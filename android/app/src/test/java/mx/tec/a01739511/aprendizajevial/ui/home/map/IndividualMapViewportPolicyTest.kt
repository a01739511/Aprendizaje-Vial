package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapViewportPolicyTest {
    @Test
    fun initialTransformFitsWideAndTallSurfacesWithoutProvisionalScale() {
        val mapDimensions = MapDimensions(width = 19, height = 12)
        val deviceWide = MapDeviceViewportConfiguration(
            widthDp = 320.0,
            heightDp = 180.0,
            density = 1.0
        )
        val deviceTall = MapDeviceViewportConfiguration(
            widthDp = 180.0,
            heightDp = 320.0,
            density = 1.0
        )
        val policy = IndividualMapViewportPolicy(
            mapDimensions = mapDimensions,
            regionSize = RegionSize(width = 8, height = 8),
            boundedMapSize = MapPoint(
                x = mapDimensions.width * RoadMapTileSize + 3_560.0,
                y = mapDimensions.height * RoadMapTileSize + 3_560.0
            ),
            cityOrigin = MapPoint(x = 1_780.0, y = 1_780.0)
        )
        val frame = StaticMapFrame(
            map = RoadMap(
                columns = mapDimensions.width,
                rows = mapDimensions.height,
                pieces = listOf(
                    RoadPiece(
                        definition = RoadPieceDefinition(
                            id = "initial-transform-street",
                            kind = RoadPieceKind.STRAIGHT,
                            localPorts = setOf(RoadPort.WEST, RoadPort.EAST)
                        ),
                        cell = MapCell(column = 0, row = 0)
                    )
                )
            ),
            quality = RoadMapFrameQuality.FALLBACK
        )

        val wide = policy.resolve(
            device = deviceWide,
            candidateTransform = MapViewport(
                scale = 1.0,
                translation = MapPoint(x = 0.0, y = 0.0)
            ),
            frame = frame
        )
        val tall = policy.resolve(
            device = deviceTall,
            candidateTransform = MapViewport(
                scale = 1.0,
                translation = MapPoint(x = 0.0, y = 0.0)
            ),
            frame = frame
        )

        assertTrue(wide.hasValidFirstFrame)
        assertTrue(tall.hasValidFirstFrame)
        assertTrue(wide.mapBoundsOnScreen.covers(deviceWide.viewportSizePixels))
        assertTrue(tall.mapBoundsOnScreen.covers(deviceTall.viewportSizePixels))
        assertEquals(0.0, wide.mapBoundsOnScreen.left, 0.000001)
        assertEquals(deviceWide.viewportSizePixels.x, wide.mapBoundsOnScreen.right, 0.000001)
        assertEquals(
            deviceWide.viewportSizePixels.y,
            wide.mapBoundsOnScreen.top + wide.mapBoundsOnScreen.bottom,
            0.000001
        )
        assertEquals(0.0, tall.mapBoundsOnScreen.top, 0.000001)
        assertEquals(deviceTall.viewportSizePixels.y, tall.mapBoundsOnScreen.bottom, 0.000001)
        assertEquals(
            deviceTall.viewportSizePixels.x,
            tall.mapBoundsOnScreen.left + tall.mapBoundsOnScreen.right,
            0.000001
        )
        assertTrue(wide.transform.scale > 1.0)
        assertTrue(tall.transform.scale > 1.0)
    }

    @Test
    fun sameInteraction_keepsMobileAndTabletViewportsCoveredWithValidRegionsAndFirstFrame() {
        val mapDimensions = MapDimensions(width = 5, height = 3)
        val regionSize = RegionSize(width = 2, height = 2)
        val frame = StaticMapFrame(
            map = RoadMap(
                columns = mapDimensions.width,
                rows = mapDimensions.height,
                pieces = listOf(
                    RoadPiece(
                        definition = RoadPieceDefinition(
                            id = "responsive-street",
                            kind = RoadPieceKind.STRAIGHT,
                            localPorts = setOf(RoadPort.WEST, RoadPort.EAST)
                        ),
                        cell = MapCell(column = 2, row = 1)
                    )
                )
            ),
            quality = RoadMapFrameQuality.FALLBACK
        )
        val cityOrigin = MapPoint(x = 1_780.0, y = 1_780.0)
        val policy = IndividualMapViewportPolicy(
            mapDimensions = mapDimensions,
            regionSize = regionSize,
            boundedMapSize = MapPoint(
                x = mapDimensions.width * RoadMapTileSize + cityOrigin.x * 2.0,
                y = mapDimensions.height * RoadMapTileSize + cityOrigin.y * 2.0
            ),
            cityOrigin = cityOrigin
        )
        val devices = listOf(
            MapDeviceViewportConfiguration(widthDp = 360.0, heightDp = 640.0, density = 2.0),
            MapDeviceViewportConfiguration(widthDp = 800.0, heightDp = 1_280.0, density = 1.5)
        )
        val sameExtremeInteraction = MapViewport(
            scale = 24.0,
            translation = MapPoint(x = 500.0, y = -500.0)
        )

        val states = devices.map { device ->
            policy.resolve(
                device = device,
                candidateTransform = sameExtremeInteraction,
                frame = frame
            )
        }

        states.zip(devices).forEach { (state, device) ->
            assertSame(frame, state.frame)
            assertTrue(state.hasValidFirstFrame)
            assertTrue(state.mapBoundsOnScreen.covers(device.viewportSizePixels))
            assertTrue(state.transform.scale in 1.0..8.0)
            assertTrue(state.transform != sameExtremeInteraction)
            assertTrue(state.visibleRegionIds.isNotEmpty())
            assertTrue(
                state.visibleRegionIds.all { id ->
                    id.column in 0..2 && id.row in 0..1
                }
            )
        }
        assertEquals(states.first().transform.scale, states.last().transform.scale, 0.0)
        assertEquals(8.0, states.first().transform.scale, 0.0)
        assertEquals(states.first().visibleRegionIds, states.last().visibleRegionIds)
    }
}
