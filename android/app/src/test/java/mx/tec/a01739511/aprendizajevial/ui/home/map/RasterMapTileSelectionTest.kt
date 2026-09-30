package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Test

class RasterMapTileSelectionTest {
    @Test
    fun choosesPowerOfTwoLevelAndCoversTheVisibleWorldWithNoDuplicates() {
        val bounds = MapWorldBounds(
            left = 120.0,
            top = 640.0,
            right = 1_180.0,
            bottom = 1_240.0
        )

        val tiles = RasterMapTileSelection.select(
            worldBounds = bounds,
            mapWidth = 2_048,
            mapHeight = 2_048,
            contentScale = 1.3
        )

        assertEquals(1, tiles.first().level)
        assertEquals(6, tiles.size)
        assertEquals(tiles.size, tiles.toSet().size)
        assertEquals(
            listOf(
                RasterMapTileKey(level = 1, column = 0, row = 1),
                RasterMapTileKey(level = 1, column = 1, row = 1),
                RasterMapTileKey(level = 1, column = 2, row = 1),
                RasterMapTileKey(level = 1, column = 0, row = 2),
                RasterMapTileKey(level = 1, column = 1, row = 2),
                RasterMapTileKey(level = 1, column = 2, row = 2)
            ),
            tiles
        )
    }

    @Test
    fun clampsSelectionToMapBounds() {
        val tiles = RasterMapTileSelection.select(
            worldBounds = MapWorldBounds(-900.0, -900.0, 900.0, 900.0),
            mapWidth = 1_024,
            mapHeight = 1_024,
            contentScale = .4
        )

        assertEquals(
            listOf(RasterMapTileKey(level = -1, column = 0, row = 0)),
            tiles
        )
    }

    @Test
    fun cropsPackagedRoadHaloBeforeDrawingTheTileCore() {
        assertEquals(
            TilePixelBounds(left = 32, top = 32, right = 288, bottom = 288),
            RasterMapTileSelection.PrebuiltRoadTile.sourceBounds(
                key = RasterMapTileKey(level = 1, column = 0, row = 0),
                bitmapWidth = 320,
                bitmapHeight = 320,
                mapWidth = (19 * RoadMapTileSize).toInt(),
                mapHeight = (12 * RoadMapTileSize).toInt()
            )
        )
    }

    @Test
    fun keepsLegacyUnpaddedRoadBitmapUnchanged() {
        assertEquals(
            TilePixelBounds(left = 0, top = 0, right = 1_024, bottom = 1_024),
            RasterMapTileSelection.PrebuiltRoadTile.sourceBounds(
                key = RasterMapTileKey(level = 1, column = 0, row = 0),
                bitmapWidth = 1_024,
                bitmapHeight = 1_024,
                mapWidth = (19 * RoadMapTileSize).toInt(),
                mapHeight = (12 * RoadMapTileSize).toInt()
            )
        )
    }

    @Test
    fun cropsEdgeTileUsingItsSmallerCore() {
        assertEquals(
            TilePixelBounds(left = 1, top = 1, right = 49, bottom = 193),
            RasterMapTileSelection.PrebuiltRoadTile.sourceBounds(
                key = RasterMapTileKey(level = -4, column = 1, row = 0),
                bitmapWidth = 50,
                bitmapHeight = 194,
                mapWidth = (19 * RoadMapTileSize).toInt(),
                mapHeight = (12 * RoadMapTileSize).toInt()
            )
        )
    }
}
