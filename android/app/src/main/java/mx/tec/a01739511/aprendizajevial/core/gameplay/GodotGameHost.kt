package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.app.Activity
import android.content.res.Configuration
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultDelivery

enum class GodotLaunchStatus {
    STARTED,
    UNKNOWN_GAME,
    CONTRACT_MISMATCH,
    ACTIVE_SESSION,
    ENGINE_UNAVAILABLE
}

data class GodotLaunchResult(
    val status: GodotLaunchStatus,
    val gameId: String,
    val scenePath: String? = null
) {
    val started: Boolean
        get() = status == GodotLaunchStatus.STARTED
}

/**
 * One logical host for the process. It owns the active delivery gate and asks
 * the bridge to replace only the current scene, never to initialize a second
 * engine for another round.
 */
class GodotGameHost(
    private val registry: GodotGameRegistry,
    private val engine: GodotEngineBridge,
    onResult: (GameResult) -> Unit = {},
    private val onDiagnostic: (String) -> Unit = {}
) {
    private val lock = Any()
    private var activeSession: ActiveSession? = null
    private var closed = false
    private var resultListener: ((GameResult) -> Unit)? = onResult
    private var resultDeliveryEnabled = true
    private val pendingResults = mutableListOf<GameResult>()

    val isClosed: Boolean
        get() = synchronized(lock) { closed }

    val activeSessionId: String?
        get() = synchronized(lock) { activeSession?.context?.sessionId }

    val renderView: android.view.View?
        get() = (engine as? GodotRenderSurface)?.renderView

    /** Resolves the scene string and starts it only after this call. */
    fun start(context: GameLaunchContext): GodotLaunchResult {
        if (context.contractVersion != GODOT_CONTRACT_VERSION) {
            return GodotLaunchResult(
                status = GodotLaunchStatus.CONTRACT_MISMATCH,
                gameId = context.gameId
            )
        }

        val scene = registry.resolve(context.gameId)
            ?: return GodotLaunchResult(
                status = GodotLaunchStatus.UNKNOWN_GAME,
                gameId = context.gameId
            )

        val previous = synchronized(lock) {
            if (closed) {
                return GodotLaunchResult(
                    status = GodotLaunchStatus.ENGINE_UNAVAILABLE,
                    gameId = context.gameId
                )
            }
            if (activeSession?.context?.sessionId == context.sessionId) {
                return GodotLaunchResult(
                    status = GodotLaunchStatus.ACTIVE_SESSION,
                    gameId = context.gameId,
                    scenePath = activeSession?.scene?.scenePath
                )
            }
            activeSession.also { activeSession = null }
        }
        if (previous != null) {
            previous.delivery.cancel()
            engine.releaseScene()
        }

        val delivery = GameResultDelivery(
            sessionId = context.sessionId,
            gameId = context.gameId
        )
        val start = GodotStartMessage(context)
        synchronized(lock) {
            if (closed) {
                delivery.cancel()
                return GodotLaunchResult(
                    status = GodotLaunchStatus.ENGINE_UNAVAILABLE,
                    gameId = context.gameId
                )
            }
            activeSession = ActiveSession(context, scene, delivery)
        }

        val loaded = runCatching {
            engine.loadScene(scene, start, ::receive)
        }.getOrDefault(false)
        if (!loaded) {
            synchronized(lock) {
                if (activeSession?.context?.sessionId == context.sessionId) {
                    activeSession = null
                }
            }
            delivery.cancel()
            engine.releaseScene()
            return GodotLaunchResult(
                status = GodotLaunchStatus.ENGINE_UNAVAILABLE,
                gameId = context.gameId,
                scenePath = scene.scenePath
            )
        }

        return GodotLaunchResult(
            status = GodotLaunchStatus.STARTED,
            gameId = context.gameId,
            scenePath = scene.scenePath
        )
    }

    /** Accepts only a terminal message for the currently active session. */
    fun receive(message: GodotMessage): Boolean {
        if (message !is GodotResultMessage ||
            message.contractVersion != GODOT_CONTRACT_VERSION
        ) {
            onDiagnostic("Ignored non-terminal or unsupported Godot callback.")
            return false
        }

        val result = message.toGameResult()
        var listener: ((GameResult) -> Unit)? = null
        val accepted = synchronized(lock) {
            val current = activeSession ?: return@synchronized false
            if (current.context.gameId != message.gameId ||
                current.context.sessionId != message.sessionId
            ) {
                return@synchronized false
            }
            if (!current.delivery.deliver(result)) return@synchronized false
            activeSession = null
            if (resultDeliveryEnabled) listener = resultListener
            if (listener == null) pendingResults += result
            true
        }
        if (!accepted) {
            onDiagnostic(
                "Ignored stale, duplicate, foreign, or cancelled Godot result " +
                    "for session ${message.sessionId}."
            )
            return false
        }

        engine.releaseScene()
        listener?.invoke(result)
        return true
    }

    /** Emits one Android-owned cancellation and rejects any later Godot callback. */
    fun cancel(sessionId: String? = null): Boolean {
        val requestedSessionId = sessionId ?: activeSessionId ?: return false
        var listener: ((GameResult) -> Unit)? = null
        val cancelled = synchronized(lock) {
            val current = activeSession ?: return@synchronized null
            if (current.context.sessionId != requestedSessionId) return@synchronized null
            val result = GameResult.cancelled(
                sessionId = current.context.sessionId,
                gameId = current.context.gameId
            )
            if (!current.delivery.deliver(result)) return@synchronized null
            activeSession = null
            if (resultDeliveryEnabled) listener = resultListener
            if (listener == null) pendingResults += result
            result
        } ?: return false

        engine.cancelScene(requestedSessionId)
        engine.releaseScene()
        listener?.invoke(cancelled)
        return true
    }

    /** Updates the Android listener without creating another engine host. */
    fun setResultListener(listener: (GameResult) -> Unit) {
        val pending = synchronized(lock) {
            resultListener = listener
            if (!resultDeliveryEnabled) {
                emptyList()
            } else {
                pendingResults.toList().also { pendingResults.clear() }
            }
        }
        pending.forEach(listener)
    }

    fun onActivityStart() = engine.onHostStart()

    fun onActivityResume() {
        engine.onHostResume()
        val (listener, pending) = synchronized(lock) {
            resultDeliveryEnabled = true
            val currentListener = resultListener
            val readyResults = if (currentListener == null) {
                emptyList()
            } else {
                pendingResults.toList().also { pendingResults.clear() }
            }
            currentListener to readyResults
        }
        if (listener != null) pending.forEach(listener)
    }

    fun onActivityPause() {
        synchronized(lock) { resultDeliveryEnabled = false }
        engine.onHostPause()
    }

    fun onActivityStop() = engine.onHostStop()

    fun bindActivity(activity: Activity) {
        (engine as? GodotActivityBoundEngineBridge)?.bindActivity(activity)
    }

    fun onActivityCreated() = engine.onHostActivityCreated()

    fun onActivityConfigurationChanged(newConfiguration: Configuration) =
        engine.onHostConfigurationChanged(newConfiguration)

    /**
     * A configuration recreation rebinds the same process engine and keeps its
     * active game. A finished execution abandons that game but leaves the
     * process-owned engine available for the next Activity in this process.
     */
    fun onActivityDestroyed(isChangingConfigurations: Boolean) {
        val abandonedSession = synchronized(lock) {
            resultDeliveryEnabled = false
            resultListener = null
            if (isChangingConfigurations) {
                null
            } else {
                pendingResults.clear()
                activeSession.also { session ->
                    activeSession = null
                    session?.delivery?.cancel()
                }
            }
        }
        abandonedSession?.let { session ->
            engine.cancelScene(session.context.sessionId)
            engine.releaseScene()
        }
        engine.onHostActivityDestroyed(isChangingConfigurations)
    }

    /** Releases only the current scene while preserving the process-owned engine. */
    fun releaseActiveSession() {
        val session = synchronized(lock) {
            activeSession.also { activeSession = null }
        }
        if (session == null) return

        session.delivery.cancel()
        engine.cancelScene(session.context.sessionId)
        engine.releaseScene()
    }

    /** Releases the active scene without allowing a late callback to escape. */
    fun close() {
        val session = synchronized(lock) {
            if (closed) return@synchronized null
            closed = true
            resultDeliveryEnabled = false
            resultListener = null
            pendingResults.clear()
            activeSession.also { activeSession = null }
        }
        session?.let {
            it.delivery.cancel()
            engine.cancelScene(it.context.sessionId)
        }
        engine.close()
    }

    private data class ActiveSession(
        val context: GameLaunchContext,
        val scene: GodotSceneRegistration,
        val delivery: GameResultDelivery
    )
}

/** Process owner that prevents a second logical host from being created. */
object GodotGameHostProcess {
    private val lock = Any()
    private var host: GodotGameHost? = null

    fun current(): GodotGameHost? = synchronized(lock) {
        host?.takeUnless { it.isClosed }
    }

    fun obtain(
        registry: GodotGameRegistry,
        engine: GodotEngineBridge,
        onResult: (GameResult) -> Unit = {},
        onDiagnostic: (String) -> Unit = {}
    ): GodotGameHost = synchronized(lock) {
        val current = host
        if (current != null && !current.isClosed) {
            current.setResultListener(onResult)
            return@synchronized current
        }
        GodotGameHost(registry, engine, onResult, onDiagnostic).also { host = it }
    }

    fun onActivityStart() = (synchronized(lock) { host })?.onActivityStart()

    fun onActivityResume() = (synchronized(lock) { host })?.onActivityResume()

    fun onActivityPause() = (synchronized(lock) { host })?.onActivityPause()

    fun onActivityStop() = (synchronized(lock) { host })?.onActivityStop()

    fun onActivityCreated(activity: Activity) {
        val current = synchronized(lock) { host } ?: return
        current.bindActivity(activity)
        current.onActivityCreated()
    }

    fun onActivityConfigurationChanged(newConfiguration: Configuration) =
        (synchronized(lock) { host })?.onActivityConfigurationChanged(newConfiguration)

    fun onActivityDestroyed(isChangingConfigurations: Boolean) =
        (synchronized(lock) { host })?.onActivityDestroyed(isChangingConfigurations)

    fun close() {
        val current = synchronized(lock) {
            host.also { host = null }
        }
        current?.close()
    }
}
