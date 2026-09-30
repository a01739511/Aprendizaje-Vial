package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Reuses a selected world-tile set until pan or zoom leaves its safe window. */
class HysteresisWorldMapTileSelectionController(
    private val lodHysteresis: Double = 0.1
) {
    private var state: SelectionState? = null
    private var lodSelector: StableMapLodSelector? = null

    @Synchronized
    fun select(
        viewport: MapWorldBounds,
        grid: WorldTileGrid,
        mapVersion: String,
        layer: MapTileLayer,
        contentScale: Double,
        resourceHash: String? = null,
        maximumLod: Int? = null
    ): List<MapTileKey> {
        val effectiveMaximumLod = maximumLod ?: grid.maximumLod
        require(effectiveMaximumLod in grid.minimumLod..grid.maximumLod) {
            "The selected maximum LOD must be within the grid's LOD range."
        }
        val effectiveGrid = if (effectiveMaximumLod == grid.maximumLod) {
            grid
        } else {
            grid.copy(maximumLod = effectiveMaximumLod)
        }
        val previous = state
        val sameInput = previous != null &&
            previous.grid == effectiveGrid &&
            previous.mapVersion == mapVersion &&
            previous.layer == layer &&
            previous.resourceHash == resourceHash
        val selector = lodSelector?.takeIf {
            it.minimumLod == effectiveGrid.minimumLod &&
                it.maximumLod == effectiveGrid.maximumLod
        } ?: StableMapLodSelector(
            minimumLod = effectiveGrid.minimumLod,
            maximumLod = effectiveGrid.maximumLod,
            hysteresis = lodHysteresis
        ).also { lodSelector = it }
        // LOD is selected against the density actually shipped by the
        // bundle. A 256 px tile covering 1024 world units has a 0.25 px/unit
        // base density; comparing it directly with screen scale would keep
        // the renderer on a visibly under-resolved level at maximum zoom.
        val packagedBaseDensity =
            effectiveGrid.tilePixelSize / effectiveGrid.baseTileWorldSize
        val normalizedContentScale = contentScale / packagedBaseDensity
        val lod = selector.select(
            contentScale = normalizedContentScale,
            previousLod = previous?.lod?.takeIf { sameInput }
        )
        if (sameInput && previous?.lod == lod && contains(previous.window, viewport)) {
            return previous.keys
        }

        val keys = WorldMapTileSelection.select(
            viewport = viewport,
            grid = effectiveGrid,
            mapVersion = mapVersion,
            layer = layer,
            lod = lod,
            resourceHash = resourceHash
        )
        val windowPadding = effectiveGrid.tileWorldSize(lod)
        state = SelectionState(
            grid = effectiveGrid,
            mapVersion = mapVersion,
            layer = layer,
            resourceHash = resourceHash,
            lod = lod,
            window = MapWorldBounds(
                left = viewport.left - windowPadding,
                top = viewport.top - windowPadding,
                right = viewport.right + windowPadding,
                bottom = viewport.bottom + windowPadding
            ),
            keys = keys
        )
        return keys
    }

    @Synchronized
    fun clear() {
        state = null
    }

    private data class SelectionState(
        val grid: WorldTileGrid,
        val mapVersion: String,
        val layer: MapTileLayer,
        val resourceHash: String?,
        val lod: Int,
        val window: MapWorldBounds,
        val keys: List<MapTileKey>
    )

    private fun contains(outer: MapWorldBounds, other: MapWorldBounds): Boolean =
        other.left >= outer.left &&
            other.top >= outer.top &&
            other.right <= outer.right &&
            other.bottom <= outer.bottom
}

/** Legacy raster adapter that gets the same selection hysteresis as world tiles. */
class HysteresisRasterMapTileSelectionController {
    private val delegate = HysteresisWorldMapTileSelectionController()
    private var grid: WorldTileGrid? = null
    private var lastKeys: List<MapTileKey>? = null
    private var lastSpecs: List<RasterMapTileSpec>? = null

    @Synchronized
    fun selectSpecs(
        worldBounds: MapWorldBounds,
        mapWidth: Int,
        mapHeight: Int,
        contentScale: Double,
        maximumLod: Int? = null
    ): List<RasterMapTileSpec> {
        require(mapWidth > 0 && mapHeight > 0) {
            "Map dimensions must be positive."
        }
        val cachedGrid = grid?.takeIf {
            it.worldWidth == mapWidth.toDouble() &&
                it.worldHeight == mapHeight.toDouble()
        } ?: WorldTileGrid(
            worldWidth = mapWidth.toDouble(),
            worldHeight = mapHeight.toDouble(),
            baseTileWorldSize = RasterMapTileSelection.TilePixelSize.toDouble(),
            // Packaged road tiles are 256px images covering a 1024-unit
            // world tile. Keeping that density here makes LOD selection
            // choose the shipped resolution instead of treating the bundle
            // as a 1024px-per-tile raster.
            tilePixelSize = RasterMapTileSelection.PrebuiltRoadTile.TilePixelSize,
            paddingWorld = 0.0,
            minimumLod = -4,
            maximumLod = 4
        ).also { grid = it }
        val keys = delegate.select(
            viewport = worldBounds,
            grid = cachedGrid,
            mapVersion = "legacy-raster",
            layer = MapTileLayer.ROADS,
            contentScale = contentScale,
            maximumLod = maximumLod
        )
        if (keys === lastKeys) return requireNotNull(lastSpecs)

        return keys.map { key ->
            RasterMapTileSelection.specFor(RasterMapTileKey(key.lod, key.column, key.row))
        }.also {
            lastKeys = keys
            lastSpecs = it
        }
    }
}
