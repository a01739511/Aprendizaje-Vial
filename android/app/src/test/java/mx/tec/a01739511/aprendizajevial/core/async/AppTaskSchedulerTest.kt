package mx.tec.a01739511.aprendizajevial.core.async

import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTaskSchedulerTest {
    @Test
    fun submittingNewWorkWithSameKeyCancelsPreviousWork() {
        val firstStarted = CountDownLatch(1)
        val firstInterrupted = CountDownLatch(1)
        val firstCompleted = CountDownLatch(1)
        val replacementStarted = CountDownLatch(1)
        val replacementCompleted = CountDownLatch(1)
        val firstResult = AtomicReference<TaskResult<String>>()
        val replacementResult = AtomicReference<TaskResult<String>>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val key = TaskKey("screen:individual:map")

        try {
            val firstHandle = scheduler.submit(key = key) {
                firstStarted.countDown()
                try {
                    CountDownLatch(1).await()
                    "stale"
                } catch (error: InterruptedException) {
                    firstInterrupted.countDown()
                    Thread.currentThread().interrupt()
                    "ignored"
                }
            }
            firstHandle.onComplete {
                firstResult.set(it)
                firstCompleted.countDown()
            }
            assertTrue(firstStarted.await(1, TimeUnit.SECONDS))

            val replacementHandle = scheduler.submit(key = key) {
                replacementStarted.countDown()
                "fresh"
            }
            replacementHandle.onComplete {
                replacementResult.set(it)
                replacementCompleted.countDown()
            }

            assertTrue(firstInterrupted.await(1, TimeUnit.SECONDS))
            assertTrue(firstCompleted.await(1, TimeUnit.SECONDS))
            assertTrue(replacementStarted.await(1, TimeUnit.SECONDS))
            assertTrue(replacementCompleted.await(1, TimeUnit.SECONDS))
            assertTrue(firstResult.get() is TaskResult.Cancelled)
            assertEquals(TaskResult.Success("fresh"), replacementResult.get())
            assertTrue(firstHandle.isDone)
            assertTrue(replacementHandle.isDone)
        } finally {
            scheduler.close()
        }
    }

    @Test
    fun submittingHeavyWorkReturnsBeforeWorkCompletes() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val completed = CountDownLatch(1)
        val workerThread = AtomicReference<Thread>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )

        try {
            val handle = scheduler.submit(
                key = TaskKey("home:individual:initial"),
                priority = TaskPriority.VISIBLE
            ) {
                workerThread.set(Thread.currentThread())
                started.countDown()
                release.await(2, TimeUnit.SECONDS)
                "ready"
            }
            handle.onComplete { completed.countDown() }

            assertTrue(started.await(1, TimeUnit.SECONDS))
            assertFalse(completed.await(50, TimeUnit.MILLISECONDS))
            assertNotSame(Thread.currentThread(), workerThread.get())

            release.countDown()
            assertTrue(completed.await(1, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            scheduler.close()
        }
    }

    @Test
    fun queuedWorkRunsFromHighestToLowestPriority() {
        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        val queuedWorkFinished = CountDownLatch(4)
        val executionOrder = Collections.synchronizedList(mutableListOf<String>())
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )

        try {
            scheduler.submit(
                key = TaskKey("priority:blocker"),
                priority = TaskPriority.VISIBLE
            ) {
                blockerStarted.countDown()
                releaseBlocker.await(2, TimeUnit.SECONDS)
            }
            assertTrue(blockerStarted.await(1, TimeUnit.SECONDS))

            scheduler.submit(
                key = TaskKey("priority:maintenance"),
                priority = TaskPriority.MAINTENANCE
            ) {
                executionOrder += "maintenance"
                queuedWorkFinished.countDown()
            }
            scheduler.submit(
                key = TaskKey("priority:prefetch"),
                priority = TaskPriority.PREFETCH
            ) {
                executionOrder += "prefetch"
                queuedWorkFinished.countDown()
            }
            scheduler.submit(
                key = TaskKey("priority:nearby"),
                priority = TaskPriority.NEARBY
            ) {
                executionOrder += "nearby"
                queuedWorkFinished.countDown()
            }
            scheduler.submit(
                key = TaskKey("priority:visible"),
                priority = TaskPriority.VISIBLE
            ) {
                executionOrder += "visible"
                queuedWorkFinished.countDown()
            }

            releaseBlocker.countDown()
            assertTrue(queuedWorkFinished.await(1, TimeUnit.SECONDS))
            assertEquals(
                listOf("visible", "nearby", "prefetch", "maintenance"),
                executionOrder.toList()
            )
        } finally {
            releaseBlocker.countDown()
            scheduler.close()
        }
    }

    @Test
    fun cancellingByStableKeyCancelsPendingWork() {
        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        val taskCompleted = CountDownLatch(1)
        val taskStarted = AtomicReference(false)
        val result = AtomicReference<TaskResult<String>>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val queuedKey = TaskKey("map:visible:region-01")

        try {
            scheduler.submit(
                key = TaskKey("cancel:blocker"),
                priority = TaskPriority.VISIBLE
            ) {
                blockerStarted.countDown()
                releaseBlocker.await(2, TimeUnit.SECONDS)
            }
            assertTrue(blockerStarted.await(1, TimeUnit.SECONDS))

            val handle = scheduler.submit(
                key = queuedKey,
                priority = TaskPriority.VISIBLE
            ) {
                taskStarted.set(true)
                "should not run"
            }
            handle.onComplete {
                result.set(it)
                taskCompleted.countDown()
            }

            assertTrue(scheduler.cancel(queuedKey))
            assertTrue(taskCompleted.await(1, TimeUnit.SECONDS))
            assertTrue(result.get() is TaskResult.Cancelled)

            releaseBlocker.countDown()
            assertFalse(taskStarted.get())
            assertFalse(scheduler.cancel(queuedKey))
        } finally {
            releaseBlocker.countDown()
            scheduler.close()
        }
    }

    @Test
    fun cancellingScopeCancelsAllItsPendingWork() {
        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        val scopedTasksCompleted = CountDownLatch(2)
        val scopedTasksStarted = AtomicInteger()
        val results = CopyOnWriteArrayList<TaskResult<String>>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val scope = scheduler.createScope()

        try {
            scheduler.submit(
                key = TaskKey("scope:blocker"),
                priority = TaskPriority.VISIBLE
            ) {
                blockerStarted.countDown()
                releaseBlocker.await(2, TimeUnit.SECONDS)
            }
            assertTrue(blockerStarted.await(1, TimeUnit.SECONDS))

            val firstHandle = scheduler.submit(
                key = TaskKey("scope:screen-content:header"),
                priority = TaskPriority.VISIBLE,
                scope = scope
            ) {
                scopedTasksStarted.incrementAndGet()
                "should not run:header"
            }
            firstHandle.onComplete {
                results += it
                scopedTasksCompleted.countDown()
            }
            val secondHandle = scheduler.submit(
                key = TaskKey("scope:screen-content:body"),
                priority = TaskPriority.NEARBY,
                scope = scope
            ) {
                scopedTasksStarted.incrementAndGet()
                "should not run:body"
            }
            secondHandle.onComplete {
                results += it
                scopedTasksCompleted.countDown()
            }

            assertTrue(scope.cancel())
            assertTrue(scope.isCancelled)
            assertTrue(scopedTasksCompleted.await(1, TimeUnit.SECONDS))
            assertEquals(2, results.size)
            assertTrue(results.all { it is TaskResult.Cancelled })

            releaseBlocker.countDown()
            assertEquals(0, scopedTasksStarted.get())
            assertFalse(scope.cancel())
        } finally {
            releaseBlocker.countDown()
            scheduler.close()
        }
    }

    @Test
    fun completedWorkReportsSuccessThroughItsPublicHandle() {
        val completed = CountDownLatch(1)
        val result = AtomicReference<TaskResult<String>>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )

        try {
            val handle = scheduler.submit(
                key = TaskKey("result:success"),
                priority = TaskPriority.VISIBLE
            ) {
                "ready"
            }
            handle.onComplete {
                result.set(it)
                completed.countDown()
            }

            assertTrue(completed.await(1, TimeUnit.SECONDS))
            assertEquals(TaskResult.Success("ready"), result.get())
            assertTrue(handle.isDone)
        } finally {
            scheduler.close()
        }
    }

    @Test
    fun registeringListenerAfterCompletionDeliversStoredResult() {
        val initialListenerCompleted = CountDownLatch(1)
        val lateListenerCompleted = CountDownLatch(1)
        val lateResult = AtomicReference<TaskResult<String>>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )

        try {
            val handle = scheduler.submit(
                key = TaskKey("result:late-listener"),
                priority = TaskPriority.VISIBLE
            ) {
                "ready"
            }
            handle.onComplete {
                assertTrue(handle.isDone)
                initialListenerCompleted.countDown()
            }

            assertTrue(initialListenerCompleted.await(1, TimeUnit.SECONDS))
            assertTrue(handle.isDone)

            handle.onComplete {
                lateResult.set(it)
                lateListenerCompleted.countDown()
            }

            assertTrue(lateListenerCompleted.await(1, TimeUnit.SECONDS))
            assertEquals(TaskResult.Success("ready"), lateResult.get())
        } finally {
            scheduler.close()
        }
    }

    @Test
    fun cancellingRunningWorkInterruptsItAndReportsCancellation() {
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val completed = CountDownLatch(1)
        val result = AtomicReference<TaskResult<String>>()
        val scheduler: AppTaskScheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )

        try {
            val handle = scheduler.submit(
                key = TaskKey("cancel:running"),
                priority = TaskPriority.VISIBLE
            ) {
                started.countDown()
                try {
                    CountDownLatch(1).await()
                    "unexpected"
                } catch (error: InterruptedException) {
                    interrupted.countDown()
                    Thread.currentThread().interrupt()
                    "ignored"
                }
            }
            handle.onComplete {
                result.set(it)
                completed.countDown()
            }

            assertTrue(started.await(1, TimeUnit.SECONDS))
            assertTrue(handle.cancel())
            assertTrue(interrupted.await(1, TimeUnit.SECONDS))
            assertTrue(completed.await(1, TimeUnit.SECONDS))
            assertTrue(result.get() is TaskResult.Cancelled)
            assertTrue(handle.isDone)
        } finally {
            scheduler.close()
        }
    }
}
