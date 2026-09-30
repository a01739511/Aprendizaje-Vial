package mx.tec.a01739511.aprendizajevial.core.navigation

import java.util.concurrent.Executor
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskDispatchHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class C1NavigationContractTest {
    @Test
    fun destinationIsPublishedBeforeSlowPreparationCanRun() {
        val dispatcher = DeterministicDispatcher()
        val scheduler = testScheduler(dispatcher)
        val navigator: AppNavigator = DefaultAppNavigator()
        var preparationStarted = false

        try {
            navigator.navigate(AppDestination.INDIVIDUAL_MAP)
            scheduler.submit(
                key = TaskKey("navigation:individual-map:prepare"),
                priority = TaskPriority.PREFETCH
            ) {
                preparationStarted = true
            }

            assertEquals(AppDestination.INDIVIDUAL_MAP, navigator.currentDestination.value)
            assertFalse(preparationStarted)

            dispatcher.runNext()

            assertTrue(preparationStarted)
        } finally {
            scheduler.close()
        }
    }

    @Test
    fun visibleWorkRunsBeforePrefetchAndMaintenanceWork() {
        val dispatcher = DeterministicDispatcher()
        val scheduler = testScheduler(dispatcher)
        val executionOrder = mutableListOf<String>()

        try {
            scheduler.submit(
                key = TaskKey("priority:maintenance"),
                priority = TaskPriority.MAINTENANCE
            ) {
                executionOrder += "maintenance"
            }
            scheduler.submit(
                key = TaskKey("priority:prefetch"),
                priority = TaskPriority.PREFETCH
            ) {
                executionOrder += "prefetch"
            }
            scheduler.submit(
                key = TaskKey("priority:visible"),
                priority = TaskPriority.VISIBLE
            ) {
                executionOrder += "visible"
            }

            dispatcher.runAll()

            assertEquals(listOf("visible", "prefetch", "maintenance"), executionOrder)
        } finally {
            scheduler.close()
        }
    }

    @Test
    fun staleResultFromPreviousDestinationIsNotPublishedAfterNavigationChanges() {
        val dispatcher = DeterministicDispatcher()
        val scheduler = testScheduler(dispatcher)
        val sessions = AppScreenSessionManager(scheduler)
        val published = mutableListOf<String>()
        var stalePreparationRan = false

        try {
            sessions.activate(AppDestination.INDIVIDUAL_MAP)
            val previousScope = requireNotNull(sessions.currentScope)
            val staleHandle = scheduler.submit(
                key = TaskKey("navigation:individual-map:stale"),
                priority = TaskPriority.VISIBLE,
                scope = previousScope
            ) {
                stalePreparationRan = true
                "stale-result"
            }
            staleHandle.onComplete { result ->
                if (result is TaskResult.Success) published += result.value
            }

            sessions.activate(AppDestination.MINIGAMES)
            dispatcher.runNext(allowCancelled = true)

            assertEquals(AppDestination.MINIGAMES, sessions.currentDestination)
            assertTrue(previousScope.isCancelled)
            assertFalse(stalePreparationRan)
            assertTrue(published.isEmpty())
        } finally {
            sessions.close()
            scheduler.close()
        }
    }

    @Test
    fun destroyingNavigationScopeCancelsWorkAndPreventsItsPublication() {
        val dispatcher = DeterministicDispatcher()
        val scheduler = testScheduler(dispatcher)
        val sessions = AppScreenSessionManager(scheduler)
        val results = mutableListOf<TaskResult<String>>()
        var preparationRan = false

        try {
            sessions.activate(AppDestination.PODIUM)
            val scope = requireNotNull(sessions.currentScope)
            val handle: TaskHandle<String> = scheduler.submit(
                key = TaskKey("navigation:podium:scope"),
                priority = TaskPriority.VISIBLE,
                scope = scope
            ) {
                preparationRan = true
                "should-not-run"
            }
            handle.onComplete { result -> results += result }

            sessions.close()
            dispatcher.runNext(allowCancelled = true)

            assertTrue(scope.isCancelled)
            assertEquals(listOf(TaskResult.Cancelled), results)
            assertFalse(preparationRan)
        } finally {
            sessions.close()
            scheduler.close()
        }
    }

    private fun testScheduler(dispatcher: DeterministicDispatcher): AppTaskScheduler =
        DefaultAppTaskScheduler(
            dispatcher = dispatcher,
            completionExecutor = Executor { it.run() }
        )
}

private class DeterministicDispatcher : TaskDispatcher {
    private val pending = mutableListOf<QueuedTask>()
    private var sequence = 0L

    override fun dispatch(priority: TaskPriority, task: Runnable): TaskDispatchHandle =
        QueuedTask(priority, sequence++, task).also(pending::add)

    fun runNext(allowCancelled: Boolean = false) {
        val next = pending
            .filter { allowCancelled || !it.cancelled }
            .minWithOrNull(compareBy<QueuedTask>({ it.priority.ordinal }, { it.sequence }))
            ?: return
        pending.remove(next)
        next.task.run()
    }

    fun runAll() {
        while (pending.any { !it.cancelled }) runNext()
    }

    override fun close() = Unit

    private class QueuedTask(
        val priority: TaskPriority,
        val sequence: Long,
        val task: Runnable
    ) : TaskDispatchHandle {
        var cancelled: Boolean = false

        override fun cancel(): Boolean {
            if (cancelled) return false
            cancelled = true
            return true
        }
    }
}
