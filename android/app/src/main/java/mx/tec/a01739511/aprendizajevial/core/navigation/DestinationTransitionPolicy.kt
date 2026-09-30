package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens

/**
 * Public contract for entering a destination's content.
 *
 * The policy describes only the destination subtree. Runtime work, the shared
 * background and input remain outside the transition itself.
 */
data class DestinationTransitionPolicy(
    val destination: AppDestination,
    val fadeInDurationMillis: Int,
    val fadesOut: Boolean,
    val animatesBackground: Boolean,
    val includesRuntimeWork: Boolean,
    val preservesInteraction: Boolean,
    val animationProfile: AnimationProfile
) {
    val snapsToFinalState: Boolean
        get() = animationProfile.resolve(AnimationTokens.ContentFadeIn).isImmediate

    companion object {
        const val CONTENT_FADE_IN_DURATION_MILLIS: Int = 220

        fun forDestination(
            destination: AppDestination,
            animationProfile: AnimationProfile = AnimationProfile.FULL
        ): DestinationTransitionPolicy =
            DestinationTransitionPolicy(
                destination = destination,
                fadeInDurationMillis = animationProfile.resolve(
                    AnimationTokens.ContentFadeIn
                ).durationMillis,
                fadesOut = false,
                animatesBackground = false,
                includesRuntimeWork = false,
                preservesInteraction = true,
                animationProfile = animationProfile
            )
    }
}
