package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRouteTest {
    @Test
    fun typedGameplayAndRecapRoutesPreserveTheirPayloadsAndBackStack() {
        val context = GameLaunchContext(
            contractVersion = 1,
            sessionId = "session-1",
            gameId = "cruza-calle",
            flow = GameFlow.INDIVIDUAL,
            mode = null,
            level = 1,
            difficulty = "calm",
            activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
            currentRound = 1,
            totalRounds = 1,
            seed = 7L
        )
        val gameplay = AppRoute.Gameplay(context)
        val recap = AppRoute.Recap(
            sessionId = "session-1",
            result = GameResult.completed("session-1", "cruza-calle")
        )
        val navigator: AppNavigator = DefaultAppNavigator()

        navigator.navigate(gameplay)
        assertEquals(AppDestination.GAMEPLAY, navigator.currentDestination.value)
        assertEquals(gameplay, navigator.currentRoute.value)

        navigator.navigate(recap)
        assertEquals(AppDestination.RECAP, navigator.currentDestination.value)
        assertEquals(recap, navigator.currentRoute.value)

        assertTrue(navigator.back())
        assertEquals(gameplay, navigator.currentRoute.value)

        val restored = DefaultAppNavigator(snapshot = navigator.snapshot())
        assertEquals(gameplay, restored.currentRoute.value)
    }
}
