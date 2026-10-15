package mx.tec.a01739511.aprendizajevial.ui.intro

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.graphics.PathParser

internal const val FUNDACION_ADO_INTRO_DURATION_MS = 1680L
private const val TIMELINE_START_MS = 60f
private const val TIMELINE_END_MS = 1740f
private const val PURPLE = 0xFF481653
private const val RED = 0xFFD30611

internal data class FundacionAdoIntroFit(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float
)

/** Aspect-preserving fit shared by the two native intro canvases. */
internal object FundacionAdoIntroLayoutPolicy {
    private const val VIEW_WIDTH = 1_920f
    private const val VIEW_HEIGHT = 1_080f

    fun fit(width: Float, height: Float): FundacionAdoIntroFit {
        val scale = minOf(width / VIEW_WIDTH, height / VIEW_HEIGHT)
        return FundacionAdoIntroFit(
            scale = scale,
            offsetX = (width - VIEW_WIDTH * scale) / 2f,
            offsetY = (height - VIEW_HEIGHT * scale) / 2f
        )
    }
}

private data class PreparedPath(
    val path: Path,
    val fill: Color,
    val stroke: Color?,
    val strokeWidth: Float
)

private data class PreparedArtwork(
    val finalArtwork: List<PreparedPath>,
    val cleanPurple: List<Path>,
    val cleanPurpleClip: Path,
    val cleanRed: Path,
    val cleanRedCounter: Path,
    val solidRed: Path,
    val solidPurpleBottom: Path,
    val solidPurpleTop: Path
)

/**
 * Native, vector-only Fundación ADO intro.
 *
 * Replace the package declaration if necessary and copy this file together
 * with FundacionAdoVectorData.kt into the Android project.
 */
@Composable
fun FundacionAdoIntroCanvas(
    modifier: Modifier = Modifier,
    autoplay: Boolean = true,
    playbackSpeed: Float = 1f,
    holdFinalArtwork: Boolean = false,
    restartKey: Any? = Unit,
    onFinished: (() -> Unit)? = null
) {
    require(playbackSpeed.isFinite() && playbackSpeed > 0f) {
        "Intro playback speed must be positive and finite."
    }
    var elapsedMs by remember(restartKey) { mutableLongStateOf(0L) }
    val latestOnFinished by rememberUpdatedState(onFinished)
    val artwork = remember { prepareArtwork() }

    LaunchedEffect(restartKey, autoplay) {
        elapsedMs = 0L
        if (autoplay) {
            val startedAt = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val elapsed = (
                    ((now - startedAt) / 1_000_000f) * playbackSpeed
                ).toLong().coerceAtMost(FUNDACION_ADO_INTRO_DURATION_MS)
                elapsedMs = elapsed
                if (elapsed >= FUNDACION_ADO_INTRO_DURATION_MS) {
                    // Let the Canvas render its final, completely white frame
                    // before the parent replaces it with the prewarmed home.
                    withFrameNanos { }
                    break
                }
            }
            latestOnFinished?.invoke()
        }
    }

    Canvas(
        modifier
            .fillMaxSize()
            .background(Color.White)
            // The home tree is composed underneath this canvas before it is
            // shown. Own pointer input for the whole intro so taps cannot
            // activate controls that are still transparent.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        val fit = FundacionAdoIntroLayoutPolicy.fit(size.width, size.height)

        withTransform({
            translate(fit.offsetX, fit.offsetY)
            scale(fit.scale, fit.scale, pivot = Offset.Zero)
        }) {
            drawAnimation(artwork, elapsedMs.toFloat(), holdFinalArtwork)
        }
    }
}

private fun prepareArtwork(): PreparedArtwork {
    fun parsePath(data: String): Path =
        PathParser.createPathFromPathData(data)!!.asComposePath()

    fun parseColor(value: String): Color =
        if (value.isBlank() || value == "none") Color.Transparent
        else Color(AndroidColor.parseColor(value))

    return PreparedArtwork(
        finalArtwork = FundacionAdoVectorData.finalArtwork.map {
            PreparedPath(
                path = parsePath(it.d),
                fill = parseColor(it.fill),
                stroke = it.stroke.takeIf(String::isNotBlank)?.let(::parseColor),
                strokeWidth = it.strokeWidth
            )
        },
        cleanPurple = FundacionAdoVectorData.cleanPurple.map(::parsePath),
        cleanPurpleClip = Path().apply {
            fillType = PathFillType.NonZero
            moveTo(295.146f, 60.194f)
            lineTo(460.194f, 138.835f)
            lineTo(295.146f, 202.913f)
            close()
            moveTo(295.146f, 183.495f)
            lineTo(460.194f, 267.961f)
            lineTo(295.146f, 344.660f)
            close()
        },
        cleanRed = parsePath(FundacionAdoVectorData.cleanRed),
        cleanRedCounter = parsePath(FundacionAdoVectorData.cleanRedCounter),
        solidRed = Path().apply {
            moveTo(0f, 0f)
            lineTo(141f, 68f)
            lineTo(0f, 132f)
            close()
        },
        solidPurpleBottom = Path().apply {
            moveTo(0f, 0f)
            lineTo(170f, 87f)
            lineTo(0f, 166f)
            close()
        },
        solidPurpleTop = Path().apply {
            moveTo(0f, 0f)
            lineTo(170f, 81f)
            lineTo(0f, 147f)
            close()
        }
    )
}

private fun DrawScope.drawAnimation(
    artwork: PreparedArtwork,
    elapsedTime: Float,
    holdFinalArtwork: Boolean
) {
    val time = (TIMELINE_START_MS + elapsedTime).coerceAtMost(TIMELINE_END_MS)
    val topStart = 674f
    val topEnd = 930f
    val bottomDuration = 175f
    val bottomStart = topStart + (topEnd - topStart) * inverseEaseInOut(0.75f)
    val redDuration = 158f
    val redStart = bottomStart + bottomDuration * inverseEaseInOut(0.25f)
    val textEnd = redStart + redDuration

    // The regular app intro exits to white before Home appears. During the
    // gameplay handoff, keep the finished mark intact so this same layer can
    // dissolve directly over the already mounted Godot scene.
    val exit = if (holdFinalArtwork) 0f else easeInOut(remap(time, 1185f, 1740f))
    withTransform({
        translate(0f, exit * (95f * 2f / 3f))
    }) {
        val groupAlpha = 1f - exit
        val redP = easeInOut(remap(time, 70f, 553f))
        val bottomP = easeInOut(remap(time, 145f, 604f))
        val topP = easeInOut(remap(time, 187f, 646f))
        val redOpacity = remap(time, 60f, 105f) * groupAlpha
        val bottomOpacity = remap(time, 135f, 180f) * groupAlpha
        val topOpacity = remap(time, 177f, 222f) * groupAlpha

        drawSolidTriangle(
            artwork.solidRed,
            color = Color(RED),
            x = lerp(390f, 986f, redP),
            y = lerp(384f, 357f, redP),
            scale = lerp(0.08f, 1f, redP),
            alpha = redOpacity,
            wipe = easeInOut(remap(time, redStart, redStart + redDuration))
        )
        drawSolidTriangle(
            artwork.solidPurpleBottom,
            color = Color(PURPLE),
            x = lerp(410f, 814f, bottomP),
            y = lerp(470f, 403f, bottomP),
            scale = lerp(0.08f, 1f, bottomP),
            alpha = bottomOpacity,
            wipe = easeInOut(remap(time, bottomStart, bottomStart + bottomDuration))
        )
        drawSolidTriangle(
            artwork.solidPurpleTop,
            color = Color(PURPLE),
            x = lerp(400f, 814f, topP),
            y = lerp(320f, 276f, topP),
            scale = lerp(0.08f, 1f, topP),
            alpha = topOpacity,
            wipe = easeInOut(remap(time, topStart, topEnd))
        )

        val morph = remap(time, 644f, 646f)
        drawFinalArtwork(artwork.finalArtwork, morph * groupAlpha)
        drawCleanRed(artwork, morph * groupAlpha, easeInOut(remap(
            easeInOut(remap(time, redStart, redStart + redDuration)),
            0.60f,
            0.80f
        )))
        drawCleanPurple(artwork, morph * groupAlpha)

        if (morph > 0f) {
            withTransform({
                translate(510f, 214f)
                scale(1.03f, 1.03f, pivot = Offset.Zero)
            }) {
                drawRect(Color(PURPLE), Offset(436.53f, 408.1f), Size(10.63f, 61f), alpha = morph * groupAlpha)
            }
        }

        val reveal = easeInOut(remap(time, 674f, textEnd))
        drawRect(Color.White, Offset(585f, 590f), Size(535f * (1f - reveal), 180f))
        drawRect(Color.White, Offset(1120f + 275f * reveal, 590f), Size(275f * (1f - reveal), 180f))
    }
}

private fun DrawScope.drawSolidTriangle(
    path: Path,
    color: Color,
    x: Float,
    y: Float,
    scale: Float,
    alpha: Float,
    wipe: Float
) {
    val bounds = path.getBounds()
    withTransform({
        translate(x, y)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        clipRect(
            left = bounds.left + bounds.width * wipe,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom
        ) {
            drawPath(path, color.copy(alpha = alpha), style = Fill)
        }
    }
}

private fun DrawScope.drawFinalArtwork(paths: List<PreparedPath>, alpha: Float) {
    if (alpha <= 0f) return
    withTransform({
        translate(510f, 214f)
        scale(1.03f, 1.03f, pivot = Offset.Zero)
    }) {
        paths.forEach { item ->
            drawPath(item.path, item.fill.copy(alpha = alpha), style = Fill)
            if (item.stroke != null && item.strokeWidth > 0f) {
                drawPath(item.path, item.stroke.copy(alpha = alpha), style = androidx.compose.ui.graphics.drawscope.Stroke(item.strokeWidth))
            }
        }
    }
}

private fun DrawScope.drawCleanPurple(artwork: PreparedArtwork, alpha: Float) {
    if (alpha <= 0f) return
    withTransform({
        translate(510f, 214f)
        scale(1.03f, 1.03f, pivot = Offset.Zero)
    }) {
        clipPath(artwork.cleanPurpleClip) {
            artwork.cleanPurple.forEach { drawPath(it, Color(PURPLE).copy(alpha = alpha), style = Fill) }
        }
    }
}

private fun DrawScope.drawCleanRed(artwork: PreparedArtwork, alpha: Float, counterAlpha: Float) {
    if (alpha <= 0f) return
    withTransform({
        translate(986f, 0f)
        scale(0.985f, 1f, pivot = Offset.Zero)
        translate(-986f, 0f)
        translate(1945.5f, -901.5f)
        rotate(-90f)
        scale(2.094f, 2.043f, pivot = Offset.Zero)
    }) {
        drawPath(artwork.cleanRed, Color(RED).copy(alpha = alpha), style = Fill)
        drawPath(artwork.cleanRedCounter, Color.White.copy(alpha = alpha * counterAlpha), style = Fill)
    }
}

private fun remap(value: Float, start: Float, end: Float): Float =
    ((value - start) / (end - start)).coerceIn(0f, 1f)

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction

private fun easeInOut(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return if (t < 0.5f) 4f * t * t * t
    else 1f - ((-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f)) / 2f
}

private fun inverseEaseInOut(value: Float): Float {
    val p = value.coerceIn(0f, 1f)
    return if (p < 0.5f) {
        kotlin.math.cbrt((p / 4f).toDouble()).toFloat()
    } else {
        1f - kotlin.math.cbrt(((1f - p) * 2f).toDouble()).toFloat() / 2f
    }
}
