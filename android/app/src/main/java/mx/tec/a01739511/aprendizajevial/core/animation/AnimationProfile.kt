package mx.tec.a01739511.aprendizajevial.core.animation

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/** The only animation policy exposed to application components. */
enum class AnimationProfile {
    FULL,
    REDUCED,
    OFF;

    fun resolve(token: AnimationToken): ResolvedAnimation = when (this) {
        FULL -> ResolvedAnimation(
            durationMillis = token.fullDurationMillis,
            distance = token.fullDistance,
            isImmediate = false
        )

        REDUCED -> ResolvedAnimation(
            durationMillis = (token.fullDurationMillis / 2f).roundToInt()
                .coerceAtLeast(if (token.fullDurationMillis == 0) 0 else 1),
            distance = token.fullDistance / 2f,
            isImmediate = false
        )

        OFF -> ResolvedAnimation(
            durationMillis = 0,
            distance = 0f,
            isImmediate = true
        )
    }
}

/** Shared duration/distance input; screens do not define local battery rules. */
data class AnimationToken(
    val fullDurationMillis: Int,
    val fullDistance: Float = 0f
) {
    init {
        require(fullDurationMillis >= 0) { "Animation duration cannot be negative." }
        require(fullDistance >= 0f && fullDistance.isFinite()) {
            "Animation distance must be finite and non-negative."
        }
    }
}

data class ResolvedAnimation(
    val durationMillis: Int,
    val distance: Float,
    val isImmediate: Boolean
)

/** Raw system signals used by the pure resolver and deterministic tests. */
data class AnimationSystemSignals(
    val powerSaveMode: Boolean = false,
    val reduceMotionRequested: Boolean = false,
    val animatorDurationScale: Float = 1f
)

object AnimationProfileResolver {
    fun resolve(signals: AnimationSystemSignals): AnimationProfile = when {
        signals.reduceMotionRequested || signals.animatorDurationScale <= 0f ->
            AnimationProfile.OFF

        signals.powerSaveMode -> AnimationProfile.REDUCED
        else -> AnimationProfile.FULL
    }
}

/** Public session contract for observing and updating the resolved animation profile. */
class AnimationProfileSession(initialSignals: AnimationSystemSignals) {
    private val _profile = MutableStateFlow(AnimationProfileResolver.resolve(initialSignals))

    val profile: StateFlow<AnimationProfile> = _profile.asStateFlow()

    fun update(signals: AnimationSystemSignals) {
        _profile.value = AnimationProfileResolver.resolve(signals)
    }
}

/** Android boundary that owns system signal reads and session updates for Compose hosts. */
object AnimationProfileProvider {
    fun current(context: Context): AnimationProfile {
        return AnimationProfileResolver.resolve(readSignals(context))
    }

    fun session(context: Context): AnimationProfileSession =
        AnimationProfileSession(readSignals(context))

    @Composable
    fun rememberCurrent(context: Context): AnimationProfile {
        val session = remember(context) { session(context) }
        val profile by session.profile.collectAsState()

        LaunchedEffect(session, context) {
            while (isActive) {
                session.update(readSignals(context))
                delay(PROFILE_POLL_INTERVAL_MILLIS)
            }
        }

        return profile
    }

    private fun readSignals(context: Context): AnimationSystemSignals {
        val powerSaveMode = context.getSystemService(PowerManager::class.java)
            ?.isPowerSaveMode ?: false
        val reduceMotionRequested = runCatching {
            Settings.Secure.getInt(context.contentResolver, REDUCE_MOTION_SETTING, 0) != 0
        }.getOrDefault(false)
        val animatorDurationScale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        return AnimationSystemSignals(
            powerSaveMode = powerSaveMode,
            reduceMotionRequested = reduceMotionRequested,
            animatorDurationScale = animatorDurationScale
        )
    }

    private const val REDUCE_MOTION_SETTING = "reduce_motion"
    private const val PROFILE_POLL_INTERVAL_MILLIS = 250L
}

object AnimationTokens {
    val ContentFadeIn = AnimationToken(fullDurationMillis = 220)
    val Selection = AnimationToken(fullDurationMillis = 220)
    val PopupTransition = AnimationToken(fullDurationMillis = 150)
    val MusicMuteLine = AnimationToken(fullDurationMillis = 300)
    val HomeCornerReentry = AnimationToken(fullDurationMillis = 500, fullDistance = 1f)
    val MiniGamePlayGuidanceTransition = AnimationToken(fullDurationMillis = 220, fullDistance = 32f)
    val MiniGamePlayGuidanceTimeout = AnimationToken(fullDurationMillis = 2500)
}
