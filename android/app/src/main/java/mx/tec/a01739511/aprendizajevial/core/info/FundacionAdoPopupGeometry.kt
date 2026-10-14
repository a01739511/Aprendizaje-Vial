package mx.tec.a01739511.aprendizajevial.core.info

import kotlin.math.abs

data class FundacionAdoPopupGeometry(
    val widthFraction: Float,
    val heightFraction: Float
) {
    init {
        require(widthFraction in 0f..1f)
        require(heightFraction in 0f..1f)
    }

    val horizontalMarginFraction: Float
        get() = (1f - widthFraction) / 2f

    val verticalMarginFraction: Float
        get() = (1f - heightFraction) / 2f

    fun hasEqualOuterMargins(): Boolean =
        abs(horizontalMarginFraction * 2f + widthFraction - 1f) < MARGIN_TOLERANCE &&
            abs(verticalMarginFraction * 2f + heightFraction - 1f) < MARGIN_TOLERANCE

    companion object {
        private const val MARGIN_TOLERANCE = 0.0001f
        private const val REGULAR_MINIMUM_DIMENSION_DP = 760f

        fun centeredButtonMarginDp(containerDp: Float, buttonDp: Float): Float {
            require(containerDp >= buttonDp)
            return (containerDp - buttonDp) / 2f
        }

        /** Keeps the full route list and external action within the expanded popup. */
        fun isCompactViewport(maxWidthDp: Float, maxHeightDp: Float): Boolean =
            maxHeightDp < REGULAR_MINIMUM_DIMENSION_DP ||
                maxWidthDp < REGULAR_MINIMUM_DIMENSION_DP

        fun forViewport(maxWidthDp: Float, maxHeightDp: Float): FundacionAdoPopupGeometry {
            val compact = isCompactViewport(maxWidthDp, maxHeightDp)
            return if (compact) {
                FundacionAdoPopupGeometry(widthFraction = .86f, heightFraction = .94f)
            } else {
                FundacionAdoPopupGeometry(widthFraction = .82f, heightFraction = .90f)
            }
        }
    }
}
