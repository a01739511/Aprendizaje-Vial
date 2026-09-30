package mx.tec.a01739511.aprendizajevial.core.warmup

import java.util.concurrent.atomic.AtomicReference
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination

/** Immutable description of work that may prepare one destination off the UI path. */
class ScreenWarmupSpec(
    val key: TaskKey,
    val destination: AppDestination,
    val work: () -> Unit
) {
    private var publication: (() -> Unit)? = null

    internal constructor(
        key: TaskKey,
        destination: AppDestination,
        work: () -> Unit,
        publishOnSuccess: (() -> Unit)?
    ) : this(key, destination, work) {
        publication = publishOnSuccess
    }

    internal fun publishPreparedValue() {
        publication?.invoke()
    }

    /**
     * Builds a legacy-compatible spec whose prepared value is published only
     * after the coordinator observes a successful task result.
     */
    companion object {
        fun <T : Any> prepared(
            key: TaskKey,
            destination: AppDestination,
            prepare: () -> T,
            publish: (T) -> Unit
        ): ScreenWarmupSpec {
            val preparedValue = AtomicReference<T?>(null)
            return ScreenWarmupSpec(
                key = key,
                destination = destination,
                work = { preparedValue.set(prepare()) },
                publishOnSuccess = {
                    publish(
                        preparedValue.get()
                            ?: error("Warmup publication requires a prepared value.")
                    )
                }
            )
        }
    }
}

/** Observable lifecycle of a submitted warmup item. */
enum class WarmupState {
    NOT_SUBMITTED,
    QUEUED,
    RUNNING,
    READY,
    FAILED,
    CANCELLED
}

/** Central, Compose-agnostic boundary for deferred screen preparation. */
interface ScreenWarmupCoordinator : AutoCloseable {
    /** Accepts a new key once; duplicate keys are ignored. */
    fun submit(spec: ScreenWarmupSpec): Boolean

    /** Releases queued work after the owning foreground surface is ready. */
    fun enable()

    fun state(key: TaskKey): WarmupState

    fun cancel(key: TaskKey): Boolean

    fun cancel(destination: AppDestination): Int

    override fun close()
}
