package mx.tec.a01739511.aprendizajevial.ui.home.map

import androidx.compose.ui.unit.dp
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics

enum class IndividualMapTitlePlacement {
    CENTER,
    AFTER_BACK
}

data class IndividualMapChromeLayout(
    val titlePlacement: IndividualMapTitlePlacement,
    val titleStartInsetDp: Double,
    val titleWidthDp: Double,
    val titleTopInsetDp: Double,
    val titleHeightDp: Double
)

object IndividualMapChromeLayoutPolicy {
    fun resolve(
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        density: Double
    ): IndividualMapChromeLayout? {
        if (
            viewportWidthPx <= 0 ||
            viewportHeightPx <= 0 ||
            !density.isFinite() ||
            density <= 0.0
        ) {
            return null
        }

        val viewportWidthDp = viewportWidthPx / density
        val viewportHeightDp = viewportHeightPx / density
        val responsive = appResponsiveMetrics(
            maxWidth = viewportWidthDp.dp,
            maxHeight = viewportHeightDp.dp
        )
        val titleWidthDp = if (responsive.isCompact) 220.0 else 300.0
        val titleHeightDp = if (responsive.isCompact) 40.0 else 52.0
        val rowHeightDp = if (responsive.isCompact) 44.0 else 56.0
        val titleTopInsetDp = responsive.topGutter.value +
            (rowHeightDp - titleHeightDp) / 2.0

        val titlePlacement = if (
            viewportWidthPx.toDouble() / viewportHeightPx >= ULTRA_WIDE_ASPECT_RATIO
        ) {
            IndividualMapTitlePlacement.AFTER_BACK
        } else {
            IndividualMapTitlePlacement.CENTER
        }
        val titleStartInsetDp = if (titlePlacement == IndividualMapTitlePlacement.AFTER_BACK) {
            responsive.horizontalGutter.value +
                (if (responsive.isCompact) COMPACT_BACK_BUTTON_DP else REGULAR_BACK_BUTTON_DP) +
                TITLE_GAP_DP
        } else {
            (viewportWidthDp - titleWidthDp) / 2.0
        }

        return IndividualMapChromeLayout(
            titlePlacement = titlePlacement,
            titleStartInsetDp = titleStartInsetDp,
            titleWidthDp = titleWidthDp,
            titleTopInsetDp = titleTopInsetDp,
            titleHeightDp = titleHeightDp
        )
    }

    private const val ULTRA_WIDE_ASPECT_RATIO = 2.0
    private const val COMPACT_BACK_BUTTON_DP = 44.0
    private const val REGULAR_BACK_BUTTON_DP = 58.0
    private const val TITLE_GAP_DP = 8.0
}
