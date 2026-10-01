package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow

/** Android-owned destination after a terminal gameplay result. */
object GameplayReturnPolicy {
    fun destinationFor(flow: GameFlow): AppDestination = when (flow) {
        GameFlow.INDIVIDUAL -> AppDestination.INDIVIDUAL_MAP
        GameFlow.MULTIPLAYER -> AppDestination.MULTIPLAYER_SETUP
    }

    /** Temporary placeholder exit used until each real minigame owns its result flow. */
    fun temporaryExitDestinationFor(flow: GameFlow): AppDestination = when (flow) {
        GameFlow.INDIVIDUAL -> AppDestination.INDIVIDUAL_MAP
        GameFlow.MULTIPLAYER -> AppDestination.MULTIPLAYER_SETUP
    }
}
