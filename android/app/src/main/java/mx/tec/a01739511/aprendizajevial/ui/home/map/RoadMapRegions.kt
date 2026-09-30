package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Stable zero-based coordinate of a region in the map's region grid. */
data class MapRegionId(
    val column: Int,
    val row: Int
)

/** Inclusive global cell bounds owned by a region. */
data class MapRegionCoreBounds(
    val columns: IntRange,
    val rows: IntRange
) {
    init {
        require(!columns.isEmpty()) { "A region core must contain at least one column." }
        require(!rows.isEmpty()) { "A region core must contain at least one row." }
    }

    fun contains(cell: MapCell): Boolean =
        cell.column in columns && cell.row in rows
}

/** A map partition with global coordinates and a one-cell rendering halo. */
data class RoadMapRegion(
    val id: MapRegionId,
    val coreBounds: MapRegionCoreBounds,
    val columns: Int,
    val rows: Int,
    val pieces: List<RoadPiece>
)

/** Builds the small render scene owned by this region, including its halo. */
fun RoadMapRegion.toRenderableRoadMap(routes: Collection<RoadRoute> = emptyList()): RoadMap {
    val regionCells = pieces.asSequence().map(RoadPiece::cell).toSet()
    val regionalRoutes = routes.filter { route ->
        route.steps.any { step -> step.cell in regionCells }
    }
    return RoadMap(
        columns = columns,
        rows = rows,
        pieces = pieces,
        routes = regionalRoutes
    )
}

/** Partitions a road map into deterministic rectangular cores plus one-cell halos. */
class RoadMapRegionPartitioner(
    private val coreColumns: Int,
    private val coreRows: Int
) {
    init {
        require(coreColumns > 0) { "A region core must contain at least one column." }
        require(coreRows > 0) { "A region core must contain at least one row." }
    }

    fun partition(roadMap: RoadMap): List<RoadMapRegion> {
        val regionColumnCount = (roadMap.columns + coreColumns - 1) / coreColumns
        val regionRowCount = (roadMap.rows + coreRows - 1) / coreRows
        val orderedPieces = roadMap.pieces.sortedWith(pieceOrder)

        return buildList(regionColumnCount * regionRowCount) {
            for (regionRow in 0 until regionRowCount) {
                for (regionColumn in 0 until regionColumnCount) {
                    val coreBounds = coreBoundsFor(
                        roadMap = roadMap,
                        regionColumn = regionColumn,
                        regionRow = regionRow
                    )
                    val haloBounds = haloBoundsFor(coreBounds, roadMap)
                    add(
                        RoadMapRegion(
                            id = MapRegionId(regionColumn, regionRow),
                            coreBounds = coreBounds,
                            columns = roadMap.columns,
                            rows = roadMap.rows,
                            pieces = orderedPieces.filter { piece ->
                                piece.cell.column in haloBounds.columns &&
                                    piece.cell.row in haloBounds.rows
                            }
                        )
                    )
                }
            }
        }
    }

    private fun coreBoundsFor(
        roadMap: RoadMap,
        regionColumn: Int,
        regionRow: Int
    ): MapRegionCoreBounds {
        val firstColumn = regionColumn * coreColumns
        val firstRow = regionRow * coreRows
        return MapRegionCoreBounds(
            columns = firstColumn..minOf(firstColumn + coreColumns - 1, roadMap.columns - 1),
            rows = firstRow..minOf(firstRow + coreRows - 1, roadMap.rows - 1)
        )
    }

    private fun haloBoundsFor(
        coreBounds: MapRegionCoreBounds,
        roadMap: RoadMap
    ): MapRegionCoreBounds = MapRegionCoreBounds(
        columns = maxOf(0, coreBounds.columns.first - 1)..
            minOf(roadMap.columns - 1, coreBounds.columns.last + 1),
        rows = maxOf(0, coreBounds.rows.first - 1)..
            minOf(roadMap.rows - 1, coreBounds.rows.last + 1)
    )

    private companion object {
        val pieceOrder: Comparator<RoadPiece> = compareBy<RoadPiece> { it.cell.row }
            .thenBy { it.cell.column }
            .thenBy { it.definition.id }
            .thenBy { it.clockwiseQuarterTurns }
    }
}
