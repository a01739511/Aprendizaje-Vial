package mx.tec.a01739511.aprendizajevial.core.async

/** Stable identity for one logical application task. */
@JvmInline
value class TaskKey(val value: String) {
    init {
        require(value.isNotBlank()) { "A task key cannot be blank." }
    }
}

/** Lower ordinal values are scheduled before higher ordinal values. */
enum class TaskPriority {
    VISIBLE,
    NEARBY,
    PREFETCH,
    MAINTENANCE
}

/** Cancelable lifetime owned by a screen, feature, or other application scope. */
interface TaskScope : AutoCloseable {
    val isCancelled: Boolean

    fun cancel(): Boolean

    override fun close() {
        cancel()
    }
}

/** Terminal result delivered to a task observer. */
sealed class TaskResult<out T> {
    data class Success<T>(val value: T) : TaskResult<T>()

    data class Failure(val error: Throwable) : TaskResult<Nothing>()

    data object Cancelled : TaskResult<Nothing>()
}

/** Public handle for observing or cancelling one submitted task. */
interface TaskHandle<T> {
    val key: TaskKey
    val priority: TaskPriority
    val isDone: Boolean

    fun cancel(): Boolean

    fun onComplete(listener: (TaskResult<T>) -> Unit)
}

/** Injectable execution boundary used by [AppTaskScheduler]. */
interface TaskDispatcher : AutoCloseable {
    fun dispatch(priority: TaskPriority, task: Runnable): TaskDispatchHandle
}

/** Cancellation boundary returned by a [TaskDispatcher]. */
interface TaskDispatchHandle {
    fun cancel(): Boolean
}

/** Transversal task submission boundary for every application feature. */
interface AppTaskScheduler : AutoCloseable {
    fun createScope(): TaskScope

    fun <T> submit(
        key: TaskKey,
        priority: TaskPriority = TaskPriority.VISIBLE,
        scope: TaskScope? = null,
        work: () -> T
    ): TaskHandle<T>

    fun cancel(key: TaskKey): Boolean

    override fun close()
}
