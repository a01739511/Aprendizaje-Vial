package mx.tec.a01739511.aprendizajevial.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapMusicToggleContractTest {
    @Test
    fun mapMusicToggleIsOwnedByChromeAtBottomEndOnlyWhenChromeIsVisible() {
        val visibleChrome = individualMapChromeSpec(showChrome = true)
        val hiddenChrome = individualMapChromeSpec(showChrome = false)

        assertTrue(visibleChrome.musicToggleVisible)
        assertEquals(
            IndividualMapChromeControlAnchor.BOTTOM_END,
            visibleChrome.musicToggleAnchor
        )
        assertEquals(
            IndividualMapChromeControlOwner.GUI_CHROME,
            visibleChrome.musicToggleOwner
        )
        assertFalse(hiddenChrome.musicToggleVisible)
    }
}
