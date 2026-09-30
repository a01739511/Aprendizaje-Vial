package mx.tec.a01739511.aprendizajevial.core.async

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTaskSchedulerStressTest {
    @Test
    fun rapidNavigationWithRepeatedKeysLeavesOnlyLatestWorkPerKey() {
        val dispatcher = ManualTaskDispatcher()
        val scheduler = newScheduler(dispatcher)
        val keyCount = 12
        val submissionCount = 2_400
        val handles = arrayOfNulls<TaskHandle<Int>>(submissionCount)
        val results = arrayOfNulls<TaskResult<Int>>(submissionCount)
        val executedWork = mutableListOf<Int>()
        val lastSubmissionByKey = mutableMapOf<TaskKey, Int>()

        try {
            repeat(submissionCount) { index ->
                val key = TaskKey("navigation:${index % keyCount}")
                val handle = scheduler.submit(key = key) {
                    executedWork += index
                    index
                }
                handle.onComplete { results[index] = it }
                handles[index] = handle
                lastSubmissionByKey[key] = index
            }

            lastSubmissionByKey.forEach { (key, lastIndex) ->
                val handlesForKey = handles.mapIndexedNotNull { index, handle ->
                    if (index % keyCount == lastIndex % keyCount) handle else null
                }

                assertEquals(1, handlesForKey.count { !it.isDone })
                assertFalse(handles[lastIndex]!!.isDone)
                assertTrue(
                    handlesForKey
                        .filterIndexed { index, _ -> index != handlesForKey.lastIndex }
                        .all { it.isDone }
                )
                assertEquals(key, handles[lastIndex]!!.key)
            }

            dispatcher.runPending()

            assertEquals(lastSubmissionByKey.values.toSet(), executedWork.toSet())
            assertEquals(lastSubmissionByKey.size, executedWork.size)
            handles.forEachIndexed { index, handle ->
                val result = results[index]
                if (lastSubmissionByKey.values.contains(index)) {
                    assertEquals(TaskResult.Success(index), result)
                    assertTrue(handle!!.isDone)
                } else {
                    assertTrue(result is TaskResult.Cancelled)
                    assertTrue(handle!!.isDone)
                }
            }
        } finally {
            scheduler.close()
        }
    }

    @Test
    fun cancellingScopeCancelsAllPendingWorkBeforeItCanStart() {
        val dispatcher = ManualTaskDispatcher()
        val scheduler = newScheduler(dispatcher)
        val scope = scheduler.createScope()
        val taskCount = 600
        val handles = ArrayList<TaskHandle<Int>>(taskCount)
        val results = arrayOfNulls<TaskResult<Int>>(taskCount)
        val startedWork = AtomicInteger()

        try {
            repeat(taskCount) { index ->
                val handle = scheduler.submit(
                    key = TaskKey("screen:pending:$index"),
                    scope = scope
                ) {
                    startedWork.incrementAndGet()
                    index
                }
                handle.onComplete { results[index] = it }
                handles += handle
            }

            assertTrue(scope.cancel())
            assertTrue(scope.isCancelled)
            assertFalse(scope.cancel())
            assertTrue(handles.all { it.isDone })
            assertTrue(results.all { it is TaskResult.Cancelled })

            dispatcher.runPending()

            assertEquals(0, startedWork.get())
        } finally {
            scope.cancel()
            scheduler.close()
        }
    }

    @Test
    fun closedSchedulerRejectsNewWork() {
        val scheduler = newScheduler(ManualTaskDispatcher())

        scheduler.close()

        val failure = runCatching {
            scheduler.submit(key = TaskKey("navigation:after-close")) { Unit }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
    }

    private fun newScheduler(dispatcher: TaskDispatcher): AppTaskScheduler =
        DefaultAppTaskScheduler(
            dispatcher = dispatcher,
            completionExecutor = Executor { it.run() }
        )
}

private class ManualTaskDispatcher : TaskDispatcher {
    private val closed = AtomicBoolean()
    private val pendingTasks = mutableListOf<PendingTask>()

    override fun dispatch(priority: TaskPriority, task: Runnable): TaskDispatchHandle {
        check(!closed.get()) { "The test dispatcher is closed." }
        val pendingTask = PendingTask(task)
        pendingTasks += pendingTask
        return pendingTask
    }

    fun runPending() {
        val tasksToRun = pendingTasks.toList()
        pendingTasks.clear()
        tasksToRun.forEach { it.runIfNotCancelled() }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) pendingTasks.clear()
    }

    private class PendingTask(private val task: Runnable) : TaskDispatchHandle {
        private val cancelled = AtomicBoolean()

        override fun cancel(): Boolean = cancelled.compareAndSet(false, true)

        fun runIfNotCancelled() {
            if (!cancelled.get()) task.run()
        }
    }
}
