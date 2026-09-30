package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.Executor
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadMapContentAdapterTest {
    @Test
    fun request_returnsCachedMapImmediately_withoutPreparingItAgain() {
        val sourceCalls = AtomicInteger()
        val source = MapContentSource<String, RoadMap> {
            sourceCalls.incrementAndGet()
            RoadMapScenes.union01FourWay
        }
        val scheduler = newScheduler()
        val preparer = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("road-map-adapter-cache")
        )
        val cache = LruResourceCache<RoadMap>(capacity = 2)
        val cachedMap = RoadMapScenes.union01FourWay
        cache.put(CacheKey.of("map", "cached"), cachedMap)
        val adapter = DefaultRoadMapContentAdapter(preparer, cache)
        val observed = CopyOnWriteArrayList<ResourceState<RoadMap>>()

        try {
            assertEquals(ResourceState.Ready(cachedMap), adapter.request("cached"))
            assertEquals(ResourceState.Ready(cachedMap), adapter.state("cached"))
            val subscription = adapter.observe("cached") { observed += it }
            assertEquals(0, sourceCalls.get())
            assertTrue(preparer.state is ResourceState.Idle)
            assertEquals(listOf(ResourceState.Ready(cachedMap)), observed)
            subscription.close()
        } finally {
            adapter.close()
            scheduler.close()
        }
    }

    @Test
    fun request_withoutCache_delegatesPreparation_andCachesReadyContent() {
        val sourceStarted = CountDownLatch(1)
        val sourceRelease = CountDownLatch(1)
        val preparedMap = RoadMapScenes.union02TIntersection
        val source = MapContentSource<String, RoadMap> { key ->
            assertEquals("async", key)
            sourceStarted.countDown()
            assertTrue(sourceRelease.await(2, TimeUnit.SECONDS))
            preparedMap
        }
        val scheduler = newScheduler()
        val preparer = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("road-map-adapter-prepare")
        )
        val cache = LruResourceCache<RoadMap>(capacity = 2)
        val adapter = DefaultRoadMapContentAdapter(preparer, cache)
        val observed = CopyOnWriteArrayList<ResourceState<RoadMap>>()

        try {
            val subscription = adapter.observe("async") { observed += it }
            assertTrue(adapter.request("async") is ResourceState.Loading)
            assertTrue(sourceStarted.await(2, TimeUnit.SECONDS))

            sourceRelease.countDown()
            awaitState(adapter, "async") { it == ResourceState.Ready(preparedMap) }

            assertEquals(preparedMap, cache.get(CacheKey.of("map", "async")))
            assertTrue(observed.any { it is ResourceState.Loading })
            assertEquals(ResourceState.Ready(preparedMap), observed.last())
            subscription.close()
        } finally {
            sourceRelease.countDown()
            adapter.close()
            scheduler.close()
        }
    }

    @Test
    fun state_forAnotherKey_doesNotExposeThePreparerStateOfThePreviousKey() {
        val secondSourceStarted = CountDownLatch(1)
        val secondSourceRelease = CountDownLatch(1)
        val firstMap = RoadMapScenes.union01FourWay
        val secondMap = RoadMapScenes.union03Corner90
        val source = MapContentSource<String, RoadMap> { key ->
            if (key == "second") {
                secondSourceStarted.countDown()
                assertTrue(secondSourceRelease.await(2, TimeUnit.SECONDS))
                secondMap
            } else {
                firstMap
            }
        }
        val scheduler = newScheduler()
        val preparer = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("road-map-adapter-keyed-state")
        )
        val adapter = DefaultRoadMapContentAdapter(
            preparer = preparer,
            cache = LruResourceCache(capacity = 2)
        )

        try {
            adapter.request("first")
            awaitState(adapter, "first") { it == ResourceState.Ready(firstMap) }

            assertTrue(adapter.request("second") is ResourceState.Loading)
            assertTrue(secondSourceStarted.await(2, TimeUnit.SECONDS))
            assertEquals(ResourceState.Loading<RoadMap>(), adapter.state("second"))

            secondSourceRelease.countDown()
            awaitState(adapter, "second") { it == ResourceState.Ready(secondMap) }
        } finally {
            secondSourceRelease.countDown()
            adapter.close()
            scheduler.close()
        }
    }

    @Test
    fun failedPreparation_isExposedForTheRequestedKey_andIsNotCached() {
        val failure = IllegalStateException("map unavailable")
        val source = MapContentSource<String, RoadMap> { throw failure }
        val scheduler = newScheduler()
        val preparer = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("road-map-adapter-failure")
        )
        val cache = LruResourceCache<RoadMap>(capacity = 2)
        val adapter = DefaultRoadMapContentAdapter(preparer, cache)

        try {
            adapter.request("failed")
            awaitState(adapter, "failed") {
                it is ResourceState.Failed && it.error === failure
            }

            assertEquals(null, cache.get(CacheKey.of("map", "failed")))
        } finally {
            adapter.close()
            scheduler.close()
        }
    }

    private fun newScheduler(): AppTaskScheduler = DefaultAppTaskScheduler(
        dispatcher = PriorityTaskDispatcher(workerCount = 1),
        completionExecutor = Executor { it.run() }
    )

    private fun awaitState(
        adapter: RoadMapContentAdapter,
        mapKey: String,
        predicate: (ResourceState<RoadMap>) -> Boolean
    ) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        while (System.nanoTime() < deadline && !predicate(adapter.state(mapKey))) {
            Thread.sleep(10)
        }
        assertTrue("Timed out waiting for state: ${adapter.state(mapKey)}", predicate(adapter.state(mapKey)))
    }
}
