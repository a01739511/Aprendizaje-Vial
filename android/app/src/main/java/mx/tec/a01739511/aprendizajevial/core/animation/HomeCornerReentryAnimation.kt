package mx.tec.a01739511.aprendizajevial.core.animation

enum class HomeCornerReentryTrigger {
    INTRO_TO_HOME,
    RETURN_FROM_DESTINATION
}

data class HomeCornerReentryPlan(
    val startProgress: Float,
    val targetProgress: Float,
    val durationMillis: Int,
    val isImmediate: Boolean,
    val isSharedAcrossCorners: Boolean = true
)

object HomeCornerReentryAnimation {
    fun plan(
        profile: AnimationProfile,
        trigger: HomeCornerReentryTrigger
    ): HomeCornerReentryPlan {
        if (trigger == HomeCornerReentryTrigger.INTRO_TO_HOME) {
            return HomeCornerReentryPlan(
                startProgress = 0f,
                targetProgress = 0f,
                durationMillis = 0,
                isImmediate = true
            )
        }

        val resolved = profile.resolve(AnimationTokens.HomeCornerReentry)
        if (resolved.isImmediate) {
            return HomeCornerReentryPlan(
                startProgress = 0f,
                targetProgress = 0f,
                durationMillis = 0,
                isImmediate = true
            )
        }

        return HomeCornerReentryPlan(
            startProgress = resolved.distance,
            targetProgress = 0f,
            durationMillis = resolved.durationMillis,
            isImmediate = false
        )
    }
}
