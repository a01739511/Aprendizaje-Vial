package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapChromeLayoutPolicyTest {
    @Test
    fun incompleteViewportDefersChromeLayoutUntilMeasurementIsValid() {
        assertNull(IndividualMapChromeLayoutPolicy.resolve(0, 1_080, 3.0))
        assertNull(IndividualMapChromeLayoutPolicy.resolve(2_340, 0, 3.0))
        assertNull(IndividualMapChromeLayoutPolicy.resolve(0, 0, 3.0))
    }

    @Test
    fun ultraWidePhoneKeepsTitleOutsideG2MarkerFootprintWithoutMovingTheMap() {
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

        assertFalse("RUTA INDIVIDUAL must not cover G2's marker", titleOverlapsMarker)
        assertFalse("RUTA INDIVIDUAL must not cover G2's hit target", titleOverlapsHitTarget)
        assertEquals(marker.placeId, IndividualMapPlaceOverlay(progression, geometry).hitTest(center, transform))
        assertEquals(MapPoint(9_644.0, 2_668.0), marker.worldCenter)
        assertTrue(titleLeftPx > 0.0)
    }
}
