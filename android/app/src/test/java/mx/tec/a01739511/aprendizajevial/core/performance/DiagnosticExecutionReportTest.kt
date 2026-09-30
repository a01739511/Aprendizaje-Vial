package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DiagnosticExecutionReportTest {
    @Test
    fun validateAcceptsACompleteExecutionWithCompatibleMetadata() {
        val manifest = manifest(
            DiagnosticScenarioExpectation(
                scenario = "HOME_TO_MULTIPLAYER",
                expectedRuns = 1,
                minimumSamplesPerRun = 2,
                requiredPhases = setOf("ORIGIN", "DESTINATION"),
                associatedTraceNames = setOf("navigation.request", "navigation.present")
            )
        )
        val report = report(
            scenario = "HOME_TO_MULTIPLAYER",
            samples = listOf(
                sample(iteration = 0, phase = "ORIGIN"),
                sample(iteration = 1, phase = "DESTINATION")
            )
        )

        val result = DiagnosticExecutionReportGenerator.validate(manifest, listOf(report))

        assertTrue(result.isValid)
    }

    @Test
    fun validateRejectsIncompleteAndIncompatibleExecution() {
        val manifest = manifest(
            DiagnosticScenarioExpectation(
                scenario = "HOME_TO_MULTIPLAYER",
                minimumSamplesPerRun = 2,
                requiredPhases = setOf("ORIGIN", "DESTINATION")
            )
        )
        val report = report(
            scenario = "HOME_TO_MULTIPLAYER",
            samples = listOf(sample(iteration = 0, phase = "ORIGIN"))
        ).copy(
            metadata = report(
                scenario = "HOME_TO_MULTIPLAYER",
                samples = emptyList()
            ).metadata.copy(deviceModel = "other-device")
        )

        val result = DiagnosticExecutionReportGenerator.validate(manifest, listOf(report))

        assertTrue(!result.isValid)
        assertTrue(result.errors.any { it.contains("device model") })
        assertTrue(result.errors.any { it.contains("at least 2 samples") })
        assertTrue(result.errors.any { it.contains("DESTINATION") })
    }

    @Test
    fun validateClassifiesMissingSamplesAsInconclusive() {
        val manifest = manifest(
            DiagnosticScenarioExpectation(
                scenario = "HOME_TO_MULTIPLAYER",
                minimumSamplesPerRun = 2
            )
        )
        val incompleteReport = report(
            scenario = "HOME_TO_MULTIPLAYER",
            samples = listOf(sample(iteration = 0, phase = "FRAME"))
        ).copy(
            metadata = report(
                scenario = "HOME_TO_MULTIPLAYER",
                samples = emptyList()
            ).metadata.copy(measuredIterations = 2)
        )

        val result = DiagnosticExecutionReportGenerator.validate(manifest, listOf(incompleteReport))

        assertEquals(DiagnosticValidationStatus.INCONCLUSIVE, result.status)
        assertTrue(!result.isValid)
        assertTrue(result.inconclusiveReasons.any { it.contains("at least 2 samples") })
    }

    @Test
    fun validateRejectsDuplicateRunIdsAndDifferentMeasurementProtocol() {
        val manifest = manifest(
            DiagnosticScenarioExpectation(scenario = "HOME_TO_MULTIPLAYER", expectedRuns = 2)
        )
        val first = report("HOME_TO_MULTIPLAYER", listOf(sample(0, "ORIGIN")))
        val second = first.copy(
            metadata = first.metadata.copy(measuredIterations = 99)
        )

        val result = DiagnosticExecutionReportGenerator.validate(manifest, listOf(first, second))

        assertTrue(!result.isValid)
        assertTrue(result.errors.any { it.contains("appears more than once") })
        assertTrue(result.errors.any { it.contains("measured iterations") })
    }

    @Test
    fun percentilesReturnNullWhenTheTimingSeriesIsEmpty() {
        val percentiles = DiagnosticExecutionReportGenerator.percentiles(emptyList())

        assertTrue(percentiles.p50Nanos == null)
        assertTrue(percentiles.p90Nanos == null)
        assertTrue(percentiles.p95Nanos == null)
        assertTrue(percentiles.p99Nanos == null)
        assertTrue(percentiles.maxNanos == null)
    }

    @Test
    fun summarizeUsesNearestRankPercentilesBudgetAndDiscardedEvidence() {
        val manifest = manifest(
            DiagnosticScenarioExpectation(
                scenario = "HOME_TO_MULTIPLAYER",
                associatedTraceNames = setOf("trace.z", "trace.a")
            )
        )
        val report = report(
            scenario = "HOME_TO_MULTIPLAYER",
            samples = listOf(
                timedSample(0, cpuDuration = 10_000_000L, overrun = 0L),
                timedSample(1, cpuDuration = 17_000_000L, overrun = 1_000L),
                timedSample(2, cpuDuration = 20_000_000L, overrun = 2_000L),
                timedSample(3, cpuDuration = 25_000_000L, overrun = null)
            ),
            discardedSampleCount = 2
        )

        val summary = DiagnosticExecutionReportGenerator.summarize(
            manifest = manifest,
            reports = listOf(report),
            generatedAtNanos = 99L
        )
        val run = summary.runs.single()

        assertEquals(99L, summary.generatedAtNanos)
        assertEquals(4, run.sampleCount)
        assertEquals(2, run.discardedSampleCount)
        assertEquals(1, run.missingFrameTimingCount)
        assertEquals(3, run.framesOverBudgetCount)
        assertEquals(17_000_000L, run.frameDurationCpuNanos.p50Nanos)
        assertEquals(25_000_000L, run.frameDurationCpuNanos.p99Nanos)
        assertEquals(listOf("trace.a", "trace.z"), run.associatedTraceNames)
    }

    @Test
    fun jsonSinkWritesValidationSummaryAndEvidence() {
        val directory = Files.createTempDirectory("execution-report-test").toFile()
        val manifest = manifest(
            DiagnosticScenarioExpectation(
                scenario = "HOME_TO_MULTIPLAYER",
                associatedTraceNames = setOf("trace.navigation")
            )
        )
        val summary = DiagnosticExecutionReportGenerator.summarize(
            manifest = manifest,
            reports = listOf(
                report(
                    "HOME_TO_MULTIPLAYER",
                    listOf(timedSample(0, 1L, 0L), timedSample(1, 1L, 0L))
                )
            ),
            generatedAtNanos = 7L
        )

        try {
            JsonDiagnosticExecutionReportSink(directory).write(summary)

            val output = File(directory, "d4-summary-diagnostic-execution-1.json").readText()
            assertTrue(output.contains("\"isValid\": true"))
            assertTrue(output.contains("\"status\": \"VALID\""))
            assertTrue(output.contains("\"executionMode\": \"CAUSAL\""))
            assertTrue(output.contains("\"generatedAtNanos\": 7"))
            assertTrue(output.contains("\"framesOverBudgetCount\": 0"))
            assertTrue(output.contains("\"trace.navigation\""))
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun manifest(expectation: DiagnosticScenarioExpectation) = DiagnosticExecutionManifest(
        executionId = "diagnostic-execution-1",
        expectedScenarios = listOf(expectation),
        referenceMetadata = referenceMetadata()
    )

    private fun report(
        scenario: String,
        samples: List<DiagnosticSample>,
        discardedSampleCount: Int = 0
    ) = DiagnosticRunReport(
        metadata = DiagnosticRunMetadata(
            runId = "run-1",
            scenario = scenario,
            apkVersion = referenceMetadata().apkVersion,
            deviceModel = referenceMetadata().deviceModel,
            apiLevel = referenceMetadata().apiLevel,
            orientation = referenceMetadata().orientation,
            refreshRateHz = referenceMetadata().refreshRateHz,
            warmupIterations = 1,
            measuredIterations = samples.size,
            cacheState = DiagnosticCacheState.COLD
        ),
        samples = samples,
        discardedSampleCount = discardedSampleCount
    )

    private fun timedSample(
        iteration: Int,
        cpuDuration: Long,
        overrun: Long?
    ) = DiagnosticSample(
        iteration = iteration,
        phase = "FRAME",
        startedAtNanos = iteration * 1_000_000L,
        endedAtNanos = iteration * 1_000_000L + cpuDuration,
        frameDurationCpuNanos = cpuDuration,
        frameOverrunNanos = overrun
    )

    private fun referenceMetadata() = DiagnosticRunMetadata(
        runId = "reference",
        scenario = "REFERENCE",
        apkVersion = "debug-1",
        deviceModel = "test-device",
        apiLevel = 36,
        orientation = "portrait",
        refreshRateHz = 60f,
        warmupIterations = 1,
        measuredIterations = 2,
        cacheState = DiagnosticCacheState.COLD
    )

    private fun sample(iteration: Int, phase: String) = DiagnosticSample(
        iteration = iteration,
        phase = phase,
        startedAtNanos = iteration * 1_000L,
        endedAtNanos = iteration * 1_000L + 100L
    )
}
