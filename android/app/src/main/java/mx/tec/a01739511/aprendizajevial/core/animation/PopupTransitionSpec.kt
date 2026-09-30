package mx.tec.a01739511.aprendizajevial.core.animation

enum class PopupTransitionDirection {
    OPEN,
    CLOSE
}

data class PopupTransitionFrame(
    val alpha: Float,
    /** Uniform scale of the complete popup surface. */
    val scale: Float
)

data class PopupTransitionPlan(
    val direction: PopupTransitionDirection,
    val durationMillis: Int,
    val start: PopupTransitionFrame,
    val end: PopupTransitionFrame,
    /** Normalized progress value at which an opening popup reaches its overshoot. */
    val overshootProgress: Float,
    val isImmediate: Boolean
)

object PopupTransitionSpec {
    private const val FULL_INITIAL_SCALE = .88f
    private const val FULL_OVERSHOOT_SCALE = 1.035f
    private const val REDUCED_INITIAL_SCALE = .94f
    private const val REDUCED_OVERSHOOT_SCALE = 1.01f

    fun plan(
        profile: AnimationProfile,
        direction: PopupTransitionDirection
    ): PopupTransitionPlan {
        val resolved = profile.resolve(AnimationTokens.PopupTransition)
        val initialScale = when (profile) {
            AnimationProfile.FULL -> FULL_INITIAL_SCALE
            AnimationProfile.REDUCED -> REDUCED_INITIAL_SCALE
            AnimationProfile.OFF -> 1f
        }
        val overshootScale = when (profile) {
            AnimationProfile.FULL -> FULL_OVERSHOOT_SCALE
            AnimationProfile.REDUCED -> REDUCED_OVERSHOOT_SCALE
            AnimationProfile.OFF -> 1f
        }
        val hidden = PopupTransitionFrame(alpha = 0f, scale = initialScale)
        val visible = PopupTransitionFrame(alpha = 1f, scale = 1f)
        val overshootProgress = if (initialScale == 1f) {
            1f
        } else {
            (overshootScale - initialScale) / (visible.scale - initialScale)
        }

        return when (direction) {
            PopupTransitionDirection.OPEN -> PopupTransitionPlan(
                direction = direction,
                durationMillis = resolved.durationMillis,
                start = if (resolved.isImmediate) visible else hidden,
                end = visible,
                overshootProgress = overshootProgress,
                isImmediate = resolved.isImmediate
            )

            PopupTransitionDirection.CLOSE -> PopupTransitionPlan(
                direction = direction,
                durationMillis = resolved.durationMillis,
                start = if (resolved.isImmediate) hidden else visible,
                end = hidden,
                overshootProgress = 1f,
                isImmediate = resolved.isImmediate
            )
        }
    }
}
