package mx.tec.a01739511.aprendizajevial.core.runtime

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowController
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppExecutionActivityRecreationTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun sameProcessActivityRecreationRestoresNavigationState() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_navigation", true)
            .putExtra("diagnostic_initial_destination", "MULTIPLAYER_SETUP")
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        val activeCup = newCup()
        scenario.onActivity { activity ->
            val state = ViewModelProvider(activity)[AppExecutionState::class.java]
            assertTrue(state.individualPlaceProgression.completeLevel("G2", 1))
            state.cupControllerState.value = activeCup
        }
        val originalState = currentExecutionState(scenario)

        try {
            waitForSetupScreen()
            scenario.recreate()
            val recreatedState = currentExecutionState(scenario)
            assertSame(originalState, recreatedState)
            assertEquals(1, recreatedState.individualPlaceProgression.maxLevelCompleted("G2"))
            assertSame(activeCup, recreatedState.cupControllerState.value)
            assertEquals(1, recreatedState.cupControllerState.value?.snapshot()?.currentRound)
            waitForSetupScreen()

            scenario.recreate()
            assertSame(originalState, currentExecutionState(scenario))
            waitForSetupScreen()
        } finally {
            scenario.close()
        }
    }

    @Test
    fun aFreshActivityGetsANewExecutionNamespace() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_navigation", true)
            .putExtra("diagnostic_initial_destination", "MULTIPLAYER_SETUP")
        val previousScenario = ActivityScenario.launch<MainActivity>(intent)
        val previousState = currentExecutionState(previousScenario)
        previousScenario.onActivity { activity ->
            val state = ViewModelProvider(activity)[AppExecutionState::class.java]
            assertSame(previousState, state)
            assertTrue(state.individualPlaceProgression.completeLevel("G2", 1))
            state.cupControllerState.value = newCup()
        }
        previousScenario.close()

        val freshScenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            val freshState = currentExecutionState(freshScenario)
            assertNotSame(previousState, freshState)
            assertNotEquals(previousState.namespace, freshState.namespace)
            assertEquals(0, freshState.individualPlaceProgression.maxLevelCompleted("G2"))
            assertNull(freshState.cupControllerState.value)
        } finally {
            freshScenario.close()
        }
    }

    private fun currentExecutionState(
        scenario: ActivityScenario<MainActivity>
    ): AppExecutionState {
        var state: AppExecutionState? = null
        scenario.onActivity { activity ->
            state = ViewModelProvider(activity)[AppExecutionState::class.java]
        }
        return checkNotNull(state)
    }

    private fun newCup() = CupFlowController.start(
        sessionId = "activity-lifecycle-cup",
        configuration = configureMultiplayerGame(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS,
            totalRounds = 1
        ),
        roundGameIds = listOf("cruza-calle")
    )

    private fun waitForSetupScreen() {
        composeTestRule.waitUntil(15_000) {
            composeTestRule.onAllNodesWithText(
                "CONFIGURACIÓN DE PARTIDA",
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(
            "CONFIGURACIÓN DE PARTIDA",
            useUnmergedTree = true
        ).assertIsDisplayed()
    }
}
