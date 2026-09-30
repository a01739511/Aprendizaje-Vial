package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Test

class StaticObjectsCompositionTest {
    @Test
    fun tilePlacementUsesTheSharedWorldGridAndPreservesTheRasterHalo() {
        val grid = WorldTileGrid(
            worldWidth = 4_096.0,
            worldHeight = 4_096.0,
            baseTileWorldSize = 1_024.0,
            tilePixelSize = 256,
            paddingWorld = 64.0,
            minimumLod = -1,
            maximumLod = 1
        )
        val key = MapTileKey(
            mapVersion = "individual-terra-v1",
            layer = MapTileLayer.STATIC_OBJECTS,
            lod = 1,
            column = 3,
            row = 2,
            tilePixelSize = 256,
            paddingWorld = 64.0
        )

        val destination = StaticObjectsTilePlacement.destinationFor(
            key = key,
            bitmapWidth = 320,
            bitmapHeight = 320,
            grid = grid
        )

        assertEquals(
            MapWorldBounds(
                left = 1_472.0,
                top = 960.0,
                right = 2_112.0,
                bottom = 1_600.0
            ),
            destination
        )
    }
}
