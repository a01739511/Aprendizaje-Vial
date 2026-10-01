package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualPlacePopupLayoutPolicyTest {
    @Test
    fun compactLayoutStartsOnlyBelowThePopupHeightCutoff() {
        assertTrue(IndividualPlacePopupLayoutPolicy.isCompact(499.dp))
        assertFalse(IndividualPlacePopupLayoutPolicy.isCompact(500.dp))
        assertFalse(IndividualPlacePopupLayoutPolicy.isCompact(501.dp))
    }
}
