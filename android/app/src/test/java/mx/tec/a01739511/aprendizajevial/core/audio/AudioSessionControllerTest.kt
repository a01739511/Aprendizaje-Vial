package mx.tec.a01739511.aprendizajevial.core.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSessionControllerTest {
    @Test
    fun transitionActivityIsPublishedOnlyWhileFrameAdvancementIsNeeded() {
        val controller = AudioSessionController(
            playlist = AudioPlaylist(emptyList(), seed = 1L),
            output = RecordingAudioOutput()
        )

        assertFalse(controller.musicTransitionActive.value)
        val initialRequest = controller.musicTransitionRequest.value

        controller.toggleMusic()
        assertTrue(controller.musicTransitionActive.value)
        assertEquals(initialRequest + 1L, controller.musicTransitionRequest.value)
        controller.advanceMusicTransition(500L)
        assertFalse(controller.musicTransitionActive.value)

        controller.toggleMusic()
        assertTrue(controller.musicTransitionActive.value)
        assertEquals(initialRequest + 2L, controller.musicTransitionRequest.value)
        controller.advanceMusicTransition(100L)
        controller.toggleMusic()
        assertTrue(controller.musicTransitionActive.value)
        assertEquals(initialRequest + 3L, controller.musicTransitionRequest.value)
        controller.setAnimationProfile(mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile.OFF)
        assertFalse(controller.musicTransitionActive.value)
    }

    @Test
    fun mutingFadesVolumeWithoutPausingOrRestartingAndSpamReversesFromCurrentProgress() {
        val output = RecordingAudioOutput()
        val controller = AudioSessionController(
            playlist = AudioPlaylist(listOf(AudioTrack("track-a")), seed = 1L),
            output = output
        )
        controller.onLifecycleResumed()
        controller.startAfterIntro()

        controller.toggleMusic()
        controller.advanceMusicTransition(150L)
        assertEquals(.5f, controller.musicProgress.value, 0.0001f)
        assertEquals(.5f, output.musicVolumes.last(), 0.0001f)
        assertTrue(controller.isPlaying)
        assertEquals(0, output.pauseCalls)
        assertEquals(1, output.playPositions.size)

        controller.toggleMusic()
        assertEquals(.5f, output.musicVolumes.last(), 0.0001f)
        controller.advanceMusicTransition(75L)
        assertEquals(.8536f, output.musicVolumes.last(), 0.0002f)
        controller.advanceMusicTransition(75L)
        assertEquals(1f, output.musicVolumes.last(), 0.0001f)
        assertTrue(controller.isMusicEnabled)

        controller.toggleMusic()
        controller.advanceMusicTransition(300L)
        assertEquals(0f, output.musicVolumes.last(), 0.0001f)
        assertFalse(controller.isMusicEnabled)
    }

    @Test
    fun emptyCatalogIsAControlledSilentFallback() {
        val output = RecordingAudioOutput()
        val controller = AudioSessionController(
            playlist = AudioPlaylist(emptyList(), seed = 1L),
            output = output
        )

        controller.onLifecycleResumed()
        controller.playSfx(AudioSfx.NAVIGATE)
        controller.startAfterIntro()

        assertFalse(controller.isPlaying)
        assertTrue(output.playPositions.isEmpty())
        assertTrue(output.sfx.isEmpty())
    }

    @Test
    fun playlistStartsAfterIntroAndStopsForGameplayAndCupDestinations() {
        val output = RecordingAudioOutput()
        val controller = AudioSessionController(
            playlist = AudioPlaylist(listOf(AudioTrack("track-a")), seed = 1L),
            output = output
        )

        controller.onLifecycleResumed()
        controller.startAfterIntro()
        assertTrue(controller.isPlaying)

        controller.setDestination(AudioDestination.INDIVIDUAL_GAMEPLAY)
        assertFalse(controller.isPlaying)
        controller.setDestination(AudioDestination.CUP_GAMEPLAY)
        assertFalse(controller.isPlaying)
        controller.setDestination(AudioDestination.HOME)
        assertTrue(controller.isPlaying)
    }

    @Test
    fun musicPolicyIsExplicitForEveryDestination() {
        val controller = AudioSessionController(
            playlist = AudioPlaylist(listOf(AudioTrack("track-a")), seed = 1L),
            output = RecordingAudioOutput()
        )
        val musicDestinations = setOf(
            AudioDestination.HOME,
            AudioDestination.MULTIPLAYER_SETUP,
            AudioDestination.MINIGAMES,
            AudioDestination.STORE,
            AudioDestination.INDIVIDUAL_MAP
        )
        controller.onLifecycleResumed()
        controller.startAfterIntro()

        AudioDestination.entries.forEach { destination ->
            controller.setDestination(destination)
            assertEquals(
                "Unexpected music policy for $destination",
                destination in musicDestinations,
                controller.isPlaying
            )
        }
    }

    @Test
    fun lifecyclePauseResumesTheSamePositionAndDisabledMusicSuppressesSfx() {
        val output = RecordingAudioOutput()
        val controller = AudioSessionController(
            playlist = AudioPlaylist(listOf(AudioTrack("track-a")), seed = 1L),
            output = output
        )
        controller.onLifecycleResumed()
        controller.startAfterIntro()

        controller.onLifecyclePaused()
        assertFalse(controller.isPlaying)
        assertTrue(controller.currentPositionMillis == 321L)
        controller.onLifecycleResumed()
        assertTrue(controller.isPlaying)
        assertTrue(output.playPositions.contains(321L))

        controller.playSfx(AudioSfx.CONFIRM)
        assertTrue(output.sfx == listOf(AudioSfx.CONFIRM))
        controller.toggleMusic()
        controller.playSfx(AudioSfx.RESULT)
        assertTrue(output.sfx == listOf(AudioSfx.CONFIRM))
    }

    @Test
    fun rapidButtonSoundRequestsAreForwardedWithoutControllerTruncation() {
        val output = RecordingAudioOutput()
        val controller = AudioSessionController(
            playlist = AudioPlaylist(emptyList(), seed = 1L),
            output = output
        )
        controller.onLifecycleResumed()
        controller.startAfterIntro()

        repeat(40) { controller.playSfx(AudioSfx.CONFIRM) }

        assertEquals(40, output.sfx.size)
        assertTrue(output.sfx.all { it == AudioSfx.CONFIRM })
    }
}

private class RecordingAudioOutput : SessionAudioOutput {
    val playPositions = mutableListOf<Long>()
    val sfx = mutableListOf<AudioSfx>()
    val musicVolumes = mutableListOf<Float>()
    var pauseCalls = 0

    override fun playMusic(track: AudioTrack, startPositionMillis: Long) {
        playPositions += startPositionMillis
    }

    override fun pauseMusic(): Long {
        pauseCalls += 1
        return 321L
    }

    override fun setMusicVolume(volume: Float) {
        musicVolumes += volume
    }

    override fun playSfx(effect: AudioSfx) {
        sfx += effect
    }

    override fun setMusicCompletionListener(listener: () -> Unit) = Unit

    override fun release() = Unit
}
