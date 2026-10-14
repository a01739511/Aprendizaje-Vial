package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationToken
import kotlin.math.roundToInt

data class GameplayPlatformTransitionPlan(
    val fadeToBlackMillis: Int,
    val blackHoldMillis: Long,
    val fadeFromBlackMillis: Int
) {
    val isImmediate: Boolean
        get() = fadeToBlackMillis == 0 && blackHoldMillis == 0L && fadeFromBlackMillis == 0
}

/** The black crossfade is used only when ownership moves between Android and Godot. */
object GameplayPlatformTransitionPolicy {
    private val fadeToken = AnimationToken(fullDurationMillis = 220)

    fun crossesPlatformBoundary(from: AppDestination, to: AppDestination): Boolean =
        (from == AppDestination.GAMEPLAY) xor (to == AppDestination.GAMEPLAY)

    fun plan(profile: AnimationProfile): GameplayPlatformTransitionPlan {
        val duration = (profile.resolve(fadeToken).durationMillis * 0.75f).roundToInt()
        val blackHold = when (profile) {
            AnimationProfile.FULL -> 80L
            AnimationProfile.REDUCED -> 40L
            AnimationProfile.OFF -> 0L
        }
        return GameplayPlatformTransitionPlan(
            fadeToBlackMillis = duration,
            blackHoldMillis = blackHold,
            fadeFromBlackMillis = duration
        )
    }
}
