package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.ui.home.GodotGameplayHost
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GodotHostActivityLifecycleIntegrationTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @After
    fun closeProcessHost() {
        GodotGameHostProcess.close()
    }

    @Test
    fun recreationKeepsGameplayAndFinishAllowsFreshSessionInTheSameProcess() {
        GodotGameHostProcess.close()
        val engine = RecordingGodotEngineBridge()
        val results = mutableListOf<GameResult>()
        val host = GodotGameHostProcess.obtain(
            registry = GodotGameRegistry(
                listOf(
                    GodotSceneRegistration(
                        gameId = "tracer",
                        scenePath = "res://scenes/Tracer.tscn",
                        cupEnabled = false,
                        individualEnabled = true,
                        minPlayers = 1,
                        maxPlayers = 1,
                        supportsTeams = false
                    )
                )
            ),
            engine = engine,
            onResult = results::add
        )
        val firstContext = gameplayContext("activity-recreation")
        assertTrue(host.start(firstContext).started)

        val firstScenario = launchMainActivity()
        try {
            showGameplay(firstScenario, firstContext, results::add)
            assertGameplayState("active-session")

            firstScenario.recreate()
            showGameplay(firstScenario, firstContext, results::add)
            assertGameplayState("active-session")

            assertEquals(firstContext.sessionId, host.activeSessionId)
            assertEquals(1, engine.loadCount)
            assertEquals(0, engine.cancelCount)
            assertEquals(0, engine.closeCount)
            assertTrue(engine.activityCreatedCount >= 2)
            assertTrue(engine.lastActivityDestroyedWasConfigurationChange == true)
        } finally {
            firstScenario.close()
        }

        composeTestRule.waitUntil(10_000) { host.activeSessionId == null }
        assertEquals(1, engine.cancelCount)
        assertEquals(0, engine.closeCount)

        val secondScenario = launchMainActivity()
        val secondContext = gameplayContext("new-execution")
        try {
            showGameplay(secondScenario, secondContext, results::add)
            assertGameplayState("started")

            assertEquals(secondContext.sessionId, host.activeSessionId)
            assertEquals(2, engine.loadCount)
            assertEquals(3, engine.activityCreatedCount)

            assertFalse(
                engine.emit(
                    0,
                    terminalResult(firstContext, GameResultStatus.COMPLETED)
                )
            )
            assertTrue(results.isEmpty())
            assertTrue(
                engine.emit(
                    1,
                    terminalResult(secondContext, GameResultStatus.COMPLETED)
                )
            )
            assertEquals(1, results.size)
            assertEquals(secondContext.sessionId, results.single().sessionId)
        } finally {
            secondScenario.close()
            GodotGameHostProcess.close()
        }
    }

    private fun launchMainActivity(): ActivityScenario<MainActivity> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return ActivityScenario.launch(Intent(context, MainActivity::class.java))
    }

    private fun showGameplay(
        scenario: ActivityScenario<MainActivity>,
        context: GameLaunchContext,
        onResult: (GameResult) -> Unit
    ) {
        scenario.onActivity { activity ->
            activity.setContent {
                GodotGameplayHost(
                    route = AppRoute.Gameplay(context),
                    onResult = onResult,
                    onFinish = {}
                )
            }
        }
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("gameplay-route", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
    }

    private fun assertGameplayState(state: String) {
        composeTestRule.onNodeWithTag("gameplay-route", useUnmergedTree = true).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)
        )
    }

    private fun gameplayContext(sessionId: String) = GameLaunchContext(
        contractVersion = GODOT_CONTRACT_VERSION,
        sessionId = sessionId,
        gameId = "tracer",
        flow = GameFlow.INDIVIDUAL,
        mode = null,
        level = 1,
        difficulty = "tracer",
        activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
        currentRound = 1,
        totalRounds = 1,
        seed = 73L
    )

    private fun terminalResult(
        context: GameLaunchContext,
        status: GameResultStatus
    ) = GodotResultMessage(
        contractVersion = GODOT_CONTRACT_VERSION,
        sessionId = context.sessionId,
        gameId = context.gameId,
        status = status
    )

    private class RecordingGodotEngineBridge : GodotEngineBridge {
        private val listeners = mutableListOf<(GodotMessage) -> Boolean>()
        var loadCount = 0
            private set
        var cancelCount = 0
            private set
        var closeCount = 0
            private set
        var activityCreatedCount = 0
            private set
        var lastActivityDestroyedWasConfigurationChange: Boolean? = null
            private set

        override fun loadScene(
            scene: GodotSceneRegistration,
            start: GodotStartMessage,
            onMessage: (GodotMessage) -> Boolean
        ): Boolean {
            loadCount += 1
            listeners += onMessage
            return true
        }

        override fun cancelScene(sessionId: String): Boolean {
            cancelCount += 1
            return true
        }

        override fun releaseScene() = Unit

        override fun close() {
            closeCount += 1
        }

        override fun onHostActivityCreated() {
            activityCreatedCount += 1
        }

        override fun onHostActivityDestroyed(isChangingConfigurations: Boolean) {
            lastActivityDestroyedWasConfigurationChange = isChangingConfigurations
        }

        fun emit(listenerIndex: Int, message: GodotMessage): Boolean =
            listeners.getOrNull(listenerIndex)?.invoke(message) ?: false
    }
}
