package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private const val SourceSize = 252f
private const val DashedRadius = 226f
private const val DashLength = 13f
private const val GapLength = 17f
private const val DashStrokeWidth = 7f

/**
 * Native rendering of cuarto-círculo.svg.
 *
 * The solid geometry is an Android VectorDrawable. The source SVG's dashed
 * arc is drawn on top with Compose's native PathEffect because VectorDrawable
 * has no portable stroke-dash attribute on the supported API range.
 */
@Composable
fun CornerQuarter(
    @DrawableRes vectorResource: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    mirrorX: Boolean = false,
    mirrorY: Boolean = false,
    exitProgress: Float = 0f,
    exitDirectionX: Int = 0,
    exitDirectionY: Int = 0,
    visible: Boolean = true,
    enabled: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    if (!visible) return
    val travelPx = with(LocalDensity.current) { size.toPx() * 1.20f }
    Box(
        modifier = modifier
            .interactiveClickable(enabled = enabled && onClick != null) { onClick?.invoke() }
            .size(size)
            .graphicsLayer {
                scaleX = if (mirrorX) -1f else 1f
                scaleY = if (mirrorY) -1f else 1f
                translationX = travelPx * exitProgress * exitDirectionX
                translationY = travelPx * exitProgress * exitDirectionY
            }
    ) {
        Image(
            painter = painterResource(vectorResource),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        Canvas(Modifier.fillMaxSize()) {
            drawSourceDashedArc()
        }
    }
}

private fun DrawScope.drawSourceDashedArc() {
    val scale = size.minDimension / SourceSize
    val radius = DashedRadius * scale
    val path = Path().apply {
        arcTo(
            // SVG's arc is centered at the corner (0, 0), not at the
            // center of the vector's square bounds.
            rect = Rect(-radius, -radius, radius, radius),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = true
        )
    }
    drawPath(
        path = path,
        color = AdoWhite,
        style = Stroke(
            width = DashStrokeWidth * scale,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(
                intervals = floatArrayOf(DashLength * scale, GapLength * scale)
            )
        )
    )
}

@Composable
fun BoxScope.HomeCornerQuarters(
    size: Dp,
    topStartExitProgress: Float = 0f,
    topEndExitProgress: Float = 0f,
    bottomEndExitProgress: Float = 0f,
    bottomStartExitProgress: Float = 0f,
    visibleCorners: Set<PlayerCorner> = PlayerCorner.values().toSet(),
    enabledCorners: Set<PlayerCorner> = emptySet(),
    onCornerClick: (PlayerCorner) -> Unit = {}
) {
    CornerQuarter(
        vectorResource = mx.tec.a01739511.aprendizajevial.R.drawable.quarter_corner_red,
        size = size,
        modifier = Modifier.align(androidx.compose.ui.Alignment.TopStart),
        exitProgress = topStartExitProgress,
        exitDirectionX = -1,
        exitDirectionY = -1,
        visible = PlayerCorner.TOP_LEFT in visibleCorners,
        enabled = PlayerCorner.TOP_LEFT in enabledCorners,
        onClick = { onCornerClick(PlayerCorner.TOP_LEFT) }
    )
    CornerQuarter(
        vectorResource = mx.tec.a01739511.aprendizajevial.R.drawable.quarter_corner_purple,
        size = size,
        modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd),
        mirrorX = true,
        exitProgress = topEndExitProgress,
        exitDirectionX = 1,
        exitDirectionY = -1,
        visible = PlayerCorner.TOP_RIGHT in visibleCorners,
        enabled = PlayerCorner.TOP_RIGHT in enabledCorners,
        onClick = { onCornerClick(PlayerCorner.TOP_RIGHT) }
    )
    CornerQuarter(
        vectorResource = mx.tec.a01739511.aprendizajevial.R.drawable.quarter_corner_red_light,
        size = size,
        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomStart),
        mirrorY = true,
        exitProgress = bottomStartExitProgress,
        exitDirectionX = -1,
        exitDirectionY = 1,
        visible = PlayerCorner.BOTTOM_LEFT in visibleCorners,
        enabled = PlayerCorner.BOTTOM_LEFT in enabledCorners,
        onClick = { onCornerClick(PlayerCorner.BOTTOM_LEFT) }
    )
    CornerQuarter(
        vectorResource = mx.tec.a01739511.aprendizajevial.R.drawable.quarter_corner_purple_light,
        size = size,
        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd),
        mirrorX = true,
        mirrorY = true,
        exitProgress = bottomEndExitProgress,
        exitDirectionX = 1,
        exitDirectionY = 1,
        visible = PlayerCorner.BOTTOM_RIGHT in visibleCorners,
        enabled = PlayerCorner.BOTTOM_RIGHT in enabledCorners,
        onClick = { onCornerClick(PlayerCorner.BOTTOM_RIGHT) }
    )
}
