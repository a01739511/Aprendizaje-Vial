package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Test

class RoadMapRegionPartitionerTest {
    @Test
    fun everyMapPieceBelongsToExactlyOneRegionCore() {
        val map = RoadMap(
            columns = 5,
            rows = 4,
            pieces = listOf(
                pieceAt(0, 0),
                pieceAt(2, 1),
                pieceAt(4, 3)
            )
        )

        val regions = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 2
        ).partition(map)

        map.pieces.forEach { piece ->
            assertEquals(
                "Piece at ${piece.cell} must have one owning core",
                1,
                regions.count { it.coreBounds.contains(piece.cell) }
            )
        }
    }

    @Test
    fun regionIncludesNeighboringPieceInOneCellHalo() {
        val map = RoadMap(
            columns = 4,
            rows = 2,
            pieces = listOf(pieceAt(1, 0), pieceAt(2, 0))
        )

        val regions = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 2
        ).partition(map)

        val leftRegion = regions.single { it.id == MapRegionId(column = 0, row = 0) }

        assertEquals(listOf(MapCell(1, 0), MapCell(2, 0)), leftRegion.pieces.map { it.cell })
    }

    @Test
    fun regionalRenderMapContainsOnlyItsCoreAndOneCellHalo() {
        val map = RoadMap(
            columns = 5,
            rows = 1,
            pieces = (0..4).map { column -> pieceAt(column, 0) }
        )
        val firstRegion = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 1
        ).partition(map).first()

        val renderMap = firstRegion.toRenderableRoadMap()

        assertEquals(map.columns, renderMap.columns)
        assertEquals(map.rows, renderMap.rows)
        assertEquals(
            listOf(MapCell(0, 0), MapCell(1, 0), MapCell(2, 0)),
            renderMap.pieces.map { it.cell }
        )
        assertEquals(3, renderMap.pieces.size)
    }

    @Test
    fun partialEdgeCoreAndHaloAreClippedToGlobalMapBounds() {
        val map = RoadMap(
            columns = 5,
            rows = 3,
            pieces = listOf(pieceAt(4, 2), pieceAt(3, 1), pieceAt(2, 0))
        )

        val edgeRegion = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 2
        ).partition(map).single { it.id == MapRegionId(column = 2, row = 1) }

        assertEquals(MapRegionCoreBounds(columns = 4..4, rows = 2..2), edgeRegion.coreBounds)
        assertEquals(listOf(MapCell(3, 1), MapCell(4, 2)), edgeRegion.pieces.map { it.cell })
        assertEquals(5, edgeRegion.columns)
        assertEquals(3, edgeRegion.rows)
    }

    @Test
    fun idsAndPieceOrderAreDeterministicForUnorderedInput() {
        val map = RoadMap(
            columns = 5,
            rows = 3,
            pieces = listOf(
                pieceAt(2, 1),
                pieceAt(4, 2),
                pieceAt(1, 0),
                pieceAt(0, 0)
            )
        )
        val partitioner = RoadMapRegionPartitioner(coreColumns = 2, coreRows = 2)

        val first = partitioner.partition(map)
        val second = partitioner.partition(map.copy(pieces = map.pieces.reversed()))

        assertEquals(
            listOf(
                MapRegionId(0, 0), MapRegionId(1, 0), MapRegionId(2, 0),
                MapRegionId(0, 1), MapRegionId(1, 1), MapRegionId(2, 1)
            ),
            first.map { it.id }
        )
        assertEquals(first, second)
        assertEquals(
            listOf(MapCell(0, 0), MapCell(1, 0), MapCell(2, 1)),
            first.first().pieces.map { it.cell }
        )
    }

    private fun pieceAt(column: Int, row: Int): RoadPiece = RoadPiece(
        definition = RoadPieceDefinition(
            id = "test-straight",
            kind = RoadPieceKind.STRAIGHT,
            localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
        ),
        cell = MapCell(column, row)
    )
}
