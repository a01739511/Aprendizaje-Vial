package mx.tec.a01739511.aprendizajevial.core.performance

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.pressBack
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
class PatternDiagnosticFlowTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun returningToHomeWritesObservedPhasesForEachScreenInstance() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDirectory = File(context.cacheDir, "d3-pattern-test-${System.nanoTime()}")
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_pattern", true)
            .putExtra("diagnostic_mode", diagnosticExecutionMode())
            .putExtra("diagnostic_run_id", "home-multiplayer-home")
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_cache_state", diagnosticCacheState())
            .putExtra("diagnostic_warmup_iterations", 5)
            .putExtra("diagnostic_measured_iterations", 10)
            .putExtra("diagnostic_initial_destination", AppDestination.HOME.name)

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            composeTestRule.waitForText("MULTIJUGADOR")
            composeTestRule.holdForPatternObservation()
            composeTestRule.onNodeWithText("MULTIJUGADOR").performClick()
            composeTestRule.waitForText("CONFIGURACIÓN DE PARTIDA")
            composeTestRule.holdForPatternObservation()
            pressBack()
            composeTestRule.waitForText("MULTIJUGADOR")
            composeTestRule.holdForPatternObservation()
        } finally {
            scenario.close()
        }

        val reports = outputDirectory.listFiles().orEmpty()
            .filter { it.name.startsWith("d3-pattern-") && it.extension == "json" }
        assertTrue("No D3 pattern report found in ${outputDirectory.absolutePath}", reports.isNotEmpty())
        val reportText = reports.single().readText()
        assertTrue(
            reportText.contains(
                "\"scenario\": \"${DiagnosticScenarioCatalog.PATTERN_SCREEN_CONTINUITY}\""
            )
        )
        assertTrue(reportText.contains("\"screen\": \"HOME\""))
        assertTrue(reportText.contains("\"screen\": \"MULTIPLAYER_SETUP\""))
        assertTrue(reportText.contains("\"phaseTiles\":"))
        assertTrue(reportText.contains("\"animationEnabled\": true"))
        assertTrue(reportText.contains("\"observedAtNanos\":"))

        val firstHome = reportText.indexOf("\"screen\": \"HOME\"")
        val multiplayer = reportText.indexOf("\"screen\": \"MULTIPLAYER_SETUP\"")
        val secondHome = reportText.indexOf("\"screen\": \"HOME\"", multiplayer + 1)
        assertTrue("Home must be observed before multiplayer", firstHome >= 0 && firstHome < multiplayer)
        assertTrue(
            "Home must be observed again after returning",
            multiplayer < secondHome
        )
    }

    private fun ComposeTestRule.waitForText(text: String) {
        waitUntil(15_000) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(text).assertIsDisplayed()
    }

    private fun ComposeTestRule.holdForPatternObservation() {
        waitForIdle()
        if (isRealTimePatternObservationEnabled()) {
            Thread.sleep(2_000)
        } else {
            mainClock.advanceTimeBy(1_500)
        }
        waitForIdle()
    }

    private fun isRealTimePatternObservationEnabled(): Boolean =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_pattern_realtime") == "true"

    private fun diagnosticCacheState(): String =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_cache_state")
            ?: DiagnosticCacheState.COLD.name

    private fun diagnosticExecutionMode(): String =
        InstrumentationRegistry.getArguments()
            .getString("diagnostic_mode")
            ?: DiagnosticExecutionMode.CAUSAL.name
}
