package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapChromeLayoutPolicyTest {
    @Test
    fun compactAndRegularChromeFollowTheSharedHeightCutoff() {
        val justBelowCutoff = requireNotNull(
            IndividualMapChromeLayoutPolicy.resolve(
                viewportWidthPx = 1_520,
                viewportHeightPx = 918,
                density = 2.0
            )
        )
        val atCutoff = requireNotNull(
            IndividualMapChromeLayoutPolicy.resolve(
                viewportWidthPx = 1_520,
                viewportHeightPx = 920,
                density = 2.0
            )
        )

        assertEquals(IndividualMapTitlePlacement.CENTER, justBelowCutoff.titlePlacement)
        assertEquals(220.0, justBelowCutoff.titleWidthDp, 0.0)
        assertEquals(32.0, justBelowCutoff.titleHeightDp, 0.0)
        assertEquals(24.0, justBelowCutoff.titleTopInsetDp, 0.0)
        assertEquals(270.0, justBelowCutoff.titleStartInsetDp, 0.0)

        assertEquals(IndividualMapTitlePlacement.CENTER, atCutoff.titlePlacement)
        assertEquals(300.0, atCutoff.titleWidthDp, 0.0)
        assertEquals(52.0, atCutoff.titleHeightDp, 0.0)
        assertEquals(42.0, atCutoff.titleTopInsetDp, 0.0)
        assertEquals(230.0, atCutoff.titleStartInsetDp, 0.0)
    }

    @Test
    fun incompleteViewportDefersChromeLayoutUntilMeasurementIsValid() {
        assertNull(IndividualMapChromeLayoutPolicy.resolve(0, 1_080, 3.0))
        assertNull(IndividualMapChromeLayoutPolicy.resolve(2_340, 0, 3.0))
        assertNull(IndividualMapChromeLayoutPolicy.resolve(0, 0, 3.0))
    }

    @Test
    fun ultraWidePhoneKeepsCenteredTitleOutsideG2MarkerFootprintWithoutMovingTheMap() {
        val layout = requireNotNull(
            IndividualMapChromeLayoutPolicy.resolve(
                viewportWidthPx = 2_340,
                viewportHeightPx = 1_080,
                density = 3.0
            )
        )

        val progression = mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression(
            manifest = mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest.default(),
            progress = mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress(
                mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore()
            )
        )
        val geometry = IndividualMapOverlayGeometry(
            viewportSize = MapPoint(2_340.0, 1_080.0),
            boundedMapSize = MapPoint(23_016.0, 15_848.0),
            cityOrigin = MapPoint(1_780.0, 1_780.0)
        )
        val fitScale = minOf(2_340.0 / 23_016.0, 1_080.0 / 15_848.0)
        val marker = IndividualMapPlaceOverlay(progression, geometry)
            .markers()
            .first { it.placeId == "G2" }
        val transform = WorldMapLayerTransform(
            fitScale = fitScale,
            scale = 2.0,
            translation = MapPoint(-156.0, 108.0)
        )
        val center = geometry.screenPointForWorld(
            marker.worldCenter,
            transform
        )
        val radiusPx = marker.worldRadius * fitScale * transform.scale
        val titleLeftPx = layout.titleStartInsetDp * 3.0
        val titleRightPx = (layout.titleStartInsetDp + layout.titleWidthDp) * 3.0
        val titleTopPx = layout.titleTopInsetDp * 3.0
        val titleBottomPx = (layout.titleTopInsetDp + layout.titleHeightDp) * 3.0
        val titleOverlapsMarker = titleLeftPx < center.x + radiusPx &&
            titleRightPx > center.x - radiusPx &&
            titleTopPx < center.y + radiusPx &&
            titleBottomPx > center.y - radiusPx
        val hitTopLeft = geometry.screenPointForWorld(
            MapPoint(
                marker.worldCenter.x - marker.worldRadius,
                marker.worldCenter.y - marker.worldRadius
            ),
            transform
        )
        val hitBottomRight = geometry.screenPointForWorld(
            MapPoint(
                marker.worldCenter.x + marker.worldRadius,
                marker.worldCenter.y + marker.worldRadius
            ),
            transform
        )
        val titleOverlapsHitTarget = titleLeftPx < hitBottomRight.x &&
            titleRightPx > hitTopLeft.x &&
            titleTopPx < hitBottomRight.y &&
            titleBottomPx > hitTopLeft.y

        assertFalse("MAPA INDIVIDUAL must not cover G2's marker", titleOverlapsMarker)
        assertFalse("MAPA INDIVIDUAL must not cover G2's hit target", titleOverlapsHitTarget)
        assertEquals(marker.placeId, IndividualMapPlaceOverlay(progression, geometry).hitTest(center, transform))
        assertEquals(MapPoint(2_669.0, 8_541.0), marker.worldCenter)
        assertTrue(titleLeftPx > 0.0)
    }
}
