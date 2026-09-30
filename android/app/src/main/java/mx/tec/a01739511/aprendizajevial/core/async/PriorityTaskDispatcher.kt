package mx.tec.a01739511.aprendizajevial.core.async

import java.util.Comparator
import java.util.concurrent.FutureTask
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class PriorityTaskDispatcher(
    workerCount: Int = defaultWorkerCount(),
    threadFactory: ThreadFactory = NamedTaskThreadFactory()
) : TaskDispatcher {
    init {
        require(workerCount > 0) { "The task dispatcher needs at least one worker." }
    }

    private val sequence = AtomicLong()
    private val executor = ThreadPoolExecutor(
        workerCount,
        workerCount,
        0L,
        TimeUnit.MILLISECONDS,
        PriorityBlockingQueue(11, PrioritizedTaskComparator),
        threadFactory
    )

    override fun dispatch(priority: TaskPriority, task: Runnable): TaskDispatchHandle {
        val future = PrioritizedFutureTask(
            priority = priority,
            sequence = sequence.getAndIncrement(),
            task = task
        )
        executor.execute(future)
        return FutureTaskHandle(future)
    }

    override fun close() {
        executor.shutdownNow()
    }

    private class PrioritizedFutureTask(
        val priority: TaskPriority,
        val sequence: Long,
        task: Runnable
    ) : FutureTask<Unit>(task, Unit)

    private class FutureTaskHandle(
        private val future: PrioritizedFutureTask
    ) : TaskDispatchHandle {
        override fun cancel(): Boolean = future.cancel(true)
    }

    private object PrioritizedTaskComparator : Comparator<Runnable> {
        override fun compare(first: Runnable, second: Runnable): Int {
            val firstTask = first as PrioritizedFutureTask
            val secondTask = second as PrioritizedFutureTask
            return compareValuesBy(
                firstTask,
                secondTask,
                { it.priority.ordinal },
                { it.sequence }
            )
        }
    }

    private class NamedTaskThreadFactory : ThreadFactory {
        private val nextId = AtomicInteger()

        override fun newThread(runnable: Runnable): Thread = Thread(
            runnable,
            "app-task-${nextId.incrementAndGet()}"
        ).apply {
            isDaemon = true
        }
    }

    private companion object {
        fun defaultWorkerCount(): Int =
            Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
    }
}
