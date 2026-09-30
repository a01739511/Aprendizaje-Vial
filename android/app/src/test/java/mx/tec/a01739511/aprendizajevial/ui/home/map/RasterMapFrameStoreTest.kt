package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RasterMapFrameStoreTest {
    @Test
    fun retainsPreviousCompleteFrameUntilTheNextGenerationIsComplete() {
        val firstKey = RasterMapTileKey(level = 0, column = 0, row = 0)
        val secondKey = RasterMapTileKey(level = 0, column = 1, row = 0)
        val store = RasterMapFrameStore<String>()

        val first = store.publish(
            keys = listOf(firstKey),
            loadedTiles = mapOf(firstKey to "first")
        )
        val incomplete = store.publish(
            keys = listOf(firstKey, secondKey),
            loadedTiles = mapOf(firstKey to "new-first")
        )

        assertTrue(first.isComplete)
        assertSame(first.tiles, incomplete.tiles)
        assertEquals(listOf(firstKey), incomplete.keys)

        val complete = store.publish(
            keys = listOf(firstKey, secondKey),
            loadedTiles = mapOf(firstKey to "new-first", secondKey to "new-second")
        )

        assertTrue(complete.isComplete)
        assertEquals(listOf("new-first", "new-second"), complete.tiles.values.toList())
    }
}
