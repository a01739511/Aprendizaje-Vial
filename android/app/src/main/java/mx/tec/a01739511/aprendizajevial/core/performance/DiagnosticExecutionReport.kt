package mx.tec.a01739511.aprendizajevial.core.performance

import kotlin.math.ceil

/** Contract for one scenario and the evidence required to consider its runs complete. */
data class DiagnosticScenarioExpectation(
    val scenario: String,
    val expectedRuns: Int = 1,
    val minimumSamplesPerRun: Int = 1,
    val requiredPhases: Set<String> = emptySet(),
    val associatedTraceNames: Set<String> = emptySet()
) {
    init {
        require(scenario.isNotBlank()) { "scenario must not be blank." }
        require(expectedRuns > 0) { "expectedRuns must be positive." }
        require(minimumSamplesPerRun >= 0) {
            "minimumSamplesPerRun must not be negative."
        }
        require(requiredPhases.none { it.isBlank() }) {
            "requiredPhases must not contain blank values."
        }
        require(associatedTraceNames.none { it.isBlank() }) {
            "associatedTraceNames must not contain blank values."
        }
    }
}

/** Immutable execution contract used to validate a collection of raw reports. */
data class DiagnosticExecutionManifest(
    val executionId: String,
    val expectedScenarios: List<DiagnosticScenarioExpectation>,
    val referenceMetadata: DiagnosticRunMetadata,
    val executionMode: DiagnosticExecutionMode = DiagnosticExecutionMode.CAUSAL
) {
    init {
        require(executionId.isNotBlank()) { "executionId must not be blank." }
        require(expectedScenarios.isNotEmpty()) {
            "expectedScenarios must not be empty."
        }
        require(expectedScenarios.map { it.scenario }.toSet().size == expectedScenarios.size) {
            "expectedScenarios must not contain duplicate scenario names."
        }
        require(referenceMetadata.executionMode == executionMode) {
            "referenceMetadata.executionMode must match executionMode."
        }
    }

    /** Total number of reports required by all scenario expectations. */
    val expectedRunCount: Int
        get() = expectedScenarios.sumOf { it.expectedRuns }
}

/** Stable validation outcome for a diagnostic execution. */
enum class DiagnosticValidationStatus {
    VALID,
    INVALID,
    INCONCLUSIVE
}

/** Validation outcome; messages are stable, human-readable diagnostic facts. */
data class DiagnosticValidationResult(
    val status: DiagnosticValidationStatus,
    val errors: List<String>,
    val inconclusiveReasons: List<String> = emptyList()
) {
    val isValid: Boolean
        get() = status == DiagnosticValidationStatus.VALID
}

/** Nearest-rank percentile values in nanoseconds; null means no value was available. */
data class DiagnosticFramePercentiles(
    val p50Nanos: Long?,
    val p90Nanos: Long?,
    val p95Nanos: Long?,
    val p99Nanos: Long?,
    val maxNanos: Long?
)

/**
 * Per-run timing summary.
 *
 * `sampleCount` is the number of samples retained in the report. `discardedSampleCount`
 * counts observations explicitly rejected by the recorder and is not inferred from gaps.
 * `missingFrameTimingCount` counts retained samples missing either CPU duration or overrun;
 * those samples remain visible in `sampleCount` but are omitted from the corresponding
 * percentile series. `framesOverBudgetCount` counts retained samples whose CPU duration is
 * strictly greater than the refresh-rate budget; a missing CPU duration cannot be classified.
 */
data class DiagnosticRunSummary(
    val metadata: DiagnosticRunMetadata,
    val sampleCount: Int,
    val discardedSampleCount: Int,
    val missingFrameTimingCount: Int,
    val framesOverBudgetCount: Int,
    val frameDurationCpuNanos: DiagnosticFramePercentiles,
    val frameOverrunNanos: DiagnosticFramePercentiles,
    val associatedTraceNames: List<String>
)

/** Complete platform-neutral result of one diagnostic execution. */
data class DiagnosticExecutionSummary(
    val manifest: DiagnosticExecutionManifest,
    val validation: DiagnosticValidationResult,
    val runs: List<DiagnosticRunSummary>,
    val generatedAtNanos: Long
)

/** Validates raw reports and deterministically derives summaries from them. */
object DiagnosticExecutionReportGenerator {
    /**
     * Validates report count, scenario coverage, required evidence, and device metadata.
     * Reports are never mutated and all failures are returned in stable iteration order.
     */
    fun validate(
        manifest: DiagnosticExecutionManifest,
        reports: List<DiagnosticRunReport>
    ): DiagnosticValidationResult {
        val errors = mutableListOf<String>()
        val inconclusiveReasons = mutableListOf<String>()
        val expectationsByScenario = manifest.expectedScenarios.associateBy { it.scenario }

        if (reports.size != manifest.expectedRunCount) {
            val reason = "Expected ${manifest.expectedRunCount} executions but received ${reports.size}."
            errors += reason
            inconclusiveReasons += reason
        }

        reports.groupingBy { it.metadata.runId }
            .eachCount()
            .filterValues { count -> count > 1 }
            .keys
            .sorted()
            .forEach { runId ->
                errors += "Run id '$runId' appears more than once."
            }

        reports.forEach { report ->
            val metadata = report.metadata
            val expectation = expectationsByScenario[metadata.scenario]
            if (expectation == null) {
                errors += "Unexpected scenario '${metadata.scenario}' in run '${metadata.runId}'."
                return@forEach
            }

            errors += metadataCompatibilityErrors(manifest.referenceMetadata, metadata)
                .map { field ->
                    "Run '${metadata.runId}' has incompatible $field for scenario '${metadata.scenario}'."
                }

            if (report.samples.size < expectation.minimumSamplesPerRun) {
                val reason = "Run '${metadata.runId}' for scenario '${metadata.scenario}' is incomplete: " +
                    "expected at least ${expectation.minimumSamplesPerRun} samples but received " +
                    "${report.samples.size}."
                errors += reason
                inconclusiveReasons += reason
            }

            val observedPhases = report.samples.map { it.phase }.toSet()
            expectation.requiredPhases
                .filterNot(observedPhases::contains)
                .sorted()
                .forEach { phase ->
                    val reason = "Run '${metadata.runId}' for scenario '${metadata.scenario}' is incomplete: " +
                        "required phase '$phase' was not observed."
                    errors += reason
                    inconclusiveReasons += reason
                }
        }

        manifest.expectedScenarios.forEach { expectation ->
            val actualRuns = reports.count { it.metadata.scenario == expectation.scenario }
            if (actualRuns != expectation.expectedRuns) {
                val reason = "Scenario '${expectation.scenario}' expected ${expectation.expectedRuns} runs " +
                    "but received $actualRuns."
                errors += reason
                inconclusiveReasons += reason
            }
        }

        val status = when {
            errors.any { it !in inconclusiveReasons } -> DiagnosticValidationStatus.INVALID
            inconclusiveReasons.isNotEmpty() -> DiagnosticValidationStatus.INCONCLUSIVE
            else -> DiagnosticValidationStatus.VALID
        }
        return DiagnosticValidationResult(
            status = status,
            errors = errors.toList(),
            inconclusiveReasons = inconclusiveReasons.toList()
        )
    }

    /**
     * Summarizes reports without requiring validation to pass, preserving evidence of an
     * incomplete or incompatible execution for diagnosis. The timestamp is caller-controlled
     * when deterministic output is required.
     */
    fun summarize(
        manifest: DiagnosticExecutionManifest,
        reports: List<DiagnosticRunReport>,
        generatedAtNanos: Long = System.nanoTime()
    ): DiagnosticExecutionSummary {
        val expectationsByScenario = manifest.expectedScenarios.associateBy { it.scenario }
        val validation = validate(manifest, reports)
        val summaries = reports.map { report ->
            summarizeRun(report, expectationsByScenario[report.metadata.scenario])
        }
        return DiagnosticExecutionSummary(
            manifest = manifest,
            validation = validation,
            runs = summaries,
            generatedAtNanos = generatedAtNanos
        )
    }

    /** Calculates nearest-rank p50, p90, p95, p99, and maximum values. */
    fun percentiles(values: List<Long>): DiagnosticFramePercentiles {
        if (values.isEmpty()) {
            return DiagnosticFramePercentiles(
                p50Nanos = null,
                p90Nanos = null,
                p95Nanos = null,
                p99Nanos = null,
                maxNanos = null
            )
        }
        require(values.all { it >= 0L }) { "percentile values must not be negative." }
        val sorted = values.sorted()
        return DiagnosticFramePercentiles(
            p50Nanos = nearestRank(sorted, 0.50),
            p90Nanos = nearestRank(sorted, 0.90),
            p95Nanos = nearestRank(sorted, 0.95),
            p99Nanos = nearestRank(sorted, 0.99),
            maxNanos = sorted.last()
        )
    }

    private fun summarizeRun(
        report: DiagnosticRunReport,
        expectation: DiagnosticScenarioExpectation?
    ): DiagnosticRunSummary {
        val samples = report.samples
        val cpuDurations = samples.mapNotNull { it.frameDurationCpuNanos }
        val overruns = samples.mapNotNull { it.frameOverrunNanos }
        val budgetNanos = frameBudgetNanos(report.metadata.refreshRateHz)
        return DiagnosticRunSummary(
            metadata = report.metadata,
            sampleCount = samples.size,
            discardedSampleCount = report.discardedSampleCount,
            missingFrameTimingCount = samples.count {
                it.frameDurationCpuNanos == null || it.frameOverrunNanos == null
            },
            framesOverBudgetCount = cpuDurations.count { it > budgetNanos },
            frameDurationCpuNanos = percentiles(cpuDurations),
            frameOverrunNanos = percentiles(overruns),
            associatedTraceNames = expectation?.associatedTraceNames?.sorted().orEmpty()
        )
    }

    private fun metadataCompatibilityErrors(
        reference: DiagnosticRunMetadata,
        actual: DiagnosticRunMetadata
    ): List<String> = buildList {
        if (actual.apkVersion != reference.apkVersion) add("APK version")
        if (actual.deviceModel != reference.deviceModel) add("device model")
        if (actual.apiLevel != reference.apiLevel) add("API level")
        if (actual.orientation != reference.orientation) add("orientation")
        if (actual.refreshRateHz != reference.refreshRateHz) add("refresh rate")
        if (actual.cacheState != reference.cacheState) add("cache state")
        if (actual.warmupIterations != reference.warmupIterations) add("warmup iterations")
        if (actual.measuredIterations != reference.measuredIterations) add("measured iterations")
        if (actual.executionMode != reference.executionMode) add("execution mode")
    }

    private fun frameBudgetNanos(refreshRateHz: Float): Long =
        (1_000_000_000.0 / refreshRateHz.toDouble()).toLong().coerceAtLeast(1L)

    private fun nearestRank(sortedValues: List<Long>, percentile: Double): Long {
        val rank = ceil(percentile * sortedValues.size).toInt().coerceIn(1, sortedValues.size)
        return sortedValues[rank - 1]
    }
}
