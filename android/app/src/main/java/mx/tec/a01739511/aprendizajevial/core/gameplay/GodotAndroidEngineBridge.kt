package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.app.Activity
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import android.view.ViewGroup
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotHost

/**
 * Production bridge for Godot 4.7.2. The engine is initialized on the first
 * GAMEPLAY start and remains the one process-owned instance for later scenes.
 */
class GodotAndroidEngineBridge(
    activity: Activity,
    renderContainer: FrameLayout = FrameLayout(activity.applicationContext),
    private val onDiagnostic: (String) -> Unit = {}
) : GodotEngineBridge, GodotHost, GodotRenderSurface, GodotActivityBoundEngineBridge {
    companion object {
        const val CONTRACT_VERSION: Int = GODOT_CONTRACT_VERSION
        const val MAIN_PACK_PATH = "res://godot/la-ciudad-paciente.pck"

        fun mainPackCommandLine(): List<String> = listOf("--main-pack", MAIN_PACK_PATH)
    }

    private var activity: Activity? = activity
    var renderContainer: FrameLayout = renderContainer
        private set

    private var godot: Godot? = null
    private var plugin: GodotProtocolPlugin? = null
    private var initialized = false
    private var godotReady = false
    private var hostStarted = false
    private var hostResumed = false
    private var closed = false
    private var pendingStart: GodotStartMessage? = null
    private var activeListener: ((GodotMessage) -> Boolean)? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun getActivity(): Activity? = activity

    override val renderView: FrameLayout
        get() = renderContainer

    override fun getGodot(): Godot = checkNotNull(godot) {
        "Godot is available only after GAMEPLAY initializes the bridge."
    }

    override fun getCommandLine(): List<String> = mainPackCommandLine()

    override fun loadScene(
        scene: GodotSceneRegistration,
        start: GodotStartMessage,
        onMessage: (GodotMessage) -> Boolean
    ): Boolean {
        checkMainThread()
        if (closed) return false

        activeListener = onMessage
        pendingStart = start

        return runCatching {
            ensureEngine()
            dispatchPendingStartIfReady()
            true
        }.onFailure { error ->
            diagnose("Godot engine initialization failed: ${error.message}")
            pendingStart = null
            activeListener = null
        }.getOrDefault(false)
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
            return true
        }
        if (!initialized || activeListener == null) return false
        plugin?.sendCancel(sessionId)
        return true
    }

    /** Keeps the render surface mounted while removing only the active game. */
    override fun releaseScene() {
        pendingStart = null
        activeListener = null
    }

    override fun close() {
        checkMainThread()
        if (closed) return
        pendingStart = null
        activeListener = null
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
        if (!initialized || closed) return

        val currentActivity = checkNotNull(activity) {
            "Godot Activity must be rebound before the engine view is reattached."
        }
        val currentGodot = checkNotNull(godot)
        hostStarted = false
        hostResumed = false
        renderContainer = checkNotNull(
            currentGodot.onInitRenderView(this, renderContainer)
        ) {
            "Godot did not return a render container while rebinding the Activity."
        }
        currentGodot.onConfigurationChanged(currentActivity.resources.configuration)
        diagnose("Godot render host rebound to a new Activity.")
    }

    /** Mirrors GodotFragment's host detach while retaining the process singleton. */
    override fun onHostActivityDestroyed(isChangingConfigurations: Boolean) {
        checkMainThread()
        if (!closed && initialized) {
            onHostStop()
            godot?.onDestroy(this)
            (renderContainer.parent as? ViewGroup)?.removeView(renderContainer)
            hostStarted = false
            hostResumed = false
        }
        activity = null
        diagnose(
            if (isChangingConfigurations) {
                "Godot Activity detached for configuration recreation."
            } else {
                "Godot Activity detached after the app execution ended."
            }
        )
    }

    override fun onHostConfigurationChanged(newConfiguration: Configuration) {
        if (!initialized || closed) return
        godot?.onConfigurationChanged(newConfiguration)
    }

    override fun onHostStart() {
        if (!initialized || closed || hostStarted) return
        godot?.onStart(this)
        hostStarted = true
    }

    override fun onHostResume() {
        if (!initialized || closed || hostResumed) return
        onHostStart()
        godot?.onResume(this)
        hostResumed = true
    }

    override fun onHostPause() {
        if (!initialized || closed || !hostResumed) return
        godot?.onPause(this)
        hostResumed = false
    }

    override fun onHostStop() {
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

    private fun ensureEngine() {
        if (initialized) return

        val currentActivity = checkNotNull(activity) {
            "Godot Activity must be bound before starting gameplay."
        }
        val instance = Godot.getInstance(currentActivity.applicationContext)
        godot = instance
        val runtimePlugin = GodotProtocolPlugin(
            godot = instance,
            onReady = { onGodotReady() },
            onResult = { payload -> onGodotPayload(payload) }
        )
        plugin = runtimePlugin
        check(instance.initEngine(this, mainPackCommandLine(), setOf(runtimePlugin))) {
            "Godot.initEngine returned false."
        }
        renderContainer = checkNotNull(instance.onInitRenderView(this, renderContainer)) {
            "Godot did not return a render container after engine initialization."
        }
        initialized = true
        onHostStart()
        onHostResume()
    }

    private fun onGodotReady() {
        runOnMain {
            if (closed) return@runOnMain
            godotReady = true
            dispatchPendingStartIfReady()
        }
    }

    private fun dispatchPendingStartIfReady() {
        val start = pendingStart ?: return
        val runtimePlugin = plugin ?: return
        if (!godotReady) return
        pendingStart = null
        runtimePlugin.sendStart(start.toPayload())
    }

    private fun onGodotPayload(payload: Map<String, Any?>) {
        runOnMain {
            val message = payload.toGodotResultMessage()
            if (message == null) {
                diagnose("Ignored malformed Godot terminal payload.")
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

    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "Godot Android bridge must be called on the main thread."
        }
    }

    private fun diagnose(message: String) {
        onDiagnostic(message)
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
    val points = (get("points") as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
        val playerId = key as? String ?: return@mapNotNull null
        val score = (value as? Number)?.toInt() ?: return@mapNotNull null
        playerId to score
    }.toMap()
    val errorMessage = get("error_message") as? String
    return runCatching {
        GodotResultMessage(
            contractVersion = version,
            sessionId = sessionId,
            gameId = gameId,
            status = status,
            points = points,
            errorMessage = errorMessage
        )
    }.getOrNull()
}
