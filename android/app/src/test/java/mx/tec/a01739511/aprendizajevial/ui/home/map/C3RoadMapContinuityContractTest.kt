package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class C3RoadMapContinuityContractTest {
    @Test
    fun incompleteViewportKeepsTheLastCompleteFrameVisible() {
        val source = RoadMap(
            columns = 4,
            rows = 2,
            pieces = listOf(
                C3pieceAt(0, 0),
                C3pieceAt(2, 0)
            )
        )
        val regions = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 2
        ).partition(source)
        val first = regions.single { it.id == MapRegionId(0, 0) }
        val second = regions.single { it.id == MapRegionId(1, 0) }
        val store = RoadMapFrameStore(
            fallbackFrame = RoadMapScenes.union01FourWay,
            assembler = RoadMapRegionAssembler(source.columns, source.rows)
        )

        val complete = store.update(
            visibleRegionIds = listOf(first.id, second.id),
            loadedRegions = mapOf(first.id to first, second.id to second)
        )
        val incomplete = store.update(
            visibleRegionIds = listOf(first.id, second.id),
            loadedRegions = mapOf(first.id to first)
        )

        assertEquals(RoadMapFrameQuality.REGIONAL, complete.quality)
        assertSame(complete.map, incomplete.map)
        assertEquals(RoadMapFrameQuality.REGIONAL, incomplete.quality)
    }

    @Test
    fun C3lateViewportAPublicationCannotReplaceCurrentViewportB() {
        val store = RoadMapFrameStore(
            fallbackFrame = RoadMapScenes.union01FourWay,
            assembler = RoadMapRegionAssembler(columns = 4, rows = 2)
        )
        val viewportA = store.beginViewport(listOf(MapRegionId(0, 0)))
        val viewportB = store.beginViewport(listOf(MapRegionId(1, 0)))
        val frameA = RoadMap(columns = 4, rows = 2, pieces = listOf(C3pieceAt(0, 0)))
        val frameB = RoadMap(columns = 4, rows = 2, pieces = listOf(C3pieceAt(1, 0)))

        store.publish(viewport = viewportB, assembledMap = frameB)

        val afterLateA = store.publish(
            viewport = viewportA,
            assembledMap = frameA
        )

        assertSame(frameB, afterLateA.map)
        assertEquals(viewportB, afterLateA.viewport)
    }

    @Test
    fun C3repeatedVisibleRequestIsDeduplicated() {
        val visible = MapRegionId(0, 0)
        val repository = C3RecordingRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(visibleRegions = listOf(visible), prefetchRegions = emptyList())
        coordinator.update(visibleRegions = listOf(visible), prefetchRegions = emptyList())

        assertEquals(
            listOf(C3RecordingRoadMapRegionRepository.Request(visible, TaskPriority.VISIBLE)),
            repository.requests
        )
    }

    @Test
    fun C3visibleRequestPromotesAnActivePrefetch() {
        val visibleAfterPan = MapRegionId(1, 0)
        val repository = C3RecordingRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(
            visibleRegions = emptyList(),
            prefetchRegions = listOf(visibleAfterPan)
        )
        coordinator.update(
            visibleRegions = listOf(visibleAfterPan),
            prefetchRegions = emptyList()
        )

        assertEquals(
            listOf(
                C3RecordingRoadMapRegionRepository.Request(
                    visibleAfterPan,
                    TaskPriority.PREFETCH
                ),
                C3RecordingRoadMapRegionRepository.Request(
                    visibleAfterPan,
                    TaskPriority.VISIBLE
                )
            ),
            repository.requests
        )
    }

    @Test
    fun C3abandoningARegionCancelsWorkThatCanNoLongerBenefitTheViewport() {
        val abandoned = MapRegionId(0, 0)
        val retained = MapRegionId(1, 0)
        val repository = C3RecordingRoadMapRegionRepository()
        val coordinator = RoadMapRegionPrefetchCoordinator(repository)

        coordinator.update(
            visibleRegions = listOf(abandoned),
            prefetchRegions = listOf(retained)
        )
        coordinator.update(
            visibleRegions = listOf(retained),
            prefetchRegions = emptyList()
        )

        assertEquals(listOf(abandoned, retained), repository.cancelledIds)
    }

    private fun C3pieceAt(column: Int, row: Int): RoadPiece = RoadPiece(
        definition = RoadPieceDefinition(
            id = "c3-straight-$column-$row",
            kind = RoadPieceKind.STRAIGHT,
            localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
        ),
        cell = MapCell(column, row)
    )

    private class C3RecordingRoadMapRegionRepository : RoadMapRegionRepository {
        data class Request(
            val id: MapRegionId,
            val priority: TaskPriority
        )

        val requests = mutableListOf<Request>()
        val cancelledIds = mutableListOf<MapRegionId>()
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
}
