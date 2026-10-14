package mx.tec.a01739511.aprendizajevial.core.performance

import android.content.Intent
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class NavigationDiagnosticFlowTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun homeToMultiplayerWritesAFrameWindowForTheTransition() {
        val result = runDiagnosticFlow("home-to-multiplayer") {
            waitForText("MULTIJUGADOR")
            onNodeWithText("MULTIJUGADOR").performClick()
            waitForText("CONFIGURACIÓN DE PARTIDA")
        }

        assertReportContains(result, DiagnosticScenarioCatalog.HOME_TO_MULTIPLAYER_SETUP)
    }

    @Test
    fun setupToNextWritesAFrameWindowForTheTransition() {
        val result = runDiagnosticFlow(
            runId = "setup-to-next",
            startDestination = AppDestination.MULTIPLAYER_SETUP
        ) {
            waitForText("CONFIGURACIÓN DE PARTIDA")
            onNodeWithText("SIGUIENTE").performClick()
            waitForText("SELECTOR DE MINIJUEGOS")
        }

        assertReportContains(result, DiagnosticScenarioCatalog.MULTIPLAYER_SETUP_TO_MINIGAMES)
    }

    @Test
    fun selectorToPlayWritesAFrameWindowForTheTransition() {
        val result = runDiagnosticFlow(
            runId = "selector-to-play",
            selectedMiniGames = listOf("memorama", "carrera-reacciones"),
            startDestination = AppDestination.MINIGAMES
        ) {
            waitForText("SELECTOR DE MINIJUEGOS")

            onNodeWithText("JUGAR").assertIsEnabled().performClick()
            waitUntil(5_000) {
                onAllNodesWithTag(
                    "gameplay-platform-transition-fade",
                    useUnmergedTree = true
                ).fetchSemanticsNodes().isNotEmpty()
            }
            waitUntil(10_000) {
                onAllNodesWithTag(
                    "gameplay-platform-transition-fade",
                    useUnmergedTree = true
                ).fetchSemanticsNodes().isEmpty()
            }
            waitUntil(15_000) {
                onAllNodesWithTag("gameplay-godot-surface", useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            onNodeWithTag("gameplay-godot-surface", useUnmergedTree = true)
                .assertIsDisplayed()

            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            waitUntil(5_000) {
                onAllNodesWithTag(
                    "gameplay-platform-transition-fade",
                    useUnmergedTree = true
                ).fetchSemanticsNodes().isNotEmpty()
            }
            waitUntil(10_000) {
                onAllNodesWithTag(
                    "gameplay-platform-transition-fade",
                    useUnmergedTree = true
                ).fetchSemanticsNodes().isEmpty() &&
                    onAllNodesWithText("INDIVIDUAL").fetchSemanticsNodes().isNotEmpty()
            }
        }

        assertReportContains(result, "MINIGAMES_TO_GAMEPLAY")
    }

    private fun runDiagnosticFlow(
        runId: String,
        selectedMiniGames: List<String> = emptyList(),
        startDestination: AppDestination = AppDestination.HOME,
        flow: ComposeTestRule.() -> Unit
    ): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDirectory = File(
            context.cacheDir,
            "d1-navigation-test-$runId-${System.nanoTime()}"
        )
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_navigation", true)
            .putExtra("diagnostic_mode", diagnosticExecutionMode())
            .putExtra("diagnostic_run_id", runId)
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_cache_state", diagnosticCacheState())
            .putExtra("diagnostic_warmup_iterations", 5)
            .putExtra("diagnostic_measured_iterations", 10)
            .putExtra("diagnostic_initial_destination", startDestination.name)
            .putStringArrayListExtra(
                "diagnostic_selected_minigames",
                ArrayList(selectedMiniGames)
            )

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            composeTestRule.flow()
        } finally {
            scenario.close()
        }

        return outputDirectory
    }

    private fun ComposeTestRule.waitForText(text: String) {
        waitUntil(15_000) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(text).assertIsDisplayed()
    }

    private fun assertReportContains(directory: File, scenario: String) {
        val reports = directory.listFiles().orEmpty().filter { it.extension == "json" }
        assertTrue("No diagnostic reports found in ${directory.absolutePath}", reports.isNotEmpty())
        val reportText = reports.joinToString("\n") { it.readText() }
        assertTrue("Scenario $scenario was not recorded", reportText.contains("\"scenario\": \"$scenario\""))
        assertTrue("No frame samples were recorded", reportText.contains("\"phase\": \"TRANSITION\""))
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
