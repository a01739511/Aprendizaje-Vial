package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadMapRegionAssemblerTest {
    @Test
    fun assemble_mergesRegionPiecesWithoutDuplicatingHaloCells() {
        val source = RoadMap(
            columns = 4,
            rows = 2,
            pieces = listOf(
                pieceAt(1, 0),
                pieceAt(2, 0),
                pieceAt(3, 1)
            )
        )
        val regions = RoadMapRegionPartitioner(
            coreColumns = 2,
            coreRows = 2
        ).partition(source)

        val assembled = RoadMapRegionAssembler(
            columns = source.columns,
            rows = source.rows
        ).assemble(regions)

        assertEquals(source.pieces.map { it.cell }, assembled.pieces.map { it.cell })
    }

    @Test
    fun assemble_adjacentTilesKeepsTheCoreOwnerAtTheBoundary_withoutASeamOrDuplicate() {
        val leftCore = horizontalPiece(column = 0, id = "left-core")
        val rightCore = horizontalPiece(column = 1, id = "right-core")
        val leftTile = RoadMapTile(
            coreBounds = MapRegionCoreBounds(0..0, 0..0),
            columns = 2,
            rows = 1,
            pieces = listOf(leftCore, horizontalPiece(column = 1, id = "right-halo"))
        )
        val rightTile = RoadMapTile(
            coreBounds = MapRegionCoreBounds(1..1, 0..0),
            columns = 2,
            rows = 1,
            pieces = listOf(horizontalPiece(column = 0, id = "left-halo"), rightCore)
        )

        val assembled = RoadMapTileComposer(columns = 2, rows = 1).compose(
            tiles = listOf(leftTile, rightTile)
        )

        assertEquals(listOf(leftCore, rightCore), assembled.pieces)
        assertTrue(assembled.isConnected())
        assertTrue(
            assembled.validate().none { issue ->
                issue.code == RoadMapIssueCode.DUPLICATE_CELL ||
                    issue.code == RoadMapIssueCode.PORT_MISMATCH
            }
        )
    }

    private fun pieceAt(column: Int, row: Int): RoadPiece = RoadPiece(
        definition = RoadPieceDefinition(
            id = "test-straight-$column-$row",
            kind = RoadPieceKind.STRAIGHT,
            localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
        ),
        cell = MapCell(column, row)
    )

    private fun horizontalPiece(column: Int, id: String): RoadPiece = RoadPiece(
        definition = RoadPieceDefinition(
            id = id,
            kind = RoadPieceKind.STRAIGHT,
            localPorts = setOf(RoadPort.WEST, RoadPort.EAST)
        ),
        cell = MapCell(column, 0)
    )
}
