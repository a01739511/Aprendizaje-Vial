package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadMapWarmupRepositoryTest {
    @Test
    fun completeWarmup_publishesEveryRequestedRegion_afterAllLoadsFinish() {
        val requested = listOf(MapRegionId(0, 0), MapRegionId(1, 0))
        val cache = LruResourceCache<RoadMapRegion>(capacity = requested.size)
        val cacheSizesDuringLoad = mutableListOf<Int>()
        val source = RoadMapRegionSource { id ->
            cacheSizesDuringLoad += cache.size
            regionAt(id.column, id.row)
        }
        val repository = DefaultRoadMapWarmupRepository(source, cache)
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec(requested)

            assertTrue(coordinator.submit(spec))
            coordinator.enable()
            scheduler.runNext()

            assertEquals(
                listOf(
                    regionAt(0, 0),
                    regionAt(1, 0)
                ),
                requested.map(repository::read)
            )
            assertEquals(
                listOf(WarmupState.READY),
                listOf(coordinator.state(spec.key))
            )
            assertEquals(listOf(0, 0), cacheSizesDuringLoad)
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun warmup_reusesCachedRegions_withoutLoadingThemAgain() {
        val cachedId = MapRegionId(0, 0)
        val missingId = MapRegionId(1, 0)
        val cachedRegion = regionAt(cachedId.column, cachedId.row)
        val missingRegion = regionAt(missingId.column, missingId.row)
        val sourceCalls = AtomicInteger()
        val cache = LruResourceCache<RoadMapRegion>(capacity = 2)
        cache.put(roadMapRegionCacheKey(cachedId), cachedRegion)
        val repository = DefaultRoadMapWarmupRepository(
            source = RoadMapRegionSource { id ->
                sourceCalls.incrementAndGet()
                regionAt(id.column, id.row)
            },
            cache = cache
        )
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec(listOf(cachedId, missingId))
            assertTrue(coordinator.submit(spec))
            coordinator.enable()
            scheduler.runNext()

            assertEquals(1, sourceCalls.get())
            assertSame(cachedRegion, repository.read(cachedId))
            assertEquals(missingRegion, repository.read(missingId))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun warmup_keepsFallbackAvailable_whenPreparationFails() {
        val id = MapRegionId(0, 0)
        val fallback = regionAt(id.column, id.row)
        val cache = LruResourceCache<RoadMapRegion>(capacity = 1)
        val repository = DefaultRoadMapWarmupRepository(
            source = RoadMapRegionSource { throw IllegalStateException("source unavailable") },
            cache = cache,
            fallbackRegions = mapOf(id to fallback)
        )
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            assertSame(fallback, repository.read(id))
            val spec = repository.warmupSpec(listOf(id))
            assertTrue(coordinator.submit(spec))
            coordinator.enable()
            scheduler.runNext()

            assertEquals(WarmupState.FAILED, coordinator.state(spec.key))
            assertSame(fallback, repository.read(id))
            assertNull(cache.get(roadMapRegionCacheKey(id)))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun warmup_hasStableKeyAndIndividualDestination() {
        val repository = DefaultRoadMapWarmupRepository(
            source = RoadMapRegionSource { id -> regionAt(id.column, id.row) },
            cache = LruResourceCache(capacity = 1)
        )

        val first = repository.warmupSpec(listOf(MapRegionId(0, 0)))
        val second = repository.warmupSpec(listOf(MapRegionId(1, 0)))

        assertEquals("road-map-warmup:individual", first.key.value)
        assertEquals(first.key, second.key)
        assertEquals(AppDestination.INDIVIDUAL_MAP, first.destination)
        assertEquals("road-map-region:2,3", roadMapRegionCacheKey(MapRegionId(2, 3)).value)
    }

    @Test
    fun warmup_snapshotsAndDeduplicatesTheRequestedRegionList() {
        val first = MapRegionId(0, 0)
        val second = MapRegionId(1, 0)
        val requested = mutableListOf(first, second, first)
        val loadedIds = mutableListOf<MapRegionId>()
        val repository = DefaultRoadMapWarmupRepository(
            source = RoadMapRegionSource { id ->
                loadedIds += id
                regionAt(id.column, id.row)
            },
            cache = LruResourceCache(capacity = 2)
        )
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec(requested)
            requested.clear()
            assertTrue(coordinator.submit(spec))
            coordinator.enable()
            scheduler.runNext()

            assertEquals(listOf(first, second), loadedIds)
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellation_doesNotPublishRegionsLoadedBeforeCancellation() {
        val first = MapRegionId(0, 0)
        val second = MapRegionId(1, 0)
        val firstStarted = CountDownLatch(1)
        val sourceFinished = CountDownLatch(1)
        val cache = LruResourceCache<RoadMapRegion>(capacity = 2)
        val repository = DefaultRoadMapWarmupRepository(
            source = RoadMapRegionSource { id ->
                firstStarted.countDown()
                try {
                    CountDownLatch(1).await(2, TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } finally {
                    sourceFinished.countDown()
                }
                regionAt(id.column, id.row)
            },
            cache = cache
        )
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec(listOf(first, second))
            assertTrue(coordinator.submit(spec))
            coordinator.enable()
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS))
            assertTrue(coordinator.cancel(spec.key))
            assertEquals(WarmupState.CANCELLED, coordinator.state(spec.key))
            assertTrue(sourceFinished.await(2, TimeUnit.SECONDS))

            assertNull(repository.read(first))
            assertNull(repository.read(second))
        } finally {
            coordinator.close()
            scheduler.close()
        }
    }

    private fun regionAt(column: Int, row: Int): RoadMapRegion = RoadMapRegion(
        id = MapRegionId(column, row),
        coreBounds = MapRegionCoreBounds(column..column, row..row),
        columns = 2,
        rows = 1,
        pieces = emptyList()
    )
}

private class ControlledTaskScheduler : AppTaskScheduler {
    val tasks = mutableListOf<ControlledTask<*>>()

    override fun createScope(): TaskScope = ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = ControlledTask(key, priority, scope, work).also { tasks += it }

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
        if (completed == null) listeners += listener else listener(completed)
    }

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

private class ControlledTaskScope : TaskScope {
    override var isCancelled: Boolean = false
        private set

    override fun cancel(): Boolean {
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}
