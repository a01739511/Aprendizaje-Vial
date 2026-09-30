package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Test

class RoadMapRegionPrefetchCoordinatorTest {
    @Test
    fun update_requestsVisibleAndOnlyNonVisiblePrefetchRegions() {
        val visible = MapRegionId(0, 0)
        val prefetched = MapRegionId(1, 0)
        val repository = FakeRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(
            visibleRegions = listOf(visible),
            prefetchRegions = listOf(visible, prefetched)
        )

        assertEquals(
            listOf(
                FakeRoadMapRegionRepository.Request(visible, TaskPriority.VISIBLE),
                FakeRoadMapRegionRepository.Request(prefetched, TaskPriority.PREFETCH)
            ),
            repository.requests
        )
    }

    @Test
    fun update_doesNotRepeatActiveRequests() {
        val visible = MapRegionId(0, 0)
        val prefetched = MapRegionId(1, 0)
        val repository = FakeRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(setOf(visible), setOf(prefetched))
        coordinator.update(setOf(visible), setOf(prefetched))

        assertEquals(
            listOf(
                FakeRoadMapRegionRepository.Request(visible, TaskPriority.VISIBLE),
                FakeRoadMapRegionRepository.Request(prefetched, TaskPriority.PREFETCH)
            ),
            repository.requests
        )
    }

    @Test
    fun update_cancelsStaleRequestsAndPromotesPrefetchThatBecameVisible() {
        val visible = MapRegionId(0, 0)
        val stalePrefetch = MapRegionId(1, 0)
        val promotedPrefetch = MapRegionId(2, 0)
        val repository = FakeRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(
            visibleRegions = setOf(visible),
            prefetchRegions = setOf(stalePrefetch, promotedPrefetch)
        )
        coordinator.update(
            visibleRegions = setOf(promotedPrefetch),
            prefetchRegions = emptySet()
        )

        assertEquals(listOf(visible, stalePrefetch, promotedPrefetch), repository.cancelledIds)
        assertEquals(
            listOf(
                FakeRoadMapRegionRepository.Request(visible, TaskPriority.VISIBLE),
                FakeRoadMapRegionRepository.Request(stalePrefetch, TaskPriority.PREFETCH),
                FakeRoadMapRegionRepository.Request(promotedPrefetch, TaskPriority.PREFETCH),
                FakeRoadMapRegionRepository.Request(promotedPrefetch, TaskPriority.VISIBLE)
            ),
            repository.requests
        )
    }

    @Test
    fun close_cancelsPendingPrefetchesOnce_andIgnoresLaterUpdates() {
        val visible = MapRegionId(0, 0)
        val prefetched = MapRegionId(1, 0)
        val repository = FakeRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(setOf(visible), setOf(prefetched))
        coordinator.close()
        coordinator.close()
        coordinator.update(emptySet(), setOf(prefetched))

        assertEquals(listOf(prefetched), repository.cancelledIds)
        assertEquals(
            listOf(
                FakeRoadMapRegionRepository.Request(visible, TaskPriority.VISIBLE),
                FakeRoadMapRegionRepository.Request(prefetched, TaskPriority.PREFETCH)
            ),
            repository.requests
        )
    }

    @Test
    fun update_cancelsVisibleLoadsThatLeaveViewportAndAreNotPrefetched() {
        val visible = MapRegionId(0, 0)
        val repository = FakeRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(setOf(visible), emptySet())
        coordinator.update(emptySet(), emptySet())

        assertEquals(listOf(visible), repository.cancelledIds)
    }

    @Test
    fun sustainedRightwardViewportMovement_prioritizesForwardPrefetch_afterVisibleLoads() {
        val repository = FakeRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(
            visibleRegions = setOf(MapRegionId(0, 0)),
            prefetchRegions = setOf(MapRegionId(1, 0))
        )
        coordinator.update(
            visibleRegions = setOf(MapRegionId(1, 0)),
            prefetchRegions = setOf(MapRegionId(2, 0))
        )
        coordinator.update(
            visibleRegions = setOf(MapRegionId(2, 0)),
            prefetchRegions = setOf(MapRegionId(3, 0))
        )

        assertEquals(
            listOf(
                FakeRoadMapRegionRepository.Request(
                    MapRegionId(2, 0),
                    TaskPriority.VISIBLE
                ),
                FakeRoadMapRegionRepository.Request(
                    MapRegionId(3, 0),
                    TaskPriority.NEARBY
                )
            ),
            repository.requests.takeLast(2)
        )
    }

}

public class FakeRoadMapRegionRepository : RoadMapRegionRepository {
    public data class Request(
        val id: MapRegionId,
        val priority: TaskPriority
    )

    public val requests = mutableListOf<Request>()
    public val cancelledIds = mutableListOf<MapRegionId>()

    private val states = mutableMapOf<MapRegionId, ResourceState<RoadMapRegion>>()

    override fun request(
        id: MapRegionId,
        priority: TaskPriority
    ): ResourceState<RoadMapRegion> {
        requests += Request(id, priority)
        val loading = ResourceState.Loading<RoadMapRegion>()
        states[id] = loading
        return loading
    }

    override fun state(id: MapRegionId): ResourceState<RoadMapRegion> =
        states[id] ?: ResourceState.Idle

    override fun observe(
        id: MapRegionId,
        listener: (ResourceState<RoadMapRegion>) -> Unit
    ): AutoCloseable = AutoCloseable { }

    override fun cancel(id: MapRegionId): Boolean {
        cancelledIds += id
        states[id] = ResourceState.Idle
        return true
    }

    override fun close() = Unit
}
