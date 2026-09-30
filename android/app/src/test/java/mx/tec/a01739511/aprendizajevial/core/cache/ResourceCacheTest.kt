package mx.tec.a01739511.aprendizajevial.core.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ResourceCacheTest {
    @Test
    fun sameResourceIdentityProducesSameCacheKey() {
        val first = CacheKey.of("map", "individual", "overview")
        val second = CacheKey.of("map", "individual", "overview")
        val differentVariant = CacheKey.of("map", "individual", "detail")

        assertEquals(first, second)
        assertEquals("map:individual:overview", first.value)
        assertNotEquals(first, differentVariant)
    }

    @Test
    fun cacheStoresAndReplacesResourcesThroughItsPublicApi() {
        val cache: ResourceCache<String> = LruResourceCache(capacity = 2)
        val key = CacheKey.of("image", "home", "background")

        val firstWrite = cache.put(key, "v1")

        assertNull(firstWrite.previousValue)
        assertNull(firstWrite.evictedEntry)
        assertEquals("v1", cache.get(key))

        val replacement = cache.put(key, "v2")

        assertEquals("v1", replacement.previousValue)
        assertNull(replacement.evictedEntry)
        assertEquals("v2", cache.get(key))
        assertEquals(1, cache.size)
    }

    @Test
    fun cacheEvictsLeastRecentlyUsedEntryPredictably() {
        val cache: ResourceCache<String> = LruResourceCache(capacity = 2)
        val firstKey = CacheKey.of("data", "first")
        val secondKey = CacheKey.of("data", "second")
        val thirdKey = CacheKey.of("data", "third")

        cache.put(firstKey, "one")
        cache.put(secondKey, "two")
        assertEquals("one", cache.get(firstKey))

        val write = cache.put(thirdKey, "three")

        assertEquals(CacheEntry(secondKey, "two"), write.evictedEntry)
        assertEquals("one", cache.get(firstKey))
        assertNull(cache.get(secondKey))
        assertEquals("three", cache.get(thirdKey))
        assertEquals(2, cache.size)
    }

    @Test
    fun cacheKeepsConcurrentReadsInTheLruOrder() {
        val cache: ResourceCache<String> = LruResourceCache(capacity = 2)
        val frequentlyReadKey = CacheKey.of("concurrent", "frequently-read")
        val untouchedKey = CacheKey.of("concurrent", "untouched")
        val newKey = CacheKey.of("concurrent", "new")
        val workers = 8
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(workers)

        cache.put(frequentlyReadKey, "frequently-read")
        cache.put(untouchedKey, "untouched")
        val futures = (0 until workers).map {
            executor.submit {
                start.await()
                repeat(200) {
                    assertEquals("frequently-read", cache.get(frequentlyReadKey))
                }
            }
        }

        start.countDown()
        try {
            futures.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        val write = cache.put(newKey, "new")

        assertEquals(CacheEntry(untouchedKey, "untouched"), write.evictedEntry)
        assertEquals("frequently-read", cache.get(frequentlyReadKey))
        assertNull(cache.get(untouchedKey))
        assertEquals("new", cache.get(newKey))
    }

    @Test
    fun replacingOneEntryConcurrentlyDoesNotGrowTheCache() {
        val cache: ResourceCache<Int> = LruResourceCache(capacity = 2)
        val replacedKey = CacheKey.of("concurrent", "replaced")
        val stableKey = CacheKey.of("concurrent", "stable")
        val workers = 8
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(workers)

        cache.put(replacedKey, 0)
        cache.put(stableKey, 0)
        val futures = (0 until workers).map { worker ->
            executor.submit {
                start.await()
                repeat(200) { value ->
                    cache.put(replacedKey, worker * 200 + value + 1)
                }
            }
        }

        start.countDown()
        try {
            futures.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertEquals(2, cache.size)
        assertEquals(0, cache.get(stableKey))
        assertTrue(cache.get(replacedKey)!! > 0)
    }

    @Test
    fun cacheNeverExceedsCapacityWhenManyThreadsInsertDifferentEntries() {
        val cache: ResourceCache<Int> = LruResourceCache(capacity = 8)
        val workers = 8
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(workers)
        val futures = (0 until workers).map { worker ->
            executor.submit {
                start.await()
                repeat(200) { entry ->
                    cache.put(CacheKey.of("pressure", "$worker-$entry"), entry)
                    assertTrue(cache.size <= cache.capacity)
                }
            }
        }

        start.countDown()
        try {
            futures.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertTrue(cache.size <= cache.capacity)
    }

    @Test
    fun cacheExposesRemovalAndClearThroughItsPublicApi() {
        val cache: ResourceCache<String> = LruResourceCache(capacity = 2)
        val removableKey = CacheKey.of("sound", "bell")
        val remainingKey = CacheKey.of("sound", "horn")

        cache.put(removableKey, "bell.wav")
        cache.put(remainingKey, "horn.wav")

        assertEquals("bell.wav", cache.remove(removableKey))
        assertNull(cache.get(removableKey))
        assertEquals(1, cache.size)
        assertNull(cache.remove(removableKey))

        cache.clear()

        assertEquals(0, cache.size)
        assertNull(cache.get(remainingKey))
    }

    @Test
    fun cacheCanBeRefilledAfterRemoveAndClear() {
        val cache: ResourceCache<String> = LruResourceCache(capacity = 2)
        val firstKey = CacheKey.of("recovery", "first")
        val secondKey = CacheKey.of("recovery", "second")
        val thirdKey = CacheKey.of("recovery", "third")
        val fourthKey = CacheKey.of("recovery", "fourth")
        val fifthKey = CacheKey.of("recovery", "fifth")

        cache.put(firstKey, "one")
        cache.put(secondKey, "two")
        assertEquals("one", cache.remove(firstKey))

        cache.put(thirdKey, "three")
        assertEquals(2, cache.size)
        assertEquals("two", cache.get(secondKey))
        assertEquals("three", cache.get(thirdKey))

        cache.clear()

        cache.put(fourthKey, "four")
        cache.put(fifthKey, "five")
        val write = cache.put(firstKey, "one-again")

        assertEquals(CacheEntry(fourthKey, "four"), write.evictedEntry)
        assertEquals(2, cache.size)
        assertNull(cache.get(fourthKey))
        assertEquals("five", cache.get(fifthKey))
        assertEquals("one-again", cache.get(firstKey))
    }

    @Test(expected = IllegalArgumentException::class)
    fun cacheRequiresPositiveCapacity() {
        LruResourceCache<String>(capacity = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cacheKeyRejectsSeparatorInsideAComponent() {
        CacheKey.of("map", "individual:overview")
    }
}
