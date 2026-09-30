package mx.tec.a01739511.aprendizajevial.core.performance

/** Observable representation state used by the bitmap-frame baseline harness. */
enum class BaselineVisualState {
    BITMAP_VISIBLE
}

/** Gesture buckets that must be represented by the baseline evidence. */
enum class BaselineGestureState {
    FIT_BASELINE,
    ZOOM_IN_GRADUAL,
    PAN_LOW,
    PAN_MEDIUM,
    PAN_HIGH,
    ZOOM_OUT_GRADUAL,
    ZOOM_PAN_ALTERNATING
}

/** Required visual captures for comparing the current map representation. */
enum class BaselineCaptureKind {
    FULL_MAP,
    MAX_ZOOM
}

enum class BaselineAcceptanceStatus {
    PASS,
    INCONCLUSIVE,
    FAIL
}

/** Raw, platform-neutral evidence collected from one device/profile run. */
data class BaselineEvidence(
    val deviceProfile: String,
    val entryToUsefulMapNanos: Long?,
    val visualStates: List<BaselineVisualState>,
    val gestureStates: Set<BaselineGestureState>,
    val frameDurationNanos: List<Long>,
    val frameOverrunNanos: List<Long>,
    val bitmapBytes: Long?,
    val captures: Set<BaselineCaptureKind>
)

data class BaselineAcceptanceResult(
    val status: BaselineAcceptanceStatus,
    val errors: List<String>,
    val inconclusiveReasons: List<String>
) {
    val isAccepted: Boolean
        get() = status == BaselineAcceptanceStatus.PASS
}

/** Acceptance boundary for the bitmap-frame baseline. */
object BaselineAcceptanceContract {
    val requiredGestureStates: Set<BaselineGestureState> = linkedSetOf(
        BaselineGestureState.FIT_BASELINE,
        BaselineGestureState.ZOOM_IN_GRADUAL,
        BaselineGestureState.PAN_LOW,
        BaselineGestureState.PAN_MEDIUM,
        BaselineGestureState.PAN_HIGH,
        BaselineGestureState.ZOOM_OUT_GRADUAL,
        BaselineGestureState.ZOOM_PAN_ALTERNATING
    )

    val requiredCaptureKinds: Set<BaselineCaptureKind> = linkedSetOf(
        BaselineCaptureKind.FULL_MAP,
        BaselineCaptureKind.MAX_ZOOM
    )

    private val requiredGestureCategories: Map<String, Set<BaselineGestureState>> = linkedMapOf(
        "fit baseline" to setOf(BaselineGestureState.FIT_BASELINE),
        "zoom" to setOf(
            BaselineGestureState.ZOOM_IN_GRADUAL,
            BaselineGestureState.ZOOM_OUT_GRADUAL
        ),
        "pan" to setOf(
            BaselineGestureState.PAN_LOW,
            BaselineGestureState.PAN_MEDIUM,
            BaselineGestureState.PAN_HIGH
        ),
        "zoom-pan combined" to setOf(BaselineGestureState.ZOOM_PAN_ALTERNATING)
    )

    fun evaluate(evidence: BaselineEvidence): BaselineAcceptanceResult {
        val errors = mutableListOf<String>()
        val inconclusiveReasons = mutableListOf<String>()

        if (evidence.deviceProfile.isBlank()) {
            errors += "device profile must not be blank."
        }
        if (evidence.entryToUsefulMapNanos?.let { it < 0L } == true) {
            errors += "entry-to-useful-map time must not be negative."
        }
        if (evidence.bitmapBytes?.let { it < 0L } == true) {
            errors += "bitmap bytes must not be negative."
        }
        if (evidence.frameDurationNanos.any { it < 0L }) {
            errors += "frame durations must not be negative."
        }
        if (evidence.frameDurationNanos.size != evidence.frameOverrunNanos.size) {
            errors += "frame duration and overrun samples must have the same size."
        }

        if (BaselineVisualState.BITMAP_VISIBLE !in evidence.visualStates) {
            inconclusiveReasons += "bitmap visible was not observed."
        }
        if (evidence.entryToUsefulMapNanos == null) {
            inconclusiveReasons += "entry-to-useful-map timing is missing."
        }
        if (evidence.frameDurationNanos.isEmpty()) {
            inconclusiveReasons += "frame timing samples are missing."
        }
        if (evidence.frameOverrunNanos.isEmpty()) {
            inconclusiveReasons += "frame overrun samples are missing."
        }
        if (evidence.bitmapBytes == null) {
            inconclusiveReasons += "bitmap memory evidence is missing."
        }

        val missingGestureCategories = requiredGestureCategories.keys.filter { category ->
            requiredGestureCategories.getValue(category).none(evidence.gestureStates::contains)
        }
        if (missingGestureCategories.isNotEmpty()) {
            inconclusiveReasons +=
                "gesture evidence is missing: ${missingGestureCategories.joinToString()}."
        }
        val missingCaptures = requiredCaptureKinds - evidence.captures
        if (missingCaptures.isNotEmpty()) {
            inconclusiveReasons += "capture evidence is missing: ${missingCaptures.joinToString()}."
        }

        val status = when {
            errors.isNotEmpty() -> BaselineAcceptanceStatus.FAIL
            inconclusiveReasons.isNotEmpty() -> BaselineAcceptanceStatus.INCONCLUSIVE
            else -> BaselineAcceptanceStatus.PASS
        }
        return BaselineAcceptanceResult(
            status = status,
            errors = errors.toList(),
            inconclusiveReasons = inconclusiveReasons.toList()
        )
    }
}
