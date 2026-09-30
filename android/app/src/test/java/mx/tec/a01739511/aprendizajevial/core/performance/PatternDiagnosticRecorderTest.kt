package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PatternDiagnosticRecorderTest {
    @Test
    fun recordsScreenPhaseAndControlledTimestampInOrderAndPublishesOnClose() {
        val reports = mutableListOf<PatternDiagnosticReport>()
        val recorder = InMemoryPatternDiagnosticRecorder(
            metadata = metadata(),
            reportSink = PatternDiagnosticReportSink { reports += it }
        )

        recorder.patternPhaseObserved("HOME", phaseTiles = 0.25f, timestampNanos = 100L)
        recorder.patternPhaseObserved(
            "MULTIPLAYER_SETUP",
            phaseTiles = 0.5f,
            timestampNanos = 200L
        )
        recorder.close()

        assertEquals(1, reports.size)
        assertEquals(metadata(), reports.single().metadata)
        assertEquals(
            listOf(
                PatternPhaseSample("HOME", 0.25f, 100L),
                PatternPhaseSample("MULTIPLAYER_SETUP", 0.5f, 200L)
            ),
            reports.single().samples
        )
    }

    @Test
    fun closeIsIdempotentAndRejectsObservationsAfterClosing() {
        val reports = mutableListOf<PatternDiagnosticReport>()
        val recorder = InMemoryPatternDiagnosticRecorder(
            metadata = metadata(),
            reportSink = PatternDiagnosticReportSink { reports += it }
        )

        recorder.patternPhaseObserved("HOME", phaseTiles = 0.25f, timestampNanos = 100L)
        recorder.close()
        recorder.close()

        assertEquals(1, reports.size)
        assertThrows(IllegalStateException::class.java) {
            recorder.patternPhaseObserved("HOME", phaseTiles = 0.5f, timestampNanos = 200L)
        }
    }

    @Test
    fun recordsConcurrentObservationsWithoutLoss() {
        val reports = mutableListOf<PatternDiagnosticReport>()
        val recorder = InMemoryPatternDiagnosticRecorder(
            metadata = metadata(),
            reportSink = PatternDiagnosticReportSink { reports += it }
        )
        val executor = Executors.newFixedThreadPool(4)
        val observationsPerWorker = 100

        try {
            val futures = (0 until 4).map { worker ->
                executor.submit {
                    repeat(observationsPerWorker) { observation ->
                        recorder.patternPhaseObserved(
                            screen = "SCREEN_$worker",
                            phaseTiles = observation.toFloat(),
                            timestampNanos = worker * observationsPerWorker + observation.toLong()
                        )
                    }
                }
            }
            futures.forEach { it.get() }
        } finally {
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }

        recorder.close()

        assertEquals(4 * observationsPerWorker, reports.single().samples.size)
    }

    @Test
    fun jsonSinkWritesEscapedMetadataAndSamplesToTheConfiguredFile() {
        val directory = Files.createTempDirectory("pattern-diagnostic-test").toFile()
        val report = PatternDiagnosticReport(
            metadata = metadata(
                runId = "run\"1",
                scenario = "line\nscenario",
                orientation = "portrait\\test",
                executionMode = DiagnosticExecutionMode.ACCEPTANCE
            ),
            samples = listOf(
                PatternPhaseSample(
                    screen = "HOME\"\n\\\t\u0001",
                    phaseTiles = 1.5f,
                    observedAtNanos = 42L
                )
            )
        )

        try {
            JsonPatternDiagnosticReportSink(directory, filePrefix = "pattern").write(report)

            val output = File(directory, "pattern-run_1.json").readText()
            assertTrue(output.contains("\"runId\": \"run\\\"1\""))
            assertTrue(output.contains("\"scenario\": \"line\\nscenario\""))
            assertTrue(output.contains("\"orientation\": \"portrait\\\\test\""))
            assertTrue(output.contains("\"executionMode\": \"ACCEPTANCE\""))
            assertTrue(output.contains("\"screen\": \"HOME\\\"\\n\\\\\\t\\u0001\""))
            assertTrue(output.contains("\"phaseTiles\": 1.5"))
            assertTrue(output.contains("\"observedAtNanos\": 42"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun jsonSinkPersistsInconclusiveValidationWhenPhaseDoesNotAdvance() {
        val directory = Files.createTempDirectory("pattern-validation-test").toFile()
        val report = PatternDiagnosticReport(
            metadata = metadata(),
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

        try {
            JsonPatternDiagnosticReportSink(directory, filePrefix = "pattern").write(report)

            val output = File(directory, "pattern-pattern-run-1.json").readText()
            assertTrue(output.contains("\"status\": \"INCONCLUSIVE\""))
            assertTrue(output.contains("Pattern phase did not advance"))
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun metadata(
        runId: String = "pattern-run-1",
        scenario: String = "pattern-screen-switch",
        orientation: String = "portrait",
        executionMode: DiagnosticExecutionMode = DiagnosticExecutionMode.CAUSAL
    ) = DiagnosticRunMetadata(
        runId = runId,
        scenario = scenario,
        apkVersion = "test-apk",
        deviceModel = "test-device",
        apiLevel = 36,
        orientation = orientation,
        refreshRateHz = 60f,
        warmupIterations = 0,
        measuredIterations = 1,
        cacheState = DiagnosticCacheState.COLD,
        executionMode = executionMode
    )
}
