package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.Executor
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.cache.LruMapTileCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StaticObjectsTileContractTest {
    @Test
    fun emptyStaticObjectsTileIsTransparentAndContainsNoArtwork() {
        val key = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.STATIC_OBJECTS,
            lod = 0,
            column = 0,
            row = 0,
            tilePixelSize = 1_024,
            paddingWorld = 1_024.0
        )

        val tile = StaticObjectsTile.empty(key)

        assertTrue(tile.isTransparent)
        assertTrue(tile.slots.isEmpty())
    }

    @Test
    fun versionedCatalogPlacesPilotSlotByExactWorldBoundsAndAllowsMissingEntries() {
        val grid = WorldTileGrid(
            worldWidth = 8.0,
            worldHeight = 4.0,
            baseTileWorldSize = 4.0,
            tilePixelSize = 8,
            paddingWorld = 1.0,
            minimumLod = 0,
            maximumLod = 0
        )
        val pilot = MapResourceSlot(
            id = "P1",
            bounds = MapWorldBounds(5.0, 1.0, 6.0, 2.0),
            zOrder = 10,
            version = "p1-v1",
            family = "piece",
            artworkKey = "fixture:p1"
        )
        val catalog = StaticObjectsSlotCatalog(
            mapVersion = "terra-v1",
            slots = listOf(pilot)
        )
        val key = MapTileKey("terra-v1", MapTileLayer.STATIC_OBJECTS, 0, 1, 0, 8, 1.0)

        val tile = StaticObjectsSlotLayout(catalog, grid).tileFor(key)

        assertEquals(listOf(pilot), tile.slots)
        assertEquals(MapWorldBounds(5.0, 1.0, 6.0, 2.0), tile.slots.single().bounds)
        assertNull(catalog.find("G1"))
    }

    @Test
    fun metadataOnlySlotRemainsInTheCatalogButItsTileIsTransparentUntilArtworkExists() {
        val grid = WorldTileGrid(
            worldWidth = 8.0,
            worldHeight = 4.0,
            baseTileWorldSize = 4.0,
            tilePixelSize = 8,
            paddingWorld = 1.0,
            minimumLod = 0,
            maximumLod = 0
        )
        val plannedSchool = MapResourceSlot(
            id = "G1",
            bounds = MapWorldBounds(1.0, 1.0, 2.0, 2.0),
            zOrder = 20,
            version = "school-v1",
            family = "building",
            artworkKey = null
        )
        val catalog = StaticObjectsSlotCatalog(
            mapVersion = "terra-v1",
            slots = listOf(plannedSchool)
        )
        val key = MapTileKey("terra-v1", MapTileLayer.STATIC_OBJECTS, 0, 0, 0, 8, 1.0)

        val tile = StaticObjectsSlotLayout(catalog, grid).tileFor(key)

        assertEquals(plannedSchool, catalog.find("G1"))
        assertTrue(tile.isTransparent)
        assertTrue(tile.slots.isEmpty())
    }

    @Test
    fun individualMapPublishesItsEmptyStaticObjectCatalogFromTheVersionedManifest() {
        val manifest = IndividualMapConfiguration.mapManifest
        val catalog = IndividualMapConfiguration.staticObjectsCatalog

        assertEquals(manifest.mapVersion, catalog.mapVersion)
        assertEquals(manifest.slots, catalog.slots)
    }

    @Test
    fun emptyStaticObjectsCatalogFeedsTheGenericProviderAsATransparentTile() {
        val grid = WorldTileGrid(
            worldWidth = 8.0,
            worldHeight = 4.0,
            baseTileWorldSize = 4.0,
            tilePixelSize = 8,
            paddingWorld = 1.0,
            minimumLod = 0,
            maximumLod = 0
        )
        val key = MapTileKey("terra-v1", MapTileLayer.STATIC_OBJECTS, 0, 0, 0, 8, 1.0)
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = StaticObjectsTileProvider(
            scheduler = scheduler,
            cache = LruMapTileCache(maxBytes = 1) { 1L },
            catalog = StaticObjectsSlotCatalog("terra-v1", emptyList()),
            grid = grid
        )

        try {
            provider.request(key)
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            val ready = provider.state(key)
            assertTrue(ready is ResourceState.Ready)
            assertTrue(requireNotNull(ready.content).isTransparent)
        } finally {
            provider.close()
            scheduler.close()
        }
    }
}
