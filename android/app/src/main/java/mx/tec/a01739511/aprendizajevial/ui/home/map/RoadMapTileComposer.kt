package mx.tec.a01739511.aprendizajevial.ui.home.map

/** A rectangular map tile whose pieces may include a one-cell rendering halo. */
data class RoadMapTile(
    val coreBounds: MapRegionCoreBounds,
    val columns: Int,
    val rows: Int,
    val pieces: List<RoadPiece>
)

/** Composes tiles by keeping core ownership and clipping halo duplicates. */
class RoadMapTileComposer(
    private val columns: Int,
    private val rows: Int,
    private val routes: List<RoadRoute> = emptyList()
) {
    init {
        require(columns > 0) { "The composed map must have at least one column." }
        require(rows > 0) { "The composed map must have at least one row." }
    }

    fun compose(tiles: Collection<RoadMapTile>): RoadMap {
        tiles.forEach { tile ->
            require(tile.columns == columns && tile.rows == rows) {
                "Every tile must use the composed map dimensions."
            }
        }

        val orderedTiles = tiles.sortedWith(tileOrder)
        val piecesByCell = linkedMapOf<MapCell, RoadPiece>()

        orderedTiles.forEach { tile ->
            tile.pieces
                .asSequence()
                .filter { tile.coreBounds.contains(it.cell) }
                .forEach { piece -> piecesByCell.putIfAbsent(piece.cell, piece) }
        }
        orderedTiles.forEach { tile ->
            tile.pieces.forEach { piece -> piecesByCell.putIfAbsent(piece.cell, piece) }
        }

        return RoadMap(
            columns = columns,
            rows = rows,
            pieces = piecesByCell.values.sortedWith(pieceOrder),
            routes = routes
        )
    }

    private companion object {
        val tileOrder: Comparator<RoadMapTile> =
            compareBy<RoadMapTile> { it.coreBounds.rows.first }
                .thenBy { it.coreBounds.columns.first }
        val pieceOrder: Comparator<RoadPiece> = compareBy<RoadPiece> { it.cell.row }
            .thenBy { it.cell.column }
            .thenBy { it.definition.id }
            .thenBy { it.clockwiseQuarterTurns }
    }
}
