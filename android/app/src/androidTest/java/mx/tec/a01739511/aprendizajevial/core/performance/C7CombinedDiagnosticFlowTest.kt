package mx.tec.a01739511.aprendizajevial.core.performance

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class C7CombinedDiagnosticFlowTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun repeatedMapEntryCancellationGesturesAndBackProduceCompleteDiagnostics() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDirectory = File(
            context.cacheDir,
            "c7-combined-map-test-${System.nanoTime()}"
        )
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_navigation", true)
            .putExtra("diagnostic_map", true)
            .putExtra("diagnostic_mode", diagnosticExecutionMode())
            .putExtra("diagnostic_run_id", "combined-map-navigation")
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_cache_state", diagnosticCacheState())
            .putExtra("diagnostic_warmup_iterations", 3)
            .putExtra("diagnostic_measured_iterations", 6)
            .putExtra("diagnostic_map_load_delay_ms", 750L)

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            waitForText("MULTIJUGADOR")

            repeat(3) { iteration ->
                enterMap()

                if (iteration == 0) {
                    // Leave while the delayed layer load is still pending, then
                    // re-enter immediately to exercise screen-scope cancellation.
                    composeTestRule.waitForIdle()
                    assertTrue(
                        "The delayed first map load must still be pending before back",
                        composeTestRule.onAllNodesWithTag("individual-map-content-ready")
                            .fetchSemanticsNodes()
                            .isEmpty()
                    )
                    composeTestRule.onNodeWithTag("app-back").performClick()
                    waitForText("MULTIJUGADOR")
                    enterMap()
                }

                waitForMapViewport()
                composeTestRule.onNodeWithTag("individual-map-viewport-initialized")
                    .fetchSemanticsNode()
                waitForMapContent()

                zoom(startHalfDistance = 180f, endHalfDistance = 52f)
                waitForMapGestureFrames()
                pan(Offset(120f, -64f))
                waitForMapGestureFrames()
                zoom(startHalfDistance = 42f, endHalfDistance = 140f)
                waitForMapGestureFrames()
                zoom(startHalfDistance = 140f, endHalfDistance = 54f)
                waitForMapGestureFrames()

                composeTestRule.onNodeWithTag("app-back").performClick()
                waitForText("MULTIJUGADOR")
            }
        } finally {
            scenario.close()
        }

        val reports = outputDirectory.listFiles().orEmpty().filter { it.extension == "json" }
        val reportText = reports.joinToString("\n") { it.readText() }
        assertTrue("No combined diagnostic reports found", reports.isNotEmpty())
        assertTrue(
            "Repeated Home to map navigation was not recorded",
            countOccurrences(reportText, "\"scenario\": \"HOME_TO_INDIVIDUAL_MAP\"") >= 3
        )
        assertTrue(
            "Repeated map back navigation was not recorded",
            countOccurrences(reportText, "\"scenario\": \"INDIVIDUAL_MAP_TO_HOME\"") >= 3
        )
        assertTrue(
            "Combined map gesture scenario was not recorded",
            reportText.contains(
                "\"scenario\": \"${DiagnosticScenarioCatalog.INDIVIDUAL_MAP_GESTURE_SEQUENCE}\""
            )
        )
        listOf(
            MapDiagnosticGestureState.ZOOM_OUT_GRADUAL,
            MapDiagnosticGestureState.ZOOM_IN_GRADUAL,
        ).forEach { state ->
            assertTrue("No samples for combined gesture state $state", reportText.contains(state))
        }
        assertTrue(
            "No pan samples were attributed in the combined run",
            listOf(
                MapDiagnosticGestureState.PAN_LOW,
                MapDiagnosticGestureState.PAN_MEDIUM,
                MapDiagnosticGestureState.PAN_HIGH
            ).any(reportText::contains)
        )
    }

    private fun enterMap() {
        composeTestRule.onNodeWithTag("home-individual").performClick()
        waitForText("RUTA INDIVIDUAL")
        composeTestRule.onNodeWithTag("individual-map-shell").fetchSemanticsNode()
    }

    private fun waitForMapViewport() {
        composeTestRule.waitUntil(15_000) {
            composeTestRule.onAllNodesWithTag("individual-map-viewport")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun waitForMapContent() {
        composeTestRule.waitUntil(30_000) {
            composeTestRule.onAllNodesWithTag("individual-map-content-ready")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun waitForMapGestureFrames() {
        composeTestRule.waitForIdle()
        Thread.sleep(250)
    }

    private fun pan(delta: Offset) {
        composeTestRule.onNodeWithTag("individual-map-viewport").performTouchInput {
            val start = Offset(width * .45f, height * .60f)
            swipe(start = start, end = start + delta, durationMillis = 500L)
        }
    }

    private fun zoom(startHalfDistance: Float, endHalfDistance: Float) {
        composeTestRule.onNodeWithTag("individual-map-viewport").performTouchInput {
            val center = Offset(width * .50f, height * .60f)
            pinch(
                start0 = center - Offset(startHalfDistance, 0f),
                end0 = center - Offset(endHalfDistance, 0f),
                start1 = center + Offset(startHalfDistance, 0f),
                end1 = center + Offset(endHalfDistance, 0f),
                durationMillis = 500L
            )
        }
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(15_000) {
            composeTestRule.onAllNodesWithText(text, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
    }

    private fun countOccurrences(text: String, value: String): Int =
        text.windowed(value.length, partialWindows = false).count { it == value }

    private fun diagnosticCacheState(): String =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_cache_state")
            ?: DiagnosticCacheState.COLD.name

    private fun diagnosticExecutionMode(): String =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_mode")
            ?: DiagnosticExecutionMode.CAUSAL.name
}
