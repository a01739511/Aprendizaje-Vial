package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRouteTest {
    @Test
    fun typedGameplayRoutePreservesItsPayloadAndBackStack() {
        val gameplay = AppRoute.Gameplay(testContext("session-1"))
        val navigator: AppNavigator = DefaultAppNavigator()

        navigator.navigate(gameplay)
        assertEquals(AppDestination.GAMEPLAY, navigator.currentDestination.value)
        assertEquals(gameplay, navigator.currentRoute.value)

        assertTrue(navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)

        val restored = DefaultAppNavigator(snapshot = navigator.snapshot())
        assertEquals(AppDestination.HOME, restored.currentDestination.value)
    }

    @Test
    fun replacingGameplayForTheNextRoundKeepsItsPayloadAndBackStack() {
        val first = AppRoute.Gameplay(testContext("session-1", gameId = "game-a"))
        val replacement = AppRoute.Gameplay(
            testContext("session-1", currentRound = 2, gameId = "game-b")
        )
        val navigator: AppNavigator = DefaultAppNavigator()

        navigator.navigate(first)

        assertTrue(navigator.replaceCurrent(replacement))
        assertEquals(replacement, navigator.currentRoute.value)
        assertTrue(navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
    }

    private fun testContext(
        sessionId: String,
        currentRound: Int = 1,
        gameId: String = "cruza-calle"
    ): GameLaunchContext = GameLaunchContext(
        contractVersion = 1,
        sessionId = sessionId,
        gameId = gameId,
        flow = GameFlow.MULTIPLAYER,
        mode = mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode.NO_TEAMS,
        level = 1,
        difficulty = "calm",
        activePlayers = listOf(
            ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT),
            ActivePlayer("P2", PlayerCorner.TOP_LEFT)
        ),
        currentRound = currentRound,
        totalRounds = 3,
        seed = 7L
    )
}
