package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionDirection
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionPlan

internal fun PopupTransitionPlan.animationSpec(): AnimationSpec<Float> {
    if (direction == PopupTransitionDirection.CLOSE) {
        return tween(durationMillis = durationMillis)
    }

    val planDurationMillis = durationMillis
    val peakProgress = overshootProgress
    val peakTimeMillis = (planDurationMillis * .62f)
        .roundToInt()
        .coerceIn(1, planDurationMillis - 1)

    return keyframes {
        durationMillis = planDurationMillis
        0f at 0
        peakProgress at peakTimeMillis using FastOutSlowInEasing
        1f at planDurationMillis using LinearOutSlowInEasing
    }
}

/** Transforms the measured popup surface as one layer; its children keep their layout. */
internal fun Modifier.popupScaleFade(
    progress: () -> Float,
    initialScale: Float
): Modifier = graphicsLayer {
    val animatedProgress = progress()
    alpha = animatedProgress.coerceIn(0f, 1f)
    val scale = initialScale + (1f - initialScale) * animatedProgress
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin.Center
}
