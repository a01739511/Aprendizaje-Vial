package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadMapRegionLoadCoordinatorTest {
    @Test
    fun deduplicates_repeated_tile_requests_and_discards_obsolete_viewport_loads() {
        val oldRegionId = MapRegionId(0, 0)
        val newRegionId = MapRegionId(1, 0)
        val oldStarted = CountDownLatch(1)
        val oldRelease = CountDownLatch(1)
        val oldFinished = CountDownLatch(1)
        val sourceCalls = AtomicInteger()
        val source = RoadMapRegionSource { id ->
            sourceCalls.incrementAndGet()
            if (id == oldRegionId) {
                oldStarted.countDown()
                try {
                    while (!oldRelease.await(25, TimeUnit.MILLISECONDS)) {
                        // Keep the obsolete load alive after cancellation.
                    }
                } catch (_: InterruptedException) {
                    while (!oldRelease.await(25, TimeUnit.MILLISECONDS)) {
                        // A late result must not become current.
                    }
                } finally {
                    oldFinished.countDown()
                }
            }
            regionAt(id)
        }
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 2),
            completionExecutor = Executor { it.run() }
        )
        val repository = DefaultRoadMapRegionRepository(
            scheduler = scheduler,
            source = source,
            cache = LruResourceCache(capacity = 4)
        )
        val coordinator: RoadMapRegionLoadCoordinator =
            RoadMapRegionPrefetchCoordinator(repository)

        try {
            coordinator.updateViewport(setOf(oldRegionId))
            assertTrue(oldStarted.await(2, TimeUnit.SECONDS))

            coordinator.updateViewport(setOf(oldRegionId))
            assertEquals(1, sourceCalls.get())

            coordinator.updateViewport(setOf(newRegionId))
            awaitState(repository, newRegionId) { it is ResourceState.Ready }

            oldRelease.countDown()
            assertTrue(oldFinished.await(2, TimeUnit.SECONDS))
            assertEquals(2, sourceCalls.get())
            assertEquals(ResourceState.Idle, repository.state(oldRegionId))
            assertTrue(repository.state(newRegionId) is ResourceState.Ready)
        } finally {
            oldRelease.countDown()
            coordinator.close()
            repository.close()
            scheduler.close()
        }
    }

    private fun regionAt(id: MapRegionId): RoadMapRegion = RoadMapRegion(
        id = id,
        coreBounds = MapRegionCoreBounds(id.column..id.column, id.row..id.row),
        columns = 2,
        rows = 1,
        pieces = emptyList()
    )

    private fun awaitState(
        repository: RoadMapRegionRepository,
        id: MapRegionId,
        predicate: (ResourceState<RoadMapRegion>) -> Boolean
    ) {
        repeat(100) {
            if (predicate(repository.state(id))) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out waiting for state: ${repository.state(id)}")
    }
}
