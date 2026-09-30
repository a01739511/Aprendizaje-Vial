package mx.tec.a01739511.aprendizajevial.core.performance

/** Cache state recorded with a diagnostic run so cold and warm data stay comparable. */
enum class DiagnosticCacheState {
    COLD,
    WARM
}

/** Metadata that identifies the exact execution represented by a diagnostic report. */
data class DiagnosticRunMetadata(
    val runId: String,
    val scenario: String,
    val apkVersion: String,
    val deviceModel: String,
    val apiLevel: Int,
    val orientation: String,
    val refreshRateHz: Float,
    val warmupIterations: Int,
    val measuredIterations: Int,
    val cacheState: DiagnosticCacheState,
    val executionMode: DiagnosticExecutionMode = DiagnosticExecutionMode.CAUSAL
) {
    init {
        require(runId.isNotBlank()) { "runId must not be blank." }
        require(scenario.isNotBlank()) { "scenario must not be blank." }
        require(apkVersion.isNotBlank()) { "apkVersion must not be blank." }
        require(deviceModel.isNotBlank()) { "deviceModel must not be blank." }
        require(apiLevel > 0) { "apiLevel must be positive." }
        require(orientation.isNotBlank()) { "orientation must not be blank." }
        require(refreshRateHz.isFinite() && refreshRateHz > 0f) {
            "refreshRateHz must be finite and positive."
        }
        require(warmupIterations >= 0) { "warmupIterations must not be negative." }
        require(measuredIterations >= 0) { "measuredIterations must not be negative." }
    }
}

/** One raw observation captured during a diagnostic run. */
data class DiagnosticSample(
    val iteration: Int,
    val phase: String,
    val startedAtNanos: Long,
    val endedAtNanos: Long,
    val frameOverrunNanos: Long? = null,
    val frameDurationCpuNanos: Long? = null
) {
    init {
        require(iteration >= 0) { "iteration must not be negative." }
        require(phase.isNotBlank()) { "phase must not be blank." }
        require(endedAtNanos >= startedAtNanos) {
            "endedAtNanos must not precede startedAtNanos."
        }
        require(frameDurationCpuNanos == null || frameDurationCpuNanos >= 0L) {
            "frameDurationCpuNanos must not be negative."
        }
    }
}

/** Immutable report for exactly one diagnostic execution. */
data class DiagnosticRunReport(
    val metadata: DiagnosticRunMetadata,
    val samples: List<DiagnosticSample>,
    val discardedSampleCount: Int = 0
) {
    init {
        require(discardedSampleCount >= 0) { "discardedSampleCount must not be negative." }
    }
}

/** Public recording boundary used by tests and future diagnostic instrumentation. */
interface DiagnosticRun : AutoCloseable {
    val isClosed: Boolean

    fun record(sample: DiagnosticSample)

    fun discardSample()

    fun snapshot(): DiagnosticRunReport
}

/** Factory boundary that creates independent diagnostic executions. */
interface DiagnosticReportCollector {
    fun startRun(metadata: DiagnosticRunMetadata): DiagnosticRun
}

/** Thread-safe in-memory collector with no production UI or navigation side effects. */
class InMemoryDiagnosticReportCollector : DiagnosticReportCollector {
    override fun startRun(metadata: DiagnosticRunMetadata): DiagnosticRun =
        InMemoryDiagnosticRun(metadata)
}

private class InMemoryDiagnosticRun(
    private val metadata: DiagnosticRunMetadata
) : DiagnosticRun {
    private val lock = Any()
    private val samples = mutableListOf<DiagnosticSample>()
    private var discardedSampleCount = 0
    private var closed = false

    override val isClosed: Boolean
        get() = synchronized(lock) { closed }

    override fun record(sample: DiagnosticSample) {
        synchronized(lock) {
            ensureOpen()
            samples += sample
        }
    }

    override fun discardSample() {
        synchronized(lock) {
            ensureOpen()
            discardedSampleCount += 1
        }
    }

    override fun snapshot(): DiagnosticRunReport = synchronized(lock) {
        DiagnosticRunReport(
            metadata = metadata,
            samples = samples.toList(),
            discardedSampleCount = discardedSampleCount
        )
    }

    override fun close() {
        synchronized(lock) {
            closed = true
        }
    }

    private fun ensureOpen() {
        check(!closed) { "Cannot modify a diagnostic run after it is closed." }
    }
}
