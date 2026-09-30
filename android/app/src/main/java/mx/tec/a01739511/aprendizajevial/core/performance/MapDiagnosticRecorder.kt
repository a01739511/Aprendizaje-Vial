package mx.tec.a01739511.aprendizajevial.core.performance

/** Stable gesture-state labels used as DiagnosticSample.phase values. */
object MapDiagnosticGestureState {
    const val FIT_BASELINE = "FIT_BASELINE"
    const val ZOOM_IN_GRADUAL = "ZOOM_IN_GRADUAL"
    const val PAN_LOW = "PAN_LOW"
    const val PAN_MEDIUM = "PAN_MEDIUM"
    const val PAN_HIGH = "PAN_HIGH"
    const val ZOOM_OUT_GRADUAL = "ZOOM_OUT_GRADUAL"
    const val ZOOM_PAN_ALTERNATING = "ZOOM_PAN_ALTERNATING"
}

/** Public recording boundary for map gesture diagnostics. */
interface MapDiagnosticRecorder : AutoCloseable {
    fun mapPresented(metadata: DiagnosticRunMetadata)

    fun gestureStateChanged(state: String, timestampNanos: Long)

    fun gestureEnded(timestampNanos: Long)

    fun frameRendered(frame: DiagnosticFrame)
}

/** Null-object implementation used when map diagnostics are disabled. */
object NoOpMapDiagnosticRecorder : MapDiagnosticRecorder {
    override fun mapPresented(metadata: DiagnosticRunMetadata) = Unit

    override fun gestureStateChanged(state: String, timestampNanos: Long) = Unit

    override fun gestureEnded(timestampNanos: Long) = Unit

    override fun frameRendered(frame: DiagnosticFrame) = Unit

    override fun close() = Unit
}

/** Thread-safe in-memory map recorder that publishes one report when closed. */
class InMemoryMapDiagnosticRecorder(
    private val collector: DiagnosticReportCollector,
    private val reportSink: DiagnosticReportSink? = null
) : MapDiagnosticRecorder {
    private val lock = Any()
    private var run: DiagnosticRun? = null
    private var activeState: String? = null
    private var lastEventTimestampNanos: Long? = null
    private var lastFrameTimestampNanos: Long? = null
    private val stateChanges = mutableListOf<StateChange>()
    private var nextIteration = 0
    private var closed = false

    override fun mapPresented(metadata: DiagnosticRunMetadata) {
        synchronized(lock) {
            check(!closed) { "Cannot start a map diagnostic run after the recorder is closed." }
            check(run == null) { "A map diagnostic run is already active." }
            run = collector.startRun(metadata)
            activeState = null
            lastEventTimestampNanos = null
            lastFrameTimestampNanos = null
            stateChanges.clear()
            nextIteration = 0
        }
    }

    override fun gestureStateChanged(state: String, timestampNanos: Long) {
        require(state.isNotBlank()) { "state must not be blank." }
        require(timestampNanos >= 0L) { "timestampNanos must not be negative." }

        synchronized(lock) {
            if (closed) return
            ensureRunStarted()
            ensureMonotonicEvent(timestampNanos)
            activeState = state
            stateChanges += StateChange(timestampNanos, state)
            lastEventTimestampNanos = timestampNanos
        }
    }

    override fun gestureEnded(timestampNanos: Long) {
        require(timestampNanos >= 0L) { "timestampNanos must not be negative." }

        synchronized(lock) {
            if (closed) return
            ensureRunStarted()
            check(activeState != null) { "Cannot end a gesture before its state is set." }
            ensureMonotonicEvent(timestampNanos)
            activeState = null
            lastEventTimestampNanos = timestampNanos
        }
    }

    override fun frameRendered(frame: DiagnosticFrame) {
        synchronized(lock) {
            if (closed) return
            val diagnosticRun = run ?: return
            if (!isMonotonicFrame(frame.timestampNanos)) {
                // Window frame callbacks are asynchronous and may arrive after
                // a newer event with an older intended-vsync timestamp. Keep
                // the report valid and expose the observation as discarded.
                diagnosticRun.discardSample()
                return
            }
            val state = stateAt(frame.timestampNanos) ?: activeState ?: return
            diagnosticRun.record(frame.toSample(phase = state, iteration = nextIteration++))
            lastFrameTimestampNanos = frame.timestampNanos
        }
    }

    override fun close() {
        val report = synchronized(lock) {
            if (closed) return
            closed = true
            val diagnosticRun = run ?: return
            val snapshot = diagnosticRun.snapshot()
            diagnosticRun.close()
            run = null
            activeState = null
            snapshot
        }
        reportSink?.write(report)
    }

    private fun ensureRunStarted() {
        check(run != null) { "Call mapPresented before recording map diagnostics." }
    }

    private fun ensureMonotonicEvent(timestampNanos: Long) {
        require(isMonotonicEvent(timestampNanos)) {
            "Diagnostic timestamps must be monotonic."
        }
    }

    private fun isMonotonicEvent(timestampNanos: Long): Boolean {
        val previous = lastEventTimestampNanos
        return previous == null || timestampNanos >= previous
    }

    private fun isMonotonicFrame(timestampNanos: Long): Boolean {
        val previous = lastFrameTimestampNanos
        return previous == null || timestampNanos >= previous
    }

    private fun stateAt(timestampNanos: Long): String? = stateChanges
        .asReversed()
        .firstOrNull { change -> change.timestampNanos <= timestampNanos }
        ?.state

    private data class StateChange(
        val timestampNanos: Long,
        val state: String?
    )
}

private fun DiagnosticFrame.toSample(phase: String, iteration: Int): DiagnosticSample {
    val endedAtNanos = try {
        Math.addExact(timestampNanos, frameDurationCpuNanos)
    } catch (error: ArithmeticException) {
        throw IllegalArgumentException(
            "frame timestamp and duration overflow DiagnosticSample range.",
            error
        )
    }
    return DiagnosticSample(
        iteration = iteration,
        phase = phase,
        startedAtNanos = timestampNanos,
        endedAtNanos = endedAtNanos,
        frameOverrunNanos = frameOverrunNanos,
        frameDurationCpuNanos = frameDurationCpuNanos
    )
}
