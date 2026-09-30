package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Test

class RoadMapSpatialIndexTest {
    @Test
    fun inverseTransformedTouch_returnsTheSameStreetForFullAndRegionalFrames() {
        val street = RoadPiece(
            definition = RoadPieceDefinition(
                id = "interactive-street",
                kind = RoadPieceKind.STRAIGHT,
                localPorts = setOf(RoadPort.WEST, RoadPort.EAST)
            ),
            cell = MapCell(column = 1, row = 0)
        )
        val fullMap = RoadMap(columns = 3, rows = 1, pieces = listOf(street))
        val middleRegion = RoadMapRegionPartitioner(coreColumns = 1, coreRows = 1)
            .partition(fullMap)
            .single { it.id == MapRegionId(column = 1, row = 0) }
        val regionalMap = RoadMapRegionAssembler(columns = 3, rows = 1)
            .assemble(listOf(middleRegion))
        val fullFrame = StaticMapFrame(
            map = fullMap,
            quality = RoadMapFrameQuality.FALLBACK
        )
        val regionalFrame = StaticMapFrame(
            map = regionalMap,
            quality = RoadMapFrameQuality.REGIONAL,
            viewport = RoadMapViewport(
                generation = 3L,
                visibleRegionIds = listOf(middleRegion.id)
            )
        )
        val viewport = MapViewport(
            scale = 2.0,
            translation = MapPoint(x = 30.0, y = -20.0)
        )
        val touchPoint = viewport.screenPointFor(
            MapPoint(
                x = RoadMapTileSize.toDouble() - 4.0,
                y = RoadMapTileSize.toDouble() / 2.0
            )
        )

        val fullHit = RoadMapSpatialIndex(fullFrame).hitTest(
            screenPoint = touchPoint,
            viewport = viewport,
            touchTolerancePixels = 16.0
        )
        val regionalHit = RoadMapSpatialIndex(regionalFrame).hitTest(
            screenPoint = touchPoint,
            viewport = viewport,
            touchTolerancePixels = 16.0
        )

        assertEquals(VectorMapHit(street), fullHit)
        assertEquals(fullHit, regionalHit)
    }
}
