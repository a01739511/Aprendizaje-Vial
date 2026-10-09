package mx.tec.a01739511.aprendizajevial.core.integration

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class C6ActivityLifecycleIntegrationTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun C6_activityRecreatesAfterDestinationNavigationAndBackDoesNotCrash() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scenario = ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java))

        try {
            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithText("MULTIJUGADOR", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithText("MULTIJUGADOR", useUnmergedTree = true).performClick()
            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithText("CONFIGURACIÓN DE PARTIDA", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            scenario.recreate()
            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithText("CONFIGURACIÓN DE PARTIDA", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }

            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            scenario.onActivity { activity ->
                assertFalse("Back must not finish the Activity from setup", activity.isFinishing)
            }
            waitForText("MULTIJUGADOR")
        } finally {
            scenario.close()
        }
    }

    @Test
    fun C6_mapRecreatesAndSystemBackReturnsToHome() {
        val scenario = launchMainActivity()

        try {
            waitForText("MULTIJUGADOR")
            composeTestRule.onNodeWithTag("home-individual").performClick()
            waitForText("RUTA INDIVIDUAL")

            scenario.recreate()
            waitForText("RUTA INDIVIDUAL")

            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            waitForText("MULTIJUGADOR")
            scenario.onActivity { activity ->
                assertFalse("Back must not finish the Activity from the map", activity.isFinishing)
            }
        } finally {
            scenario.close()
        }
    }

    @Test
    fun C6_systemBackDismissesInfoOverlayBeforeKeepingHome() {
        val scenario = launchMainActivity()

        try {
            waitForText("MULTIJUGADOR")
            assertTrue(
                composeTestRule.onAllNodesWithText("TIENDA", useUnmergedTree = true)
                    .fetchSemanticsNodes().isEmpty()
            )
            assertTrue(
                composeTestRule.onAllNodesWithText("GUARDAR", useUnmergedTree = true)
                    .fetchSemanticsNodes().isEmpty()
            )
            composeTestRule.onNodeWithContentDescription("INFO").performClick()
            waitForText("NUESTRAS RUTAS")

            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse("Back on INFO must not finish the Activity", activity.isFinishing)
            }

            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithText("NUESTRAS RUTAS", useUnmergedTree = true)
                    .fetchSemanticsNodes().isEmpty()
            }
            waitForText("MULTIJUGADOR")
        } finally {
            scenario.close()
        }
    }

    @Test
    fun C6_selectorRecreatesAndVisualBackTraversesItsRealRoute() {
        val scenario = launchMainActivity()

        try {
            waitForText("MULTIJUGADOR")
            composeTestRule.onNodeWithText("MULTIJUGADOR").performClick()
            waitForText("CONFIGURACIÓN DE PARTIDA")
            composeTestRule.onNodeWithText("SIGUIENTE").performClick()
            waitForText("SELECTOR DE MINIJUEGOS")

            scenario.recreate()
            waitForText("SELECTOR DE MINIJUEGOS")

            composeTestRule.onNodeWithTag("app-back").performClick()
            waitForText("CONFIGURACIÓN DE PARTIDA")
            composeTestRule.onNodeWithTag("app-back").performClick()
            waitForText("MULTIJUGADOR")
        } finally {
            scenario.close()
        }
    }

    @Test
    fun C6_storeRecreatesAndVisualBackRecoversToHomeFromARealDestination() {
        val scenario = launchMainActivity(AppDestination.STORE)

        try {
            waitForText("TIENDA")
            scenario.recreate()
            waitForText("TIENDA")

            composeTestRule.onNodeWithTag("app-back").performClick()
            waitForText("MULTIJUGADOR")
        } finally {
            scenario.close()
        }
    }

    private fun launchMainActivity(
        initialDestination: AppDestination? = null
    ): ActivityScenario<MainActivity> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java)
        if (initialDestination != null) {
            intent.putExtra("diagnostic_navigation", true)
                .putExtra("diagnostic_initial_destination", initialDestination.name)
        }
        return ActivityScenario.launch(intent)
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(15_000) {
            composeTestRule.onAllNodesWithText(text, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
    }
}
