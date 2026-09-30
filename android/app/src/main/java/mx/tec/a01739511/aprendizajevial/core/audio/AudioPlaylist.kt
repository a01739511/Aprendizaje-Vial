package mx.tec.a01739511.aprendizajevial.core.audio

import kotlin.random.Random

/** Optional platform resource for one track; null means controlled silence. */
data class AudioTrack(
    val id: String,
    val resourceId: Int? = null
) {
    init {
        require(id.isNotBlank()) { "Audio track id cannot be blank." }
    }
}

/** Seeded playlist queue with no repetition before exhaustion. */
class AudioPlaylist(
    tracks: List<AudioTrack>,
    seed: Long
) {
    private val catalog = tracks.toList()
    private val random = Random(seed)
    private var remaining = mutableListOf<AudioTrack>()
    private var lastTrackId: String? = null

    init {
        require(catalog.map { it.id }.toSet().size == catalog.size) {
            "Audio track ids must be unique."
        }
    }

    fun next(): AudioTrack? {
        if (catalog.isEmpty()) return null
        if (remaining.isEmpty()) {
            remaining = catalog.shuffled(random).toMutableList()
            if (remaining.size > 1 && remaining.first().id == lastTrackId) {
                remaining[0] = remaining[1].also { remaining[1] = remaining[0] }
            }
        }
        return remaining.removeAt(0).also { lastTrackId = it.id }
    }
}
