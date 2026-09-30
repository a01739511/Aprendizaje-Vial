package mx.tec.a01739511.aprendizajevial.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPlaylistTest {
    @Test
    fun playlistDoesNotRepeatBeforeExhaustionAndReshufflesAfterwards() {
        val playlist = AudioPlaylist(
            tracks = listOf(
                AudioTrack("track-a"),
                AudioTrack("track-b"),
                AudioTrack("track-c")
            ),
            seed = 17L
        )

        val firstCycle = List(3) { playlist.next()!!.id }
        val secondCycle = List(3) { playlist.next()!!.id }

        assertEquals(3, firstCycle.toSet().size)
        assertEquals(3, secondCycle.toSet().size)
        assertTrue(firstCycle.toSet() == secondCycle.toSet())
        assertEquals(6, firstCycle.size + secondCycle.size)
    }
}
