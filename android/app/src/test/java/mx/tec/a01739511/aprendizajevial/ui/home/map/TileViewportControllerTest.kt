package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TileViewportControllerTest {
    @Test
    fun selects_regions_covering_viewport_and_one_cell_halo_in_row_major_order() {
        val selectedRegions = DefaultTileViewportController.selectTiles(
            viewport = GridViewport(left = 8, top = 8, right = 16, bottom = 16),
            mapDimensions = MapDimensions(width = 32, height = 24),
            regionSize = RegionSize(width = 8, height = 8)
        )

        assertEquals(
            listOf(
                MapRegionId(0, 0), MapRegionId(1, 0), MapRegionId(2, 0),
                MapRegionId(0, 1), MapRegionId(1, 1), MapRegionId(2, 1),
                MapRegionId(0, 2), MapRegionId(1, 2), MapRegionId(2, 2)
            ),
            selectedRegions
        )
    }

    @Test
    fun keeps_the_tile_set_inside_its_hysteresis_window_and_updates_after_crossing_it() {
        val controller: TileViewportController = HysteresisTileViewportController()
        val mapDimensions = MapDimensions(width = 40, height = 24)
        val regionSize = RegionSize(width = 8, height = 8)

        val initial = controller.selectTiles(
            viewport = GridViewport(left = 8, top = 8, right = 16, bottom = 16),
            mapDimensions = mapDimensions,
            regionSize = regionSize
        )
        val insideSameTileSet = controller.selectTiles(
            viewport = GridViewport(left = 9, top = 8, right = 17, bottom = 16),
            mapDimensions = mapDimensions,
            regionSize = regionSize
        )
        val afterCrossingThreshold = controller.selectTiles(
            viewport = GridViewport(left = 10, top = 8, right = 18, bottom = 16),
            mapDimensions = mapDimensions,
            regionSize = regionSize
        )

        assertEquals(initial, insideSameTileSet)
        assertNotEquals(initial, afterCrossingThreshold)
    }
}
