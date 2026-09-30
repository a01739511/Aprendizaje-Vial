package mx.tec.a01739511.aprendizajevial.core.audio

import android.content.Context
import android.media.MediaPlayer

/** Resource-backed output; null resources deliberately resolve to silence. */
class AndroidSessionAudioOutput(
    context: Context,
    private val catalog: AudioCatalog
) : SessionAudioOutput {
    private companion object {
        const val MUSIC_GAIN = 0.6f
    }

    private val appContext = context.applicationContext
    private var musicPlayer: MediaPlayer? = null
    private var musicTrackId: String? = null
    private var musicVolume = 1f
    private var completionListener: () -> Unit = {}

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
        val player = runCatching { MediaPlayer.create(appContext, resourceId) }.getOrNull()
            ?: return
        player.setOnCompletionListener { player.release() }
        player.start()
    }

    override fun setMusicCompletionListener(listener: () -> Unit) {
        completionListener = listener
    }

    override fun release() {
        releaseMusicPlayer()
    }

    private fun releaseMusicPlayer() {
        musicPlayer?.let { player ->
            runCatching { player.release() }
        }
        musicPlayer = null
        musicTrackId = null
    }
}
