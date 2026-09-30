package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope

/** Owns the cancelable task scope associated with the currently active screen. */
class AppScreenSessionManager(
    private val taskScheduler: AppTaskScheduler
) : AutoCloseable {
    private val lock = Any()
    private var activeSession: Session? = null
    private var closed = false

    val currentDestination: AppDestination?
        get() = synchronized(lock) { activeSession?.destination }

    val currentScope: TaskScope?
        get() = synchronized(lock) { activeSession?.scope }

    fun activate(destination: AppDestination) {
        synchronized(lock) {
            check(!closed) { "The screen session manager is closed." }

            if (activeSession?.destination == destination) return

            activeSession?.scope?.cancel()
            activeSession = Session(
                destination = destination,
                scope = taskScheduler.createScope()
            )
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            activeSession?.scope?.cancel()
        }
    }

    private data class Session(
        val destination: AppDestination,
        val scope: TaskScope
    )
}
