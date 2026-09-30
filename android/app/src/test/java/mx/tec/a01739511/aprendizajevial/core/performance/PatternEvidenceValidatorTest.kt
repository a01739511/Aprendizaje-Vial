package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternEvidenceValidatorTest {
    @Test
    fun presentScreensWithoutPhaseAdvancementAreInconclusive() {
        val report = PatternDiagnosticReport(
            metadata = DiagnosticRunMetadata(
                runId = "pattern-no-advancement",
                scenario = DiagnosticScenarioCatalog.PATTERN_SCREEN_CONTINUITY,
                apkVersion = "test-apk",
                deviceModel = "test-device",
                apiLevel = 36,
                orientation = "portrait",
                refreshRateHz = 60f,
                warmupIterations = 0,
                measuredIterations = 1,
                cacheState = DiagnosticCacheState.COLD
            ),
            samples = listOf(
                PatternPhaseSample("HOME", phaseTiles = 0f, observedAtNanos = 100L),
                PatternPhaseSample(
                    "MULTIPLAYER_SETUP",
                    phaseTiles = 0f,
                    observedAtNanos = 200L
                ),
                PatternPhaseSample("HOME", phaseTiles = 0f, observedAtNanos = 300L)
            )
        )

        val result = PatternEvidenceValidator.validate(report)

        assertEquals(DiagnosticValidationStatus.INCONCLUSIVE, result.status)
        assertTrue(result.inconclusiveReasons.any { it.contains("phase", ignoreCase = true) })
    }
}
