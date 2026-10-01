package mx.tec.a01739511.aprendizajevial.core.audio

import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute

/** Maps the visible app route to the audio policy destination selected by the app root. */
fun audioDestinationFor(destination: AppDestination, route: AppRoute): AudioDestination =
    when (destination) {
        AppDestination.HOME -> AudioDestination.HOME
        AppDestination.MULTIPLAYER_SETUP -> AudioDestination.MULTIPLAYER_SETUP
        AppDestination.MINIGAMES -> AudioDestination.MINIGAMES
        AppDestination.STORE -> AudioDestination.STORE
        AppDestination.INDIVIDUAL_MAP -> AudioDestination.INDIVIDUAL_MAP
        AppDestination.GAMEPLAY -> if (
            (route as? AppRoute.Gameplay)?.context?.flow == GameFlow.MULTIPLAYER
        ) {
            AudioDestination.CUP_GAMEPLAY
        } else {
            AudioDestination.INDIVIDUAL_GAMEPLAY
        }
    }
