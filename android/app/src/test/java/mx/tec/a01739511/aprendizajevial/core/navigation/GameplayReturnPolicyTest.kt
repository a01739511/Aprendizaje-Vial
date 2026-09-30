package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class GameplayReturnPolicyTest {
    @Test
    fun individualResultsReturnToMapAndCupResultsEnterMandatoryRecap() {
        assertEquals(
            AppDestination.INDIVIDUAL_MAP,
            GameplayReturnPolicy.destinationFor(GameFlow.INDIVIDUAL)
        )
        assertEquals(
            AppDestination.RECAP,
            GameplayReturnPolicy.destinationFor(GameFlow.MULTIPLAYER)
        )
    }

    @Test
    fun temporaryGameplayExitReturnsIndividualToMapButKeepsMultiplayerPodium() {
        assertEquals(
            AppDestination.INDIVIDUAL_MAP,
            GameplayReturnPolicy.temporaryExitDestinationFor(GameFlow.INDIVIDUAL)
        )
        assertEquals(
            AppDestination.PODIUM,
            GameplayReturnPolicy.temporaryExitDestinationFor(GameFlow.MULTIPLAYER)
        )
    }
}
