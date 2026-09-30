package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class C5PatternContinuityContractTest {
    @Test
    fun onePhaseSourcePreservesNavigationOrderAdvancesAndStopsAfterClose() {
        val reports = mutableListOf<PatternDiagnosticReport>()
        val recorder = InMemoryPatternDiagnosticRecorder(
            metadata = DiagnosticRunMetadata(
                runId = "c5-pattern-continuity-contract-unique",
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
            reportSink = PatternDiagnosticReportSink { reports += it }
        )

        recorder.patternPhaseObserved("HOME", phaseTiles = 0f, timestampNanos = 100L)
        recorder.patternPhaseObserved(
            "MULTIPLAYER_SETUP",
            phaseTiles = 0.25f,
            timestampNanos = 200L
        )
        recorder.patternPhaseObserved("MINIGAMES", phaseTiles = 0.5f, timestampNanos = 300L)
        recorder.patternPhaseObserved("PODIUM", phaseTiles = 0.75f, timestampNanos = 400L)
        recorder.patternPhaseObserved("HOME", phaseTiles = 1f, timestampNanos = 500L)

        recorder.close()

        val report = reports.single()
        assertEquals(
            listOf("HOME", "MULTIPLAYER_SETUP", "MINIGAMES", "PODIUM", "HOME"),
            report.samples.map { it.screen }
        )
        assertEquals(
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
            report.samples.map { it.phaseTiles }
        )
        assertEquals(
            DiagnosticValidationStatus.VALID,
            PatternEvidenceValidator.validate(report).status
        )

        assertThrows(IllegalStateException::class.java) {
            recorder.patternPhaseObserved("HOME", phaseTiles = 1.25f, timestampNanos = 600L)
        }
        assertEquals(1, reports.size)
    }
}
