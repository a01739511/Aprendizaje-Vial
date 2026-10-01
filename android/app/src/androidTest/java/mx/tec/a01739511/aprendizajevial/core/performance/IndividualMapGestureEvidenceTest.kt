package mx.tec.a01739511.aprendizajevial.core.performance

import android.content.Intent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.ui.home.productionMapFrameTag
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class IndividualMapGestureEvidenceTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun recordsRealZoomAndZoomPanEvidenceFromTheVisibleMap() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val runId = "punto-0-gesture-${System.nanoTime()}"
        val outputDirectory = File(context.cacheDir, runId)
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_map_baseline", true)
            .putExtra("diagnostic_run_id", runId)
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_initial_destination", AppDestination.INDIVIDUAL_MAP.name)

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            composeTestRule.waitForTag("individual-map-viewport", 15_000)
            composeTestRule.waitForTag(productionMapFrameTag(), 30_000)
            composeTestRule.waitForTag("individual-map-content-ready", 30_000)

            val beforeZoom = composeTestRule.mapFrameBounds()
            composeTestRule.zoom(startHalfDistance = 40f, endHalfDistance = 120f)
            composeTestRule.waitForIdle()
            val afterZoom = composeTestRule.mapFrameBounds()
            val zoomChanged = afterZoom.width > beforeZoom.width + 2f ||
                afterZoom.height > beforeZoom.height + 2f
            assertTrue("The real zoom gesture must change map bounds", zoomChanged)

            val beforeZoomPan = composeTestRule.mapFrameBounds()
            composeTestRule.zoomAndPan()
            composeTestRule.waitForIdle()
            val afterZoomPan = composeTestRule.mapFrameBounds()
            val zoomPanScaleChanged = afterZoomPan.width > beforeZoomPan.width + 2f ||
                afterZoomPan.height > beforeZoomPan.height + 2f
            val zoomPanPositionChanged = abs(afterZoomPan.left - beforeZoomPan.left) > 2f ||
                abs(afterZoomPan.top - beforeZoomPan.top) > 2f
            assertTrue(
                "The real zoom-pan gesture must change map scale",
                zoomPanScaleChanged
            )
            assertTrue(
                "The real zoom-pan gesture must change map position",
                zoomPanPositionChanged
            )

            check(outputDirectory.mkdirs() || outputDirectory.isDirectory)
            File(outputDirectory, "gesture-evidence-$runId.json").writeText(
                """
                {
                  "schemaVersion": 1,
                  "runId": "$runId",
                  "deviceProfile": "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
                  "viewport": ${rectJson(composeTestRule.viewportBounds())},
                  "zoom": {
                    "startHalfDistance": 40,
                    "endHalfDistance": 120,
                    "before": ${rectJson(beforeZoom)},
                    "after": ${rectJson(afterZoom)},
                    "scaleChanged": $zoomChanged
                  },
                  "zoomPan": {
                    "startHalfDistance": 42,
                    "endHalfDistance": 104,
                    "centroidDelta": {"x": 96, "y": -42},
                    "before": ${rectJson(beforeZoomPan)},
                    "after": ${rectJson(afterZoomPan)},
                    "scaleChanged": $zoomPanScaleChanged,
                    "positionChanged": $zoomPanPositionChanged
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        } finally {
            scenario.close()
        }
    }

    private fun ComposeTestRule.waitForTag(tag: String, timeoutMillis: Long) {
        waitUntil(timeoutMillis) {
            onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeTestRule.viewportBounds(): Rect =
        onNodeWithTag("individual-map-viewport").fetchSemanticsNode().boundsInRoot

    private fun ComposeTestRule.mapFrameBounds(): Rect =
        onNodeWithTag(productionMapFrameTag()).fetchSemanticsNode().boundsInRoot

    private fun ComposeTestRule.zoom(startHalfDistance: Float, endHalfDistance: Float) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val center = androidx.compose.ui.geometry.Offset(width * .50f, height * .68f)
            pinch(
                start0 = center - androidx.compose.ui.geometry.Offset(startHalfDistance, 0f),
                end0 = center - androidx.compose.ui.geometry.Offset(endHalfDistance, 0f),
                start1 = center + androidx.compose.ui.geometry.Offset(startHalfDistance, 0f),
                end1 = center + androidx.compose.ui.geometry.Offset(endHalfDistance, 0f),
                durationMillis = 180L
            )
        }
    }

    private fun ComposeTestRule.zoomAndPan() {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val startCenter = androidx.compose.ui.geometry.Offset(width * .46f, height * .62f)
            val endCenter = startCenter + androidx.compose.ui.geometry.Offset(96f, -42f)
            pinch(
                start0 = startCenter - androidx.compose.ui.geometry.Offset(42f, 0f),
                end0 = endCenter - androidx.compose.ui.geometry.Offset(104f, 0f),
                start1 = startCenter + androidx.compose.ui.geometry.Offset(42f, 0f),
                end1 = endCenter + androidx.compose.ui.geometry.Offset(104f, 0f),
                durationMillis = 180L
            )
        }
    }

    private fun rectJson(rect: Rect): String =
        "{\"left\":${rect.left},\"top\":${rect.top},\"right\":${rect.right},\"bottom\":${rect.bottom},\"width\":${rect.width},\"height\":${rect.height}}"
}
