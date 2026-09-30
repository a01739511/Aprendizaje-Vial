package mx.tec.a01739511.aprendizajevial.ui.home.map

import kotlin.math.ceil
import kotlin.math.log
import kotlin.math.pow

/** Exact city-space rectangle covered by the current device viewport. */
data class MapWorldBounds(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double
) {
    init {
        require(left.isFinite() && top.isFinite()) { "World bounds origin must be finite." }
        require(right.isFinite() && bottom.isFinite()) { "World bounds end must be finite." }
        require(right >= left && bottom >= top) { "World bounds must not be inverted." }
    }
}

/** Pixel rectangle for the core of a decoded raster tile. */
data class TilePixelBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    init {
        require(left >= 0 && top >= 0) { "Tile pixel bounds cannot start below zero." }
        require(right > left && bottom > top) {
            "Tile pixel bounds must have positive area."
        }
    }
}

/** Stable identity for one raster tile at one power-of-two resolution level. */
data class RasterMapTileKey(
    val level: Int,
    val column: Int,
    val row: Int
)

data class RasterMapTileSpec(
    val key: RasterMapTileKey,
    val worldLeft: Double,
    val worldTop: Double,
    val worldSize: Double,
    val pixelSize: Int = RasterMapTileSelection.TilePixelSize
)

/** Selects a bounded, deterministic raster tile set for the visible city area. */
object RasterMapTileSelection {
    const val TilePixelSize: Int = 1_024
    const val MinLevel: Int = -4
    const val MaxLevel: Int = 4

    /** Geometry of the packaged road bundle, which uses a transparent halo. */
    object PrebuiltRoadTile {
        const val TilePixelSize: Int = 256
        const val PaddingWorld: Double = 64.0

        /**
         * Returns the source rectangle containing only the tile core.
         *
         * Packaged road PNGs include [PaddingWorld] around the core so that
         * strokes crossing a tile boundary are rendered completely. The
         * destination rectangle is still the core world rectangle; drawing
         * the entire padded bitmap there compresses every road and creates
         * visible seams between neighboring tiles.
         *
         * Legacy/runtime-rendered tiles are unpadded 1024px bitmaps. They are
         * deliberately returned unchanged so the fallback path keeps its
         * existing behavior.
         */
        fun sourceBounds(
            key: RasterMapTileKey,
            bitmapWidth: Int,
            bitmapHeight: Int,
            mapWidth: Int,
            mapHeight: Int
        ): TilePixelBounds {
            require(bitmapWidth > 0 && bitmapHeight > 0) {
                "Road tile bitmap dimensions must be positive."
            }
            require(mapWidth > 0 && mapHeight > 0) {
                "Road map dimensions must be positive."
            }

            val worldSize = RasterMapTileSelection.TilePixelSize /
                2.0.pow(key.level)
            val worldLeft = key.column * worldSize
            val worldTop = key.row * worldSize
            val coreWorldWidth = (mapWidth - worldLeft)
                .coerceIn(0.0, worldSize)
            val coreWorldHeight = (mapHeight - worldTop)
                .coerceIn(0.0, worldSize)
            val pixelsPerWorld = TilePixelSize / worldSize
            val corePixelWidth = ceil(coreWorldWidth * pixelsPerWorld).toInt()
            val corePixelHeight = ceil(coreWorldHeight * pixelsPerWorld).toInt()
            val haloPixelSize = ceil(
                minOf(PaddingWorld, worldSize) * pixelsPerWorld
            ).toInt()
            val expectedWidth = corePixelWidth + haloPixelSize * 2
            val expectedHeight = corePixelHeight + haloPixelSize * 2

            if (bitmapWidth != expectedWidth || bitmapHeight != expectedHeight) {
                return TilePixelBounds(
                    left = 0,
                    top = 0,
                    right = bitmapWidth,
                    bottom = bitmapHeight
                )
            }

            return TilePixelBounds(
                left = haloPixelSize,
                top = haloPixelSize,
                right = haloPixelSize + corePixelWidth,
                bottom = haloPixelSize + corePixelHeight
            )
        }
    }

    fun select(
        worldBounds: MapWorldBounds,
        mapWidth: Int,
        mapHeight: Int,
        contentScale: Double
    ): List<RasterMapTileKey> = selectSpecs(
        worldBounds = worldBounds,
        mapWidth = mapWidth,
        mapHeight = mapHeight,
        contentScale = contentScale
    ).map(RasterMapTileSpec::key)

    fun selectSpecs(
        worldBounds: MapWorldBounds,
        mapWidth: Int,
        mapHeight: Int,
        contentScale: Double
    ): List<RasterMapTileSpec> {
        require(mapWidth > 0 && mapHeight > 0) { "Map dimensions must be positive." }
        require(contentScale.isFinite() && contentScale > 0.0) {
            "Content scale must be finite and positive."
        }

        val level = levelFor(contentScale)
        val resolutionScale = 2.0.pow(level)
        val worldTileSize = TilePixelSize / resolutionScale
        val keys = WorldMapTileSelection.select(
            viewport = worldBounds,
            grid = WorldTileGrid(
                worldWidth = mapWidth.toDouble(),
                worldHeight = mapHeight.toDouble(),
                baseTileWorldSize = TilePixelSize.toDouble(),
                tilePixelSize = TilePixelSize,
                paddingWorld = 0.0,
                minimumLod = MinLevel,
                maximumLod = MaxLevel
            ),
            mapVersion = "legacy-raster",
            layer = MapTileLayer.ROADS,
            lod = level
        )

        return keys.map { key ->
            RasterMapTileSpec(
                key = RasterMapTileKey(level, key.column, key.row),
                worldLeft = key.column * worldTileSize,
                worldTop = key.row * worldTileSize,
                worldSize = worldTileSize
            )
        }
    }

    fun specFor(key: RasterMapTileKey): RasterMapTileSpec {
        require(key.level in MinLevel..MaxLevel) {
            "Raster tile level is outside the supported range."
        }
        val worldSize = TilePixelSize / 2.0.pow(key.level)
        return RasterMapTileSpec(
            key = key,
            worldLeft = key.column * worldSize,
            worldTop = key.row * worldSize,
            worldSize = worldSize
        )
    }

    fun levelFor(contentScale: Double): Int =
        ceil(log(contentScale, 2.0)).toInt()
            .coerceIn(MinLevel, MaxLevel)
}
