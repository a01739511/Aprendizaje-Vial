package mx.tec.a01739511.aprendizajevial.ui.home

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import java.lang.Math.floorMod
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpPatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.PatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoHomeBackground
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoHomeMask
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRedLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

@Composable
fun MobilityBackground(
    modifier: Modifier = Modifier,
    animatePattern: Boolean = true,
    showFocusMask: Boolean = false,
    patternDiagnosticRecorder: PatternDiagnosticRecorder = NoOpPatternDiagnosticRecorder,
    diagnosticScreen: String = "UNKNOWN",
    animationProfile: AnimationProfile = AnimationProfile.FULL
) {
    val context = LocalContext.current
    val officialIcons = remember {
        listOf(
            R.drawable.ado_desafio,
            R.drawable.ado_enfoque,
            R.drawable.ado_accion,
            R.drawable.ado_resultados
        ).map { BitmapFactory.decodeResource(context.resources, it).asImageBitmap() }
    }
    // The artwork repeats every four tiles because the icon sequence has four
    // items. Animating exactly that period makes the restart frame identical
    // to the first frame, so no seam can be seen at any point in the loop.
    val patternPeriodTiles = officialIcons.size.toFloat()
    val patternAnimationEnabled = animatePattern && animationProfile != AnimationProfile.OFF
    val animatedPhaseState = if (patternAnimationEnabled) {
        val transition = rememberInfiniteTransition(label = "mobility-pattern")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = patternPeriodTiles,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    // 50% faster than the previous speed: the same four-tile period
                    // completes in 16 seconds while retaining the exact seamless endpoint.
                    durationMillis = (4000 * officialIcons.size).coerceAtLeast(4000),
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "mobility-pattern-phase"
        )
    } else {
        null
    }
    val phaseTiles = animatedPhaseState?.value ?: 0f

    // Diagnostic-only observation follows the animated state itself. A Canvas
    // draw callback is not guaranteed to run for every animation invalidation,
    // so observing snapshot changes is required to distinguish continuity from
    // a reset when a screen instance is recreated.
    if (patternDiagnosticRecorder !== NoOpPatternDiagnosticRecorder) {
        LaunchedEffect(patternDiagnosticRecorder, diagnosticScreen, patternAnimationEnabled) {
            snapshotFlow { animatedPhaseState?.value ?: 0f }
                .collect { phase ->
                    patternDiagnosticRecorder.patternPhaseObserved(
                        screen = diagnosticScreen,
                        phaseTiles = phase,
                        animationEnabled = patternAnimationEnabled,
                        timestampNanos = System.nanoTime()
                    )
                }
        }
    }

    Canvas(modifier.fillMaxSize()) {
        drawRect(AdoHomeBackground)
        val tile = 92.dp.toPx()
        val offset = -phaseTiles * tile
        val visibleColumns = ceil(size.width / tile).toInt() + 2
        val rows = (size.height / tile).toInt() + 2
        for (row in 0 until rows) {
            // Start one full pattern period off-screen so staggered rows never
            // expose a gap at the left edge while the pattern is moving.
            for (column in -officialIcons.size until visibleColumns + officialIcons.size) {
                val left = column * tile + offset + if (row % 2 == 0) 0f else tile / 2f
                val top = row * tile - tile * .15f
                drawRoundRect(
                    color = AdoPurple.copy(alpha = .13f),
                    topLeft = Offset(left + tile * .12f, top + tile * .12f),
                    size = Size(tile * .70f, tile * .70f),
                    cornerRadius = CornerRadius(tile * .12f)
                )
                val image = officialIcons[floorMod(row * visibleColumns + column, officialIcons.size)]
                val maxIconSize = tile * .48f
                val imageScale = minOf(maxIconSize / image.width, maxIconSize / image.height)
                val imageWidth = (image.width * imageScale).toInt().coerceAtLeast(1)
                val imageHeight = (image.height * imageScale).toInt().coerceAtLeast(1)
                drawImage(
                    image = image,
                    dstOffset = IntOffset(
                        (left + (tile - imageWidth) / 2f).toInt(),
                        (top + (tile - imageHeight) / 2f).toInt()
                    ),
                    dstSize = IntSize(imageWidth, imageHeight),
                    // 35% relative increase over the previous .288f opacity.
                    // The radial focus veil below is the mask and remains unchanged.
                    alpha = .3888f,
                    colorFilter = ColorFilter.tint(
                        if ((row + column) % 5 == 0) AdoRedLight else AdoPurpleLight
                    )
                )
            }
        }

        if (showFocusMask) {
            // Pure radial focus veil: no rectangular panel or border. The center is
            // readable while the animated pattern naturally returns toward the edges.
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AdoHomeMask.copy(alpha = .975f),
                        AdoHomeMask.copy(alpha = .91f),
                        AdoHomeMask.copy(alpha = .58f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * .50f, size.height * .48f),
                    radius = maxOf(size.width, size.height) * .374f
                )
            )
        }

    }
}
