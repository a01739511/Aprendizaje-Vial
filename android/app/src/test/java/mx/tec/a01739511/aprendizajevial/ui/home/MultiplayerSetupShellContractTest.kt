package mx.tec.a01739511.aprendizajevial.ui.home

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerSetupShellContractTest {
    @Test
    fun configurationAndMiniGameDestinationsShareHeaderAndMusicIdentity() {
        val configuration = multiplayerSetupShellSpec(AppDestination.MULTIPLAYER_SETUP)
        val miniGames = multiplayerSetupShellSpec(AppDestination.MINIGAMES)

        assertEquals(configuration.shellId, miniGames.shellId)
        assertEquals(configuration.musicButtonId, miniGames.musicButtonId)
        assertEquals(AppDestination.HOME, configuration.backDestination)
        assertEquals(AppDestination.MULTIPLAYER_SETUP, miniGames.backDestination)
        assertEquals("CONFIGURACIÓN DE PARTIDA", configuration.title)
        assertEquals("SELECTOR DE MINIJUEGOS", miniGames.title)
        assertNotEquals(configuration.title, miniGames.title)
    }

    @Test
    fun titleUsesAStableCenteredSlotAndContentFadeWithoutLayoutAnimation() {
        val configuration = multiplayerSetupShellSpec(AppDestination.MULTIPLAYER_SETUP)
        val miniGames = multiplayerSetupShellSpec(AppDestination.MINIGAMES)

        assertEquals("multiplayer-setup-title-slot", configuration.titleSlotId)
        assertEquals(configuration.titleSlotId, miniGames.titleSlotId)
        assertEquals(AnimationTokens.ContentFadeIn, configuration.titleFadeToken)

        val transition = multiplayerSetupHeaderTransitionSpec(AnimationProfile.FULL)
        assertTrue(transition.titleAreaIsStable)
        assertFalse(transition.animatesLayout)
        assertTrue(transition.keepsChromeVisible)
        assertEquals(220, transition.animation.durationMillis)
    }
}
