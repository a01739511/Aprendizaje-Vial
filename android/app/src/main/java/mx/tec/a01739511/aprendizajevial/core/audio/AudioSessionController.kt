package mx.tec.a01739511.aprendizajevial.core.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.MusicMuteTransition

/** App destinations that participate in the session-audio policy. */
enum class AudioDestination {
    INTRO,
    HOME,
    MULTIPLAYER_SETUP,
    MINIGAMES,
    STORE,
    INDIVIDUAL_MAP,
    INDIVIDUAL_GAMEPLAY,
    CUP_GAMEPLAY
}

/** Centralized interaction effects. Missing resources are intentionally silent. */
enum class AudioSfx {
    NAVIGATE,
    BACK,
    CONFIRM,
    START,
    TOGGLE,
    CANCEL,
    RESULT
}

/** Optional resource catalog; the empty default is the controlled silent fallback. */
data class AudioCatalog(
    val playlist: List<AudioTrack> = emptyList(),
    val sfxResourceIds: Map<AudioSfx, Int> = emptyMap()
)

interface SessionAudioOutput {
    fun playMusic(track: AudioTrack, startPositionMillis: Long)

    /** Resumes a paused player when supported, with a safe restart fallback. */
    fun resumeMusic(track: AudioTrack, startPositionMillis: Long) =
        playMusic(track, startPositionMillis)

    fun pauseMusic(): Long

    fun setMusicVolume(volume: Float)

    fun playSfx(effect: AudioSfx)

    fun setMusicCompletionListener(listener: () -> Unit)

    fun release()
}

/** Android-owned audio state shared by every destination in one activity session. */
class AudioSessionController(
    private val playlist: AudioPlaylist,
    private val output: SessionAudioOutput,
    initialMusicEnabled: Boolean = true
) {
    private val lock = Any()
    private var destination = AudioDestination.INTRO
    private var lifecycleResumed = false
    private var startedAfterIntro = false
    private var closed = false
    private var musicEnabled = initialMusicEnabled
    private var currentTrack: AudioTrack? = null
    private var positionMillis = 0L
    private var playing = false
    private var trackPaused = false
    private var animationProfile = AnimationProfile.FULL
    private var platformTransitionProgress = 0f
    private val musicTransition = MusicMuteTransition(
        initialProgress = if (initialMusicEnabled) 0f else 1f
    )
    private val _musicEnabled = MutableStateFlow(initialMusicEnabled)
    private val _musicProgress = MutableStateFlow(musicTransition.progress)
    private val _musicTransitionActive = MutableStateFlow(musicTransition.isAnimating)
    private val _musicTransitionRequest = MutableStateFlow(0L)

    val musicEnabledState: StateFlow<Boolean> = _musicEnabled.asStateFlow()
    val musicProgress: StateFlow<Float> = _musicProgress.asStateFlow()
    val musicTransitionActive: StateFlow<Boolean> = _musicTransitionActive.asStateFlow()
    val musicTransitionRequest: StateFlow<Long> = _musicTransitionRequest.asStateFlow()

    init {
        output.setMusicCompletionListener(::onMusicCompleted)
    }

    val isMusicEnabled: Boolean
        get() = synchronized(lock) { musicEnabled }

    val isPlaying: Boolean
        get() = synchronized(lock) { playing }

    val currentTrackId: String?
        get() = synchronized(lock) { currentTrack?.id }

    val currentPositionMillis: Long
        get() = synchronized(lock) { positionMillis }

    fun startAfterIntro() = synchronized(lock) {
        if (closed) return@synchronized
        startedAfterIntro = true
        if (destination == AudioDestination.INTRO) destination = AudioDestination.HOME
        reconcileLocked()
    }

    fun setDestination(next: AudioDestination) = synchronized(lock) {
        if (closed) return@synchronized
        val returningFromGameplay = destination.isGameplay() && !next.isGameplay()
        destination = next
        if (returningFromGameplay) {
            positionMillis = 0L
            trackPaused = false
        }
        reconcileLocked()
    }

    fun onLifecycleResumed() = synchronized(lock) {
        if (closed) return@synchronized
        lifecycleResumed = true
        reconcileLocked()
    }

    fun onLifecyclePaused() = synchronized(lock) {
        if (closed) return@synchronized
        lifecycleResumed = false
        pauseLocked()
    }

    fun toggleMusic(): Boolean = setMusicEnabled(!isMusicEnabled)

    fun setMusicEnabled(enabled: Boolean): Boolean = synchronized(lock) {
        if (closed) return musicEnabled
        if (musicEnabled == enabled) return musicEnabled
        musicEnabled = enabled
        _musicEnabled.value = musicEnabled
        musicTransition.setTarget(animationProfile, musicEnabled)
        publishMusicTransitionRequestLocked()
        publishMusicProgressLocked()
        applyMusicVolumeLocked()
        reconcileLocked()
        musicEnabled
    }

    fun setAnimationProfile(profile: AnimationProfile) = synchronized(lock) {
        if (closed || profile == animationProfile) return@synchronized
        animationProfile = profile
        musicTransition.setTarget(animationProfile, musicEnabled)
        publishMusicTransitionRequestLocked()
        publishMusicProgressLocked()
        applyMusicVolumeLocked()
    }

    /** Advances the single mute transition; callers provide deterministic frame time. */
    fun advanceMusicTransition(elapsedMillis: Long) = synchronized(lock) {
        if (closed) return@synchronized
        musicTransition.advanceBy(elapsedMillis)
        publishMusicProgressLocked()
        applyMusicVolumeLocked()
    }

    /** Aligns platform music with the Android/Godot black fade, where 1 is fully black. */
    fun setPlatformTransitionProgress(progress: Float) = synchronized(lock) {
        if (closed) return@synchronized
        require(progress.isFinite() && progress in 0f..1f) {
            "Platform transition progress must be between 0 and 1."
        }
        if (platformTransitionProgress == progress) return@synchronized
        platformTransitionProgress = progress
        applyMusicVolumeLocked()
    }

    fun playSfx(effect: AudioSfx) = synchronized(lock) {
        if (!closed && startedAfterIntro && musicEnabled && lifecycleResumed) {
            output.playSfx(effect)
        }
    }

    fun close() = synchronized(lock) {
        if (closed) return@synchronized
        pauseLocked()
        closed = true
        output.release()
    }

    private fun onMusicCompleted() = synchronized(lock) {
        if (closed || !shouldPlayLocked()) return@synchronized
        playing = false
        positionMillis = 0L
        currentTrack = playlist.next()
        startCurrentTrackLocked()
    }

    private fun reconcileLocked() {
        if (shouldPlayLocked()) {
            if (currentTrack == null) currentTrack = playlist.next()
            if (!playing) startCurrentTrackLocked()
        } else {
            pauseLocked()
        }
    }

    private fun shouldPlayLocked(): Boolean =
        startedAfterIntro && lifecycleResumed &&
            destination in setOf(
                AudioDestination.HOME,
                AudioDestination.MULTIPLAYER_SETUP,
                AudioDestination.MINIGAMES,
                AudioDestination.STORE,
                AudioDestination.INDIVIDUAL_MAP
            )

    private fun startCurrentTrackLocked() {
        val track = currentTrack ?: return
        output.setMusicVolume(effectiveMusicVolumeLocked())
        if (trackPaused) {
            output.resumeMusic(track, positionMillis)
        } else {
            output.playMusic(track, positionMillis)
        }
        trackPaused = false
        playing = true
    }

    private fun publishMusicProgressLocked() {
        _musicProgress.value = musicTransition.progress
        _musicTransitionActive.value = musicTransition.isAnimating
    }

    private fun publishMusicTransitionRequestLocked() {
        _musicTransitionRequest.value += 1L
    }

    private fun applyMusicVolumeLocked() {
        if (playing) output.setMusicVolume(effectiveMusicVolumeLocked())
    }

    private fun effectiveMusicVolumeLocked(): Float =
        musicTransition.musicVolume * (1f - platformTransitionProgress)

    private fun pauseLocked() {
        if (!playing) return
        positionMillis = output.pauseMusic().coerceAtLeast(0L)
        playing = false
        trackPaused = true
    }
}

private fun AudioDestination.isGameplay(): Boolean =
    this == AudioDestination.INDIVIDUAL_GAMEPLAY || this == AudioDestination.CUP_GAMEPLAY
