package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppScreenSessionManagerTest {
    @Test
    fun activateCreatesAndExposesTheSessionForTheDestination() {
        val scheduler = RecordingScheduler()
        val manager = AppScreenSessionManager(scheduler)

        manager.activate(AppDestination.HOME)

        assertEquals(AppDestination.HOME, manager.currentDestination)
        assertNotNull(manager.currentScope)
        assertSame(scheduler.createdScopes.single(), manager.currentScope)
    }

    @Test
    fun activatingTheSameDestinationReusesTheCurrentSession() {
        val scheduler = RecordingScheduler()
        val manager = AppScreenSessionManager(scheduler)

        manager.activate(AppDestination.HOME)
        val firstScope = manager.currentScope
        manager.activate(AppDestination.HOME)

        assertEquals(1, scheduler.createdScopes.size)
        assertSame(firstScope, manager.currentScope)
        assertEquals(false, scheduler.createdScopes.single().isCancelled)
    }

    @Test
    fun activatingAnotherDestinationCancelsThePreviousScopeAndCreatesANewOne() {
        val scheduler = RecordingScheduler()
        val manager = AppScreenSessionManager(scheduler)

        manager.activate(AppDestination.HOME)
        val firstScope = scheduler.createdScopes.single()

        manager.activate(AppDestination.INDIVIDUAL_MAP)

        assertEquals(AppDestination.INDIVIDUAL_MAP, manager.currentDestination)
        assertEquals(2, scheduler.createdScopes.size)
        assertEquals(1, firstScope.cancelCalls)
        assertEquals(false, scheduler.createdScopes[1].isCancelled)
        assertNotSame(firstScope, manager.currentScope)
    }

    @Test
    fun closeCancelsTheCurrentScopeOnlyOnce() {
        val scheduler = RecordingScheduler()
        val manager = AppScreenSessionManager(scheduler)

        manager.activate(AppDestination.STORE)
        val currentScope = scheduler.createdScopes.single()

        manager.close()
        manager.close()

        assertEquals(1, currentScope.cancelCalls)
        assertTrue(currentScope.isCancelled)
        assertEquals(AppDestination.STORE, manager.currentDestination)
        assertSame(currentScope, manager.currentScope)
    }

    @Test
    fun activatingAfterCloseIsRejectedWithoutCreatingAnotherSession() {
        val scheduler = RecordingScheduler()
        val manager = AppScreenSessionManager(scheduler)

        manager.activate(AppDestination.HOME)
        val closedScope = manager.currentScope
        manager.close()

        var rejected = false
        try {
            manager.activate(AppDestination.STORE)
        } catch (_: IllegalStateException) {
            rejected = true
        }

        assertTrue(rejected)
        assertEquals(1, scheduler.createdScopes.size)
        assertEquals(AppDestination.HOME, manager.currentDestination)
        assertSame(closedScope, manager.currentScope)
    }
}

private class RecordingScheduler : AppTaskScheduler {
    val createdScopes = mutableListOf<RecordingScope>()

    override fun createScope(): TaskScope = RecordingScope().also(createdScopes::add)

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = error("Task submission is not needed for this test.")

    override fun cancel(key: TaskKey): Boolean = false

    override fun close() = Unit
}

private class RecordingScope : TaskScope {
    var cancelCalls: Int = 0

    override var isCancelled: Boolean = false
        private set

    override fun cancel(): Boolean {
        cancelCalls += 1
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}
