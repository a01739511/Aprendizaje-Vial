package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.app.Activity
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.widget.FrameLayout
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.view.ViewCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.godotengine.godot.Dictionary as GodotDictionary
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotHost
import org.godotengine.godot.utils.ProcessPhoenix
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Production bridge for Godot 4.7.2. The engine can be initialized during the
 * native intro and remains the one process-owned instance for later scenes.
 */
class GodotAndroidEngineBridge(
    activity: Activity,
    renderContainer: FrameLayout = FrameLayout(activity.applicationContext),
    private val onDiagnostic: (String) -> Unit = {}
) : GodotEngineBridge, GodotHost, GodotRenderSurface, GodotActivityBoundEngineBridge {
    companion object {
        const val CONTRACT_VERSION: Int = GODOT_CONTRACT_VERSION
        const val MAIN_PACK_PATH = "res://godot/la-ciudad-paciente.pck"
        private const val HOST_READY_TIMEOUT_MS = 30_000L
        private const val GAMEPLAY_START_TIMEOUT_MS = 30_000L
        private const val RENDER_FRAME_TIMEOUT_MS = 12_000L

        fun mainPackCommandLine(): List<String> = listOf(
            "--main-pack",
            MAIN_PACK_PATH,
            "--disable_godot_splash"
        )

        private val engineInitializationExecutor = Executors.newSingleThreadExecutor { task ->
            Thread({
                runCatching {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                }
                task.run()
            }, "GodotEngineInitialization").apply { isDaemon = true }
        }
    }

    private var activity: Activity? = activity
    var renderContainer: FrameLayout = renderContainer
        private set

    private var godot: Godot? = null
    private var plugin: GodotProtocolPlugin? = null
    private var engineInitializationStarted = false
    private var nativeEngineInitialized = false
    private var initialized = false
    private var godotReady = false
    private var hostStarted = false
    private var hostResumed = false
    private var hostShouldBeStarted = false
    private var hostShouldBeResumed = false
    private var closed = false
    private var initializationFailure: String? = null
    private var pendingStart: GodotStartMessage? = null
    private var activeGameplaySessionId: String? = null
    private var activeListener: ((GodotMessage) -> Boolean)? = null
    private var appAudioEnabled = true
    private var audioEnabledRequestListener: ((Boolean) -> Unit)? = null
    private val lastRenderedFrameElapsedMs = AtomicLong(0L)
    private val processRecoveryScheduled = AtomicBoolean(false)
    private var resumeFrameBaselineElapsedMs = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val renderFrameWatchdog = object : Runnable {
        override fun run() {
            if (!shouldMonitorGameplayRendering()) return
            val now = SystemClock.elapsedRealtime()
            val lastFrame = lastRenderedFrameElapsedMs.get()
            val frameArrivedAfterResume = lastFrame > resumeFrameBaselineElapsedMs
            if (!frameArrivedAfterResume || now - lastFrame > RENDER_FRAME_TIMEOUT_MS) {
                requestProcessRecovery(
                    "Godot did not render after Android resumed " +
                        "(last frame ${now - lastFrame} ms ago)."
                )
                return
            }
            resumeFrameBaselineElapsedMs = lastFrame
            mainHandler.postDelayed(this, RENDER_FRAME_TIMEOUT_MS)
        }
    }
    private val hostReadinessTimeout = Runnable {
        if (!closed && pendingStart != null && !godotReady) {
            val message = "Godot no confirmó que el minijuego estuviera listo a tiempo."
            mutableInitializationError.value = message
            diagnose(message)
        }
    }
    private val gameplayStartTimeout = Runnable {
        if (!closed && activeGameplaySessionId != null && activeListener != null &&
            !mutableGameplayReadiness.value
        ) {
            val message = "Godot no confirmó el inicio del minijuego a tiempo."
            mutableInitializationError.value = message
            diagnose(message)
        }
    }
    private val mutableGameplayReadiness = MutableStateFlow(false)
    private val mutableInitializationError = MutableStateFlow<String?>(null)

    override val gameplayReadiness: StateFlow<Boolean> =
        mutableGameplayReadiness.asStateFlow()
    override val initializationError: StateFlow<String?> =
        mutableInitializationError.asStateFlow()
    override val isGameplayReady: Boolean
        get() = mutableGameplayReadiness.value

    override fun getActivity(): Activity? = activity

    override val renderView: FrameLayout
        get() = renderContainer

    override fun getGodot(): Godot = checkNotNull(godot) {
        "Godot is available only after GAMEPLAY initializes the bridge."
    }

    override fun getCommandLine(): List<String> = mainPackCommandLine()

    /** Starts the engine early while Android keeps its own UI in front. */
    override fun prepareEngine(): Boolean {
        checkMainThread()
        if (closed) return false
        return runCatching {
            ensureEngine()
            true
        }.onFailure { error ->
            failEngineInitialization(error)
        }.getOrDefault(false)
    }

    override fun loadScene(
        scene: GodotSceneRegistration,
        start: GodotStartMessage,
        onMessage: (GodotMessage) -> Boolean
    ): Boolean {
        checkMainThread()
        if (closed) return false

        diagnose(
            "Godot START requested: session=${start.sessionId}, game=${start.gameId}, " +
                "surfaceReady=$initialized, hostReady=$godotReady."
        )
        activeListener = onMessage
        pendingStart = start
        activeGameplaySessionId = start.sessionId
        mutableGameplayReadiness.value = false
        mutableInitializationError.value = null

        return runCatching {
            ensureEngine()
            scheduleHostReadyTimeout()
            dispatchPendingStartIfReady()
            scheduleRenderFrameWatchdog()
            true
        }.onFailure { error ->
            failEngineInitialization(error)
        }.getOrDefault(false)
    }

    override fun setAudioEnabled(enabled: Boolean) {
        runOnMain {
            if (appAudioEnabled == enabled) return@runOnMain
            appAudioEnabled = enabled
            plugin?.sendAudioEnabled(enabled)
        }
    }

    override fun setAudioEnabledRequestListener(listener: ((Boolean) -> Unit)?) {
        runOnMain { audioEnabledRequestListener = listener }
    }

    override fun bindActivity(activity: Activity) {
        checkMainThread()
        check(!closed) { "A closed Godot bridge cannot bind another Activity." }
        this.activity = activity
    }

    override fun cancelScene(sessionId: String): Boolean {
        checkMainThread()
        if (closed) return false
        if (pendingStart?.sessionId == sessionId) {
            pendingStart = null
            activeGameplaySessionId = null
            activeListener = null
            mutableGameplayReadiness.value = false
            mutableInitializationError.value = null
            mainHandler.removeCallbacks(hostReadinessTimeout)
            mainHandler.removeCallbacks(gameplayStartTimeout)
            mainHandler.removeCallbacks(renderFrameWatchdog)
            return true
        }
        if (!initialized || activeListener == null) return false
        plugin?.sendCancel(sessionId)
        return true
    }

    /** Keeps the render surface mounted while removing only the active game. */
    override fun releaseScene() {
        pendingStart = null
        activeGameplaySessionId = null
        activeListener = null
        mutableGameplayReadiness.value = false
        mutableInitializationError.value = null
        mainHandler.removeCallbacks(hostReadinessTimeout)
        mainHandler.removeCallbacks(gameplayStartTimeout)
        mainHandler.removeCallbacks(renderFrameWatchdog)
    }

    override fun close() {
        checkMainThread()
        if (closed) return
        mainHandler.removeCallbacks(hostReadinessTimeout)
        mainHandler.removeCallbacks(gameplayStartTimeout)
        mainHandler.removeCallbacks(renderFrameWatchdog)
        pendingStart = null
        activeGameplaySessionId = null
        activeListener = null
        mutableGameplayReadiness.value = false
        onHostStop()
        godot?.onDestroy(this)
        (renderContainer.parent as? ViewGroup)?.removeView(renderContainer)
        renderContainer.removeAllViews()
        activity = null
        closed = true
    }

    /** Reuses this bridge, plugin, router, and render container after Activity recreation. */
    override fun onHostActivityCreated() {
        checkMainThread()
        if (closed || !nativeEngineInitialized) return

        val currentActivity = checkNotNull(activity) {
            "Godot Activity must be rebound before the engine view is reattached."
        }
        val currentGodot = checkNotNull(godot)
        if (!initialized) {
            finishEngineInitialization()
            currentGodot.onConfigurationChanged(currentActivity.resources.configuration)
            return
        }
        hostStarted = false
        hostResumed = false
        renderContainer = initializeRenderView(currentGodot, renderContainer)
        currentGodot.onConfigurationChanged(currentActivity.resources.configuration)
        diagnose("Godot render host rebound to a new Activity.")
    }

    /** Mirrors GodotFragment's host detach while retaining the process singleton. */
    override fun onHostActivityDestroyed(isChangingConfigurations: Boolean) {
        checkMainThread()
        mainHandler.removeCallbacks(renderFrameWatchdog)
        hostShouldBeStarted = false
        hostShouldBeResumed = false
        if (!closed && initialized) {
            onHostStop()
            (renderContainer.parent as? ViewGroup)?.removeView(renderContainer)
            hostStarted = false
            hostResumed = false
            diagnose("Godot render host detached; process engine retained.")
        }
        activity = null
        diagnose(
            if (isChangingConfigurations) {
                "Godot Activity detached for configuration recreation."
            } else {
                "Godot Activity detached; process engine retained for the next Activity."
            }
        )
    }

    override fun onHostConfigurationChanged(newConfiguration: Configuration) {
        if (!initialized || closed) return
        godot?.onConfigurationChanged(newConfiguration)
    }

    override fun onHostStart() {
        hostShouldBeStarted = true
        if (!initialized || closed || hostStarted) return
        godot?.onStart(this)
        hostStarted = true
    }

    override fun onHostResume() {
        hostShouldBeResumed = true
        if (!initialized || closed || hostResumed) return
        if (godotReady && godot?.runStatus != Godot.RunStatus.STARTED) {
            requestProcessRecovery("Godot was no longer running when Android resumed.")
            return
        }
        onHostStart()
        resumeFrameBaselineElapsedMs = lastRenderedFrameElapsedMs.get()
        godot?.onResume(this)
        hostResumed = true
        scheduleRenderFrameWatchdog()
    }

    override fun onHostPause() {
        hostShouldBeResumed = false
        if (!initialized || closed || !hostResumed) return
        mainHandler.removeCallbacks(renderFrameWatchdog)
        godot?.onPause(this)
        hostResumed = false
    }

    override fun onHostStop() {
        hostShouldBeResumed = false
        hostShouldBeStarted = false
        if (!initialized || closed) return
        if (hostResumed) onHostPause()
        if (hostStarted) {
            godot?.onStop(this)
            hostStarted = false
        }
    }

    override fun onGodotMainLoopStarted() {
        diagnose("Godot main loop started.")
    }

    override fun onGodotRestartRequested(instance: Godot) {
        if (instance !== godot) return
        requestProcessRecovery("Godot requested a full runtime restart.")
    }

    override fun onGodotForceQuit(instance: Godot) {
        if (instance !== godot) return
        runOnMain {
            val currentActivity = activity
            if (currentActivity != null) {
                diagnose("Godot could not stop its renderer; terminating the stale process.")
                ProcessPhoenix.forceQuit(currentActivity)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    private fun ensureEngine() {
        if (initialized || engineInitializationStarted) return
        initializationFailure?.let { throw IllegalStateException(it) }
        if (nativeEngineInitialized) {
            finishEngineInitialization()
            return
        }

        val currentActivity = checkNotNull(activity) {
            "Godot Activity must be bound before starting gameplay."
        }
        val instance = Godot.getInstance(currentActivity.applicationContext)
        godot = instance
        val runtimePlugin = GodotProtocolPlugin(
            godot = instance,
            onReady = { onGodotReady() },
            onGameplayReady = { sessionId -> onGodotGameplayReady(sessionId) },
            onResult = { payload -> onGodotPayload(payload) },
            audioEnabledState = { appAudioEnabled },
            onAudioEnabledRequested = { enabled ->
                runOnMain {
                    if (!closed) audioEnabledRequestListener?.invoke(enabled)
                }
            },
            onRenderedFrame = { lastRenderedFrameElapsedMs.set(SystemClock.elapsedRealtime()) }
        )
        plugin = runtimePlugin
        engineInitializationStarted = true
        diagnose("Godot native initialization queued at background priority.")
        try {
            engineInitializationExecutor.execute {
                val failure = runCatching {
                    check(instance.initEngine(this, mainPackCommandLine(), setOf(runtimePlugin))) {
                        "Godot.initEngine returned false."
                    }
                }.exceptionOrNull()
                mainHandler.post {
                    if (closed) {
                        instance.onDestroy(this)
                    } else if (failure != null) {
                        failEngineInitialization(failure)
                    } else {
                        nativeEngineInitialized = true
                        finishEngineInitialization()
                    }
                }
            }
        } catch (error: Throwable) {
            engineInitializationStarted = false
            throw error
        }
    }

    /** Completes Android View and lifecycle setup after Godot's native setup. */
    private fun finishEngineInitialization() {
        checkMainThread()
        if (!nativeEngineInitialized || initialized || closed || activity == null) return

        runCatching {
            val instance = checkNotNull(godot)
            renderContainer = initializeRenderView(instance, renderContainer)
            initialized = true
            when {
                hostShouldBeResumed -> onHostResume()
                hostShouldBeStarted -> onHostStart()
            }
            diagnose("Godot render surface attached after native initialization.")
            dispatchPendingStartIfReady()
        }.onFailure(::failEngineInitialization)
    }

    private fun failEngineInitialization(error: Throwable) {
        checkMainThread()
        mainHandler.removeCallbacks(hostReadinessTimeout)
        mainHandler.removeCallbacks(gameplayStartTimeout)
        initializationFailure = error.message ?: error.javaClass.simpleName
        pendingStart = null
        activeGameplaySessionId = null
        activeListener = null
        mutableGameplayReadiness.value = false
        mutableInitializationError.value = initializationFailure
        diagnose("Godot engine initialization failed: $initializationFailure")
    }

    private fun onGodotReady() {
        runOnMain {
            if (closed) return@runOnMain
            mainHandler.removeCallbacks(hostReadinessTimeout)
            godotReady = true
            mutableInitializationError.value = null
            diagnose("Godot host ready to receive START.")
            dispatchPendingStartIfReady()
        }
    }

    private fun onGodotGameplayReady(sessionId: String) {
        runOnMain {
            if (closed || activeGameplaySessionId != sessionId || activeListener == null) {
                diagnose("Ignored gameplay-ready callback for stale session $sessionId.")
                return@runOnMain
            }
            mainHandler.removeCallbacks(gameplayStartTimeout)
            mutableInitializationError.value = null
            mutableGameplayReadiness.value = true
            diagnose("Godot gameplay ready for session $sessionId.")
            scheduleRenderFrameWatchdog()
        }
    }

    /** Removes the embedded host's window side effects from Android-owned screens. */
    private fun initializeRenderView(
        engine: Godot,
        providedContainer: FrameLayout
    ): FrameLayout {
        val currentActivity = checkNotNull(activity) {
            "Godot Activity must be bound before initializing its render view."
        }
        val alreadyTurnScreenOn =
            currentActivity.window.attributes.flags and
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON != 0
        val initializedContainer = try {
            engine.onInitRenderView(this, providedContainer)
        } finally {
            if (!alreadyTurnScreenOn) {
                currentActivity.window.clearFlags(
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
            // Godot installs a decor-wide IME animation callback. The app owns
            // keyboard and window-inset behavior on its native screens.
            ViewCompat.setWindowInsetsAnimationCallback(
                currentActivity.window.decorView,
                null
            )
        }
        return checkNotNull(initializedContainer) {
            "Godot did not return a render container."
        }
    }

    private fun dispatchPendingStartIfReady() {
        val start = pendingStart ?: return
        val runtimePlugin = plugin ?: return
        if (!godotReady) return
        pendingStart = null
        diagnose("Sending Godot START: session=${start.sessionId}, game=${start.gameId}.")
        mainHandler.removeCallbacks(gameplayStartTimeout)
        mainHandler.postDelayed(gameplayStartTimeout, GAMEPLAY_START_TIMEOUT_MS)
        runtimePlugin.sendAudioEnabled(appAudioEnabled)
        val isPhone = (activity?.resources?.configuration?.smallestScreenWidthDp ?: 600) < 600
        runtimePlugin.sendStart(start.toPayload() + ("phone_layout" to isPhone))
    }

    private fun onGodotPayload(payload: Map<String, Any?>) {
        runOnMain {
            val message = payload.toGodotResultMessage()
            if (message == null) {
                diagnose(
                    "Ignored malformed Godot terminal payload: " +
                        payload.entries.joinToString { (key, value) ->
                            "$key=${value.variantShape()}"
                        }
                )
                return@runOnMain
            }
            val listener = activeListener
            if (listener == null) {
                diagnose("Ignored late Godot result for session ${message.sessionId}.")
                return@runOnMain
            }
            listener(message)
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun scheduleRenderFrameWatchdog() {
        mainHandler.removeCallbacks(renderFrameWatchdog)
        if (shouldMonitorGameplayRendering()) {
            mainHandler.postDelayed(renderFrameWatchdog, RENDER_FRAME_TIMEOUT_MS)
        }
    }

    private fun shouldMonitorGameplayRendering(): Boolean =
        !closed && hostResumed && godotReady &&
            mutableGameplayReadiness.value && activeListener != null

    private fun requestProcessRecovery(reason: String) {
        if (!processRecoveryScheduled.compareAndSet(false, true)) return
        runOnMain {
            if (closed) return@runOnMain
            val currentActivity = activity
            if (currentActivity == null) {
                processRecoveryScheduled.set(false)
                diagnose("Godot process recovery was deferred because no Activity is bound.")
                return@runOnMain
            }
            diagnose("$reason Restarting the app process to recreate Godot.")
            runCatching { ProcessPhoenix.triggerRebirth(currentActivity) }
                .onFailure { error ->
                    processRecoveryScheduled.set(false)
                    diagnose("Godot process recovery failed: ${error.message}")
                }
        }
    }

    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "Godot Android bridge must be called on the main thread."
        }
    }

    private fun diagnose(message: String) {
        onDiagnostic(message)
    }

    private fun scheduleHostReadyTimeout() {
        mainHandler.removeCallbacks(hostReadinessTimeout)
        if (pendingStart != null && !godotReady) {
            mainHandler.postDelayed(
                hostReadinessTimeout,
                HOST_READY_TIMEOUT_MS
            )
        }
    }
}

private fun Map<String, Any?>.toGodotResultMessage(): GodotResultMessage? {
    val version = (get("protocol_version") as? Number)?.toInt() ?: return null
    val sessionId = get("session_id") as? String ?: return null
    val gameId = get("game_id") as? String ?: return null
    val status = when (get("type") as? String) {
        "COMPLETED" -> mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus.COMPLETED
        "CANCELLED" -> mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus.CANCELLED
        "ERROR" -> mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus.ERROR
        else -> return null
    }
    val rawPoints = get("points").toVariantMap() ?: return null
    val points = mutableMapOf<String, Int>()
    for ((key, value) in rawPoints) {
        val recipientId = key as? String ?: return null
        val score = value.toExactInt() ?: return null
        if (recipientId.isBlank() || score < 0) return null
        points[recipientId] = score
    }
    val completedGameIds = if (containsKey("completed_game_ids")) {
        get("completed_game_ids").toStringList() ?: return null
    } else {
        emptyList()
    }
    val podium = if (containsKey("podium")) {
        val rawPodium = get("podium").toVariantList() ?: return null
        val entries = mutableListOf<mx.tec.a01739511.aprendizajevial.core.minigames.GamePodiumEntry>()
        for (item in rawPodium) {
            val entry = item.toVariantMap() ?: return null
            val recipientId = entry["recipient_id"] as? String ?: return null
            val displayName = entry["display_name"] as? String ?: return null
            val score = entry["points"].toExactInt() ?: return null
            val rank = entry["rank"].toExactInt() ?: return null
            val isTeam = entry["is_team"] as? Boolean ?: return null
            val memberIds = entry["member_ids"].toStringList() ?: return null
            val memberNames = entry["member_names"].toStringList() ?: return null
            entries += mx.tec.a01739511.aprendizajevial.core.minigames.GamePodiumEntry(
                    recipientId = recipientId,
                    displayName = displayName,
                    points = score,
                    rank = rank,
                    isTeam = isTeam,
                    memberIds = memberIds,
                    memberNames = memberNames
                )
        }
        entries
    } else {
        emptyList()
    }
    val errorMessage = if (containsKey("error_message")) {
        get("error_message") as? String ?: return null
    } else {
        null
    }
    val passed = if (containsKey("passed")) {
        get("passed") as? Boolean ?: return null
    } else {
        null
    }
    return runCatching {
        GodotResultMessage(
            contractVersion = version,
            sessionId = sessionId,
            gameId = gameId,
            status = status,
            points = points,
            errorMessage = errorMessage,
            completedGameIds = completedGameIds,
            podium = podium,
            passed = passed
        )
    }.getOrNull()
}

private fun Any?.toExactInt(): Int? {
    val number = this as? Number ?: return null
    val value = number.toLong()
    if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return null
    if (number.toDouble() != value.toDouble()) return null
    return value.toInt()
}

private fun Any?.toStringList(): List<String>? {
    val values = toVariantList() ?: return null
    val strings = mutableListOf<String>()
    for (value in values) {
        strings += value as? String ?: return null
    }
    return strings
}

private fun Any?.toVariantList(): List<Any?>? = when (this) {
    is List<*> -> this
    is Array<*> -> asList()
    is Iterable<*> -> toList()
    else -> null
}

private fun Any?.toVariantMap(): Map<*, *>? = when (this) {
    is Map<*, *> -> this
    is GodotDictionary -> entries.associate { (key, value) -> key to value }
    else -> null
}

private fun Any?.variantShape(): String = when (this) {
    null -> "null"
    is Map<*, *> -> "Map(${size})"
    is GodotDictionary -> "GodotDictionary(${size})"
    is List<*> -> "List(${size})"
    is Array<*> -> "Array(${size})"
    is Iterable<*> -> "Iterable"
    else -> javaClass.simpleName
}
