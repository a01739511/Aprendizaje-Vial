package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldMapTileContractTest {
    @Test
    fun selectionCarriesTheProducedLodHashIntoEveryTileIdentity() {
        val hash = "d".repeat(64)
        val grid = WorldTileGrid(
            worldWidth = 2_048.0,
            worldHeight = 2_048.0,
            baseTileWorldSize = 1_024.0,
            tilePixelSize = 1_024,
            paddingWorld = 64.0,
            minimumLod = 0,
            maximumLod = 0
        )

        val keys = WorldMapTileSelection.select(
            viewport = MapWorldBounds(0.0, 0.0, 1_024.0, 1_024.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0,
            resourceHash = hash
        )

        assertTrue(keys.isNotEmpty())
        assertTrue(keys.all { it.resourceHash == hash })
    }

    @Test
    fun selectionUsesWorldBoundsPaddingAndVersionedLayerIdentityDeterministically() {
        val grid = WorldTileGrid(
            worldWidth = 2_048.0,
            worldHeight = 2_048.0,
            baseTileWorldSize = 1_024.0,
            tilePixelSize = 1_024,
            paddingWorld = 64.0,
            minimumLod = -1,
            maximumLod = 2
        )
        val nearTileBoundary = MapWorldBounds(
            left = 900.0,
            top = 900.0,
            right = 1_000.0,
            bottom = 1_000.0
        )

        val v1 = WorldMapTileSelection.select(
            viewport = nearTileBoundary,
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0
        )
        val v1Repeat = WorldMapTileSelection.select(
            viewport = nearTileBoundary,
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0
        )
        val v2 = WorldMapTileSelection.select(
            viewport = nearTileBoundary,
            grid = grid,
            mapVersion = "terra-v2",
            layer = MapTileLayer.FRAME,
            lod = 1
        )

        assertEquals(v1, v1Repeat)
        assertEquals(4, v1.size)
        assertEquals(setOf(0, 1), v1.map { it.column }.toSet())
        assertEquals(setOf(0, 1), v1.map { it.row }.toSet())
        assertTrue(v1.all { it.mapVersion == "terra-v1" })
        assertTrue(v1.all { it.layer == MapTileLayer.ROADS })
        assertTrue(v1.all { it.lod == 0 })
        assertEquals(4, v2.size)
        assertTrue(v2.all { it.mapVersion == "terra-v2" })
        assertTrue(v2.all { it.layer == MapTileLayer.FRAME })
        assertTrue(v2.all { it.lod == 1 })
        assertFalse(v1.toSet().intersect(v2.toSet()).isNotEmpty())

        val atWorldEdge = WorldMapTileSelection.select(
            viewport = MapWorldBounds(-32.0, -32.0, 64.0, 64.0),
            grid = grid,
            mapVersion = "terra-v1",
            layer = MapTileLayer.STATIC_OBJECTS,
            lod = 0
        )
        assertEquals(
            listOf(
                MapTileKey(
                    mapVersion = "terra-v1",
                    layer = MapTileLayer.STATIC_OBJECTS,
                    lod = 0,
                    column = 0,
                    row = 0,
                    tilePixelSize = 1_024,
                    paddingWorld = 64.0
                )
            ),
            atWorldEdge
        )
    }

    @Test
    fun manifestDescribesIndependentLayersAndStableDataDrivenSlots() {
        val manifest = WorldMapManifest(
            mapVersion = "terra-v1",
            grid = WorldTileGrid(
                worldWidth = 2_048.0,
                worldHeight = 2_048.0,
                baseTileWorldSize = 1_024.0,
                tilePixelSize = 1_024,
                paddingWorld = 64.0,
                minimumLod = -1,
                maximumLod = 2
            ),
            layers = listOf(
                MapLayerManifest(
                    layer = MapTileLayer.FRAME,
                    source = "svg:individual-map-frame",
                    renderer = "vector",
                    version = "frame-v1",
                    cachePolicy = MapTileCachePolicy.MEMORY
                ),
                MapLayerManifest(
                    layer = MapTileLayer.ROADS,
                    source = "roads:terra",
                    renderer = "raster",
                    version = "roads-v1",
                    cachePolicy = MapTileCachePolicy.MEMORY
                ),
                MapLayerManifest(
                    layer = MapTileLayer.STATIC_OBJECTS,
                    source = "catalog:static-objects",
                    renderer = "data-driven",
                    version = "objects-v1",
                    cachePolicy = MapTileCachePolicy.MEMORY
                )
            ),
            slots = listOf(
                MapResourceSlot(
                    id = "P1",
                    bounds = MapWorldBounds(100.0, 200.0, 300.0, 400.0),
                    zOrder = 10,
                    version = "p1-v1",
                    family = "piece"
                ),
                MapResourceSlot(
                    id = "G1",
                    bounds = MapWorldBounds(1_000.0, 1_100.0, 1_400.0, 1_500.0),
                    zOrder = 20,
                    version = "g1-v1",
                    family = "group"
                )
            )
        )

        assertEquals("terra-v1", manifest.mapVersion)
        assertEquals(
            setOf(MapTileLayer.FRAME, MapTileLayer.ROADS, MapTileLayer.STATIC_OBJECTS),
            manifest.layers.map { it.layer }.toSet()
        )
        assertEquals(
            MapLayerManifest(
                layer = MapTileLayer.STATIC_OBJECTS,
                source = "catalog:static-objects",
                renderer = "data-driven",
                version = "objects-v1",
                cachePolicy = MapTileCachePolicy.MEMORY
            ),
            manifest.layer(MapTileLayer.STATIC_OBJECTS)
        )
        assertEquals(setOf("P1", "G1"), manifest.slots.map { it.id }.toSet())
        assertEquals("piece", manifest.slot("P1").family)
        assertEquals(MapWorldBounds(1_000.0, 1_100.0, 1_400.0, 1_500.0), manifest.slot("G1").bounds)
    }
}
