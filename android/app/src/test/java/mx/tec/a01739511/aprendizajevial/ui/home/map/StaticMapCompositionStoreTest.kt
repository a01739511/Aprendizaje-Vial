package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class StaticMapCompositionStoreTest {
    @Test
    fun anIncompleteNextGenerationKeepsTheLastCompleteCompositionVisible() {
        val initial = StaticMapCompositionSnapshot<String, String, String>(
            stage = StaticMapCompositionStage.FINAL,
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = WorldMapLayerTransform(1.0, 1.0, MapPoint(0.0, 0.0)),
            frame = "frame-0",
            roads = "roads-0",
            objects = "objects-0",
            generation = 4L
        )
        val store = StaticMapCompositionStore(initial)
        val next = store.begin(
            viewport = MapWorldBounds(4.0, 0.0, 8.0, 4.0),
            transform = initial.transform
        )

        store.publishFrame(next, "frame-1")
        store.publishRoads(next, "roads-1")

        assertSame(initial, store.current())

        store.publishObjects(next, "objects-1")
        store.publishFinal(next)
        assertEquals("frame-1", store.current().frame)
        assertEquals("roads-1", store.current().roads)
        assertEquals("objects-1", store.current().objects)
    }

    @Test
    fun progressiveLayersAdvanceWithoutPublishingPartialFinalComposition() {
        val initial = StaticMapCompositionSnapshot<String, String, String>(
            stage = StaticMapCompositionStage.BASE,
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = WorldMapLayerTransform(1.0, 1.0, MapPoint(0.0, 0.0)),
            frame = "fallback"
        )
        val store = StaticMapCompositionStore(initial)
        val generation = store.begin(
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = initial.transform
        )

        store.publishFrame(generation, "frame")
        assertEquals(StaticMapCompositionStage.FRAME, store.current().stage)
        assertNull(store.current().roads)
        assertNull(store.current().objects)

        store.publishRoads(generation, "roads")
        assertEquals(StaticMapCompositionStage.ROADS, store.current().stage)
        assertEquals("roads", store.current().roads)
        assertNull(store.current().objects)

        store.publishObjects(generation, "objects")
        assertEquals(StaticMapCompositionStage.OBJECTS, store.current().stage)
        assertEquals("objects", store.current().objects)

        store.publishFinal(generation)
        assertEquals(StaticMapCompositionStage.FINAL, store.current().stage)
        assertEquals("frame", store.current().frame)
        assertEquals("roads", store.current().roads)
        assertEquals("objects", store.current().objects)
    }

    @Test
    fun outOfOrderAndStaleLayersCannotReplaceTheCurrentGeneration() {
        val initial = StaticMapCompositionSnapshot<String, String, String>(
            stage = StaticMapCompositionStage.BASE,
            viewport = MapWorldBounds(0.0, 0.0, 4.0, 4.0),
            transform = WorldMapLayerTransform(1.0, 1.0, MapPoint(0.0, 0.0)),
            frame = "fallback"
        )
        val store = StaticMapCompositionStore(initial)
        val first = store.begin(initial.viewport, initial.transform)
        val second = store.begin(MapWorldBounds(4.0, 0.0, 8.0, 4.0), initial.transform)

        store.publishRoads(first, "stale-roads")
        store.publishObjects(second, "objects-2")
        assertSame(initial, store.current())

        store.publishFrame(second, "frame-2")
        store.publishRoads(second, "roads-2")
        assertEquals(StaticMapCompositionStage.OBJECTS, store.current().stage)
        assertEquals("frame-2", store.current().frame)
        assertEquals("roads-2", store.current().roads)
        assertEquals("objects-2", store.current().objects)

        store.publishFinal(first)
        assertEquals(2L, store.current().generation)
        assertEquals("roads-2", store.current().roads)
    }
}
