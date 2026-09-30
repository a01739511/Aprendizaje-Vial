package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class MiniGameColorTest {
    @Test
    fun argbLongIsConvertedToAnSrgbColorWithoutTreatingItAsPackedComposeColor() {
        assertEquals(
            Color(0xFF1B2DBA.toInt()),
            miniGameAccentColor(0xFF1B2DBAL)
        )
    }
}
