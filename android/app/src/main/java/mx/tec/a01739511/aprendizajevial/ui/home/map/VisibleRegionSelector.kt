package mx.tec.a01739511.aprendizajevial.ui.home.map

data class GridViewport(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    init {
        require(right >= left) { "The viewport right edge cannot precede its left edge." }
        require(bottom >= top) { "The viewport bottom edge cannot precede its top edge." }
    }
}

data class MapDimensions(
    val width: Int,
    val height: Int
) {
    init {
        require(width > 0) { "The map width must be positive." }
        require(height > 0) { "The map height must be positive." }
    }
}

data class RegionSize(
    val width: Int,
    val height: Int
) {
    init {
        require(width > 0) { "The region width must be positive." }
        require(height > 0) { "The region height must be positive." }
    }
}

data class RegionCoordinate(
    val column: Int,
    val row: Int
)

interface VisibleRegionSelector {
    fun selectVisibleRegions(
        viewport: GridViewport,
        mapDimensions: MapDimensions,
        regionSize: RegionSize
    ): List<RegionCoordinate>
}

object DefaultVisibleRegionSelector : VisibleRegionSelector {
    override fun selectVisibleRegions(
        viewport: GridViewport,
        mapDimensions: MapDimensions,
        regionSize: RegionSize
    ): List<RegionCoordinate> {
        val columns = intersectingRegionRange(
            start = viewport.left,
            end = viewport.right,
            mapExtent = mapDimensions.width,
            regionExtent = regionSize.width
        ) ?: return emptyList()
        val rows = intersectingRegionRange(
            start = viewport.top,
            end = viewport.bottom,
            mapExtent = mapDimensions.height,
            regionExtent = regionSize.height
        ) ?: return emptyList()

        return buildList {
            for (row in rows) {
                for (column in columns) {
                    add(RegionCoordinate(column = column, row = row))
                }
            }
        }
    }

    private fun intersectingRegionRange(
        start: Int,
        end: Int,
        mapExtent: Int,
        regionExtent: Int
    ): IntRange? {
        val clippedStart = maxOf(start.toLong(), 0L)
        val clippedEnd = minOf(end.toLong(), mapExtent.toLong())
        if (clippedStart >= clippedEnd) return null

        val firstRegion = (clippedStart / regionExtent).toInt()
        val lastRegion = ((clippedEnd - 1) / regionExtent).toInt()
        return firstRegion..lastRegion
    }
}
