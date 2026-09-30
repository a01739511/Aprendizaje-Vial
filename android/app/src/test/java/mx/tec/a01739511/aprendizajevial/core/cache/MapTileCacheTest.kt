package mx.tec.a01739511.aprendizajevial.core.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class MapTileCacheTest {
    @Test
    fun reuses_ready_tiles_and_evicts_complete_lru_entries_without_exceeding_byte_budget() {
        val cache: MapTileCache<TestTile> = LruMapTileCache(
            maxBytes = 10,
            byteCost = TestTile::bytes
        )
        val firstKey = CacheKey.of("map-tile", "first")
        val secondKey = CacheKey.of("map-tile", "second")
        val thirdKey = CacheKey.of("map-tile", "third")
        val firstTile = TestTile("first", bytes = 4)

        cache.put(firstKey, firstTile)
        cache.put(secondKey, TestTile("second", bytes = 4))

        assertSame(firstTile, cache.get(firstKey))

        val write = cache.put(thirdKey, TestTile("third", bytes = 6))

        assertEquals(CacheEntry(secondKey, TestTile("second", bytes = 4)), write.evictedEntry)
        assertSame(firstTile, cache.get(firstKey))
        assertNull(cache.get(secondKey))
        assertEquals(TestTile("third", bytes = 6), cache.get(thirdKey))
        assertEquals(10L, cache.currentBytes)
        assertEquals(10L, cache.maxBytes)
    }

    private data class TestTile(
        val name: String,
        val bytes: Long
    )
}
