package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Selects bounded, non-visible neighboring regions for background preloading. */
interface AdjacentMapRegionSelector {
    fun selectPreloadRegions(
        visibleRegions: Collection<MapRegionId>,
        gridColumns: Int,
        gridRows: Int
    ): List<MapRegionId>
}

object DefaultAdjacentMapRegionSelector : AdjacentMapRegionSelector {
    override fun selectPreloadRegions(
        visibleRegions: Collection<MapRegionId>,
        gridColumns: Int,
        gridRows: Int
    ): List<MapRegionId> {
        require(gridColumns > 0) { "The grid must contain at least one column." }
        require(gridRows > 0) { "The grid must contain at least one row." }

        val visible = visibleRegions.toSet()
        return visibleRegions
            .asSequence()
            .flatMap { region ->
                neighborOffsets.asSequence().map { (columnOffset, rowOffset) ->
                    MapRegionId(
                        column = region.column + columnOffset,
                        row = region.row + rowOffset
                    )
                }
            }
            .filter { region ->
                region.isInside(gridColumns, gridRows) && region !in visible
            }
            .distinct()
            .sortedWith(compareBy<MapRegionId> { it.row }.thenBy { it.column })
            .toList()
    }

    private fun MapRegionId.isInside(gridColumns: Int, gridRows: Int): Boolean =
        column in 0 until gridColumns && row in 0 until gridRows

    private val neighborOffsets = listOf(
        -1 to -1,
        0 to -1,
        1 to -1,
        -1 to 0,
        1 to 0,
        -1 to 1,
        0 to 1,
        1 to 1
    )
}
