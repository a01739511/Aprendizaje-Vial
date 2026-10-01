package mx.tec.a01739511.aprendizajevial.ui.intro

import org.junit.Assert.assertEquals
import org.junit.Test

class FundacionAdoIntroLayoutPolicyTest {
    @Test
    fun compactLandscapeIntroFitsTheFullSixteenByNineArtwork() {
        val fit = FundacionAdoIntroLayoutPolicy.fit(width = 640f, height = 360f)

        assertEquals(1f / 3f, fit.scale, 0.000001f)
        assertEquals(0f, fit.offsetX, 0f)
        assertEquals(0f, fit.offsetY, 0f)
    }

    @Test
    fun widerWindowCentersTheUncroppedArtworkWithinItsHeight() {
        val fit = FundacionAdoIntroLayoutPolicy.fit(width = 1_280f, height = 800f)

        assertEquals(2f / 3f, fit.scale, 0.000001f)
        assertEquals(0f, fit.offsetX, 0f)
        assertEquals(40f, fit.offsetY, 0.0001f)
    }
}
