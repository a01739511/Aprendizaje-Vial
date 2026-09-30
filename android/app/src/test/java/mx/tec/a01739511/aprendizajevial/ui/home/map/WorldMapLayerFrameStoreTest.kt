package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class WorldMapLayerFrameStoreTest {
    @Test
    fun frameAndRoadsPublishWithOneTransformAndRetainThePreviousCompleteSnapshot() {
        val initial = WorldMapLayerSnapshot(
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = WorldMapLayerTransform(
                fitScale = 0.5,
                scale = 2.0,
                translation = MapPoint(3.0, 4.0)
            ),
            frame = "frame-0",
            roads = "roads-0"
        )
        val store = WorldMapLayerFrameStore(initial)
        val nextViewport = MapWorldBounds(4.0, 0.0, 8.0, 4.0)
        val nextTransform = WorldMapLayerTransform(
            fitScale = 0.5,
            scale = 3.0,
            translation = MapPoint(-2.0, 1.0)
        )
        val generation = store.begin(nextViewport, nextTransform)

        store.publishFrame(generation, "frame-1")
        val pending = store.current()
        assertSame(initial, pending)

        store.publishRoads(generation, "roads-1")
        val published = store.current()

        assertEquals(nextViewport, published.viewport)
        assertEquals(nextTransform, published.transform)
        assertEquals("frame-1", published.frame)
        assertEquals("roads-1", published.roads)
    }

    @Test
    fun aLateLayerFromAnOlderGenerationCannotReplaceTheCurrentSnapshot() {
        val initial = WorldMapLayerSnapshot(
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = WorldMapLayerTransform(1.0, 1.0, MapPoint(0.0, 0.0)),
            frame = "frame-0",
            roads = "roads-0"
        )
        val store = WorldMapLayerFrameStore(initial)
        val first = store.begin(
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = initial.transform
        )
        val second = store.begin(
            viewport = MapWorldBounds(4.0, 0.0, 8.0, 4.0),
            transform = initial.transform
        )

        store.publishFrame(second, "frame-2")
        store.publishRoads(second, "roads-2")
        store.publishFrame(first, "late-frame-1")
        store.publishRoads(first, "late-roads-1")

        assertEquals("frame-2", store.current().frame)
        assertEquals("roads-2", store.current().roads)
        assertEquals(second, store.current().generation)
    }
}
