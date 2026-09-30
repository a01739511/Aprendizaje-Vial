package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private val GuidanceCharacterWidth = 64.dp
private val GuidanceCharacterHeight = 82.dp
private val GuidanceItemGap = 6.dp
private val GuidanceBubbleWidth = 220.dp
private val GuidancePointerWidth = 18.dp
private val GuidancePointerHeight = 10.dp

/** A non-modal speech guide positioned toward an anchor measured in root coordinates. */
@Composable
fun AnchoredNonModalGuidance(
    visible: Boolean,
    message: String,
    characterPainter: Painter,
    characterContentDescription: String?,
    anchorBoundsInRoot: Rect,
    animationProfile: AnimationProfile,
    onGuideBoundsInRoot: (Rect?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var viewportBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var bubbleHeightPx by remember(message) { mutableIntStateOf(0) }

    val transition = animationProfile.resolve(AnimationTokens.MiniGamePlayGuidanceTransition)
    val transitionDistancePx = with(density) { transition.distance.dp.roundToPx() }

    LaunchedEffect(visible) {
        if (!visible) onGuideBoundsInRoot(null)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { viewportBoundsInRoot = it.boundsInRoot() }
    ) {
        val viewportWidthPx = constraints.maxWidth.coerceAtLeast(0)
        val viewportHeightPx = constraints.maxHeight.coerceAtLeast(0)
        val viewport = viewportBoundsInRoot
        val viewportLeftInRoot = viewport?.left ?: 0f
        val viewportTopInRoot = viewport?.top ?: 0f
        val bubbleWidthPx = with(density) { GuidanceBubbleWidth.roundToPx() }
            .coerceAtMost(viewportWidthPx)
        val bubbleHeight = bubbleHeightPx.coerceAtMost(viewportHeightPx)
        val pointerWidthPx = with(density) { GuidancePointerWidth.roundToPx() }
            .coerceAtMost(viewportWidthPx)
        val pointerHeightPx = with(density) { GuidancePointerHeight.roundToPx() }
            .coerceAtMost(viewportHeightPx)
        val characterWidthPx = with(density) { GuidanceCharacterWidth.roundToPx() }
            .coerceAtMost(viewportWidthPx)
        val characterHeightPx = with(density) { GuidanceCharacterHeight.roundToPx() }
            .coerceAtMost(viewportHeightPx)
        val itemGapPx = with(density) { GuidanceItemGap.roundToPx() }

        val anchorCenterX = (anchorBoundsInRoot.center.x - viewportLeftInRoot)
            .coerceIn(pointerWidthPx / 2f, (viewportWidthPx - pointerWidthPx / 2f).coerceAtLeast(0f))
        val pointerLeft = (anchorCenterX - pointerWidthPx / 2f).roundToInt()
            .coerceIn(0, (viewportWidthPx - pointerWidthPx).coerceAtLeast(0))
        val anchorTop = (anchorBoundsInRoot.top - viewportTopInRoot)
            .coerceIn(0f, viewportHeightPx.toFloat())
        val anchorBottom = (anchorBoundsInRoot.bottom - viewportTopInRoot)
            .coerceIn(0f, viewportHeightPx.toFloat())

        val pointerTopAbove = anchorTop.roundToInt() - pointerHeightPx
        val hasRoomAbove = pointerTopAbove - bubbleHeight >= 0
        val hasRoomBelow = viewportHeightPx - anchorBottom.roundToInt() >=
            pointerHeightPx + bubbleHeight
        val pointsDown = hasRoomAbove || !hasRoomBelow
        val pointerTop = if (pointsDown) {
            pointerTopAbove.coerceIn(0, (viewportHeightPx - pointerHeightPx).coerceAtLeast(0))
        } else {
            anchorBottom.roundToInt().coerceIn(0, (viewportHeightPx - pointerHeightPx).coerceAtLeast(0))
        }
        val bubbleTop = if (pointsDown) {
            (pointerTop - bubbleHeight).coerceAtLeast(0)
        } else {
            (pointerTop + pointerHeightPx).coerceAtMost((viewportHeightPx - bubbleHeight).coerceAtLeast(0))
        }
        val bubbleLeft = (anchorCenterX - bubbleWidthPx / 2f).roundToInt()
            .coerceIn(0, (viewportWidthPx - bubbleWidthPx).coerceAtLeast(0))

        val characterLeft = when {
            bubbleLeft >= characterWidthPx + itemGapPx -> bubbleLeft - characterWidthPx - itemGapPx
            bubbleLeft + bubbleWidthPx + itemGapPx + characterWidthPx <= viewportWidthPx ->
                bubbleLeft + bubbleWidthPx + itemGapPx
            else -> (bubbleLeft - characterWidthPx - itemGapPx)
                .coerceIn(0, (viewportWidthPx - characterWidthPx).coerceAtLeast(0))
        }
        val characterBottom = if (pointsDown) pointerTop + pointerHeightPx else bubbleTop + bubbleHeight
        val characterTop = (characterBottom - characterHeightPx)
            .coerceIn(0, (viewportHeightPx - characterHeightPx).coerceAtLeast(0))

        val groupLeft = min(characterLeft, min(bubbleLeft, pointerLeft))
        val groupTop = min(characterTop, min(bubbleTop, pointerTop))
        val groupRight = max(
            characterLeft + characterWidthPx,
            max(bubbleLeft + bubbleWidthPx, pointerLeft + pointerWidthPx)
        )
        val groupBottom = max(
            characterTop + characterHeightPx,
            max(bubbleTop + bubbleHeight, pointerTop + pointerHeightPx)
        )
        val groupWidth = (groupRight - groupLeft).coerceAtLeast(0)
        val groupHeight = (groupBottom - groupTop).coerceAtLeast(0)

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier
                .offset { IntOffset(groupLeft, groupTop) }
                .zIndex(1f)
                .onGloballyPositioned {
                    onGuideBoundsInRoot(if (visible) it.boundsInRoot() else null)
                },
            enter = fadeIn(tween(transition.durationMillis)) + slideIn(
                animationSpec = tween(transition.durationMillis)
            ) {
                IntOffset(x = -transitionDistancePx, y = transitionDistancePx)
            },
            exit = fadeOut(tween(transition.durationMillis)) + slideOut(
                animationSpec = tween(transition.durationMillis)
            ) {
                IntOffset(x = -transitionDistancePx, y = transitionDistancePx)
            }
        ) {
            Box(
                modifier = Modifier.size(
                    width = with(density) { groupWidth.toDp() },
                    height = with(density) { groupHeight.toDp() }
                )
            ) {
                Image(
                    painter = characterPainter,
                    contentDescription = characterContentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .offset { IntOffset(characterLeft - groupLeft, characterTop - groupTop) }
                        .size(GuidanceCharacterWidth, GuidanceCharacterHeight)
                        .testTag("anchored-guidance-character")
                )

                Surface(
                    modifier = Modifier
                        .offset { IntOffset(bubbleLeft - groupLeft, bubbleTop - groupTop) }
                        .width(with(density) { bubbleWidthPx.toDp() })
                        .onGloballyPositioned {
                            if (bubbleHeightPx != it.size.height) bubbleHeightPx = it.size.height
                        }
                        .testTag("anchored-guidance-bubble"),
                    shape = RoundedCornerShape(16.dp),
                    color = AdoWhite,
                    border = BorderStroke(1.dp, AdoPurpleDeep.copy(alpha = .18f)),
                    shadowElevation = 5.dp
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = AdoInk,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 3
                    )
                }

                Canvas(
                    modifier = Modifier
                        .offset { IntOffset(pointerLeft - groupLeft, pointerTop - groupTop) }
                        .size(GuidancePointerWidth, GuidancePointerHeight)
                        .testTag("anchored-guidance-pointer")
                ) {
                    val pointer = Path().apply {
                        if (pointsDown) {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width / 2f, size.height)
                        } else {
                            moveTo(0f, size.height)
                            lineTo(size.width, size.height)
                            lineTo(size.width / 2f, 0f)
                        }
                        close()
                    }
                    drawPath(pointer, color = AdoWhite)
                }
            }
        }
    }
}
