package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult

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

    data class Recap(
        val sessionId: String,
        val result: GameResult? = null
    ) : AppRoute {
        override val destination: AppDestination = AppDestination.RECAP

        init {
            require(sessionId.isNotBlank()) { "Recap session id cannot be blank." }
            require(result == null || result.sessionId == sessionId) {
                "Recap result must belong to the recap session."
            }
        }
    }

    companion object {
        fun forDestination(destination: AppDestination): AppRoute =
            Standard(destination)
    }
}
