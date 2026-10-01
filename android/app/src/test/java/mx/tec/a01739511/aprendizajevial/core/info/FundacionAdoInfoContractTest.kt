package mx.tec.a01739511.aprendizajevial.core.info

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FundacionAdoInfoContractTest {
    @Test
    fun externalLinkUsesTheCanonicalFundacionAdoUrl() {
        var requestedUrl: String? = null

        val result = FundacionAdoInfoContract.openCanonicalLink { url ->
            requestedUrl = url
            true
        }

        assertEquals("https://www.fundacionado.org/", requestedUrl)
        assertEquals(ExternalLinkLaunchStatus.OPENED, result.status)
    }

    @Test
    fun missingBrowserProducesAVisibleFallbackMessage() {
        val result = FundacionAdoInfoContract.openCanonicalLink { false }

        assertEquals(ExternalLinkLaunchStatus.BROWSER_UNAVAILABLE, result.status)
        assertEquals(
            FundacionAdoInfoContract.BROWSER_UNAVAILABLE_MESSAGE,
            result.visibleMessage
        )
        assertNotNull(result.visibleMessage)
    }

    @Test
    fun popupGeometryAdaptsToViewportAndKeepsOuterMarginsEqual() {
        val compact = FundacionAdoPopupGeometry.forViewport(
            maxWidthDp = 640f,
            maxHeightDp = 480f
        )
        val expanded = FundacionAdoPopupGeometry.forViewport(
            maxWidthDp = 1280f,
            maxHeightDp = 800f
        )

        assertEquals(.90f, compact.widthFraction, .0001f)
        assertEquals(.94f, compact.heightFraction, .0001f)
        assertEquals(.82f, expanded.widthFraction, .0001f)
        assertEquals(.90f, expanded.heightFraction, .0001f)
        assertEquals(.05f, compact.horizontalMarginFraction, .0001f)
        assertEquals(.03f, compact.verticalMarginFraction, .0001f)
        assertEquals(.09f, expanded.horizontalMarginFraction, .0001f)
        assertEquals(.05f, expanded.verticalMarginFraction, .0001f)
        assertTrue(compact.hasEqualOuterMargins())
        assertTrue(expanded.hasEqualOuterMargins())
    }

    @Test
    fun compactViewportKeepsItsStrictHeightAndWidthCutoffs() {
        assertTrue(FundacionAdoPopupGeometry.isCompactViewport(800f, 759f))
        assertEquals(false, FundacionAdoPopupGeometry.isCompactViewport(800f, 760f))
        assertEquals(false, FundacionAdoPopupGeometry.isCompactViewport(800f, 761f))

        assertTrue(FundacionAdoPopupGeometry.isCompactViewport(759f, 800f))
        assertEquals(false, FundacionAdoPopupGeometry.isCompactViewport(760f, 800f))
        assertEquals(false, FundacionAdoPopupGeometry.isCompactViewport(761f, 800f))
    }

    @Test
    fun closeButtonEndMarginMatchesItsCenteredTopMargin() {
        assertEquals(
            16f,
            FundacionAdoPopupGeometry.centeredButtonMarginDp(
                containerDp = 68f,
                buttonDp = 36f
            ),
            .0001f
        )
        assertEquals(
            35f,
            FundacionAdoPopupGeometry.centeredButtonMarginDp(
                containerDp = 114f,
                buttonDp = 44f
            ),
            .0001f
        )
    }
}
