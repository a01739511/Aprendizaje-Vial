package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Popup-specific compact profile for its denser vertical header and level layout. */
internal object IndividualPlacePopupLayoutPolicy {
    const val COMPACT_HEIGHT_LIMIT_DP = 500

    fun isCompact(maxHeight: Dp): Boolean = maxHeight < COMPACT_HEIGHT_LIMIT_DP.dp
}
