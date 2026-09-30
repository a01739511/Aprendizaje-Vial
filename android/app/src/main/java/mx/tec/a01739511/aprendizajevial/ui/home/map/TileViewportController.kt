package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Selects map regions covering a viewport plus the rendering halo in map cells. */
interface TileViewportController {
    fun selectTiles(
        viewport: GridViewport,
        mapDimensions: MapDimensions,
        regionSize: RegionSize,
        haloCells: Int = 1
    ): List<MapRegionId>
}

object DefaultTileViewportController : TileViewportController {
    override fun selectTiles(
        viewport: GridViewport,
        mapDimensions: MapDimensions,
        regionSize: RegionSize,
        haloCells: Int
    ): List<MapRegionId> {
        require(haloCells >= 0) { "The tile halo cannot be negative." }

        val expandedViewport = expandViewport(viewport, haloCells)
        return DefaultVisibleRegionSelector
            .selectVisibleRegions(expandedViewport, mapDimensions, regionSize)
            .map { coordinate -> MapRegionId(coordinate.column, coordinate.row) }
    }

}

/** Retains the current tile set until the viewport leaves its halo window. */
class HysteresisTileViewportController(
    private val delegate: TileViewportController = DefaultTileViewportController
) : TileViewportController {
    private var state: SelectionState? = null

    override fun selectTiles(
        viewport: GridViewport,
        mapDimensions: MapDimensions,
        regionSize: RegionSize,
        haloCells: Int
    ): List<MapRegionId> {
        val current = state
        if (current != null &&
            current.mapDimensions == mapDimensions &&
            current.regionSize == regionSize &&
            current.haloCells == haloCells &&
            contains(current.window, viewport)
        ) {
            return current.regionIds
        }

        val selectedRegions = delegate.selectTiles(
            viewport = viewport,
            mapDimensions = mapDimensions,
            regionSize = regionSize,
            haloCells = haloCells
        )
        state = SelectionState(
            mapDimensions = mapDimensions,
            regionSize = regionSize,
            haloCells = haloCells,
            window = expandViewport(viewport, haloCells),
            regionIds = selectedRegions
        )
        return selectedRegions
    }

    private data class SelectionState(
        val mapDimensions: MapDimensions,
        val regionSize: RegionSize,
        val haloCells: Int,
        val window: GridViewport,
        val regionIds: List<MapRegionId>
    )
}

private fun expandViewport(viewport: GridViewport, haloCells: Int): GridViewport = GridViewport(
    left = viewport.left - haloCells,
    top = viewport.top - haloCells,
    right = viewport.right + haloCells,
    bottom = viewport.bottom + haloCells
)

private fun contains(outer: GridViewport, other: GridViewport): Boolean =
    other.left >= outer.left &&
        other.top >= outer.top &&
        other.right <= outer.right &&
        other.bottom <= outer.bottom
