package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewportTest {
    @Test
    fun panMovesEveryScreenPointByExactlyTheFingerDelta() {
        val viewport = MapViewport(
            scale = 4.0,
            translation = MapPoint(x = 120.0, y = -80.0)
        )
        val worldPoint = MapPoint(x = 220.0, y = 140.0)
        val fingerDelta = MapPoint(x = -96.0, y = 42.0)

        val beforeScreen = viewport.screenPointFor(worldPoint)
        val afterScreen = viewport.pannedBy(fingerDelta).screenPointFor(worldPoint)

        assertEquals(fingerDelta.x, afterScreen.x - beforeScreen.x, 0.000000001)
        assertEquals(fingerDelta.y, afterScreen.y - beforeScreen.y, 0.000000001)
    }

    @Test
    fun zoomAroundKeepsTheWorldFocusUnderTheSameScreenPoint() {
        val viewport = MapViewport(
            scale = 1.5,
            translation = MapPoint(x = 90.0, y = -40.0)
        )
        val worldFocus = MapPoint(x = 210.0, y = 130.0)
        val screenFocus = viewport.screenPointFor(worldFocus)

        val zoomedViewport = viewport.zoomAround(
            worldFocus = worldFocus,
            screenFocus = screenFocus,
            zoomFactor = 2.0
        )

        val zoomedScreenFocus = zoomedViewport.screenPointFor(worldFocus)
        assertEquals(screenFocus.x, zoomedScreenFocus.x, 0.000000001)
        assertEquals(screenFocus.y, zoomedScreenFocus.y, 0.000000001)
    }

    @Test
    fun constrainedViewportKeepsThePlayableMapCoveringTheScreenAfterExtremePanAndZoom() {
        val limits = MapViewportLimits(
            viewportSize = MapPoint(x = 1_000.0, y = 600.0),
            mapSize = MapPoint(x = 1_600.0, y = 1_000.0),
            minimumScale = 1.0,
            maximumScale = 12.0
        )

        val constrained = MapViewport(
            scale = 24.0,
            translation = MapPoint(x = 5_000.0, y = -5_000.0)
        ).constrainedBy(limits)

        val mapLeft = (limits.viewportSize.x - limits.mapSize.x) / 2.0
        val mapTop = (limits.viewportSize.y - limits.mapSize.y) / 2.0
        val mapRight = mapLeft + limits.mapSize.x
        val mapBottom = mapTop + limits.mapSize.y
        val screenCenter = MapPoint(
            x = limits.viewportSize.x / 2.0,
            y = limits.viewportSize.y / 2.0
        )
        val transformedLeft = screenCenter.x + constrained.translation.x +
            (mapLeft - screenCenter.x) * constrained.scale
        val transformedTop = screenCenter.y + constrained.translation.y +
            (mapTop - screenCenter.y) * constrained.scale
        val transformedRight = screenCenter.x + constrained.translation.x +
            (mapRight - screenCenter.x) * constrained.scale
        val transformedBottom = screenCenter.y + constrained.translation.y +
            (mapBottom - screenCenter.y) * constrained.scale

        assertEquals(12.0, constrained.scale, 0.000000001)
        assertTrue(transformedLeft <= 0.0)
        assertTrue(transformedTop <= 0.0)
        assertTrue(transformedRight >= limits.viewportSize.x)
        assertTrue(transformedBottom >= limits.viewportSize.y)
    }
}
