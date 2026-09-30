package mx.tec.a01739511.aprendizajevial.core.warmup

import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenWarmupCoordinatorTest {
    @Test
    fun submittedWorkWaitsUntilCoordinatorIsEnabled() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = AtomicInteger()

        try {
            assertTrue(
                coordinator.submit(
                    ScreenWarmupSpec(
                        key = TaskKey("screen:store"),
                        destination = AppDestination.STORE,
                        work = { executions.incrementAndGet() }
                    )
                )
            )

            assertEquals(0, executions.get())
            assertEquals(WarmupState.QUEUED, coordinator.state(TaskKey("screen:store")))
            assertEquals(0, scheduler.tasks.size)
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun enablingSchedulesOnePrefetchAndPublishesReadyAfterCompletion() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = AtomicInteger()
        val key = TaskKey("screen:podium")

        try {
            coordinator.submit(
                ScreenWarmupSpec(
                    key = key,
                    destination = AppDestination.PODIUM,
                    work = { executions.incrementAndGet() }
                )
            )

            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            assertEquals(WarmupState.RUNNING, coordinator.state(key))
            assertEquals(0, executions.get())

            scheduler.runNext()

            assertEquals(1, executions.get())
            assertEquals(WarmupState.READY, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun successfulPreparedWorkPublishesItsPreparedValue() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val published = mutableListOf<String>()
        val key = TaskKey("screen:prepared")

        try {
            coordinator.submit(
                ScreenWarmupSpec.prepared<String>(
                    key = key,
                    destination = AppDestination.STORE,
                    prepare = { "catalog" },
                    publish = { published += it }
                )
            )
            coordinator.enable()

            scheduler.runNext()

            assertEquals(listOf("catalog"), published)
            assertEquals(WarmupState.READY, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancelledPreparedWorkNeverPublishes() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val published = mutableListOf<String>()
        val key = TaskKey("screen:cancel-prepared")

        try {
            coordinator.submit(
                ScreenWarmupSpec.prepared(
                    key = key,
                    destination = AppDestination.STORE,
                    prepare = { "catalog" },
                    publish = { published += it }
                )
            )
            coordinator.enable()

            assertTrue(coordinator.cancel(key))
            scheduler.runNext()

            assertTrue(published.isEmpty())
            assertEquals(WarmupState.CANCELLED, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellationSuppressesALateSuccessfulPublication() {
        val scheduler = NonInterruptibleTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val published = mutableListOf<String>()
        val key = TaskKey("screen:late-success")

        try {
            coordinator.submit(
                ScreenWarmupSpec.prepared(
                    key = key,
                    destination = AppDestination.STORE,
                    prepare = { "catalog" },
                    publish = { published += it }
                )
            )
            coordinator.enable()

            assertTrue(coordinator.cancel(key))
            scheduler.runNext()

            assertTrue(published.isEmpty())
            assertEquals(WarmupState.CANCELLED, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun failedPreparedWorkDoesNotPublish() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val published = mutableListOf<String>()
        val key = TaskKey("screen:failed-prepared")

        try {
            coordinator.submit(
                ScreenWarmupSpec.prepared<String>(
                    key = key,
                    destination = AppDestination.STORE,
                    prepare = { error("preparation failed") },
                    publish = { published += it }
                )
            )
            coordinator.enable()
            scheduler.runNext()

            assertTrue(published.isEmpty())
            assertEquals(WarmupState.FAILED, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun closedPreparedWorkNeverPublishes() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val published = mutableListOf<String>()
        val key = TaskKey("screen:close-prepared")

        coordinator.submit(
            ScreenWarmupSpec.prepared(
                key = key,
                destination = AppDestination.STORE,
                prepare = { "catalog" },
                publish = { published += it }
            )
        )
        coordinator.enable()
        coordinator.close()
        scheduler.runNext()

        assertTrue(published.isEmpty())
        assertEquals(WarmupState.CANCELLED, coordinator.state(key))
    }

    @Test
    fun duplicateKeyIsAcceptedOnlyOnce() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = AtomicInteger()
        val key = TaskKey("screen:individual")

        try {
            assertTrue(
                coordinator.submit(
                    ScreenWarmupSpec(key, AppDestination.INDIVIDUAL_MAP) {
                        executions.incrementAndGet()
                    }
                )
            )
            assertFalse(
                coordinator.submit(
                    ScreenWarmupSpec(key, AppDestination.INDIVIDUAL_MAP) {
                        executions.incrementAndGet()
                    }
                )
            )

            coordinator.enable()
            assertEquals(1, scheduler.tasks.size)
            scheduler.runNext()

            assertEquals(1, executions.get())
            assertEquals(WarmupState.READY, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun severalDuplicateSubmissionsScheduleEachAcceptedKeyOnlyOnce() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = mutableListOf<String>()
        val firstKey = TaskKey("screen:duplicate:first")
        val secondKey = TaskKey("screen:duplicate:second")

        try {
            assertTrue(
                coordinator.submit(
                    ScreenWarmupSpec(firstKey, AppDestination.STORE) {
                        executions += "first-accepted"
                    }
                )
            )
            repeat(3) {
                assertFalse(
                    coordinator.submit(
                        ScreenWarmupSpec(firstKey, AppDestination.STORE) {
                            executions += "first-duplicate"
                        }
                    )
                )
            }
            assertTrue(
                coordinator.submit(
                    ScreenWarmupSpec(secondKey, AppDestination.STORE) {
                        executions += "second-accepted"
                    }
                )
            )
            repeat(2) {
                assertFalse(
                    coordinator.submit(
                        ScreenWarmupSpec(secondKey, AppDestination.STORE) {
                            executions += "second-duplicate"
                        }
                    )
                )
            }

            coordinator.enable()
            scheduler.runNext()
            scheduler.runNext()

            assertEquals(listOf("first-accepted", "second-accepted"), executions)
            assertEquals(WarmupState.READY, coordinator.state(firstKey))
            assertEquals(WarmupState.READY, coordinator.state(secondKey))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun coordinatorRunsAtMostOneWarmupAtATime() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = mutableListOf<String>()
        val firstKey = TaskKey("screen:first")
        val secondKey = TaskKey("screen:second")

        try {
            coordinator.submit(
                ScreenWarmupSpec(firstKey, AppDestination.STORE) {
                    executions += "first"
                }
            )
            coordinator.submit(
                ScreenWarmupSpec(secondKey, AppDestination.PODIUM) {
                    executions += "second"
                }
            )
            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(WarmupState.RUNNING, coordinator.state(firstKey))
            assertEquals(WarmupState.QUEUED, coordinator.state(secondKey))

            scheduler.runNext()

            assertEquals(listOf("first"), executions)
            assertEquals(2, scheduler.tasks.size)
            assertEquals(WarmupState.RUNNING, coordinator.state(secondKey))

            scheduler.runNext()

            assertEquals(listOf("first", "second"), executions)
            assertEquals(WarmupState.READY, coordinator.state(secondKey))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellingQueuedWorkByKeyPreventsItsExecution() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = AtomicInteger()
        val firstKey = TaskKey("screen:active")
        val cancelledKey = TaskKey("screen:cancelled")

        try {
            coordinator.submit(ScreenWarmupSpec(firstKey, AppDestination.STORE) { Unit })
            coordinator.submit(
                ScreenWarmupSpec(cancelledKey, AppDestination.PODIUM) {
                    executions.incrementAndGet()
                }
            )
            coordinator.enable()

            assertTrue(coordinator.cancel(cancelledKey))
            assertEquals(WarmupState.CANCELLED, coordinator.state(cancelledKey))

            scheduler.runNext()

            assertEquals(0, executions.get())
            assertEquals(WarmupState.CANCELLED, coordinator.state(cancelledKey))
            assertEquals(1, scheduler.tasks.size)
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellingRunningWorkByKeyPreventsItsExecution() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = AtomicInteger()
        val key = TaskKey("screen:running-cancel")

        try {
            coordinator.submit(
                ScreenWarmupSpec(key, AppDestination.INDIVIDUAL_MAP) {
                    executions.incrementAndGet()
                }
            )
            coordinator.enable()

            assertTrue(coordinator.cancel(key))
            scheduler.runNext()

            assertEquals(0, executions.get())
            assertEquals(WarmupState.CANCELLED, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellingDestinationCancelsAllItsSubmittedWork() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val destination = AppDestination.MINIGAMES
        val firstKey = TaskKey("screen:minigames:first")
        val secondKey = TaskKey("screen:minigames:second")

        try {
            coordinator.submit(ScreenWarmupSpec(firstKey, destination) { Unit })
            coordinator.submit(ScreenWarmupSpec(secondKey, destination) { Unit })
            coordinator.enable()

            assertEquals(2, coordinator.cancel(destination))
            assertEquals(WarmupState.CANCELLED, coordinator.state(firstKey))
            assertEquals(WarmupState.CANCELLED, coordinator.state(secondKey))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellingDestinationMarksAllMatchingKeysBeforeActiveCancellationCompletes() {
        val firstKey = TaskKey("screen:minigames:active")
        val secondKey = TaskKey("screen:minigames:queued")
        val scheduler = ReentrantCancellationTaskScheduler(firstKey, secondKey)
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        scheduler.coordinator = coordinator

        try {
            coordinator.submit(ScreenWarmupSpec(firstKey, AppDestination.MINIGAMES) { Unit })
            coordinator.submit(ScreenWarmupSpec(secondKey, AppDestination.MINIGAMES) { Unit })
            coordinator.enable()

            assertEquals(2, coordinator.cancel(AppDestination.MINIGAMES))
            assertEquals(WarmupState.CANCELLED, scheduler.stateObservedDuringActiveCancellation)
            assertEquals(WarmupState.CANCELLED, coordinator.state(firstKey))
            assertEquals(WarmupState.CANCELLED, coordinator.state(secondKey))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun closeCancelsPendingWorkAndSuppressesLaterExecution() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = AtomicInteger()
        val key = TaskKey("screen:after-close")

        coordinator.submit(
            ScreenWarmupSpec(key, AppDestination.STORE) {
                executions.incrementAndGet()
            }
        )
        coordinator.enable()
        coordinator.close()

        scheduler.runNext()

        assertEquals(0, executions.get())
        assertEquals(WarmupState.CANCELLED, coordinator.state(key))
    }
}

private class ControlledTaskScheduler : AppTaskScheduler {
    val tasks = mutableListOf<ControlledTask<*>>()

    override fun createScope(): TaskScope = ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> {
        return ControlledTask(key, priority, scope, work).also { tasks += it }
    }

    override fun cancel(key: TaskKey): Boolean =
        tasks.firstOrNull { it.key == key }?.cancel() ?: false

    fun runNext() {
        tasks.firstOrNull { !it.isDone }?.run()
    }

    override fun close() = Unit
}

private class ControlledTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority,
    private val scope: TaskScope?,
    private val work: () -> T
) : TaskHandle<T> {
    private val listeners = mutableListOf<(TaskResult<T>) -> Unit>()
    private var result: TaskResult<T>? = null

    override val isDone: Boolean
        get() = result != null

    override fun cancel(): Boolean {
        if (isDone) return false
        complete(TaskResult.Cancelled)
        return true
    }

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        val completed = result
        if (completed == null) {
            listeners += listener
        } else {
            listener(completed)
        }
    }

    fun run() {
        if (isDone || scope?.isCancelled == true) return
        val taskResult: TaskResult<T> = try {
            TaskResult.Success(work())
        } catch (error: Throwable) {
            TaskResult.Failure(error)
        }
        complete(taskResult)
    }

    private fun complete(taskResult: TaskResult<T>) {
        if (isDone) return
        result = taskResult
        listeners.toList().also { listeners.clear() }.forEach { it(taskResult) }
    }
}

private class ControlledTaskScope : TaskScope {
    override var isCancelled: Boolean = false
        private set

    override fun cancel(): Boolean {
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}

private class NonInterruptibleTaskScheduler : AppTaskScheduler {
    private val task = NonInterruptibleTask()

    override fun createScope(): TaskScope = ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = task.bind(key, priority, scope, work)

    override fun cancel(key: TaskKey): Boolean = task.cancel()

    fun runNext() = task.run()

    override fun close() = Unit
}

private class ReentrantCancellationTaskScheduler(
    private val activeKey: TaskKey,
    private val queuedKey: TaskKey
) : AppTaskScheduler {
    lateinit var coordinator: ScreenWarmupCoordinator
    var stateObservedDuringActiveCancellation: WarmupState? = null
        private set

    private val tasks = mutableListOf<ReentrantCancellationTask<*>>()

    override fun createScope(): TaskScope = ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> {
        val task = ReentrantCancellationTask(
            key = key,
            priority = priority,
            scope = scope,
            work = work,
            onCancel = {
                if (key == activeKey) {
                    stateObservedDuringActiveCancellation = coordinator.state(queuedKey)
                }
            }
        )
        tasks += task
        return task
    }

    override fun cancel(key: TaskKey): Boolean =
        tasks.firstOrNull { it.key == key }?.cancel() ?: false

    override fun close() = Unit
}

private class ReentrantCancellationTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority,
    private val scope: TaskScope?,
    private val work: () -> T,
    private val onCancel: () -> Unit
) : TaskHandle<T> {
    private val listeners = mutableListOf<(TaskResult<T>) -> Unit>()
    private var result: TaskResult<T>? = null

    override val isDone: Boolean
        get() = result != null

    override fun cancel(): Boolean {
        if (isDone) return false
        onCancel()
        complete(TaskResult.Cancelled)
        return true
    }

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        val completed = result
        if (completed == null) listeners += listener else listener(completed)
    }

    @Suppress("UNUSED_PARAMETER")
    fun run() {
        if (isDone || scope?.isCancelled == true) return
        val taskResult = try {
            TaskResult.Success(work())
        } catch (error: Throwable) {
            TaskResult.Failure(error)
        }
        complete(taskResult)
    }

    private fun complete(taskResult: TaskResult<T>) {
        if (isDone) return
        result = taskResult
        listeners.toList().also { listeners.clear() }.forEach { it(taskResult) }
    }
}

private class NonInterruptibleTask : TaskHandle<Any?> {
    private var work: (() -> Any?)? = null
    private var result: TaskResult<Any?>? = null
    private val listeners = mutableListOf<(TaskResult<Any?>) -> Unit>()

    private var taskKey: TaskKey? = null
    private var taskPriority: TaskPriority? = null
    override val key: TaskKey
        get() = requireNotNull(taskKey)
    override val priority: TaskPriority
        get() = requireNotNull(taskPriority)
    private var scope: TaskScope? = null

    fun <T> bind(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> {
        @Suppress("UNCHECKED_CAST")
        return apply {
            this.taskKey = key
            this.taskPriority = priority
            this.scope = scope
            this.work = { work() }
        } as TaskHandle<T>
    }

    override val isDone: Boolean
        get() = result != null

    override fun cancel(): Boolean = false

    override fun onComplete(listener: (TaskResult<Any?>) -> Unit) {
        val completed = result
        if (completed == null) listeners += listener else listener(completed)
    }

    fun run() {
        if (isDone || scope?.isCancelled == true) return
        val taskResult = try {
            TaskResult.Success(work!!.invoke())
        } catch (error: Throwable) {
            TaskResult.Failure(error)
        }
        result = taskResult
        listeners.toList().also { listeners.clear() }.forEach { it(taskResult) }
    }
}
