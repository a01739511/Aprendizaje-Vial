package mx.tec.a01739511.aprendizajevial.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool

/** Resource-backed output; null resources deliberately resolve to silence. */
class AndroidSessionAudioOutput(
    context: Context,
    private val catalog: AudioCatalog
) : SessionAudioOutput {
    private companion object {
        const val MUSIC_GAIN = 0.6f
        const val SFX_GAIN = 0.82f
        const val MAX_SIMULTANEOUS_SFX = 32
    }

    private val appContext = context.applicationContext
    private val sfxLock = Any()
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(MAX_SIMULTANEOUS_SFX)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val soundIdByResource = mutableMapOf<Int, Int>()
    private val loadedSoundIds = mutableSetOf<Int>()
    private val pendingSoundIds = mutableSetOf<Int>()
    private var soundEffectsReleased = false
    private var musicPlayer: MediaPlayer? = null
    private var musicTrackId: String? = null
    private var musicVolume = 1f
    private var completionListener: () -> Unit = {}

    init {
        soundPool.setOnLoadCompleteListener { _, soundId, status ->
            synchronized(sfxLock) {
                if (!soundEffectsReleased && status == 0) {
                    loadedSoundIds += soundId
                    if (pendingSoundIds.remove(soundId)) playSoundLocked(soundId)
                } else if (status != 0) {
                    soundIdByResource.entries.removeAll { it.value == soundId }
                    pendingSoundIds.remove(soundId)
                }
            }
        }
        catalog.sfxResourceIds.values.distinct().forEach { resourceId ->
            val soundId = runCatching {
                soundPool.load(appContext, resourceId, 1)
            }.getOrDefault(0)
            if (soundId != 0) soundIdByResource[resourceId] = soundId
        }
    }

    override fun playMusic(track: AudioTrack, startPositionMillis: Long) {
        releaseMusicPlayer()
        val resourceId = track.resourceId ?: return
        val player = runCatching { MediaPlayer.create(appContext, resourceId) }.getOrNull()
            ?: return
        musicPlayer = player
        musicTrackId = track.id
        player.setOnCompletionListener { completionListener() }
        if (startPositionMillis > 0L) {
            player.seekTo(startPositionMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
        player.setVolume(musicVolume, musicVolume)
        player.start()
    }

    override fun resumeMusic(track: AudioTrack, startPositionMillis: Long) {
        val player = musicPlayer
        if (player == null || musicTrackId != track.id) {
            playMusic(track, startPositionMillis)
            return
        }

        val resumed = runCatching {
            if (startPositionMillis > 0L) {
                player.seekTo(startPositionMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            }
            player.setVolume(musicVolume, musicVolume)
            if (!player.isPlaying) player.start()
        }.isSuccess
        if (!resumed) playMusic(track, startPositionMillis)
    }

    override fun pauseMusic(): Long {
        val player = musicPlayer ?: return 0L
        val position = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
        if (runCatching { player.isPlaying }.getOrDefault(false)) {
            runCatching { player.pause() }
        }
        return position
    }

    override fun setMusicVolume(volume: Float) {
        require(volume in 0f..1f) { "Music volume must be between 0 and 1." }
        musicVolume = volume * MUSIC_GAIN
        musicPlayer?.setVolume(musicVolume, musicVolume)
    }

    override fun playSfx(effect: AudioSfx) {
        val resourceId = catalog.sfxResourceIds[effect] ?: return
        synchronized(sfxLock) {
            if (soundEffectsReleased) return
            val soundId = soundIdByResource[resourceId] ?: return
            if (soundId !in loadedSoundIds) pendingSoundIds += soundId
            else playSoundLocked(soundId)
        }
    }

    override fun setMusicCompletionListener(listener: () -> Unit) {
        completionListener = listener
    }

    override fun release() {
        releaseMusicPlayer()
        synchronized(sfxLock) {
            if (!soundEffectsReleased) {
                soundEffectsReleased = true
                loadedSoundIds.clear()
                pendingSoundIds.clear()
                soundIdByResource.clear()
                soundPool.release()
            }
        }
    }

    private fun releaseMusicPlayer() {
        musicPlayer?.let { player ->
            runCatching { player.release() }
        }
        musicPlayer = null
        musicTrackId = null
    }

    private fun playSoundLocked(soundId: Int) {
        runCatching {
            soundPool.play(soundId, SFX_GAIN, SFX_GAIN, 1, 0, 1f)
        }
    }
}
