package mx.tec.a01739511.aprendizajevial.ui.intro

import mx.tec.a01739511.aprendizajevial.ui.home.interactiveButtonAction

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import mx.tec.a01739511.aprendizajevial.R
import kotlin.math.min

private const val INTRO_DURATION_MS = 1750f
private const val VIEWPORT_WIDTH = 1920f
private const val VIEWPORT_HEIGHT = 1080f
private const val ART_TRANSLATE_X = 510f
private const val ART_TRANSLATE_Y = 214f
private const val ART_SCALE = 1.03f
private const val EXIT_DISTANCE = 95f * 2f / 3f

private val IntroPurple = Color(0xFF481653)
private val IntroRed = Color(0xFFD30611)

// The original SVG contains several layered, anti-traced purple fragments for
// the mark. The clean six-band construction below is the canonical geometry;
// exclude the source fragments so they cannot double-render during the morph.
private val HiddenFinalPathIndices = setOf(0, 9, 10, 12, 14, 15, 16, 19, 23, 25, 50)

private data class SvgPathSpec(
    val path: Path,
    val color: Color,
    val index: Int
)

private class IntroVectorAssets(svg: String) {
    val finalPaths = parseSvgPaths(svg)
        .filterNot { it.index in HiddenFinalPathIndices }

    val cleanPurplePaths = listOf(
        "M 295.146,60.194 L 460.194,138.835 L 452.451,155.085 L 295.146,80.133 Z",
        "M 460.194,138.835 L 295.146,202.913 L 295.146,183.604 L 453.679,122.055 Z",
        "M 295.146,183.495 L 460.194,267.961 L 451.994,283.985 L 295.146,203.715 Z",
        "M 460.194,267.961 L 295.146,344.660 L 295.146,324.811 L 452.608,251.637 Z"
    ).map(::parsePath)

    val cleanRedPath = parseTransformedPath(
        pathData = "M 646.32,461.64 c 0.78,-1.73 -0.85,-2.41 -1.95,-3.3 c -5.3,-0.83 -5.67,0.11 -9.88,1.66 c -1.67,-0.08 -3.3,-0.37 -4.89,-0.85 c -0.44,0.16 -0.7,0.47 -0.77,0.93 c -2,-1.96 -2.87,-5.49 -4.26,-7.92 c 5.42,0.09 10.8,-0.13 16.16,-0.66 c -2.4,-0.32 -4.81,-0.59 -7.25,-0.8 c -1.97,-0.09 -3.95,-0.11 -5.93,-0.08 c -1.38,-0.2 -2.38,0.32 -2.98,1.54 c -0.96,-1.1 -1.74,-0.93 -2.32,0.48 c -1.36,2.34 -6.54,15.19 -7.99,16.08 c -3.94,0.29 -7.89,0.36 -11.84,0.22 c -0.9,0 -1.29,-0.44 -1.17,-1.33 c 9.67,-21.46 19.55,-42.82 29.66,-64.1 c 0.79,-2.87 2.86,-1.04 3.43,0.76 c 9.73,20.92 19.5,41.82 29.29,62.7 c 0.53,1.16 0.19,1.81 -1.03,1.94 c -3.04,0.09 -6.08,0.16 -9.13,0.23 c -4.65,0.5 -4.55,-4.91 -7.15,-7.5 Z",
        matrixValues = floatArrayOf(.985f, 0f, 14.79f, 0f, 1f, 0f, 0f, 0f, 1f),
        svgMatrixValues = floatArrayOf(0f, -2.043f, 1945.5f, 2.094f, 0f, -901.5f, 0f, 0f, 1f)
    )

    val cleanRedCounter = parseTransformedPath(
        pathData = "M 624.26,448.94 c 2.05,-5.22 4.32,-10.35 6.82,-15.4 c 0.32,-1.09 1,-1.44 2.03,-1.04 c 2.54,5.13 5.03,10.29 7.49,15.49 c 0.53,1.18 0.16,1.8 -1.11,1.84 c -4.32,-0.03 -8.65,-0.01 -12.98,0.04 c -0.91,0.03 -1.67,-0.28 -2.25,-0.93 Z",
        matrixValues = floatArrayOf(.985f, 0f, 14.79f, 0f, 1f, 0f, 0f, 0f, 1f),
        svgMatrixValues = floatArrayOf(0f, -2.043f, 1945.5f, 2.094f, 0f, -901.5f, 0f, 0f, 1f)
    )

    private fun parseTransformedPath(
        pathData: String,
        matrixValues: FloatArray,
        svgMatrixValues: FloatArray
    ): Path {
        val androidPath = PathParser.createPathFromPathData(pathData)
            ?: error("Invalid intro path")
        androidPath.transform(Matrix().apply { setValues(svgMatrixValues) })
        androidPath.transform(Matrix().apply { setValues(matrixValues) })
        return androidPath.asComposePath()
    }
}

/**
 * Native, vector-only Fundación ADO intro. The source SVG is parsed once when
 * this composable enters composition; no SVG, Path or Matrix work happens in
 * the frame loop.
 */
@Composable
fun FundacionAdoIntro(
    modifier: Modifier = Modifier,
    autoplay: Boolean = true,
    restartKey: Any? = Unit,
    onFinished: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val assets = remember {
        val svg = context.resources.openRawResource(R.raw.intro_final)
            .bufferedReader()
            .use { it.readText() }
        IntroVectorAssets(svg)
    }
    val animationTimeMs = remember { mutableFloatStateOf(0f) }
    val latestOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(restartKey, autoplay) {
        animationTimeMs.floatValue = 0f
        if (!autoplay) return@LaunchedEffect

        var startNanos = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (startNanos == 0L) startNanos = now
            val elapsedMs = (now - startNanos) / 1_000_000f
            animationTimeMs.floatValue = elapsedMs.coerceIn(0f, INTRO_DURATION_MS)
            if (elapsedMs >= INTRO_DURATION_MS) break
        }
        animationTimeMs.floatValue = INTRO_DURATION_MS
        latestOnFinished?.invoke()
    }

    FundacionAdoIntroFrame(
        modifier = modifier,
        assets = assets,
        timeMs = animationTimeMs.floatValue
    )
}

@Composable
private fun FundacionAdoIntroFrame(
    modifier: Modifier,
    assets: IntroVectorAssets,
    timeMs: Float
) {
    Canvas(modifier = modifier.background(Color.White)) {
        val viewportScale = min(size.width / VIEWPORT_WIDTH, size.height / VIEWPORT_HEIGHT)
        val viewportOffsetX = (size.width / viewportScale - VIEWPORT_WIDTH) / 2f
        val viewportOffsetY = (size.height / viewportScale - VIEWPORT_HEIGHT) / 2f
        val exit = easeInOut(remap(timeMs, 1185f, 1740f))
        val contentAlpha = 1f - exit

        withTransform({
            translate(viewportOffsetX, viewportOffsetY)
            scale(viewportScale, viewportScale, pivot = Offset.Zero)
            translate(0f, exit * EXIT_DISTANCE)
        }) {
            drawIntroTriangles(timeMs, contentAlpha)

            val morph = remap(timeMs, 644f, 646f)
            drawFinalLogo(assets, morph * contentAlpha)

            val redWipe = easeInOut(remap(timeMs, RED_START, RED_START + RED_DURATION))
            drawCleanLogoCorrections(assets, morph * contentAlpha, redWipe)

            val reveal = easeInOut(remap(timeMs, 674f, TEXT_END))
            drawTextCovers(reveal, contentAlpha)
        }
    }
}

private fun DrawScope.drawIntroTriangles(timeMs: Float, groupAlpha: Float) {
    val redProgress = easeInOut(remap(timeMs, 70f, 553f))
    val redOpacity = remap(timeMs, 60f, 105f) * groupAlpha

    drawMovingTriangle(
        triangle = redTriangle,
        baseWidth = 141f,
        x = lerp(390f, 986f, redProgress),
        y = lerp(384f, 357f, redProgress),
        scale = lerp(.08f, 1f, redProgress),
        wipe = easeInOut(remap(timeMs, RED_START, RED_START + RED_DURATION)),
        color = IntroRed,
        alpha = redOpacity
    )
}

private fun DrawScope.drawMovingTriangle(
    triangle: Path,
    baseWidth: Float,
    x: Float,
    y: Float,
    scale: Float,
    wipe: Float,
    color: Color,
    alpha: Float
) {
    if (alpha <= 0f || wipe >= 1f) return
    withTransform({
        translate(x, y)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        clipRect(left = wipe * baseWidth, top = -200f, right = baseWidth, bottom = 300f) {
            drawPath(triangle, color.copy(alpha = alpha))
        }
    }
}

private fun DrawScope.drawFinalLogo(assets: IntroVectorAssets, alpha: Float) {
    if (alpha <= 0f) return
    withTransform({
        translate(ART_TRANSLATE_X, ART_TRANSLATE_Y)
        scale(ART_SCALE, ART_SCALE, pivot = Offset.Zero)
    }) {
        assets.finalPaths.forEach { spec ->
            drawPath(spec.path, spec.color.copy(alpha = alpha))
        }
    }
}

private fun DrawScope.drawCleanLogoCorrections(
    assets: IntroVectorAssets,
    alpha: Float,
    redWipe: Float
) {
    if (alpha <= 0f) return

    // The red A is already in viewport coordinates after its SVG rotation
    // and base correction. It must not inherit the purple mark's translation.
    drawPath(assets.cleanRedPath, IntroRed.copy(alpha = alpha))
    val counterReveal = easeInOut(remap(redWipe, .60f, .80f))
    drawPath(assets.cleanRedCounter, Color.White.copy(alpha = alpha * counterReveal))

    withTransform({
        translate(ART_TRANSLATE_X, ART_TRANSLATE_Y)
        scale(ART_SCALE, ART_SCALE, pivot = Offset.Zero)
    }) {
        assets.cleanPurplePaths.forEach { path ->
            drawPath(path, IntroPurple.copy(alpha = alpha))
        }
        drawRect(
            color = IntroPurple.copy(alpha = alpha),
            topLeft = Offset(436.53f, 408.1f),
            size = Size(10.63f, 61f)
        )
    }
}

private fun DrawScope.drawTextCovers(reveal: Float, alpha: Float) {
    if (alpha <= 0f) return
    drawRect(
        color = Color.White.copy(alpha = alpha),
        topLeft = Offset(585f, 590f),
        size = Size(535f * (1f - reveal), 180f)
    )
    drawRect(
        color = Color.White.copy(alpha = alpha),
        topLeft = Offset(1120f + 275f * reveal, 590f),
        size = Size(275f * (1f - reveal), 180f)
    )
}

private fun parseSvgPaths(svg: String): List<SvgPathSpec> {
    val pathTags = Regex("""<path\b[^>]*>""")
    val dAttribute = Regex("""\bd=\"([^\"]+)\"""")
    val fillAttribute = Regex("""\bfill=\"(#[0-9a-fA-F]{6})\"""")
    return pathTags.findAll(svg).mapIndexedNotNull { index, match ->
        val tag = match.value
        val d = dAttribute.find(tag)?.groupValues?.get(1) ?: return@mapIndexedNotNull null
        val fill = fillAttribute.find(tag)?.groupValues?.get(1) ?: "#FFFFFF"
        SvgPathSpec(
            path = parsePath(d),
            color = Color(android.graphics.Color.parseColor(fill)),
            index = index
        )
    }.toList()
}

private fun parsePath(pathData: String): Path =
    PathParser.createPathFromPathData(pathData)?.asComposePath()
        ?: error("Invalid intro path data")

private fun easeInOut(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return if (x < .5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
}

private fun easeOutCubic(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return 1f - (1f - x) * (1f - x) * (1f - x)
}

private fun remap(value: Float, start: Float, end: Float): Float =
    ((value - start) / (end - start)).coerceIn(0f, 1f)

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)

private val redTriangle = Path().apply {
    moveTo(0f, 0f)
    lineTo(141f, 68f)
    lineTo(0f, 132f)
    close()
}

// Coordinates measured from the supplied 1920x1080 intro at the last stable
// entry frame, immediately before the logo morph begins.
private val originalEntryPurpleTop = Path().apply {
    moveTo(729f, 306f)
    lineTo(896f, 382f)
    lineTo(729f, 458f)
    close()
}

private val originalEntryPurpleBottom = Path().apply {
    moveTo(820f, 441f)
    lineTo(987f, 518f)
    lineTo(820f, 596f)
    close()
}

private val originalEntryRed = Path().apply {
    moveTo(968f, 384f)
    lineTo(1113f, 450f)
    lineTo(968f, 516f)
    close()
}

private val BOTTOM_START = 674f + (930f - 674f) * inverseEaseInOut(.75f)
private const val BOTTOM_DURATION = 175f
private val RED_START = BOTTOM_START + BOTTOM_DURATION * inverseEaseInOut(.25f)
private const val RED_DURATION = 158f
private val TEXT_END = RED_START + RED_DURATION

private fun inverseEaseInOut(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return if (x < .5f) kotlin.math.cbrt(x / 4f)
    else 1f - kotlin.math.cbrt((1f - x) * 2f) / 2f
}

/** Manual validation surface for the required time checkpoints. */
@Composable
fun FundacionAdoIntroValidationScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val assets = remember {
        val svg = context.resources.openRawResource(R.raw.intro_final)
            .bufferedReader()
            .use { it.readText() }
        IntroVectorAssets(svg)
    }
    var timeMs by remember { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var startNanos = 0L
        val initial = timeMs
        while (playing && timeMs < INTRO_DURATION_MS) {
            val now = withFrameNanos { it }
            if (startNanos == 0L) startNanos = now
            timeMs = (initial + (now - startNanos) / 1_000_000f).coerceAtMost(INTRO_DURATION_MS)
        }
        playing = false
    }

    Column(modifier.fillMaxSize().background(Color(0xFFEFF1F4))) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            FundacionAdoIntroFrame(Modifier.fillMaxSize(), assets, timeMs)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = interactiveButtonAction { playing = !playing }) { Text(if (playing) "Pausar" else "Reproducir") }
            Button(onClick = interactiveButtonAction { playing = false; timeMs = 0f }) { Text("Reiniciar") }
            Text("${timeMs.toInt()} ms", modifier = Modifier.padding(top = 12.dp))
        }
        Slider(
            value = timeMs,
            onValueChange = { playing = false; timeMs = it },
            valueRange = 0f..INTRO_DURATION_MS,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

/**
 * Step 1 checkpoint: only the three filled entry triangles from the supplied
 * intro are shown. No SVG logo, morph, cleanup layer or exit animation is
 * involved here, so the geometry can be approved independently.
 */
@Composable
fun FundacionAdoEntryValidationScreen(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize().background(Color.White)) {
        val viewportScale = min(size.width / VIEWPORT_WIDTH, size.height / VIEWPORT_HEIGHT)
        val viewportOffsetX = (size.width / viewportScale - VIEWPORT_WIDTH) / 2f
        val viewportOffsetY = (size.height / viewportScale - VIEWPORT_HEIGHT) / 2f

        withTransform({
            translate(viewportOffsetX, viewportOffsetY)
            scale(viewportScale, viewportScale, pivot = Offset.Zero)
        }) {
            drawPath(originalEntryPurpleTop, IntroPurple)
            drawPath(originalEntryPurpleBottom, IntroPurple)
            drawPath(originalEntryRed, IntroRed)
        }
    }
}

private const val ENTRY_ANIMATION_DURATION_MS = 2400f
private const val ENTRY_MORPH_DURATION_MS = 3400f
private const val ENTRY_MORPH_START_MS = 2375f
private const val ENTRY_MORPH_END_MS = 3250f

/** Step 2 checkpoint: the approved entry geometry with its original motion. */
@Composable
fun FundacionAdoEntryAnimationValidationScreen(modifier: Modifier = Modifier) {
    var timeMs by remember { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var startNanos = 0L
        val initial = timeMs
        while (playing && timeMs < ENTRY_ANIMATION_DURATION_MS) {
            val now = withFrameNanos { it }
            if (startNanos == 0L) startNanos = now
            timeMs = (initial + (now - startNanos) / 1_000_000f)
                .coerceAtMost(ENTRY_ANIMATION_DURATION_MS)
        }
        playing = false
    }

    Column(modifier.fillMaxSize().background(Color(0xFFEFF1F4))) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(Modifier.fillMaxSize().background(Color.White)) {
                val viewportScale = min(size.width / VIEWPORT_WIDTH, size.height / VIEWPORT_HEIGHT)
                val viewportOffsetX = (size.width / viewportScale - VIEWPORT_WIDTH) / 2f
                val viewportOffsetY = (size.height / viewportScale - VIEWPORT_HEIGHT) / 2f
                withTransform({
                    translate(viewportOffsetX, viewportOffsetY)
                    scale(viewportScale, viewportScale, pivot = Offset.Zero)
                }) {
                    drawOriginalEntryAnimation(timeMs)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = interactiveButtonAction { playing = !playing }) {
                Text(if (playing) "Pausar" else "Reproducir")
            }
            Button(onClick = interactiveButtonAction { playing = false; timeMs = 0f }) { Text("Reiniciar") }
            Text("${timeMs.toInt()} ms", modifier = Modifier.padding(top = 12.dp))
        }
        Slider(
            value = timeMs,
            onValueChange = { playing = false; timeMs = it },
            valueRange = 0f..ENTRY_ANIMATION_DURATION_MS,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

/** Step 3 checkpoint: the approved entry motion followed by the original logo morph. */
@Composable
fun FundacionAdoEntryMorphValidationScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val assets = remember {
        val svg = context.resources.openRawResource(R.raw.intro_final)
            .bufferedReader()
            .use { it.readText() }
        IntroVectorAssets(svg)
    }
    var timeMs by remember { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var startNanos = 0L
        val initial = timeMs
        while (playing && timeMs < ENTRY_MORPH_DURATION_MS) {
            val now = withFrameNanos { it }
            if (startNanos == 0L) startNanos = now
            timeMs = (initial + (now - startNanos) / 1_000_000f)
                .coerceAtMost(ENTRY_MORPH_DURATION_MS)
        }
        playing = false
    }

    Column(modifier.fillMaxSize().background(Color(0xFFEFF1F4))) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(Modifier.fillMaxSize().background(Color.White)) {
                val viewportScale = min(size.width / VIEWPORT_WIDTH, size.height / VIEWPORT_HEIGHT)
                val viewportOffsetX = (size.width / viewportScale - VIEWPORT_WIDTH) / 2f
                val viewportOffsetY = (size.height / viewportScale - VIEWPORT_HEIGHT) / 2f
                withTransform({
                    translate(viewportOffsetX, viewportOffsetY)
                    scale(viewportScale, viewportScale, pivot = Offset.Zero)
                }) {
                    drawEntryToLogoMorph(assets, timeMs)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = interactiveButtonAction { playing = !playing }) {
                Text(if (playing) "Pausar" else "Reproducir")
            }
            Button(onClick = interactiveButtonAction { playing = false; timeMs = 0f }) {
                Text("Reiniciar")
            }
            Text("${timeMs.toInt()} ms", modifier = Modifier.padding(top = 12.dp))
        }
        Slider(
            value = timeMs,
            onValueChange = { playing = false; timeMs = it },
            valueRange = 0f..ENTRY_MORPH_DURATION_MS,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

private fun DrawScope.drawEntryToLogoMorph(assets: IntroVectorAssets, timeMs: Float) {
    val entryFade = easeInOut(
        remap(timeMs, ENTRY_MORPH_START_MS + 150f, ENTRY_MORPH_START_MS + 420f)
    )
    val markMorph = easeOutCubic(
        remap(timeMs, ENTRY_MORPH_START_MS + 420f, ENTRY_MORPH_END_MS)
    )
    val textReveal = easeOutCubic(
        remap(timeMs, ENTRY_MORPH_START_MS + 520f, ENTRY_MORPH_END_MS)
    )
    drawOriginalEntryAnimation(timeMs, groupAlpha = 1f - entryFade)

    if (markMorph <= 0f && textReveal <= 0f) return

    // The supplied SVG is the source of truth for the destination geometry.
    // The symbol and wordmark have independent reveals so the intermediate
    // frames follow the original intro instead of stacking two full logos.
    drawCleanLogoCorrections(assets, markMorph, redWipe = markMorph)
    drawFinalLogo(assets, textReveal)
}

private fun DrawScope.drawOriginalEntryAnimation(timeMs: Float, groupAlpha: Float = 1f) {
    val redGrow = easeInOut(remap(timeMs, 1000f, 1375f))
    val redMove = easeInOut(remap(timeMs, 1375f, 2375f))
    drawEntryTriangle(
        path = entryRedTriangle,
        left = lerp(420f, 968f, redMove),
        centerY = 450f,
        scale = lerp(.4f, 1f, redGrow),
        alpha = easeInOut(remap(timeMs, 1000f, 1125f)) * groupAlpha,
        color = IntroRed
    )

    val bottomGrow = easeInOut(remap(timeMs, 1250f, 1625f))
    val bottomMove = easeInOut(remap(timeMs, 1625f, 2375f))
    drawEntryTriangle(
        path = entryPurpleBottomTriangle,
        left = lerp(420f, 820f, bottomMove),
        centerY = 518f,
        scale = lerp(.4f, 1f, bottomGrow),
        alpha = easeInOut(remap(timeMs, 1250f, 1500f)) * groupAlpha,
        color = IntroPurple
    )

    val topGrow = easeInOut(remap(timeMs, 1500f, 1875f))
    val topMove = easeInOut(remap(timeMs, 1875f, 2375f))
    drawEntryTriangle(
        path = entryPurpleTopTriangle,
        left = lerp(420f, 729f, topMove),
        centerY = 382f,
        scale = lerp(.4f, 1f, topGrow),
        alpha = easeInOut(remap(timeMs, 1500f, 1750f)) * groupAlpha,
        color = IntroPurple
    )
}

private fun DrawScope.drawEntryTriangle(
    path: Path,
    left: Float,
    centerY: Float,
    scale: Float,
    alpha: Float,
    color: Color
) {
    if (alpha <= 0f) return
    withTransform({
        translate(left, centerY)
        scale(scale, scale, pivot = Offset.Zero)
        translate(0f, -pathBoundsCenterY(path))
    }) {
        drawPath(path, color.copy(alpha = alpha))
    }
}

private fun pathBoundsCenterY(path: Path): Float = when (path) {
    entryRedTriangle -> 66f
    entryPurpleBottomTriangle -> 77.5f
    else -> 76f
}

private val entryRedTriangle = Path().apply {
    moveTo(0f, 0f)
    lineTo(145f, 66f)
    lineTo(0f, 132f)
    close()
}

private val entryPurpleBottomTriangle = Path().apply {
    moveTo(0f, 0f)
    lineTo(167f, 77f)
    lineTo(0f, 155f)
    close()
}

private val entryPurpleTopTriangle = Path().apply {
    moveTo(0f, 0f)
    lineTo(167f, 76f)
    lineTo(0f, 152f)
    close()
}

@Composable
fun FundacionAdoIntroPreview() {
    FundacionAdoIntro(autoplay = false, modifier = Modifier.fillMaxSize())
}
