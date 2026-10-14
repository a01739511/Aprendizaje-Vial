package mx.tec.a01739511.aprendizajevial.core.animation

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

data class MusicMuteLineAnimationPlan(
    val startProgress: Float,
    val targetProgress: Float,
    val durationMillis: Int,
    val isImmediate: Boolean
)

/** Deterministic normalized transition shared by the mute line and music volume. */
class MusicMuteTransition(initialProgress: Float = 0f) {
    private var startProgress = initialProgress.coerceIn(0f, 1f)
    private var elapsedMillis = 0L
    private var durationMillis = 0

    var progress: Float = startProgress
        private set

    var targetProgress: Float = startProgress
        private set

    val musicVolume: Float
        get() = ((1f + cos(Math.PI * progress).toFloat()) / 2f)
            .coerceIn(0f, 1f)

    val isAnimating: Boolean
        get() = progress != targetProgress

    init {
        require(initialProgress.isFinite() && initialProgress in 0f..1f) {
            "Music mute transition progress must be between 0 and 1."
        }
    }

    fun setTarget(
        profile: AnimationProfile,
        musicEnabled: Boolean
    ): MusicMuteLineAnimationPlan {
        val plan = MusicMuteLineAnimation.plan(
            profile = profile,
            musicEnabled = musicEnabled,
            currentProgress = progress
        )
        startProgress = plan.startProgress
        targetProgress = plan.targetProgress
        durationMillis = plan.durationMillis
        elapsedMillis = 0L
        progress = plan.startProgress
        if (plan.isImmediate) progress = plan.targetProgress
        return plan
    }

    fun advanceBy(elapsedMillis: Long) {
        require(elapsedMillis >= 0L) { "Elapsed time cannot be negative." }
        if (!isAnimating || durationMillis == 0) return

        this.elapsedMillis = (this.elapsedMillis + elapsedMillis)
            .coerceAtMost(durationMillis.toLong())
        val fraction = this.elapsedMillis.toFloat() / durationMillis.toFloat()
        progress = startProgress + (targetProgress - startProgress) * fraction
        if (this.elapsedMillis == durationMillis.toLong()) {
            progress = targetProgress
        }
    }
}

object MusicMuteLineAnimation {
    fun plan(
        profile: AnimationProfile,
        musicEnabled: Boolean,
        currentProgress: Float
    ): MusicMuteLineAnimationPlan {
        require(currentProgress in 0f..1f) {
            "Music mute line progress must be between 0 and 1."
        }

        val targetProgress = if (musicEnabled) 0f else 1f
        val resolved = profile.resolve(AnimationTokens.MusicMuteLine)
        if (resolved.isImmediate) {
            return MusicMuteLineAnimationPlan(
                startProgress = targetProgress,
                targetProgress = targetProgress,
                durationMillis = 0,
                isImmediate = true
            )
        }

        val distance = abs(targetProgress - currentProgress)
        if (distance == 0f) {
            return MusicMuteLineAnimationPlan(
                startProgress = currentProgress,
                targetProgress = targetProgress,
                durationMillis = 0,
                isImmediate = true
            )
        }

        return MusicMuteLineAnimationPlan(
            startProgress = currentProgress,
            targetProgress = targetProgress,
            durationMillis = (resolved.durationMillis * distance)
                .roundToInt()
                .coerceAtLeast(1),
            isImmediate = false
        )
    }
}
