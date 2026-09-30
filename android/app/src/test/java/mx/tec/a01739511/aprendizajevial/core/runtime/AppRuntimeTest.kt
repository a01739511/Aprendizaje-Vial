package mx.tec.a01739511.aprendizajevial.core.runtime

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheWrite
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.performance.InMemoryPerformanceMonitor
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import org.junit.Assert.assertSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRuntimeTest {
    @Test
    fun injectedInfrastructureRemainsAvailableAndClosesSafely() {
        val scheduler = RecordingTaskScheduler()
        val cache = RecordingResourceCache()
        val closeEvents = mutableListOf<String>()
        val warmup = RecordingWarmupCoordinator(closeEvents)
        scheduler.closeEvents = closeEvents
        cache.clearEvents = closeEvents
        val runtime = AppRuntime(
            taskScheduler = scheduler,
            resourceCache = cache,
            warmupCoordinator = warmup
        )

        assertSame(scheduler, runtime.taskScheduler)
        assertSame(cache, runtime.resourceCache)
        assertSame(warmup, runtime.warmupCoordinator)

        runtime.close()
        runtime.close()

        assertEquals(listOf("warmup", "scheduler", "cache"), closeEvents)
        assertEquals(1, scheduler.closeCount)
        assertEquals(1, cache.clearCount)
    }

    @Test
    fun defaultWarmupUsesTheRuntimeScheduler() {
        val scheduler = RecordingTaskScheduler()
        val runtime = AppRuntime(taskScheduler = scheduler)

        try {
            assertEquals(0, scheduler.submittedCount)
            assertTrue(runtime.warmupCoordinator.submit(
                ScreenWarmupSpec(
                    key = TaskKey("runtime:default-warmup"),
                    destination = AppDestination.STORE,
                    work = {}
                )
            ))
            runtime.warmupCoordinator.enable()
            assertEquals(1, scheduler.submittedCount)
            assertEquals(TaskPriority.PREFETCH, scheduler.lastPriority)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun typedCacheViewUsesTheRuntimeOwnedCache() {
        val cache = LruResourceCache<String>(capacity = 2)
        val runtime = AppRuntime(resourceCache = cache)

        try {
            assertSame(cache, runtime.cacheFor<String>())
        } finally {
            runtime.close()
        }
    }

    @Test
    fun injectedPerformanceMonitorRemainsAvailableToTheApplicationRoot() {
        val monitor = InMemoryPerformanceMonitor()
        val runtime = AppRuntime(performanceMonitor = monitor)

        try {
            assertSame(monitor, runtime.performanceMonitor)
        } finally {
            runtime.close()
        }
    }

    private class RecordingTaskScheduler : AppTaskScheduler {
        var closeCount = 0
        var submittedCount = 0
        var lastPriority: TaskPriority? = null
        var closeEvents: MutableList<String> = mutableListOf()

        override fun createScope(): TaskScope = object : TaskScope {
            override val isCancelled: Boolean = false
            override fun cancel(): Boolean = true
        }

        override fun <T> submit(
            key: TaskKey,
            priority: TaskPriority,
            scope: TaskScope?,
            work: () -> T
        ): TaskHandle<T> {
            submittedCount += 1
            lastPriority = priority
            return RecordingTaskHandle(key, priority)
        }

        override fun cancel(key: TaskKey): Boolean = error("Not used by this behavior test")

        override fun close() {
            closeCount += 1
            closeEvents += "scheduler"
        }
    }

    private class RecordingResourceCache : ResourceCache<String> {
        override val capacity: Int = 1
        override val size: Int = 0
        var clearCount = 0
        var clearEvents: MutableList<String> = mutableListOf()

        override fun get(key: CacheKey): String? = error("Not used by this behavior test")

        override fun put(key: CacheKey, value: String): CacheWrite<String> =
            error("Not used by this behavior test")

        override fun remove(key: CacheKey): String? = error("Not used by this behavior test")

        override fun clear() {
            clearCount += 1
            clearEvents += "cache"
        }
    }

    private class RecordingWarmupCoordinator : ScreenWarmupCoordinator {
        private val closeEvents: MutableList<String>

        constructor(closeEvents: MutableList<String> = mutableListOf()) {
            this.closeEvents = closeEvents
        }

        override fun submit(spec: ScreenWarmupSpec): Boolean = false

        override fun enable() = Unit

        override fun state(key: TaskKey): WarmupState = WarmupState.NOT_SUBMITTED

        override fun cancel(key: TaskKey): Boolean = false

        override fun cancel(destination: mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination): Int = 0

        override fun close() {
            closeEvents += "warmup"
        }
    }

    private class RecordingTaskHandle<T>(
        override val key: TaskKey,
        override val priority: TaskPriority
    ) : TaskHandle<T> {
        override val isDone: Boolean = false

        override fun cancel(): Boolean = true

        override fun onComplete(listener: (TaskResult<T>) -> Unit) = Unit
    }
}
