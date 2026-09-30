package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Test

class VisibleRegionSelectorTest {
    private val selector: VisibleRegionSelector = DefaultVisibleRegionSelector

    @Test
    fun selects_regions_intersecting_viewport_in_row_major_order() {
        val visibleRegions = selector.selectVisibleRegions(
            viewport = GridViewport(left = 5, top = 7, right = 25, bottom = 22),
            mapDimensions = MapDimensions(width = 40, height = 30),
            regionSize = RegionSize(width = 10, height = 10)
        )

        assertEquals(
            listOf(
                RegionCoordinate(column = 0, row = 0),
                RegionCoordinate(column = 1, row = 0),
                RegionCoordinate(column = 2, row = 0),
                RegionCoordinate(column = 0, row = 1),
                RegionCoordinate(column = 1, row = 1),
                RegionCoordinate(column = 2, row = 1),
                RegionCoordinate(column = 0, row = 2),
                RegionCoordinate(column = 1, row = 2),
                RegionCoordinate(column = 2, row = 2)
            ),
            visibleRegions
        )
    }

    @Test
    fun clips_a_viewport_partially_outside_the_map() {
        val visibleRegions = selector.selectVisibleRegions(
            viewport = GridViewport(left = 28, top = 18, right = 50, bottom = 40),
            mapDimensions = MapDimensions(width = 35, height = 25),
            regionSize = RegionSize(width = 10, height = 10)
        )

        assertEquals(
            listOf(
                RegionCoordinate(column = 2, row = 1),
                RegionCoordinate(column = 3, row = 1),
                RegionCoordinate(column = 2, row = 2),
                RegionCoordinate(column = 3, row = 2)
            ),
            visibleRegions
        )
    }

    @Test
    fun returns_empty_when_the_viewport_does_not_intersect_the_map() {
        val visibleRegions = selector.selectVisibleRegions(
            viewport = GridViewport(left = -20, top = -20, right = -1, bottom = -1),
            mapDimensions = MapDimensions(width = 35, height = 25),
            regionSize = RegionSize(width = 10, height = 10)
        )

        assertEquals(emptyList<RegionCoordinate>(), visibleRegions)
    }

    @Test
    fun returns_deterministic_regions_without_duplicates_when_viewport_covers_map() {
        val viewport = GridViewport(left = -10, top = -10, right = 50, bottom = 50)
        val mapDimensions = MapDimensions(width = 25, height = 25)
        val regionSize = RegionSize(width = 10, height = 10)

        val visibleRegions = selector.selectVisibleRegions(viewport, mapDimensions, regionSize)

        assertEquals(visibleRegions.size, visibleRegions.toSet().size)
        assertEquals(
            visibleRegions,
            selector.selectVisibleRegions(viewport, mapDimensions, regionSize)
        )
        assertEquals(
            listOf(
                RegionCoordinate(column = 0, row = 0),
                RegionCoordinate(column = 1, row = 0),
                RegionCoordinate(column = 2, row = 0),
                RegionCoordinate(column = 0, row = 1),
                RegionCoordinate(column = 1, row = 1),
                RegionCoordinate(column = 2, row = 1),
                RegionCoordinate(column = 0, row = 2),
                RegionCoordinate(column = 1, row = 2),
                RegionCoordinate(column = 2, row = 2)
            ),
            visibleRegions
        )
    }
}
