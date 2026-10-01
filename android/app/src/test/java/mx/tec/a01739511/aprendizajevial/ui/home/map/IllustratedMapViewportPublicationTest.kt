package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class IllustratedMapViewportPublicationTest {
    @Test
    fun failedVisibleTileKeepsLastCompleteViewportAndUsesOverviewFallback() {
        val previousViewport = snapshot(
            visibleKeys = listOf(tile(column = 0)),
            readyKeys = listOf(tile(column = 0))
        )
        val failedKey = tile(column = 2)
        val failedViewport = snapshot(
            visibleKeys = listOf(tile(column = 1), failedKey),
            readyKeys = listOf(tile(column = 1)),
            failedKeys = listOf(failedKey)
        )

        val publication = resolveIllustratedMapViewportPublication(
            previousCompleteSnapshot = previousViewport,
            candidate = failedViewport
        )

        assertFalse(failedViewport.isComplete)
        assertTrue(failedViewport.isSettled)
        assertSame(previousViewport, publication?.snapshot)
        assertTrue(publication?.usesOverviewFallback == true)
    }

    @Test
    fun completeVisibleViewportReplacesThePreviousSnapshotWithoutFallback() {
        val previousViewport = snapshot(
            visibleKeys = listOf(tile(column = 0)),
            readyKeys = listOf(tile(column = 0))
        )
        val completeViewport = snapshot(
            visibleKeys = listOf(tile(column = 1), tile(column = 2)),
            readyKeys = listOf(tile(column = 1), tile(column = 2))
        )

        val publication = resolveIllustratedMapViewportPublication(
            previousCompleteSnapshot = previousViewport,
            candidate = completeViewport
        )

        assertSame(completeViewport, publication?.snapshot)
        assertFalse(publication?.usesOverviewFallback == true)
    }

    @Test
    fun pendingVisibleViewportIsNotPublishedOrMarkedAsFallback() {
        val previousViewport = snapshot(
            visibleKeys = listOf(tile(column = 0)),
            readyKeys = listOf(tile(column = 0))
        )
        val pendingViewport = snapshot(
            visibleKeys = listOf(tile(column = 1), tile(column = 2)),
            readyKeys = listOf(tile(column = 1))
        )

        val publication = resolveIllustratedMapViewportPublication(
            previousCompleteSnapshot = previousViewport,
            candidate = pendingViewport
        )

        assertNull(publication)
    }

    private fun snapshot(
        visibleKeys: List<MapTileKey>,
        readyKeys: List<MapTileKey>,
        failedKeys: List<MapTileKey> = emptyList()
    ): IllustratedMapTileSnapshot<String> = IllustratedMapTileSnapshot(
        visibleKeys = visibleKeys,
        prefetchKeys = emptyList(),
        readyTiles = readyKeys.associateWith { key -> "tile-${key.column}" },
        failedKeys = failedKeys.toSet()
    )

    private fun tile(column: Int): MapTileKey = MapTileKey(
        mapVersion = "illustrated-v1",
        layer = MapTileLayer.STATIC_OBJECTS,
        lod = 0,
        column = column,
        row = 0,
        tilePixelSize = 512,
        paddingWorld = 64.0
    )
}
