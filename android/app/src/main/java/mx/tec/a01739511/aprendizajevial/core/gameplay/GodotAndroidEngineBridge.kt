package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.app.Activity
import android.os.Looper
import android.widget.FrameLayout
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotHost

/**
 * Production bridge for Godot 4.7.2. The engine is initialized on the first
 * GAMEPLAY start and remains the one process-owned instance for later scenes.
 */
class GodotAndroidEngineBridge(
    private val activity: Activity,
    val renderContainer: FrameLayout = FrameLayout(activity),
    private val onDiagnostic: (String) -> Unit = {}
) : GodotEngineBridge, GodotHost, GodotRenderSurface {
    companion object {
        const val CONTRACT_VERSION: Int = GODOT_CONTRACT_VERSION
        const val MAIN_PACK_PATH = "res://godot/la-ciudad-paciente.pck"

        fun mainPackCommandLine(): List<String> = listOf("--main-pack", MAIN_PACK_PATH)
    }

    private var godot: Godot? = null
    private var plugin: GodotProtocolPlugin? = null
    private var initialized = false
    private var godotReady = false
    private var hostStarted = false
    private var hostResumed = false
    private var closed = false
    private var pendingStart: GodotStartMessage? = null
    private var activeListener: ((GodotMessage) -> Boolean)? = null

    override fun getActivity(): Activity = activity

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
        renderContainer.removeAllViews()
        closed = true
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

        val instance = Godot.getInstance(activity)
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
        instance.onInitRenderView(this, renderContainer)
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
            activity.runOnUiThread(block)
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
