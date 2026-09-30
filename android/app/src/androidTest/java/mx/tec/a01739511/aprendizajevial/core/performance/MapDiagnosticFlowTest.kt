package mx.tec.a01739511.aprendizajevial.core.performance

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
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
class MapDiagnosticFlowTest {
    @get:Rule
    val composeTestRule = androidx.compose.ui.test.junit4.createEmptyComposeRule()

    @Test
    fun fixedMapGestureSequenceWritesAValidatedReport() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDirectory = File(context.cacheDir, "d2-map-test-${System.nanoTime()}")
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_map", true)
            .putExtra("diagnostic_mode", diagnosticExecutionMode())
            .putExtra("diagnostic_run_id", "fixed-gesture-sequence")
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_cache_state", diagnosticCacheState())
            .putExtra("diagnostic_warmup_iterations", 5)
            .putExtra("diagnostic_measured_iterations", 10)
            .putExtra("diagnostic_initial_destination", AppDestination.INDIVIDUAL_MAP.name)

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            composeTestRule.waitForMapViewport()
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pan(Offset(180f, 0f))
            composeTestRule.waitForMapGestureFrames()
            // Keep the low-scale attribution observable even when the first
            // synthetic swipe is consumed while the viewport settles.
            composeTestRule.pan(Offset(90f, 0f))
            composeTestRule.waitForMapGestureFrames()
            // Keep the first zoom inside the medium-pan scale bucket; the
            // following standalone pan must produce a PAN_MEDIUM sample.
            composeTestRule.pinchGesture(
                startHalfDistance = 40f,
                endHalfDistance = 60f,
                durationMillis = 250L
            )
            composeTestRule.waitForMapGestureFrames()
            repeat(3) {
                composeTestRule.pan(Offset(-160f, 80f))
                composeTestRule.waitForMapGestureFrames()
            }
            // Raise the scale deliberately before the high-scale pan so the
            // state is observable even when a pinch emits few callbacks.
            composeTestRule.pinchGesture(startHalfDistance = 40f, endHalfDistance = 140f)
            composeTestRule.waitForMapGestureFrames()
            repeat(2) {
                composeTestRule.pinchGesture(startHalfDistance = 20f, endHalfDistance = 180f)
                composeTestRule.waitForMapGestureFrames()
            }
            composeTestRule.pan(Offset(120f, -140f))
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pinchGesture(startHalfDistance = 110f, endHalfDistance = 260f)
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pan(Offset(120f, -140f))
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pinchGesture(startHalfDistance = 260f, endHalfDistance = 70f)
            composeTestRule.waitForMapGestureFrames()
            composeTestRule.pinchWithPanGesture()
            composeTestRule.waitForMapGestureFrames()
        } finally {
            scenario.close()
        }

        val reports = outputDirectory.listFiles().orEmpty()
            .filter { it.name.startsWith("d2-map-") && it.extension == "json" }
        assertTrue("No D2 map report found in ${outputDirectory.absolutePath}", reports.isNotEmpty())
        val reportText = reports.single().readText()
        assertTrue(
            reportText.contains(
                "\"scenario\": \"${DiagnosticScenarioCatalog.INDIVIDUAL_MAP_GESTURE_SEQUENCE}\""
            )
        )
        if (requiresCompleteStateCoverage()) {
            listOf(
                MapDiagnosticGestureState.FIT_BASELINE,
                MapDiagnosticGestureState.ZOOM_IN_GRADUAL,
                MapDiagnosticGestureState.PAN_LOW,
                MapDiagnosticGestureState.PAN_MEDIUM,
                MapDiagnosticGestureState.PAN_HIGH,
                MapDiagnosticGestureState.ZOOM_OUT_GRADUAL,
                MapDiagnosticGestureState.ZOOM_PAN_ALTERNATING
            ).forEach { state ->
                assertTrue(
                    "No frame samples for state $state",
                    reportText.contains("\"phase\": \"$state\"")
                )
            }
        }
    }

    /**
     * FrameMetrics callbacks are asynchronous and may not be attributable to
     * every synthetic gesture state. The ordinary connected suite validates
     * the report without inventing missing samples; focal runs can opt into
     * the stronger coverage assertion explicitly.
     */
    private fun requiresCompleteStateCoverage(): Boolean =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_require_complete_map_states") == "true"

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
        endHalfDistance: Float,
        durationMillis: Long = 1_000L
    ) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val center = Offset(width * .50f, height * .60f)
            pinch(
                start0 = center - Offset(startHalfDistance, 0f),
                end0 = center - Offset(endHalfDistance, 0f),
                start1 = center + Offset(startHalfDistance, 0f),
                end1 = center + Offset(endHalfDistance, 0f),
                durationMillis = durationMillis
            )
        }
    }

    private fun ComposeTestRule.pinchWithPanGesture() {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val startCenter = Offset(width * .45f, height * .58f)
            val endCenter = startCenter + Offset(150f, 80f)
            pinch(
                start0 = startCenter - Offset(45f, 0f),
                end0 = endCenter - Offset(145f, 0f),
                start1 = startCenter + Offset(45f, 0f),
                end1 = endCenter + Offset(145f, 0f),
                durationMillis = 1_000L
            )
        }
    }

    private fun diagnosticCacheState(): String =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_cache_state")
            ?: DiagnosticCacheState.COLD.name

    private fun diagnosticExecutionMode(): String =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_mode")
            ?: DiagnosticExecutionMode.CAUSAL.name
}
