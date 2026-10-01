package mx.tec.a01739511.aprendizajevial.core.runtime

import mx.tec.a01739511.aprendizajevial.core.audio.AudioPlaylist
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSessionController
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSfx
import mx.tec.a01739511.aprendizajevial.core.audio.AudioTrack
import mx.tec.a01739511.aprendizajevial.core.audio.SessionAudioOutput
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowController
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppExecutionStateTest {
    @Test
    fun newExecutionStartsWithFreshProgressCupAndAudioState() {
        val firstExecution = AppExecutionState()

        assertEquals(0, firstExecution.individualPlaceProgression.maxLevelCompleted("G2"))
        assertTrue(firstExecution.individualPlaceProgression.completeLevel("G2", 1))
        val cup = CupFlowController.start(
            sessionId = "cup-one",
            configuration = configureMultiplayerGame(
                playerCount = 2,
                mode = MultiplayerMode.NO_TEAMS,
                totalRounds = 1
            ),
            roundGameIds = listOf("cruza-calle")
        )
        firstExecution.cupControllerState.value = cup

        val firstAudio = firstExecution.audioControllerOrCreate(::newAudioController)
        firstAudio.toggleMusic()
        assertFalse(firstAudio.isMusicEnabled)
        assertSame(firstAudio, firstExecution.audioControllerOrCreate(::newAudioController))

        val newExecution = AppExecutionState()

        assertNotEquals(firstExecution.namespace, newExecution.namespace)
        assertEquals(0, newExecution.individualPlaceProgression.maxLevelCompleted("G2"))
        assertNull(newExecution.cupControllerState.value)
        val freshAudio = newExecution.audioControllerOrCreate(::newAudioController)
        assertNotSame(firstAudio, freshAudio)
        assertTrue(freshAudio.isMusicEnabled)
    }

    private fun newAudioController() = AudioSessionController(
        playlist = AudioPlaylist(listOf(AudioTrack("track")), seed = 1L),
        output = SilentSessionAudioOutput()
    )
}

private class SilentSessionAudioOutput : SessionAudioOutput {
    override fun playMusic(track: AudioTrack, startPositionMillis: Long) = Unit

    override fun pauseMusic(): Long = 0L

    override fun setMusicVolume(volume: Float) = Unit

    override fun playSfx(effect: AudioSfx) = Unit

    override fun setMusicCompletionListener(listener: () -> Unit) = Unit

    override fun release() = Unit
}
