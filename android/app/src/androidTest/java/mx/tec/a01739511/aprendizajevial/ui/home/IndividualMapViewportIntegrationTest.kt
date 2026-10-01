package mx.tec.a01739511.aprendizajevial.ui.home

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapFrameShadow
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayer
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayerLoader
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapCell
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererMode
import mx.tec.a01739511.aprendizajevial.ui.home.map.PreparedIndividualMapFrame
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMap
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPiece
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPieceDefinition
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPieceKind
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadPort
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IndividualMapViewportIntegrationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun compactLandscapeSurfaceKeepsMapContentHiddenUntilTheInitialTransformExists() {
        runSurface(width = 640.dp, height = 360.dp)
    }

    @Test
    fun regularLandscapeSurfaceKeepsMapContentHiddenUntilTheInitialTransformExists() {
        runSurface(width = 800.dp, height = 500.dp)
    }

    @Test
    fun chromeRemainsVisibleWhileTheViewportAwaitsItsFirstMeasurement() {
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                Box(modifier = androidx.compose.ui.Modifier.size(320.dp, 180.dp)) {
                    IndividualMapScreen(
                        onBack = {},
                        runtime = runtime,
                        rendererModeOverride = MapRendererMode.VECTOR,
                        showChrome = true,
                        layerLoader = ImmediateViewportLayerLoader()
                    )
                }
            }

            assertTrue(
                "The previous centered chrome shell must remain visible before viewport measurement",
                composeTestRule.onAllNodesWithText("RUTA INDIVIDUAL", useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            )
        } finally {
            runtime.close()
        }
    }

    private fun runSurface(width: Dp, height: Dp) {
        composeTestRule.mainClock.autoAdvance = false
        val runtime = AppRuntime()
        val loader = ImmediateViewportLayerLoader()

        try {
            composeTestRule.setContent {
                Box(modifier = androidx.compose.ui.Modifier.size(width, height)) {
                    IndividualMapScreen(
                        onBack = {},
                        runtime = runtime,
                        rendererModeOverride = MapRendererMode.VECTOR,
                        showChrome = false,
                        layerLoader = loader
                    )
                }
            }

            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("individual-map-viewport-not-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            assertTrue(
                "Map content must remain hidden before the initial viewport transform",
                composeTestRule.onAllNodesWithTag("individual-map-viewport")
                    .fetchSemanticsNodes()
                    .isEmpty()
            )

            repeat(3) { composeTestRule.mainClock.advanceTimeByFrame() }
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("individual-map-viewport")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("individual-map-viewport").assertIsDisplayed()
        } finally {
            runtime.close()
        }
    }
}

private class ImmediateViewportLayerLoader : IndividualMapLayerLoader {
    override fun start(
        onFrameReady: (PreparedIndividualMapFrame) -> Unit,
        onRoadsReady: (RoadMap) -> Unit,
        onFailure: (IndividualMapLayer, Throwable) -> Unit
    ) {
        val frame = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        onFrameReady(
            PreparedIndividualMapFrame(
                frame = frame,
                shadow = IndividualMapFrameShadow(
                    bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ALPHA_8),
                    sourceWidth = frame.width,
                    sourceHeight = frame.height,
                    offsetX = 0,
                    offsetY = 0
                )
            )
        )
        onRoadsReady(
            RoadMap(
                columns = 1,
                rows = 1,
                pieces = listOf(
                    RoadPiece(
                        definition = RoadPieceDefinition(
                            id = "viewport-straight",
                            kind = RoadPieceKind.STRAIGHT,
                            localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
                        ),
                        cell = MapCell(column = 0, row = 0)
                    )
                )
            )
        )
    }

    override fun close() = Unit
}
