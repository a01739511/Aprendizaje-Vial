package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class WorldMapTileSelectionControllerTest {
    @Test
    fun reusesTheExactTileSetInsideItsWindowAndRecomputesAfterCrossingIt() {
        val grid = WorldTileGrid(
            worldWidth = 4_096.0,
            worldHeight = 2_048.0,
            baseTileWorldSize = 1_024.0,
            tilePixelSize = 1_024,
            paddingWorld = 64.0,
            minimumLod = 0,
            maximumLod = 1
        )
        val controller = HysteresisWorldMapTileSelectionController()

        val initial = controller.select(
            viewport = MapWorldBounds(100.0, 100.0, 900.0, 900.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            contentScale = 1.0
        )
        val insideWindow = controller.select(
            viewport = MapWorldBounds(120.0, 110.0, 920.0, 910.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            contentScale = 1.0
        )
        val afterCrossing = controller.select(
            viewport = MapWorldBounds(1_200.0, 100.0, 2_000.0, 900.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            contentScale = 1.0
        )

        assertSame(initial, insideWindow)
        assertNotSame(initial, afterCrossing)
    }

    @Test
    fun rasterSelectionAlsoReusesItsTileSpecsDuringAStableGestureWindow() {
        val controller = HysteresisRasterMapTileSelectionController()
        val first = controller.selectSpecs(
            worldBounds = MapWorldBounds(100.0, 100.0, 900.0, 900.0),
            mapWidth = 2_048,
            mapHeight = 2_048,
            contentScale = 1.0
        )
        val second = controller.selectSpecs(
            worldBounds = MapWorldBounds(120.0, 110.0, 920.0, 910.0),
            mapWidth = 2_048,
            mapHeight = 2_048,
            contentScale = 1.0
        )

        assertSame(first, second)
    }

    @Test
    fun rasterSelectionUsesPackagedRoadDensityForLodChoice() {
        val controller = HysteresisRasterMapTileSelectionController()

        val tiles = controller.selectSpecs(
            worldBounds = MapWorldBounds(0.0, 0.0, 1_024.0, 1_024.0),
            mapWidth = 19 * RoadMapTileSize.toInt(),
            mapHeight = 12 * RoadMapTileSize.toInt(),
            contentScale = .25
        )

        assertEquals(0, tiles.first().key.level)
    }

    @Test
    fun deviceVariantCapsConstrainedLodButLeavesTheHighEndAvailable() {
        val grid = WorldTileGrid(
            worldWidth = 4_096.0,
            worldHeight = 2_048.0,
            baseTileWorldSize = 1_024.0,
            tilePixelSize = 1_024,
            paddingWorld = 64.0,
            minimumLod = 0,
            maximumLod = 4
        )
        val lowVariant = MapTileVariantCatalog.resolve(
            profile = MapTileDeviceProfile(MapTileFormFactor.MOBILE, 128, true, 420),
            availableMinimumLod = grid.minimumLod,
            availableMaximumLod = grid.maximumLod
        )
        val highVariant = MapTileVariantCatalog.resolve(
            profile = MapTileDeviceProfile(MapTileFormFactor.MOBILE, 768, false, 560),
            availableMinimumLod = grid.minimumLod,
            availableMaximumLod = grid.maximumLod
        )
        val lowController = HysteresisWorldMapTileSelectionController()
        val highController = HysteresisWorldMapTileSelectionController()

        val lowKeys = lowController.select(
            viewport = MapWorldBounds(0.0, 0.0, 1_024.0, 1_024.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            contentScale = 16.0,
            maximumLod = lowVariant.resolveMaximumLod(grid.minimumLod, grid.maximumLod)
        )
        val highKeys = highController.select(
            viewport = MapWorldBounds(0.0, 0.0, 1_024.0, 1_024.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            contentScale = 16.0,
            maximumLod = highVariant.resolveMaximumLod(grid.minimumLod, grid.maximumLod)
        )

        assertEquals(2, lowKeys.first().lod)
        assertEquals(4, highKeys.first().lod)
    }
}
