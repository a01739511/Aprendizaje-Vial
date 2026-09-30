package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CopyOnWriteArrayList
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.cache.LruMapTileCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldMapTileProviderTest {
    @Test
    fun lodSelectionUsesHysteresisAroundStableResolutionThresholds() {
        val selector = StableMapLodSelector(
            minimumLod = -2,
            maximumLod = 2,
            hysteresis = 0.1
        )

        assertEquals(0, selector.select(contentScale = 1.05, previousLod = 0))
        assertEquals(1, selector.select(contentScale = 1.11, previousLod = 0))
        assertEquals(1, selector.select(contentScale = 0.95, previousLod = 1))
        assertEquals(0, selector.select(contentScale = 0.89, previousLod = 1))
    }

    @Test
    fun prebuiltProviderLoadsProducedTilesThroughAResourceSource() {
        val key = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            lod = 0,
            column = 1,
            row = 2,
            tilePixelSize = 1_024,
            paddingWorld = 64.0,
            resourceHash = "c".repeat(64)
        )
        val loadedKeys = mutableListOf<MapTileKey>()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = PrebuiltWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            source = PrebuiltWorldMapTileSource { requestedKey ->
                loadedKeys += requestedKey
                "prebuilt:${requestedKey.layer.manifestId}:${requestedKey.lod}"
            }
        )

        try {
            provider.request(key)
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }

            assertEquals(
                ResourceState.Ready("prebuilt:frame:0"),
                provider.state(key)
            )
            provider.request(key)
            assertEquals(listOf(key), loadedKeys)
        } finally {
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun packagedBundleSourceResolvesOneTileWithoutRequestingAWholeMapImage() {
        val key = MapTileKey(
            mapVersion = "individual-terra-v1",
            layer = MapTileLayer.FRAME,
            lod = 0,
            column = 1,
            row = 2,
            tilePixelSize = 256,
            paddingWorld = 64.0
        )
        val bundleRoot = "individual-map/tiles/frame/frame"
        val tilePath = PrebuiltWorldMapTileAssetPath.forKey(bundleRoot, key)
        val requestedPaths = mutableListOf<String>()
        val packagedTiles = mapOf(tilePath to "packaged-frame-tile")
        val source = PackagedWorldMapTileSource<String>(bundleRoot) { path ->
            requestedPaths += path
            packagedTiles[path]
        }
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = PrebuiltWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            source = source
        )

        try {
            provider.request(key)
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }

            assertEquals(ResourceState.Ready("packaged-frame-tile"), provider.state(key))
            assertEquals(listOf(tilePath), requestedPaths)
            assertTrue(tilePath.contains("/lod-0/"))
            assertTrue(tilePath.endsWith("tile-c0001-r0002.png"))
            assertTrue(requestedPaths.none { it.endsWith("full.png") })
        } finally {
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun missingPackagedTileUsesOnlyThePerTileFallbackSource() {
        val key = MapTileKey(
            mapVersion = "individual-terra-v1",
            layer = MapTileLayer.FRAME,
            lod = 2,
            column = 3,
            row = 4,
            tilePixelSize = 256,
            paddingWorld = 128.0
        )
        val primary = PackagedWorldMapTileSource<String>(OfflineMapTileBundleRoots.FRAME) { null }
        val fallback = PrebuiltWorldMapTileSource<String> { "svg-fallback:${it.lod}:${it.column}:${it.row}" }
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = PrebuiltWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            source = FallbackPrebuiltWorldMapTileSource(primary, fallback)
        )

        try {
            provider.request(key)
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }

            assertEquals(
                ResourceState.Ready("svg-fallback:2:3:4"),
                provider.state(key)
            )
        } finally {
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun repeatedRequestForTheSameTileIsDeduplicatedAndCached() {
        val key = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0,
            column = 1,
            row = 2,
            tilePixelSize = 1_024,
            paddingWorld = 64.0
        )
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val materializations = AtomicInteger()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = DefaultWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            materialize = {
                materializations.incrementAndGet()
                started.countDown()
                assertTrue(release.await(2, TimeUnit.SECONDS))
                "tile:${it.column}:${it.row}"
            }
        )

        try {
            assertTrue(provider.request(key) is ResourceState.Loading)
            assertTrue(started.await(2, TimeUnit.SECONDS))
            assertTrue(provider.request(key) is ResourceState.Loading)
            assertEquals(1, materializations.get())

            release.countDown()
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("tile:1:2"), provider.state(key))
            assertEquals(1, materializations.get())
        } finally {
            release.countDown()
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun invalidatingAMapVersionDropsItsCachedTiles() {
        val key = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0,
            column = 1,
            row = 2,
            tilePixelSize = 1_024,
            paddingWorld = 64.0
        )
        val materializations = AtomicInteger()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = DefaultWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            materialize = { "tile-${materializations.incrementAndGet()}" }
        )

        try {
            provider.request(key)
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("tile-1"), provider.state(key))
            assertEquals(1, provider.invalidate("terra-v1"))
            assertEquals(ResourceState.Idle, provider.state(key))

            provider.request(key)
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("tile-2"), provider.state(key))
        } finally {
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun invalidatingAProducedTileHashDropsOnlyTheMatchingCachedTile() {
        val oldHash = "a".repeat(64)
        val newHash = "b".repeat(64)
        val oldKey = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0,
            column = 1,
            row = 2,
            tilePixelSize = 1_024,
            paddingWorld = 64.0,
            resourceHash = oldHash
        )
        val newKey = oldKey.copy(resourceHash = newHash)
        val materializations = AtomicInteger()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = DefaultWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            materialize = { "tile-${materializations.incrementAndGet()}" }
        )

        try {
            provider.request(oldKey)
            repeat(100) {
                if (provider.state(oldKey) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("tile-1"), provider.state(oldKey))
            provider.request(newKey)
            repeat(100) {
                if (provider.state(newKey) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("tile-2"), provider.state(newKey))
            assertEquals(2, materializations.get())

            assertEquals(1, provider.invalidateResource("terra-v1", oldHash))
            assertEquals(ResourceState.Idle, provider.state(oldKey))
            provider.request(newKey)
            repeat(100) {
                if (provider.state(newKey) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("tile-2"), provider.state(newKey))
            assertEquals(2, materializations.get())
        } finally {
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun invalidatingAnInFlightTileRejectsItsLateResult() {
        val key = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0,
            column = 1,
            row = 2,
            tilePixelSize = 1_024,
            paddingWorld = 64.0
        )
        val firstStarted = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val releaseSecond = CountDownLatch(1)
        val materializations = AtomicInteger()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = DefaultWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            materialize = {
                when (materializations.incrementAndGet()) {
                    1 -> {
                        firstStarted.countDown()
                        awaitIgnoringInterrupt(releaseFirst)
                        "old"
                    }
                    else -> {
                        secondStarted.countDown()
                        awaitIgnoringInterrupt(releaseSecond)
                        "new"
                    }
                }
            }
        )

        try {
            provider.request(key)
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS))
            assertEquals(1, provider.invalidate("terra-v1"))
            provider.request(key)
            releaseFirst.countDown()
            assertTrue(secondStarted.await(2, TimeUnit.SECONDS))
            Thread.sleep(100)
            assertTrue(provider.state(key) is ResourceState.Loading)

            releaseSecond.countDown()
            repeat(100) {
                if (provider.state(key) is ResourceState.Ready) return@repeat
                Thread.sleep(10)
            }
            assertEquals(ResourceState.Ready("new"), provider.state(key))
        } finally {
            releaseFirst.countDown()
            releaseSecond.countDown()
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun cancellingAPendingTilePreventsPublication() {
        val key = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.FRAME,
            lod = 1,
            column = 0,
            row = 0,
            tilePixelSize = 1_024,
            paddingWorld = 64.0
        )
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        val provider = DefaultWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 64) { it.length.toLong() }
            ),
            materialize = {
                started.countDown()
                assertTrue(release.await(2, TimeUnit.SECONDS))
                "frame"
            }
        )

        try {
            provider.request(key)
            assertTrue(started.await(2, TimeUnit.SECONDS))
            assertTrue(provider.cancel(key))

            release.countDown()
            Thread.sleep(100)
            assertEquals(ResourceState.Idle, provider.state(key))
        } finally {
            release.countDown()
            provider.close()
            scheduler.close()
        }
    }

    @Test
    fun visibleTileIsDispatchedBeforeQueuedPrefetchTile() {
        val blockerStarted = CountDownLatch(1)
        val blockerRelease = CountDownLatch(1)
        val prefetchStarted = CountDownLatch(1)
        val visibleStarted = CountDownLatch(1)
        val order = CopyOnWriteArrayList<String>()
        val scheduler = DefaultAppTaskScheduler(
            dispatcher = PriorityTaskDispatcher(workerCount = 1),
            completionExecutor = Executor { it.run() }
        )
        scheduler.submit(
            key = TaskKey("world-map-tile-priority-blocker"),
            priority = TaskPriority.MAINTENANCE
        ) {
            blockerStarted.countDown()
            assertTrue(blockerRelease.await(2, TimeUnit.SECONDS))
        }
        val provider = DefaultWorldMapTileProvider(
            scheduler = scheduler,
            store = MapTileCacheWorldMapTileStore(
                LruMapTileCache(maxBytes = 128) { it.length.toLong() }
            ),
            materialize = {
                order += it.layer.manifestId
                if (it.layer == MapTileLayer.ROADS) prefetchStarted.countDown()
                if (it.layer == MapTileLayer.FRAME) visibleStarted.countDown()
                it.layer.manifestId
            }
        )
        val prefetchKey = MapTileKey(
            mapVersion = "terra-v1",
            layer = MapTileLayer.ROADS,
            lod = 0,
            column = 0,
            row = 0,
            tilePixelSize = 1_024,
            paddingWorld = 64.0
        )
        val visibleKey = prefetchKey.copy(layer = MapTileLayer.FRAME)

        try {
            assertTrue(blockerStarted.await(2, TimeUnit.SECONDS))
            provider.request(prefetchKey, TaskPriority.PREFETCH)
            provider.request(visibleKey, TaskPriority.VISIBLE)
            blockerRelease.countDown()

            assertTrue(visibleStarted.await(2, TimeUnit.SECONDS))
            assertTrue(prefetchStarted.await(2, TimeUnit.SECONDS))
            assertEquals(listOf("frame", "roads"), order)
        } finally {
            blockerRelease.countDown()
            provider.close()
            scheduler.close()
        }
    }

    private fun awaitIgnoringInterrupt(latch: CountDownLatch) {
        while (true) {
            try {
                latch.await()
                return
            } catch (_: InterruptedException) {
                Thread.interrupted()
            }
        }
    }
}
