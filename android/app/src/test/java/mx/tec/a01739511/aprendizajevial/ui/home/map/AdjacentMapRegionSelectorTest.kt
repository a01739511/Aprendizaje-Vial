package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Test

class AdjacentMapRegionSelectorTest {
    private val selector: AdjacentMapRegionSelector = DefaultAdjacentMapRegionSelector

    @Test
    fun selects_all_eight_adjacent_regions_in_row_major_order() {
        val preloadRegions = selector.selectPreloadRegions(
            visibleRegions = listOf(MapRegionId(column = 1, row = 1)),
            gridColumns = 3,
            gridRows = 3
        )

        assertEquals(
            listOf(
                MapRegionId(column = 0, row = 0),
                MapRegionId(column = 1, row = 0),
                MapRegionId(column = 2, row = 0),
                MapRegionId(column = 0, row = 1),
                MapRegionId(column = 2, row = 1),
                MapRegionId(column = 0, row = 2),
                MapRegionId(column = 1, row = 2),
                MapRegionId(column = 2, row = 2)
            ),
            preloadRegions
        )
    }

    @Test
    fun clips_to_grid_excludes_visible_regions_and_deduplicates_candidates() {
        val preloadRegions = selector.selectPreloadRegions(
            visibleRegions = listOf(
                MapRegionId(column = 1, row = 1),
                MapRegionId(column = 2, row = 1),
                MapRegionId(column = 1, row = 1)
            ),
            gridColumns = 4,
            gridRows = 3
        )

        assertEquals(
            listOf(
                MapRegionId(column = 0, row = 0),
                MapRegionId(column = 1, row = 0),
                MapRegionId(column = 2, row = 0),
                MapRegionId(column = 3, row = 0),
                MapRegionId(column = 0, row = 1),
                MapRegionId(column = 3, row = 1),
                MapRegionId(column = 0, row = 2),
                MapRegionId(column = 1, row = 2),
                MapRegionId(column = 2, row = 2),
                MapRegionId(column = 3, row = 2)
            ),
            preloadRegions
        )
    }
}
