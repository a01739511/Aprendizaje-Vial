package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameplayTemporaryExitNavigationContractTest {
    @Test
    fun individualTemporaryExitReplacesGameplayAndBackReachesHome() {
        val navigator: AppNavigator = DefaultAppNavigator()
        navigator.navigate(AppDestination.INDIVIDUAL_MAP)
        navigator.navigate(gameplayRoute(GameFlow.INDIVIDUAL, "individual-session"))

        val destination = GameplayReturnPolicy.temporaryExitDestinationFor(GameFlow.INDIVIDUAL)
        assertTrue(navigator.replaceCurrent(AppRoute.Standard(destination)))

        assertEquals(AppDestination.INDIVIDUAL_MAP, navigator.currentDestination.value)
        assertEquals(
            listOf(AppDestination.HOME),
            navigator.snapshot().backStack
        )
        assertTrue(navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertFalse(navigator.back())
    }

    @Test
    fun multiplayerTemporaryExitReplacesGameplayAndBackDoesNotReturnToGameplay() {
        val navigator: AppNavigator = DefaultAppNavigator()
        navigator.navigate(AppDestination.MULTIPLAYER_SETUP)
        navigator.navigate(AppDestination.MINIGAMES)
        navigator.navigate(gameplayRoute(GameFlow.MULTIPLAYER, "multiplayer-session"))

        val destination = GameplayReturnPolicy.temporaryExitDestinationFor(GameFlow.MULTIPLAYER)
        assertTrue(navigator.replaceCurrent(AppRoute.Standard(destination)))

        assertEquals(AppDestination.MULTIPLAYER_SETUP, navigator.currentDestination.value)
        assertFalse(navigator.snapshot().backStack.contains(AppDestination.GAMEPLAY))
        assertTrue(navigator.back())
        assertEquals(AppDestination.MINIGAMES, navigator.currentDestination.value)
        assertFalse(navigator.currentDestination.value == AppDestination.GAMEPLAY)
    }

    private fun gameplayRoute(flow: GameFlow, sessionId: String): AppRoute.Gameplay =
        AppRoute.Gameplay(
            GameLaunchContext(
                contractVersion = 1,
                sessionId = sessionId,
                gameId = "tracer",
                flow = flow,
                mode = if (flow == GameFlow.MULTIPLAYER) MultiplayerMode.NO_TEAMS else null,
                level = 1,
                difficulty = "contract",
                activePlayers = if (flow == GameFlow.MULTIPLAYER) {
                    listOf(
                        ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT),
                        ActivePlayer("P2", PlayerCorner.TOP_LEFT)
                    )
                } else {
                    listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT))
                },
                currentRound = 1,
                totalRounds = 1,
                seed = 1L
            )
        )
}
