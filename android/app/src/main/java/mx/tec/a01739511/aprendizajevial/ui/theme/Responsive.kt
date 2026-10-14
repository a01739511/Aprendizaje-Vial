package mx.tec.a01739511.aprendizajevial.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shared landscape metrics; compact applies below 760 dp wide or 460 dp tall. */
data class AppResponsiveMetrics(
    val isCompact: Boolean,
    val horizontalGutter: Dp,
    val topGutter: Dp,
    val bottomGutter: Dp,
    val sectionGap: Dp,
    val cardGap: Dp,
    val controlHeight: Dp,
    val utilityButtonSize: Dp,
    val titleSize: Dp,
    val bodySize: Dp
)

fun AppResponsiveMetrics.chromeEdgeInset(): Dp =
    if (isCompact) 24.dp else horizontalGutter

fun appResponsiveMetrics(maxWidth: Dp, maxHeight: Dp): AppResponsiveMetrics {
    // Evaluate the current window dimensions so resizable surfaces can switch profiles.
    val compact = maxHeight < 460.dp || maxWidth < 760.dp
    return if (compact) {
        AppResponsiveMetrics(
            isCompact = true,
            horizontalGutter = 16.dp,
            topGutter = 8.dp,
            bottomGutter = 8.dp,
            sectionGap = 8.dp,
            cardGap = 12.dp,
            controlHeight = 52.dp,
            utilityButtonSize = 58.dp,
            titleSize = 20.dp,
            bodySize = 13.dp
        )
    } else {
        AppResponsiveMetrics(
            isCompact = false,
            horizontalGutter = 42.dp,
            topGutter = 18.dp,
            bottomGutter = 22.dp,
            sectionGap = 18.dp,
            cardGap = 36.dp,
            controlHeight = 82.dp,
            utilityButtonSize = 84.dp,
            titleSize = 28.dp,
            bodySize = 17.dp
        )
    }
}
