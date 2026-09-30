package mx.tec.a01739511.aprendizajevial.core.integration

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheWrite
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppNavigator
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.navigation.AppScreenSessionManager
import mx.tec.a01739511.aprendizajevial.core.navigation.DefaultAppNavigator
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class C6SystemIntegrationContractTest {
    @Test
    fun C6_allDestinationsCancelThePreviousScreenScopeAndRetainOnlyTheCurrentOne() {
        val scheduler = C6RecordingTaskScheduler()
        val sessions = AppScreenSessionManager(scheduler)

        try {
            AppDestination.values().forEach { destination ->
                sessions.activate(destination)

                assertEquals(destination, sessions.currentDestination)
                assertSame(scheduler.scopes.last(), sessions.currentScope)
            }

            val currentScope = scheduler.scopes.last()
            scheduler.scopes.dropLast(1).forEach { previousScope ->
                assertTrue(previousScope.isCancelled)
                assertEquals(1, previousScope.cancelCalls)
            }
            assertFalse(currentScope.isCancelled)
            assertSame(currentScope, sessions.currentScope)
            assertEquals(AppDestination.values().size, scheduler.scopes.size)
        } finally {
            sessions.close()
        }
    }

    @Test
    fun C6_navigatorDoesNotDuplicateTransitionsAndReturnsToHome() {
        val navigator: AppNavigator = DefaultAppNavigator()

        navigator.navigate(AppDestination.INDIVIDUAL_MAP)
        navigator.navigate(AppDestination.INDIVIDUAL_MAP)

        assertTrue(navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertFalse(navigator.back())

        navigator.navigate(AppDestination.STORE)
        navigator.navigate(AppDestination.STORE)

        assertTrue(navigator.popToRoot())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertFalse(navigator.popToRoot())
        assertFalse(navigator.back())
    }

    @Test
    fun C6_runtimeClosesWarmupSchedulerAndCacheExactlyOnce() {
        val closeEvents = mutableListOf<String>()
        val scheduler = C6RecordingTaskScheduler(closeEvents)
        val warmup = C6RecordingWarmupCoordinator(closeEvents)
        val cache = C6RecordingResourceCache(closeEvents)
        val runtime = AppRuntime(
            taskScheduler = scheduler,
            resourceCache = cache,
            warmupCoordinator = warmup
        )

        runtime.close()
        runtime.close()

        assertEquals(1, warmup.closeCount)
        assertEquals(1, scheduler.closeCount)
        assertEquals(1, cache.clearCount)
        assertEquals(listOf("warmup", "scheduler", "cache"), closeEvents)
    }

    @Test
    fun C6_overlayEnumerationContainsThreeDistinctStates() {
        val overlays = AppOverlay.values().toList()

        assertEquals(listOf(AppOverlay.NONE, AppOverlay.INFO, AppOverlay.LOGIN), overlays)
        assertEquals(3, overlays.toSet().size)
        assertTrue(AppOverlay.NONE != AppOverlay.INFO)
        assertTrue(AppOverlay.NONE != AppOverlay.LOGIN)
        assertTrue(AppOverlay.INFO != AppOverlay.LOGIN)
    }
}

private class C6RecordingTaskScheduler(
    private val closeEvents: MutableList<String> = mutableListOf()
) : AppTaskScheduler {
    val scopes = mutableListOf<C6RecordingTaskScope>()
    var closeCount = 0
        private set

    override fun createScope(): TaskScope = C6RecordingTaskScope().also(scopes::add)

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = C6RecordingTaskHandle(key, priority)

    override fun cancel(key: TaskKey): Boolean = false

    override fun close() {
        closeCount += 1
        closeEvents += "scheduler"
    }
}

private class C6RecordingTaskScope : TaskScope {
    var cancelCalls = 0
        private set

    override var isCancelled = false
        private set

    override fun cancel(): Boolean {
        cancelCalls += 1
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}

private class C6RecordingTaskHandle<T>(
    override val key: TaskKey,
    override val priority: TaskPriority
) : TaskHandle<T> {
    override val isDone = false

    override fun cancel(): Boolean = true

    override fun onComplete(listener: (TaskResult<T>) -> Unit) = Unit
}

private class C6RecordingWarmupCoordinator(
    private val closeEvents: MutableList<String>
) : ScreenWarmupCoordinator {
    var closeCount = 0
        private set

    override fun submit(spec: ScreenWarmupSpec): Boolean = false

    override fun enable() = Unit

    override fun state(key: TaskKey): WarmupState = WarmupState.NOT_SUBMITTED

    override fun cancel(key: TaskKey): Boolean = false

    override fun cancel(destination: AppDestination): Int = 0

    override fun close() {
        closeCount += 1
        closeEvents += "warmup"
    }
}

private class C6RecordingResourceCache(
    private val clearEvents: MutableList<String>
) : ResourceCache<String> {
    override val capacity = 1
    override val size = 0
    var clearCount = 0
        private set

    override fun get(key: CacheKey): String? = null

    override fun put(key: CacheKey, value: String): CacheWrite<String> =
        CacheWrite(previousValue = null, evictedEntry = null)

    override fun remove(key: CacheKey): String? = null

    override fun clear() {
        clearCount += 1
        clearEvents += "cache"
    }
}
