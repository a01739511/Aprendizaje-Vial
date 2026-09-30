package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RoadMapFrameStoreTest {
    @Test
    fun backgroundAssembly_canPublishACompleteRegionalFrame_withoutReassemblingOnTheUiPath() {
        val fallback = RoadMap(columns = 4, rows = 2, pieces = emptyList())
        val regional = RoadMap(
            columns = 4,
            rows = 2,
            pieces = listOf(pieceAt(0, 0))
        )
        val store = RoadMapFrameStore(
            fallbackFrame = fallback,
            assembler = RoadMapRegionAssembler(fallback.columns, fallback.rows)
        )

        val viewport = store.beginViewport(listOf(MapRegionId(0, 0)))
        val published = store.publish(
            viewport = viewport,
            assembledMap = regional
        )

        assertEquals(RoadMapFrameQuality.REGIONAL, published.quality)
        assertEquals(viewport, published.viewport)
        assertSame(regional, published.map)
        assertSame(regional, store.current().map)
    }

    @Test
    fun incompleteRegionalLoad_keepsTheLastUsableFrame_untilAllVisibleRegionsAreReady() {
        val fallback = RoadMapScenes.union01FourWay
        val source = RoadMap(
            columns = 4,
            rows = 2,
            pieces = listOf(pieceAt(0, 0), pieceAt(2, 0))
        )
        val regions = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 2
        ).partition(source)
        val firstRegion = regions.single { it.id == MapRegionId(0, 0) }
        val secondRegion = regions.single { it.id == MapRegionId(1, 0) }
        val store = RoadMapFrameStore(
            fallbackFrame = fallback,
            assembler = RoadMapRegionAssembler(source.columns, source.rows)
        )

        val pending = store.update(
            visibleRegionIds = listOf(firstRegion.id, secondRegion.id),
            loadedRegions = mapOf(firstRegion.id to firstRegion)
        )

        assertSame(fallback, pending.map)
        assertEquals(RoadMapFrameQuality.FALLBACK, pending.quality)

        val ready = store.update(
            visibleRegionIds = listOf(firstRegion.id, secondRegion.id),
            loadedRegions = mapOf(
                firstRegion.id to firstRegion,
                secondRegion.id to secondRegion
            )
        )

        assertEquals(RoadMapFrameQuality.REGIONAL, ready.quality)
        assertEquals(source.pieces.map { it.cell }, ready.map.pieces.map { it.cell })
    }

    @Test
    fun lateFrameFromPreviousViewport_cannotReplaceTheCurrentCompleteFrame() {
        val fallback = RoadMapScenes.union01FourWay
        val firstMap = RoadMapScenes.union02TIntersection
        val secondMap = RoadMapScenes.union03Corner90
        val store = RoadMapFrameStore(
            fallbackFrame = fallback,
            assembler = RoadMapRegionAssembler(fallback.columns, fallback.rows)
        )

        val firstViewport = store.beginViewport(listOf(MapRegionId(0, 0)))
        val secondViewport = store.beginViewport(listOf(MapRegionId(1, 0)))

        store.publish(secondViewport, secondMap)
        val afterLatePublication = store.publish(firstViewport, firstMap)

        assertSame(secondMap, afterLatePublication.map)
        assertEquals(secondViewport, afterLatePublication.viewport)
    }

    @Test
    fun keeps_the_last_complete_snapshot_until_the_next_generation_is_complete() {
        val fallback = RoadMap(columns = 4, rows = 2, pieces = emptyList())
        val firstRegion = regionAt(0, 0, pieceAt(0, 0))
        val secondRegion = regionAt(1, 0, pieceAt(1, 0))
        val nextRegion = regionAt(2, 0, pieceAt(2, 0))
        val store = RoadMapFrameStore(
            fallbackFrame = fallback,
            assembler = RoadMapRegionAssembler(fallback.columns, fallback.rows)
        )

        val first: StaticMapFrame = store.update(
            visibleRegionIds = listOf(firstRegion.id, secondRegion.id),
            loadedRegions = mapOf(firstRegion.id to firstRegion, secondRegion.id to secondRegion)
        )
        val pending = store.update(
            visibleRegionIds = listOf(secondRegion.id, nextRegion.id),
            loadedRegions = mapOf(nextRegion.id to nextRegion)
        )

        assertSame(first.map, pending.map)
        assertEquals(first.viewport, pending.viewport)

        val ready = store.update(
            visibleRegionIds = listOf(secondRegion.id, nextRegion.id),
            loadedRegions = mapOf(secondRegion.id to secondRegion, nextRegion.id to nextRegion)
        )

        assertEquals(RoadMapFrameQuality.REGIONAL, ready.quality)
        assertEquals(
            listOf(secondRegion.pieces.single(), nextRegion.pieces.single()),
            ready.map.pieces
        )
    }

    private fun regionAt(column: Int, row: Int, piece: RoadPiece): RoadMapRegion = RoadMapRegion(
        id = MapRegionId(column, row),
        coreBounds = MapRegionCoreBounds(column..column, row..row),
        columns = 4,
        rows = 2,
        pieces = listOf(piece)
    )

    private fun pieceAt(column: Int, row: Int): RoadPiece = RoadPiece(
        definition = RoadPieceDefinition(
            id = "test-straight-$column-$row",
            kind = RoadPieceKind.STRAIGHT,
            localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
        ),
        cell = MapCell(column, row)
    )
}
