package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class C4MapInteractionIntegrationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun mapRemainsVisibleDuringBurstOfPanZoomAndCombinedGestures() {
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime
                )
            }

            composeTestRule.assertMapViewportIsStable()

            // Low-scale pan burst.
            composeTestRule.pan(Offset(72f, 0f))
            composeTestRule.assertMapViewportIsStable()
            composeTestRule.pan(Offset(-96f, 36f))
            composeTestRule.assertMapViewportIsStable()

            // Move into the medium-scale range, then pan.
            composeTestRule.zoom(startHalfDistance = 40f, endHalfDistance = 120f)
            composeTestRule.assertMapViewportIsStable()
            composeTestRule.pan(Offset(108f, -44f))
            composeTestRule.assertMapViewportIsStable()
            composeTestRule.pan(Offset(-120f, 52f))
            composeTestRule.assertMapViewportIsStable()

            // Move into the high-scale range, then pan.
            composeTestRule.zoom(startHalfDistance = 28f, endHalfDistance = 180f)
            composeTestRule.assertMapViewportIsStable()
            composeTestRule.pan(Offset(132f, -76f))
            composeTestRule.assertMapViewportIsStable()
            composeTestRule.pan(Offset(-144f, 68f))
            composeTestRule.assertMapViewportIsStable()

            // Exercise zoom out and a combined zoom-plus-pan gesture.
            composeTestRule.zoom(startHalfDistance = 160f, endHalfDistance = 52f)
            composeTestRule.assertMapViewportIsStable()
            composeTestRule.zoomAndPan()
            composeTestRule.assertMapViewportIsStable()
        } finally {
            runtime.close()
        }
    }

    @Test
    fun mapFrameSharesViewportTransformDuringZoom() {
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime
                )
            }

            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithTag("individual-map-frame-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty() &&
                    composeTestRule.onAllNodesWithTag("individual-map-viewport")
                        .fetchSemanticsNodes()
                        .isNotEmpty()
            }
            val initialBounds = composeTestRule
                .onNodeWithTag("individual-map-frame-ready")
                .fetchSemanticsNode()
                .boundsInRoot

            composeTestRule.zoom(startHalfDistance = 42f, endHalfDistance = 132f)
            composeTestRule.waitForIdle()

            val zoomedBounds = composeTestRule
                .onNodeWithTag("individual-map-frame-ready")
                .fetchSemanticsNode()
                .boundsInRoot
            assertTrue(
                "The frame must receive the map viewport transform",
                zoomedBounds.width > initialBounds.width + 2f ||
                    zoomedBounds.height > initialBounds.height + 2f
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun mapFollowsTheFingerMagnitudeDuringPanAfterZoom() {
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime
                )
            }

            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithTag("individual-map-frame-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty() &&
                    composeTestRule.onAllNodesWithTag("individual-map-viewport")
                        .fetchSemanticsNodes()
                        .isNotEmpty()
            }

            composeTestRule.waitForIdle()
            composeTestRule.zoom(startHalfDistance = 42f, endHalfDistance = 150f)
            composeTestRule.waitForIdle()
            fun measurePan(requestedPan: Float): Float {
                val beforePan = composeTestRule
                    .onNodeWithTag("individual-map-frame-ready")
                    .fetchSemanticsNode()
                    .boundsInRoot
                composeTestRule.onNodeWithTag("individual-map-viewport")
                    .performTouchInput {
                        val start = Offset(width * 0.50f, height * 0.68f)
                        swipe(
                            start = start,
                            end = start + Offset(requestedPan, 0f),
                            durationMillis = 180L
                        )
                    }
                composeTestRule.waitForIdle()
                val afterPan = composeTestRule
                    .onNodeWithTag("individual-map-frame-ready")
                    .fetchSemanticsNode()
                    .boundsInRoot
                return afterPan.left - beforePan.left
            }

            val requestedPan = 24f
            val actualDisplacement = measurePan(requestedPan)
            assertEquals(
                "The visual map displacement must match the finger displacement",
                requestedPan,
                actualDisplacement,
                3f
            )
        } finally {
            runtime.close()
        }
    }

    private fun ComposeTestRule.assertMapViewportIsStable() {
        onNodeWithText("RUTA INDIVIDUAL").assertIsDisplayed()
        waitUntil(15_000) {
            onAllNodesWithTag("individual-map-viewport")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        onNodeWithTag("individual-map-viewport").fetchSemanticsNode()
    }

    private fun ComposeTestRule.pan(delta: Offset) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val start = Offset(width * 0.50f, height * 0.68f)
            swipe(
                start = start,
                end = start + delta,
                durationMillis = 120L
            )
        }
    }

    private fun ComposeTestRule.zoom(
        startHalfDistance: Float,
        endHalfDistance: Float
    ) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val center = Offset(width * 0.50f, height * 0.68f)
            pinch(
                start0 = center - Offset(startHalfDistance, 0f),
                end0 = center - Offset(endHalfDistance, 0f),
                start1 = center + Offset(startHalfDistance, 0f),
                end1 = center + Offset(endHalfDistance, 0f),
                durationMillis = 180L
            )
        }
    }

    private fun ComposeTestRule.zoomAndPan() {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val startCenter = Offset(width * 0.46f, height * 0.62f)
            val endCenter = startCenter + Offset(96f, -42f)
            pinch(
                start0 = startCenter - Offset(42f, 0f),
                end0 = endCenter - Offset(104f, 0f),
                start1 = startCenter + Offset(42f, 0f),
                end1 = endCenter + Offset(104f, 0f),
                durationMillis = 180L
            )
        }
    }
}
