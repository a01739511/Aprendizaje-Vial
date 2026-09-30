package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapPlaceOverlayTest {
    @Test
    fun markerLabelMeetsTabletLegibilityAndScalesWithFitAndZoom() {
        val markerDiameterWorld = IndividualMapPlaceOverlay.DEFAULT_MARKER_RADIUS_WORLD * 2.0
        val textSizeToDiameterRatio =
            IndividualMapPlaceMarkerLabelSizing.TEXT_SIZE_TO_DIAMETER_RATIO.toDouble()
        val localPaintTextSize =
            IndividualMapPlaceMarkerLabelSizing.paintTextSizeForWorldDiameter(markerDiameterWorld).toDouble()
        // The reviewed native-tablet capture measured a marker diameter of about 128 px.
        val nativeTabletScale = 128.0 / markerDiameterWorld
        val nativeTabletDiameter = markerDiameterWorld * nativeTabletScale
        val nativeTabletTextSize = localPaintTextSize * nativeTabletScale

        assertEquals(128.0, nativeTabletDiameter, .01)

        val transforms = listOf(
            WorldMapLayerTransform(
                fitScale = 0.05,
                scale = 1.0,
                translation = MapPoint(x = 0.0, y = 0.0)
            ),
            WorldMapLayerTransform(
                fitScale = 0.05,
                scale = 3.0,
                translation = MapPoint(x = 240.0, y = -180.0)
            ),
            WorldMapLayerTransform(
                fitScale = 0.041,
                scale = 1.35,
                translation = MapPoint(x = -340.0, y = 188.0)
            )
        )
        val projections = transforms.map { transform ->
            val projectedScale = transform.fitScale * transform.scale
            val projectedDiameter = markerDiameterWorld * projectedScale
            val projectedTextSize = localPaintTextSize * projectedScale
            assertEquals(
                textSizeToDiameterRatio,
                projectedTextSize / projectedDiameter,
                1e-6
            )
            projectedDiameter to projectedTextSize
        }
        assertEquals(projections[0].first * 3.0, projections[1].first, 1e-6)
        assertEquals(projections[0].second * 3.0, projections[1].second, 1e-6)

        val projectedRatio = nativeTabletTextSize / nativeTabletDiameter
        assertTrue(
            "Projected Paint textSize/marker diameter ratio was $projectedRatio; expected at least 0.22",
            projectedRatio >= 0.22
        )
        assertTrue(
            "Estimated tablet glyph height was ${nativeTabletTextSize * 0.70}; expected at least 18 px",
            nativeTabletTextSize * 0.70 >= 18.0
        )
    }

    @Test
    fun markersKeepCanonicalCentersAndOnlyUnlockedPlacesHitTestAcrossTransforms() {
        // RED against the current implementation: the default radius is still
        // the old value and locked centers still resolve to a place id.
        // GREEN after PS-02: the radius is 2.25x and locked centers resolve null.
        val manifest = IndividualPlaceManifest.default()
        val progression = IndividualPlaceProgression(
            manifest = manifest,
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        val geometry = IndividualMapOverlayGeometry(
            viewportSize = MapPoint(x = 1_600.0, y = 1_000.0),
            boundedMapSize = MapPoint(x = 23_016.0, y = 15_848.0),
            cityOrigin = MapPoint(x = 1_780.0, y = 1_780.0)
        )
        val overlay = IndividualMapPlaceOverlay(progression, geometry)
        val markers = overlay.markers().associateBy { it.placeId }

        assertEquals(MapPoint(x = 9_644.0, y = 2_668.0), markers.getValue("G2").worldCenter)
        assertEquals(MapPoint(x = 2_669.0, y = 8_541.0), markers.getValue("G9").worldCenter)
        assertEquals(MapPoint(x = 14_560.0, y = 9_259.0), markers.getValue("G11").worldCenter)
        val expectedRadius = RoadMapTileSize / 4.0 * 2.25
        assertEquals(expectedRadius, markers.getValue("G2").worldRadius, 0.0)
        assertEquals(expectedRadius, markers.getValue("G9").worldRadius, 0.0)
        assertEquals(expectedRadius, markers.getValue("G11").worldRadius, 0.0)
        assertTrue(markers.getValue("G2").isUnlocked)
        assertFalse(markers.getValue("G9").isUnlocked)
        assertFalse(markers.getValue("G11").isUnlocked)

        val transforms = listOf(
            WorldMapLayerTransform(
                fitScale = 0.05,
                scale = 3.0,
                translation = MapPoint(x = 24.0, y = -18.0)
            ),
            WorldMapLayerTransform(
                fitScale = 0.041,
                scale = 1.35,
                translation = MapPoint(x = -340.0, y = 188.0)
            )
        )
        transforms.forEach { transform ->
            markers.values.forEach { marker ->
                val screenCenter = geometry.screenPointForWorld(
                    worldPoint = marker.worldCenter,
                    transform = transform
                )
                val worldPoint = geometry.worldPointForScreen(screenCenter, transform)
                assertEquals(marker.worldCenter.x, worldPoint.x, 0.000000001)
                assertEquals(marker.worldCenter.y, worldPoint.y, 0.000000001)
                if (marker.isUnlocked) {
                    assertEquals(marker.placeId, overlay.hitTest(screenCenter, transform))
                } else {
                    assertNull(overlay.hitTest(screenCenter, transform))
                }
            }
        }

        val referenceGeometry = IndividualMapOverlayGeometry(
            viewportSize = MapPoint(x = 1_089.0, y = 711.0),
            boundedMapSize = MapPoint(x = 23_016.0, y = 15_848.0),
            cityOrigin = MapPoint(x = 1_780.0, y = 1_780.0)
        )
        val referenceTransform = WorldMapLayerTransform(
            scale = 1.0,
            translation = MapPoint(x = 0.0, y = 0.0),
            fitScale = minOf(1_089.0 / 23_016.0, 711.0 / 15_848.0)
        )
        fun assertReferenceCenter(placeId: String, expectedX: Double, expectedY: Double) {
            val screenPoint = referenceGeometry.screenPointForWorld(
                worldPoint = markers.getValue(placeId).worldCenter,
                transform = referenceTransform
            )
            assertEquals(expectedX, screenPoint.x, 1.0)
            assertEquals(expectedY, screenPoint.y, 1.0)
        }
        assertReferenceCenter("G2", expectedX = 541.0, expectedY = 200.0)
        assertReferenceCenter("G9", expectedX = 228.0, expectedY = 463.0)
        assertReferenceCenter("G11", expectedX = 761.0, expectedY = 495.0)
    }
}
