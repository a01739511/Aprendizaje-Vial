package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RoadMapRegionRepositoryTest {
    @Test
    fun cachedRegion_isReturnedImmediately_withoutRepeatingSource() {
        val sourceCalls = AtomicInteger()
        val region = regionAt(0, 0)
        val source = RoadMapRegionSource { id ->
            sourceCalls.incrementAndGet()
            region.copy(id = id)
        }
        val scheduler = newScheduler()
        val repository = DefaultRoadMapRegionRepository(
            scheduler = scheduler,
            source = source,
            cache = LruResourceCache(capacity = 2)
        )

        try {
            repository.request(region.id, TaskPriority.VISIBLE)
            awaitState(repository, region.id) { it is ResourceState.Ready }
            assertEquals(1, sourceCalls.get())
            val loaded = repository.state(region.id).content

            val cached = repository.request(region.id, TaskPriority.VISIBLE)

            assertSame(loaded, cached.content)
            assertEquals(ResourceState.Ready(loaded), cached)
            assertEquals(1, sourceCalls.get())
        } finally {
            repository.close()
            scheduler.close()
        }
    }

    private fun newScheduler() = DefaultAppTaskScheduler(
        dispatcher = PriorityTaskDispatcher(workerCount = 1),
        completionExecutor = Executor { it.run() }
    )

    private fun regionAt(column: Int, row: Int): RoadMapRegion = RoadMapRegion(
        id = MapRegionId(column, row),
        coreBounds = MapRegionCoreBounds(column..column, row..row),
        columns = 1,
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
