package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext

/** Typed route payloads layered on top of the legacy destination enum. */
sealed interface AppRoute {
    val destination: AppDestination

    /** Existing destinations that carry no new gameplay payload. */
    data class Standard(
        override val destination: AppDestination
    ) : AppRoute

    data class Gameplay(
        val context: GameLaunchContext
    ) : AppRoute {
        override val destination: AppDestination = AppDestination.GAMEPLAY
    }

    companion object {
        fun forDestination(destination: AppDestination): AppRoute =
            Standard(destination)
    }
}
