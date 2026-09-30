package mx.tec.a01739511.aprendizajevial.core.performance

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MapRendererBaselineFlowTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun baselineOpensMapRunsControlledPanAndZoomAndWritesStableFrameReport() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDirectory = File(context.cacheDir, "baseline-map-test-${System.nanoTime()}")
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_map_baseline", true)
            .putExtra("diagnostic_run_id", "baseline-map")
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_initial_destination", AppDestination.INDIVIDUAL_MAP.name)

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            composeTestRule.waitForMapViewport()
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pan(Offset(160f, 0f))
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pinchGesture(startHalfDistance = 45f, endHalfDistance = 90f)
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pan(Offset(-120f, 70f))
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pinchGesture(startHalfDistance = 100f, endHalfDistance = 55f)
            composeTestRule.waitForMapGestureFrames()
        } finally {
            scenario.close()
        }

        val reports = outputDirectory.listFiles().orEmpty()
            .filter { it.name.startsWith("baseline-map-") && it.extension == "json" }
        assertTrue("No map baseline report found in ${outputDirectory.absolutePath}", reports.isNotEmpty())
        val reportText = reports.single().readText()
        assertTrue(reportText.contains("\"schemaVersion\": 1"))
        assertTrue(
            reportText.contains(
                "\"scenario\": \"${DiagnosticScenarioCatalog.INDIVIDUAL_MAP_RENDERER_BASELINE.name}\""
            )
        )
        assertTrue(reportText.contains("\"samples\": ["))
        assertTrue(reportText.contains("\"phase\": \"FIT_BASELINE\""))
        assertTrue(reportText.contains("\"frameDurationCpuNanos\":"))
        assertTrue(reportText.contains("\"frameOverrunNanos\":"))
    }

    private fun ComposeTestRule.waitForMapViewport() {
        waitUntil(15_000) {
            onAllNodesWithTag("individual-map-viewport").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("individual-map-viewport").assertExists()
    }

    private fun ComposeTestRule.waitForMapGestureFrames() {
        waitForIdle()
        Thread.sleep(250)
    }

    private fun ComposeTestRule.pan(delta: Offset) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val start = Offset(width * .45f, height * .60f)
            swipe(start = start, end = start + delta, durationMillis = 700)
        }
    }

    private fun ComposeTestRule.pinchGesture(
        startHalfDistance: Float,
        endHalfDistance: Float
    ) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val center = Offset(width * .50f, height * .60f)
            pinch(
                start0 = center - Offset(startHalfDistance, 0f),
                end0 = center - Offset(endHalfDistance, 0f),
                start1 = center + Offset(startHalfDistance, 0f),
                end1 = center + Offset(endHalfDistance, 0f),
                durationMillis = 750L
            )
        }
    }
}
