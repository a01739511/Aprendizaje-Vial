package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StaticMapFrameRetainerTest {
    @Test
    fun panAndZoomWithinTheSameVisibleContentSet_reuseTheStaticFrame_andOnlyChangeTransform() {
        val frame = StaticMapFrame(
            map = RoadMap(
                columns = 2,
                rows = 1,
                pieces = listOf(
                    RoadPiece(
                        definition = RoadPieceDefinition(
                            id = "retained-straight",
                            kind = RoadPieceKind.STRAIGHT,
                            localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
                        ),
                        cell = MapCell(column = 0, row = 0)
                    )
                )
            ),
            quality = RoadMapFrameQuality.REGIONAL,
            viewport = RoadMapViewport(
                generation = 7L,
                visibleRegionIds = listOf(MapRegionId(column = 0, row = 0))
            )
        )
        val retainer = StaticMapFrameRetainer(frame)

        val initial = retainer.present(
            StaticMapTransform(scale = 1f, translationX = 0f, translationY = 0f)
        )
        val afterPanAndZoom = retainer.present(
            StaticMapTransform(scale = 2f, translationX = 24f, translationY = -12f)
        )

        assertSame(frame, initial.frame)
        assertSame(initial.frame, afterPanAndZoom.frame)
        assertEquals(frame.viewport, afterPanAndZoom.frame.viewport)
        assertNotEquals(initial.transform, afterPanAndZoom.transform)
        assertEquals(
            StaticMapTransform(scale = 2f, translationX = 24f, translationY = -12f),
            afterPanAndZoom.transform
        )
    }

    @Test
    fun changingTheSelectedRoute_keepsTheStaticFrame_andOnlyChangesTheDynamicOverlay() {
        val frame = StaticMapFrame(
            map = RoadMap(columns = 1, rows = 1, pieces = emptyList()),
            quality = RoadMapFrameQuality.REGIONAL,
            viewport = RoadMapViewport(
                generation = 9L,
                visibleRegionIds = listOf(MapRegionId(column = 0, row = 0))
            )
        )
        val retainer = StaticMapFrameRetainer(frame)
        val transform = StaticMapTransform(
            scale = 2f,
            translationX = 16f,
            translationY = -8f
        )

        val firstRoute = retainer.present(
            transform = transform,
            overlay = DynamicMapOverlay.SelectedRoute("route-a")
        )
        val secondRoute = retainer.present(
            transform = transform,
            overlay = DynamicMapOverlay.SelectedRoute("route-b")
        )

        assertSame(frame, firstRoute.frame)
        assertSame(firstRoute.frame, secondRoute.frame)
        assertEquals(firstRoute.transform, secondRoute.transform)
        assertNotEquals(firstRoute.overlay, secondRoute.overlay)
    }
}
