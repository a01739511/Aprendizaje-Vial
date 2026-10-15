package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationToken
import kotlin.math.roundToInt

data class GameplayPlatformTransitionPlan(
    val fadeInMillis: Int,
    val coverHoldMillis: Long,
    val fadeOutMillis: Int
) {
    val isImmediate: Boolean
        get() = fadeInMillis == 0 && coverHoldMillis == 0L && fadeOutMillis == 0
}

/** The cover transition is used only when ownership moves between Android and Godot. */
object GameplayPlatformTransitionPolicy {
    private val fadeToken = AnimationToken(fullDurationMillis = 220)

    fun crossesPlatformBoundary(from: AppDestination, to: AppDestination): Boolean =
        (from == AppDestination.GAMEPLAY) xor (to == AppDestination.GAMEPLAY)

    fun plan(profile: AnimationProfile): GameplayPlatformTransitionPlan {
        val duration = (profile.resolve(fadeToken).durationMillis * 0.75f).roundToInt()
        val coverHold = when (profile) {
            AnimationProfile.FULL -> 80L
            AnimationProfile.REDUCED -> 40L
            AnimationProfile.OFF -> 0L
        }
        return GameplayPlatformTransitionPlan(
            fadeInMillis = duration,
            coverHoldMillis = coverHold,
            fadeOutMillis = duration
        )
    }
}
