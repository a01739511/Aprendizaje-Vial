package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.cache.LruMapTileCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticObjectsTileRuntimeTest {
    @Test
    fun failedVisibleTileSettlesWithoutBeingPublishedAsReady() {
        val provider = RecordingTileProvider()
        val runtime = StaticObjectsTileRuntime(
            provider = provider,
            grid = fixtureGrid(),
            mapVersion = "individual-terra-v1",
            variant = fixtureVariant()
        )

        try {
            val first = runtime.update(
                viewport = MapWorldBounds(900.0, 900.0, 1_124.0, 1_124.0),
                contentScale = 0.25
            )
            val failedKey = first.visibleKeys.first()
            provider.failedKeys += failedKey
            val settled = runtime.update(
                viewport = MapWorldBounds(900.0, 900.0, 1_124.0, 1_124.0),
                contentScale = 0.25
            )

            assertFalse(settled.isComplete)
            assertTrue(settled.isSettled)
            assertTrue(failedKey in settled.failedKeys)
            assertTrue(failedKey !in settled.readyTiles)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun newerViewportRetainsRequestsThatAreNoLongerVisibleOrPrefetched() {
        val provider = RecordingTileProvider()
        val runtime = StaticObjectsTileRuntime(
            provider = provider,
            grid = fixtureGrid(),
            mapVersion = "individual-terra-v1",
            variant = fixtureVariant()
        )

        try {
            val first = runtime.update(
                viewport = MapWorldBounds(900.0, 900.0, 1_124.0, 1_124.0),
                contentScale = 0.25
            )
            val second = runtime.update(
                viewport = MapWorldBounds(2_900.0, 2_900.0, 3_124.0, 3_124.0),
                contentScale = 0.25
            )

            assertTrue(provider.cancelledKeys.isEmpty())
            assertTrue(provider.requests.map { it.key }.containsAll(first.visibleKeys))
            assertTrue(provider.requests.map { it.key }.containsAll(second.visibleKeys))
            assertTrue(provider.cancelledKeys.none { it in second.visibleKeys })
            assertTrue(provider.cancelledKeys.none { it in second.prefetchKeys })
        } finally {
            runtime.close()
        }
    }

    @Test
    fun staticObjectBundlePathTargetsOneVersionedRasterTile() {
        val key = MapTileKey(
            mapVersion = "individual-terra-v1",
            layer = MapTileLayer.STATIC_OBJECTS,
            lod = 1,
            column = 7,
            row = 17,
            tilePixelSize = 256,
            paddingWorld = 64.0
        )

        val path = PrebuiltWorldMapTileAssetPath.forKey(
            bundleRoot = OfflineMapTileBundleRoots.STATIC_OBJECTS,
            key = key
        )

        assertEquals(
            "individual-map/tiles/static_objects/static_objects/lod-1/" +
                "tile-c0007-r0017.png",
            path
        )
    }

    @Test
    fun rasterProviderUsesTheSharedCacheForOneStaticObjectTile() {
        val key = MapTileKey(
            mapVersion = "individual-terra-v1",
            layer = MapTileLayer.STATIC_OBJECTS,
            lod = 1,
            column = 7,
            row = 17,
            tilePixelSize = 256,
            paddingWorld = 64.0
        )
        val materializations = AtomicInteger()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = StaticObjectsRasterTileProvider(
            scheduler = scheduler,
            cache = LruMapTileCache(maxBytes = 64) { it.length.toLong() },
            source = PrebuiltWorldMapTileSource {
                "static-${materializations.incrementAndGet()}"
            }
        )

        try {
            provider.request(key)
            awaitReady(provider, key)
            assertEquals(ResourceState.Ready("static-1"), provider.state(key))

            provider.request(key)
            assertEquals(ResourceState.Ready("static-1"), provider.state(key))
            assertEquals(1, materializations.get())
        } finally {
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun runtimeRequestsOnlyVisibleStaticTilesAndBoundedPrefetchTiles() {
        val provider = RecordingTileProvider()
        val runtime = StaticObjectsTileRuntime(
            provider = provider,
            grid = fixtureGrid(),
            mapVersion = "individual-terra-v1",
            variant = fixtureVariant()
        )

        try {
            val snapshot = runtime.update(
                viewport = MapWorldBounds(900.0, 900.0, 1_124.0, 1_124.0),
                contentScale = 0.25
            )

            assertEquals(4, snapshot.visibleKeys.size)
            assertEquals(2, snapshot.prefetchKeys.size)
            assertEquals(snapshot.visibleKeys.toSet(), provider.visibleRequests.toSet())
            assertEquals(snapshot.prefetchKeys.toSet(), provider.prefetchRequests.toSet())
            assertTrue(snapshot.visibleKeys.all { it.layer == MapTileLayer.STATIC_OBJECTS })
            assertTrue(snapshot.prefetchKeys.none { it in snapshot.visibleKeys })
            assertTrue(snapshot.isComplete)
            assertTrue(provider.requests.all { it.key.layer == MapTileLayer.STATIC_OBJECTS })
        } finally {
            runtime.close()
        }
    }

    @Test
    fun residencyIndexContainsEightOneCellLotsAcrossShippedLods() {
        val keys = StaticObjectsTileResidency.keys(
            grid = IndividualMapConfiguration.offlineTileGrid,
            mapVersion = IndividualMapConfiguration.mapManifest.mapVersion
        )

        assertEquals(8, StaticObjectsTileResidency.pilotLotBounds.size)
        assertTrue(StaticObjectsTileResidency.pilotLotBounds.all {
            it.right - it.left == 1_024.0 && it.bottom - it.top == 1_024.0
        })
        assertTrue(keys.isNotEmpty())
        assertTrue(keys.all { it.layer == MapTileLayer.STATIC_OBJECTS })
        assertTrue(keys.map(MapTileKey::lod).toSet().containsAll((-4..1).toList()))
    }

    @Test
    fun pinnedStoreDoesNotEvictPinnedArtwork() {
        val key = MapTileKey("individual-terra-v1", MapTileLayer.STATIC_OBJECTS, 1, 0, 0, 256, 64.0)
        val other = key.copy(column = 1)
        val store = PinnedStaticObjectsTileStore<String>(
            maxBytes = 10,
            byteCost = { it.length.toLong() },
            pinnedKeys = listOf(key)
        )

        store.put(key, "pinned")
        store.put(other, "other")

        assertEquals("pinned", store.get(key))
        assertTrue(store.get(other) == null)
        assertTrue(store.isPinned(key))
        assertTrue(store.currentByteCount() <= 10)
    }

    @Test
    fun fullViewportNeverDropsRowMajorTileTailWhenBudgetIsExceeded() {
        val grid = WorldTileGrid(
            worldWidth = 19_456.0,
            worldHeight = 12_288.0,
            baseTileWorldSize = 1_024.0,
            tilePixelSize = 256,
            paddingWorld = 64.0,
            minimumLod = -4,
            maximumLod = 1
        )
        val viewport = MapWorldBounds(0.0, 0.0, grid.worldWidth, grid.worldHeight)
        val variants = listOf(
            fixtureVariant(id = "mobile-low", maxVisibleTiles = 12, maximumLodReduction = 2),
            fixtureVariant(id = "mobile-medium", maxVisibleTiles = 20, maximumLodReduction = 1),
            fixtureVariant(id = "mobile-high", maxVisibleTiles = 32, maximumLodReduction = 0),
            fixtureVariant(id = "tablet-medium", maxVisibleTiles = 28, maximumLodReduction = 1)
        )

        variants.forEach { variant ->
            val provider = RecordingTileProvider()
            val runtime = StaticObjectsTileRuntime(
                provider = provider,
                grid = grid,
                mapVersion = "individual-terra-v1",
                variant = variant
            )
            try {
                val snapshot = runtime.update(viewport, contentScale = 0.1)
                val lod = requireNotNull(snapshot.lod)
                val complete = WorldMapTileSelection.select(
                    viewport = viewport,
                    grid = grid,
                    mapVersion = "individual-terra-v1",
                    layer = MapTileLayer.STATIC_OBJECTS,
                    lod = lod
                )
                assertEquals("variant=${variant.id}", complete.toSet(), snapshot.visibleKeys.toSet())
                assertTrue(snapshot.visibleKeys.size <= variant.maxVisibleTiles || lod == grid.minimumLod)
                assertEquals(
                    "variant=${variant.id}",
                    snapshot.visibleKeys.toSet(),
                    provider.visibleRequests.toSet()
                )
            } finally {
                runtime.close()
            }
        }
    }

    private fun fixtureGrid() = WorldTileGrid(
        worldWidth = 4_096.0,
        worldHeight = 4_096.0,
        baseTileWorldSize = 1_024.0,
        tilePixelSize = 256,
        paddingWorld = 64.0,
        minimumLod = -1,
        maximumLod = 1
    )

    private fun fixtureVariant(
        id: String = "fixture",
        maxVisibleTiles: Int = 12,
        maximumLodReduction: Int = 0
    ) = MapTileVariant(
        id = id,
        formFactor = MapTileFormFactor.MOBILE,
        tier = MapTileDeviceTier.LOW,
        tilePixelSize = 256,
        targetDensityDpi = 160,
        cacheByteBudget = 1_024L,
        maxInstalledBundleBytes = 1_024L,
        maxVisibleTiles = maxVisibleTiles,
        maxInFlightLoads = 1,
        maxPrefetchTiles = 2,
        maximumLodReduction = maximumLodReduction,
        fallbackQuality = MapTileFallbackQuality.LOW
    )

    private fun awaitReady(
        provider: WorldMapTileProvider<String>,
        key: MapTileKey
    ) {
        repeat(100) {
            if (provider.state(key) is ResourceState.Ready) return
            Thread.sleep(10)
        }
    }

    private class RecordingTileProvider : WorldMapTileProvider<String> {
        val requests = CopyOnWriteArrayList<Request>()
        val cancelledKeys = CopyOnWriteArrayList<MapTileKey>()
        val failedKeys = CopyOnWriteArrayList<MapTileKey>()
        val visibleRequests: List<MapTileKey>
            get() = requests.filter { it.priority == TaskPriority.VISIBLE }.map { it.key }
        val prefetchRequests: List<MapTileKey>
            get() = requests.filter { it.priority == TaskPriority.PREFETCH }.map { it.key }

        override fun request(
            key: MapTileKey,
            priority: TaskPriority
        ): ResourceState<String> {
            requests += Request(key, priority)
            return ResourceState.Ready(key.toString())
        }

        override fun state(key: MapTileKey): ResourceState<String> =
            if (key in failedKeys) {
                ResourceState.Failed(IllegalStateException("fixture failure"))
            } else {
                ResourceState.Ready(key.toString())
            }

        override fun cancel(key: MapTileKey): Boolean {
            cancelledKeys += key
            return true
        }

        override fun invalidate(mapVersion: String): Int = 0

        override fun close() = Unit

        data class Request(val key: MapTileKey, val priority: TaskPriority)
    }
}
