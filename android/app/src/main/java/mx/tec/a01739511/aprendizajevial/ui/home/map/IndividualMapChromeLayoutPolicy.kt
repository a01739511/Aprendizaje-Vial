package mx.tec.a01739511.aprendizajevial.ui.home.map

import androidx.compose.ui.unit.dp
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics
import mx.tec.a01739511.aprendizajevial.ui.theme.chromeEdgeInset

enum class IndividualMapTitlePlacement {
    CENTER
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
        val titleHeightDp = if (responsive.isCompact) 32.0 else 52.0
        val titleTopInsetDp = responsive.chromeEdgeInset().value.toDouble()
        val titlePlacement = IndividualMapTitlePlacement.CENTER
        val titleStartInsetDp = (viewportWidthDp - titleWidthDp) / 2.0

        return IndividualMapChromeLayout(
            titlePlacement = titlePlacement,
            titleStartInsetDp = titleStartInsetDp,
            titleWidthDp = titleWidthDp,
            titleTopInsetDp = titleTopInsetDp,
            titleHeightDp = titleHeightDp
        )
    }
}
