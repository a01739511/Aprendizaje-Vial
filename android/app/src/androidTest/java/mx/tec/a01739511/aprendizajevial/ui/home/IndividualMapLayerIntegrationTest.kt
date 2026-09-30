package mx.tec.a01739511.aprendizajevial.ui.home

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapCell
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererMode
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapFrameShadow
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayer
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayerLoader
import mx.tec.a01739511.aprendizajevial.ui.home.map.PreparedIndividualMapFrame
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMap
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPiece
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPieceDefinition
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPieceKind
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPort
import androidx.activity.ComponentActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IndividualMapLayerIntegrationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun controlledLoaderPresentsFrameBeforeRoads_andKeepsFrameVisibleWhileRoadsAreSlow() {
        val loader = ControlledIndividualMapLayerLoader()
        val runtime = AppRuntime()
        val layers = mutableListOf<IndividualMapLayer>()

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.VECTOR,
                    layerLoader = loader,
                    onLayerStateChanged = { layers += it }
                )
            }

            composeTestRule.onNodeWithTag("individual-map-shell").assertIsDisplayed()
            assertTrue(
                composeTestRule.onAllNodesWithTag("individual-map-frame-ready")
                    .fetchSemanticsNodes()
                    .isEmpty()
            )

            loader.releaseFrame()
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("individual-map-frame-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("individual-map-frame-ready").assertIsDisplayed()
            assertEquals(listOf(IndividualMapLayer.FRAME), layers)
            assertTrue(
                composeTestRule.onAllNodesWithTag("individual-map-roads-ready")
                    .fetchSemanticsNodes()
                    .isEmpty()
            )

            loader.releaseRoads()
            composeTestRule.waitUntil(10_000) {
                composeTestRule.onAllNodesWithTag("individual-map-roads-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("individual-map-frame-ready").assertIsDisplayed()
            composeTestRule.onNodeWithTag("individual-map-roads-ready").assertIsDisplayed()
            composeTestRule.onNodeWithTag("individual-map-world-layer")
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag("individual-map-synchronized-transform")
                .assertIsDisplayed()
            assertEquals(
                listOf(IndividualMapLayer.FRAME, IndividualMapLayer.ROADS),
                layers
            )
            assertTrue(
                "Future construction content must not be required for a successful roads layer",
                IndividualMapLayer.CONSTRUCTIONS !in layers
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun frameAndRoadsFadeIndependentlyWithoutDroppingThePreviousLayer() {
        composeTestRule.mainClock.autoAdvance = false
        val loader = ControlledIndividualMapLayerLoader()
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.VECTOR,
                    layerLoader = loader
                )
            }
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()

            loader.releaseFrame()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()
            repeat(3) {
                if (composeTestRule.onAllNodesWithTag("individual-map-frame-ready")
                        .fetchSemanticsNodes()
                        .isEmpty()
                ) {
                    composeTestRule.mainClock.advanceTimeByFrame()
                    composeTestRule.waitForIdle()
                }
            }
            val frameAtStart = composeTestRule.captureCenterPixel(
                tag = "individual-map-frame-ready"
            )
            composeTestRule.mainClock.advanceTimeBy(90)
            composeTestRule.waitForIdle()
            val frameAtMidpoint = composeTestRule.captureCenterPixel(
                tag = "individual-map-frame-ready"
            )
            composeTestRule.mainClock.advanceTimeBy(180)
            composeTestRule.waitForIdle()
            val frameAtEnd = composeTestRule.captureCenterPixel(
                tag = "individual-map-frame-ready"
            )
            assertTrue(
                "Frame alpha must increase across its fade",
                frameAtStart < frameAtMidpoint && frameAtMidpoint < frameAtEnd
            )

            loader.releaseRoads()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()
            repeat(3) {
                if (composeTestRule.onAllNodesWithTag("individual-map-roads-ready")
                        .fetchSemanticsNodes()
                        .isEmpty()
                ) {
                    composeTestRule.mainClock.advanceTimeByFrame()
                    composeTestRule.waitForIdle()
                }
            }
            val roadsAtStart = composeTestRule.captureCenterGreen(
                tag = "individual-map-roads-ready"
            )
            assertTrue(
                "The frame must remain mounted while roads fade in",
                composeTestRule.onAllNodesWithTag("individual-map-frame-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            )
            composeTestRule.mainClock.advanceTimeBy(90)
            composeTestRule.waitForIdle()
            val roadsAtMidpoint = composeTestRule.captureCenterGreen(
                tag = "individual-map-roads-ready"
            )
            composeTestRule.mainClock.advanceTimeBy(180)
            composeTestRule.waitForIdle()
            val roadsAtEnd = composeTestRule.captureCenterGreen(
                tag = "individual-map-roads-ready"
            )
            assertTrue(
                "Road alpha must increase independently across its fade: " +
                    "$roadsAtStart/$roadsAtMidpoint/$roadsAtEnd",
                roadsAtEnd > roadsAtStart && roadsAtEnd > roadsAtMidpoint
            )
        } finally {
            runtime.close()
        }
    }

    private fun ComposeTestRule.captureCenterPixel(tag: String): Int {
        val bitmap = onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        return android.graphics.Color.red(
            bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        )
    }

    private fun ComposeTestRule.captureCenterGreen(tag: String): Int {
        val bitmap = onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        return android.graphics.Color.green(
            bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        )
    }
}

private class ControlledIndividualMapLayerLoader : IndividualMapLayerLoader {
    private var onFrameReady: ((PreparedIndividualMapFrame) -> Unit)? = null
    private var onRoadsReady: ((RoadMap) -> Unit)? = null

    override fun start(
        onFrameReady: (PreparedIndividualMapFrame) -> Unit,
        onRoadsReady: (RoadMap) -> Unit,
        onFailure: (IndividualMapLayer, Throwable) -> Unit
    ) {
        this.onFrameReady = onFrameReady
        this.onRoadsReady = onRoadsReady
    }

    fun releaseFrame() {
        onFrameReady?.invoke(testFrame())
    }

    fun releaseRoads() {
        onRoadsReady?.invoke(testRoadMap())
    }

    override fun close() = Unit

    private fun testFrame(): PreparedIndividualMapFrame {
        val frame = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        frame.eraseColor(android.graphics.Color.RED)
        val shadow = Bitmap.createBitmap(2, 2, Bitmap.Config.ALPHA_8)
        return PreparedIndividualMapFrame(
            frame = frame,
            shadow = IndividualMapFrameShadow(
                bitmap = shadow,
                sourceWidth = frame.width,
                sourceHeight = frame.height,
                offsetX = 0,
                offsetY = 0
            )
        )
    }

    private fun testRoadMap(): RoadMap = RoadMap(
        columns = 1,
        rows = 1,
        pieces = listOf(
            RoadPiece(
                definition = RoadPieceDefinition(
                    id = "test-straight",
                    kind = RoadPieceKind.STRAIGHT,
                    localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
                ),
                cell = MapCell(column = 0, row = 0)
            )
        )
    )
}
