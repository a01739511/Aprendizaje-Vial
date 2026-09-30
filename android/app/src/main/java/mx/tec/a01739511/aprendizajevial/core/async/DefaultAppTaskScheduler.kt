package mx.tec.a01739511.aprendizajevial.core.async

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class DefaultAppTaskScheduler(
    private val dispatcher: TaskDispatcher = PriorityTaskDispatcher(),
    private val completionExecutor: Executor = Executor { it.run() }
) : AppTaskScheduler {
    private val activeTasks = ConcurrentHashMap<TaskKey, ScheduledTask<*>>()
    private val closed = AtomicBoolean()

    override fun createScope(): TaskScope = DefaultTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> {
        check(!closed.get()) { "The task scheduler is closed." }

        val task = ScheduledTask(
            key = key,
            priority = priority,
            scope = scope,
            work = work,
            completionExecutor = completionExecutor,
            onTerminal = { completedTask ->
                activeTasks.remove(key, completedTask)
            }
        )
        activeTasks.put(key, task)?.cancel()
        task.attachTo(scope)
        task.schedule(dispatcher)
        return task
    }

    override fun cancel(key: TaskKey): Boolean = activeTasks[key]?.cancel() ?: false

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        activeTasks.values.forEach { it.cancel() }
        activeTasks.clear()
        dispatcher.close()
    }
}

private class DefaultTaskScope : TaskScope {
    private val cancelled = AtomicBoolean()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    override val isCancelled: Boolean
        get() = cancelled.get()

    override fun cancel(): Boolean {
        if (!cancelled.compareAndSet(false, true)) return false
        listeners.forEach { it() }
        listeners.clear()
        return true
    }

    fun addCancellationListener(listener: () -> Unit) {
        if (isCancelled) {
            listener()
            return
        }
        listeners += listener
        if (isCancelled && listeners.remove(listener)) listener()
    }

    fun removeCancellationListener(listener: () -> Unit) {
        listeners.remove(listener)
    }
}

private class ScheduledTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority,
    private val scope: TaskScope?,
    private val work: () -> T,
    private val completionExecutor: Executor,
    private val onTerminal: (ScheduledTask<T>) -> Unit
) : TaskHandle<T> {
    private val terminal = AtomicBoolean()
    private val dispatchHandle = AtomicReference<TaskDispatchHandle?>()
    private val stateLock = Any()
    private val listeners = mutableListOf<(TaskResult<T>) -> Unit>()
    private var result: TaskResult<T>? = null
    private var scopeListener: (() -> Unit)? = null

    override val isDone: Boolean
        get() = terminal.get()

    fun attachTo(scope: TaskScope?) {
        val managedScope = scope as? DefaultTaskScope ?: return
        val listener: () -> Unit = { cancel() }
        scopeListener = listener
        managedScope.addCancellationListener(listener)
    }

    fun schedule(dispatcher: TaskDispatcher) {
        if (scope?.isCancelled == true) {
            finish(TaskResult.Cancelled)
            return
        }

        try {
            val handle = dispatcher.dispatch(priority, Runnable { runWork() })
            dispatchHandle.set(handle)
            if (isDone) handle.cancel()
        } catch (error: Throwable) {
            finish(TaskResult.Failure(error))
        }
    }

    override fun cancel(): Boolean {
        if (!terminal.compareAndSet(false, true)) return false
        dispatchHandle.get()?.cancel()
        complete(TaskResult.Cancelled)
        return true
    }

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        val completedResult = synchronized(stateLock) {
            result ?: run {
                listeners += listener
                null
            }
        }
        if (completedResult != null) dispatchCompletion(listener, completedResult)
    }

    private fun runWork() {
        if (isDone || scope?.isCancelled == true) {
            finish(TaskResult.Cancelled)
            return
        }

        val taskResult = try {
            TaskResult.Success(work())
        } catch (error: Throwable) {
            if (isDone || scope?.isCancelled == true) {
                TaskResult.Cancelled
            } else {
                TaskResult.Failure(error)
            }
        }
        finish(taskResult)
    }

    private fun finish(taskResult: TaskResult<T>) {
        if (!terminal.compareAndSet(false, true)) return
        complete(taskResult)
    }

    private fun complete(taskResult: TaskResult<T>) {
        val pendingListeners = synchronized(stateLock) {
            result = taskResult
            listeners.toList().also { listeners.clear() }
        }
        scopeListener?.let { listener ->
            (scope as? DefaultTaskScope)?.removeCancellationListener(listener)
        }
        onTerminal(this)
        pendingListeners.forEach { listener ->
            completionExecutor.execute(Runnable { listener(taskResult) })
        }
    }

    private fun <R> dispatchCompletion(listener: (TaskResult<R>) -> Unit, taskResult: TaskResult<R>) {
        completionExecutor.execute(Runnable { listener(taskResult) })
    }
}
