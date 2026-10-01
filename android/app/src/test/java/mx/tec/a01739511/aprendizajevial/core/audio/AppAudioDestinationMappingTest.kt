package mx.tec.a01739511.aprendizajevial.core.audio

import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import org.junit.Assert.assertEquals
import org.junit.Test

class AppAudioDestinationMappingTest {
    @Test
    fun nonGameplayDestinationsMapDirectlyToAudioDestinations() {
        val mappings = mapOf(
            AppDestination.HOME to AudioDestination.HOME,
            AppDestination.MULTIPLAYER_SETUP to AudioDestination.MULTIPLAYER_SETUP,
            AppDestination.MINIGAMES to AudioDestination.MINIGAMES,
            AppDestination.STORE to AudioDestination.STORE,
            AppDestination.INDIVIDUAL_MAP to AudioDestination.INDIVIDUAL_MAP
        )

        mappings.forEach { (destination, expected) ->
            assertEquals(
                "Audio destination for $destination",
                expected,
                audioDestinationFor(destination, AppRoute.forDestination(destination))
            )
        }
    }

    @Test
    fun gameplayDestinationUsesMultiplayerFlowOnlyForCupGameplayAudio() {
        assertEquals(
            AudioDestination.CUP_GAMEPLAY,
            audioDestinationFor(
                AppDestination.GAMEPLAY,
                AppRoute.Gameplay(testContext(GameFlow.MULTIPLAYER))
            )
        )
        assertEquals(
            AudioDestination.INDIVIDUAL_GAMEPLAY,
            audioDestinationFor(
                AppDestination.GAMEPLAY,
                AppRoute.Gameplay(testContext(GameFlow.INDIVIDUAL))
            )
        )
    }

    @Test
    fun gameplayWithoutTypedGameplayRouteKeepsIndividualAudioFallback() {
        assertEquals(
            AudioDestination.INDIVIDUAL_GAMEPLAY,
            audioDestinationFor(
                AppDestination.GAMEPLAY,
                AppRoute.Standard(AppDestination.GAMEPLAY)
            )
        )
    }

    private fun testContext(flow: GameFlow): GameLaunchContext {
        val multiplayer = flow == GameFlow.MULTIPLAYER
        return GameLaunchContext(
            contractVersion = 1,
            sessionId = "audio-destination-session",
            gameId = "cruza-calle",
            flow = flow,
            mode = if (multiplayer) MultiplayerMode.NO_TEAMS else null,
            level = 1,
            difficulty = "calm",
            activePlayers = if (multiplayer) {
                listOf(
                    ActivePlayer("P1", PlayerCorner.TOP_LEFT),
                    ActivePlayer("P2", PlayerCorner.TOP_RIGHT)
                )
            } else {
                listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT))
            },
            currentRound = 1,
            totalRounds = if (multiplayer) 3 else 1,
            seed = 7L
        )
    }
}
