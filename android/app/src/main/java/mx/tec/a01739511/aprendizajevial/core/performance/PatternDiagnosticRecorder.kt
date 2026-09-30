package mx.tec.a01739511.aprendizajevial.core.performance

/** One raw observation of the animated background pattern. */
data class PatternPhaseSample(
    val screen: String,
    val phaseTiles: Float,
    val observedAtNanos: Long,
    val animationEnabled: Boolean = true
) {
    init {
        require(screen.isNotBlank()) { "screen must not be blank." }
        require(phaseTiles.isFinite()) { "phaseTiles must be finite." }
    }
}

/** Immutable report for one pattern-continuity diagnostic execution. */
data class PatternDiagnosticReport(
    val metadata: DiagnosticRunMetadata,
    val samples: List<PatternPhaseSample>
)

/** Sink used to persist a completed pattern diagnostic report. */
fun interface PatternDiagnosticReportSink {
    fun write(report: PatternDiagnosticReport)
}

/** Public recording boundary for pattern-continuity diagnostics. */
interface PatternDiagnosticRecorder : AutoCloseable {
    fun patternPhaseObserved(
        screen: String,
        phaseTiles: Float,
        animationEnabled: Boolean = true,
        timestampNanos: Long = System.nanoTime()
    )
}

/** Null-object implementation used when pattern diagnostics are disabled. */
object NoOpPatternDiagnosticRecorder : PatternDiagnosticRecorder {
    override fun patternPhaseObserved(
        screen: String,
        phaseTiles: Float,
        animationEnabled: Boolean,
        timestampNanos: Long
    ) = Unit

    override fun close() = Unit
}

/** Thread-safe in-memory recorder that publishes one report when closed. */
class InMemoryPatternDiagnosticRecorder(
    private val metadata: DiagnosticRunMetadata,
    private val reportSink: PatternDiagnosticReportSink
) : PatternDiagnosticRecorder {
    private val lock = Any()
    private val samples = mutableListOf<PatternPhaseSample>()
    private var closed = false

    override fun patternPhaseObserved(
        screen: String,
        phaseTiles: Float,
        animationEnabled: Boolean,
        timestampNanos: Long
    ) {
        val sample = PatternPhaseSample(
            screen = screen,
            phaseTiles = phaseTiles,
            observedAtNanos = timestampNanos,
            animationEnabled = animationEnabled
        )
        synchronized(lock) {
            check(!closed) { "Cannot record pattern diagnostics after the recorder is closed." }
            samples += sample
        }
    }

    override fun close() {
        val report = synchronized(lock) {
            if (closed) return
            closed = true
            PatternDiagnosticReport(metadata = metadata, samples = samples.toList())
        }
        reportSink.write(report)
    }
}
