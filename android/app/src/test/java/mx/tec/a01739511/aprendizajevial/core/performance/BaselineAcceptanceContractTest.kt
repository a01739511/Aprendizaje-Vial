package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BaselineAcceptanceContractTest {
    @Test
    fun missingBitmapVisibilityIsIncompleteNotPass() {
        val result = BaselineAcceptanceContract.evaluate(
            baselineEvidence(
                visualStates = emptyList()
            )
        )

        assertEquals(BaselineAcceptanceStatus.INCONCLUSIVE, result.status)
        assertFalse(result.isAccepted)
        assertTrue(result.inconclusiveReasons.any { it.contains("bitmap", ignoreCase = true) })
    }

    @Test
    fun completeBitmapEvidenceIsAccepted() {
        val result = BaselineAcceptanceContract.evaluate(baselineEvidence())

        assertEquals(BaselineAcceptanceStatus.PASS, result.status)
        assertTrue(result.isAccepted)
        assertTrue(result.errors.isEmpty())
        assertTrue(result.inconclusiveReasons.isEmpty())
    }

    @Test
    fun missingGestureSamplesAndCapturesAreIncompleteNotPass() {
        val result = BaselineAcceptanceContract.evaluate(
            baselineEvidence(
                gestureStates = setOf(BaselineGestureState.FIT_BASELINE),
                captures = setOf(BaselineCaptureKind.FULL_MAP)
            )
        )

        assertEquals(BaselineAcceptanceStatus.INCONCLUSIVE, result.status)
        assertFalse(result.isAccepted)
        assertTrue(result.inconclusiveReasons.any { it.contains("gesture", ignoreCase = true) })
        assertTrue(result.inconclusiveReasons.any { it.contains("zoom", ignoreCase = true) })
    }

    @Test
    fun underBudgetFrameOverrunsRemainValidTimingEvidence() {
        val result = BaselineAcceptanceContract.evaluate(
            baselineEvidence().copy(frameOverrunNanos = listOf(-8_000_000L, 0L))
        )

        assertEquals(BaselineAcceptanceStatus.PASS, result.status)
        assertTrue(result.isAccepted)
    }

    @Test
    fun anyObservedPanScaleSatisfiesTheContinuousPanRequirement() {
        val result = BaselineAcceptanceContract.evaluate(
            baselineEvidence(
                gestureStates = setOf(
                    BaselineGestureState.FIT_BASELINE,
                    BaselineGestureState.ZOOM_IN_GRADUAL,
                    BaselineGestureState.ZOOM_OUT_GRADUAL,
                    BaselineGestureState.PAN_MEDIUM,
                    BaselineGestureState.ZOOM_PAN_ALTERNATING
                )
            )
        )

        assertEquals(BaselineAcceptanceStatus.PASS, result.status)
        assertTrue(result.isAccepted)
    }

    private fun baselineEvidence(
        visualStates: List<BaselineVisualState> = listOf(BaselineVisualState.BITMAP_VISIBLE),
        gestureStates: Set<BaselineGestureState> = BaselineAcceptanceContract.requiredGestureStates,
        captures: Set<BaselineCaptureKind> = BaselineAcceptanceContract.requiredCaptureKinds
    ) = BaselineEvidence(
        deviceProfile = "test-device",
        entryToUsefulMapNanos = 120_000_000L,
        visualStates = visualStates,
        gestureStates = gestureStates,
        frameDurationNanos = listOf(8_000_000L, 12_000_000L),
        frameOverrunNanos = listOf(0L, 0L),
        bitmapBytes = 2_048L,
        captures = captures
    )
}
