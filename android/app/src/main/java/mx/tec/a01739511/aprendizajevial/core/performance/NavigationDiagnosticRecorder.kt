package mx.tec.a01739511.aprendizajevial.core.performance

import java.util.ArrayDeque
import java.util.UUID

/** One raw frame observation delivered by the Android frame adapter. */
data class DiagnosticFrame(
    val timestampNanos: Long,
    val frameDurationCpuNanos: Long,
    val frameOverrunNanos: Long
) {
    init {
        require(timestampNanos >= 0L) { "timestampNanos must not be negative." }
        require(frameDurationCpuNanos >= 0L) {
            "frameDurationCpuNanos must not be negative."
        }
    }
}

/** Stable phase labels used to delimit a navigation frame window. */
object DiagnosticFramePhase {
    const val ORIGIN_BEFORE_REQUEST = "ORIGIN_BEFORE_REQUEST"
    const val TRANSITION = "TRANSITION"
    const val DESTINATION_AFTER_PRESENTATION = "DESTINATION_AFTER_PRESENTATION"
}

/** Sink used to make completed diagnostic reports recoverable by a test or tool. */
fun interface DiagnosticReportSink {
    fun write(report: DiagnosticRunReport)
}

/** Public event boundary shared by the activity and the screen host. */
interface NavigationDiagnosticRecorder : AutoCloseable {
    fun navigationRequested(destination: String, timestampNanos: Long)

    fun screenPresented(destination: String, timestampNanos: Long)

    fun frameRendered(frame: DiagnosticFrame)
}

/** Null-object implementation used when the diagnostic intent flag is absent. */
object NoOpNavigationDiagnosticRecorder : NavigationDiagnosticRecorder {
    override fun navigationRequested(destination: String, timestampNanos: Long) = Unit

    override fun screenPresented(destination: String, timestampNanos: Long) = Unit

    override fun frameRendered(frame: DiagnosticFrame) = Unit

    override fun close() = Unit
}

/**
 * Platform-neutral navigation recorder. It retains a small frame history before
 * a request and closes a report after two frames following presentation.
 *
 * This class does not decide whether a frame is good or bad. It only preserves
 * raw timing observations and labels their relation to the navigation events.
 */
class InMemoryNavigationDiagnosticRecorder(
    private val collector: DiagnosticReportCollector,
    private val metadataFactory: (runId: String, scenario: String) -> DiagnosticRunMetadata,
    private val runIdFactory: () -> String = { UUID.randomUUID().toString() },
    private val reportSink: DiagnosticReportSink? = null,
    private val framesBeforeRequest: Int = 2,
    private val framesAfterPresentation: Int = 2
) : NavigationDiagnosticRecorder {
    init {
        require(framesBeforeRequest >= 0) { "framesBeforeRequest must not be negative." }
        require(framesAfterPresentation > 0) {
            "framesAfterPresentation must be positive."
        }
    }

    private val lock = Any()
    private val recentFrames = ArrayDeque<DiagnosticFrame>()
    private var currentDestination: String? = null
    private var activeTransition: ActiveTransition? = null
    private var closed = false

    override fun navigationRequested(destination: String, timestampNanos: Long) {
        require(destination.isNotBlank()) { "destination must not be blank." }
        require(timestampNanos >= 0L) { "timestampNanos must not be negative." }

        val completedReport = synchronized(lock) {
            if (closed) return@synchronized null

            val previous = finishActiveTransitionLocked()
            val source = currentDestination ?: UNKNOWN_DESTINATION
            val scenario = "${source}_TO_$destination"
            val runId = runIdFactory()
            val transition = ActiveTransition(
                destination = destination,
                requestedAtNanos = timestampNanos,
                run = collector.startRun(metadataFactory(runId, scenario))
            )
            recentFrames
                .toList()
                .takeLast(framesBeforeRequest)
                .forEach { frame -> transition.record(frame, DiagnosticFramePhase.ORIGIN_BEFORE_REQUEST) }
            activeTransition = transition
            previous
        }
        publish(completedReport)
    }

    override fun screenPresented(destination: String, timestampNanos: Long) {
        require(destination.isNotBlank()) { "destination must not be blank." }
        require(timestampNanos >= 0L) { "timestampNanos must not be negative." }

        synchronized(lock) {
            if (closed) return
            val transition = activeTransition
            if (transition != null && transition.destination == destination) {
                transition.presentedAtNanos = timestampNanos
            }
            currentDestination = destination
        }
    }

    override fun frameRendered(frame: DiagnosticFrame) {
        var completedReport: DiagnosticRunReport? = null
        synchronized(lock) {
            if (closed) return
            recentFrames.addLast(frame)
            while (recentFrames.size > framesBeforeRequest) {
                recentFrames.removeFirst()
            }

            val transition = activeTransition ?: return
            val phase = transition.phaseFor(frame)
            transition.record(frame, phase)
            if (transition.shouldFinish(frame)) {
                completedReport = finishActiveTransitionLocked()
            }
        }
        publish(completedReport)
    }

    override fun close() {
        var completedReport: DiagnosticRunReport? = null
        synchronized(lock) {
            if (closed) return
            completedReport = finishActiveTransitionLocked()
            closed = true
        }
        publish(completedReport)
    }

    private fun finishActiveTransitionLocked(): DiagnosticRunReport? {
        val transition = activeTransition ?: return null
        activeTransition = null
        val report = transition.run.snapshot()
        transition.run.close()
        return report
    }

    private fun publish(report: DiagnosticRunReport?) {
        if (report != null) reportSink?.write(report)
    }

    private class ActiveTransition(
        val destination: String,
        val requestedAtNanos: Long,
        val run: DiagnosticRun
    ) {
        var presentedAtNanos: Long? = null
        var destinationFrameCount = 0
        private var nextIteration = 0

        fun phaseFor(frame: DiagnosticFrame): String = when {
            frame.timestampNanos <= requestedAtNanos -> DiagnosticFramePhase.ORIGIN_BEFORE_REQUEST
            presentedAtNanos == null || frame.timestampNanos < presentedAtNanos!! ->
                DiagnosticFramePhase.TRANSITION
            else -> DiagnosticFramePhase.DESTINATION_AFTER_PRESENTATION
        }

        fun record(frame: DiagnosticFrame, phase: String) {
            run.record(
                DiagnosticSample(
                    iteration = nextIteration++,
                    phase = phase,
                    startedAtNanos = frame.timestampNanos,
                    endedAtNanos = frame.timestampNanos + frame.frameDurationCpuNanos,
                    frameOverrunNanos = frame.frameOverrunNanos,
                    frameDurationCpuNanos = frame.frameDurationCpuNanos
                )
            )
            if (phase == DiagnosticFramePhase.DESTINATION_AFTER_PRESENTATION) {
                destinationFrameCount += 1
            }
        }

        fun shouldFinish(frame: DiagnosticFrame): Boolean =
            presentedAtNanos != null &&
                frame.timestampNanos >= presentedAtNanos!! &&
                destinationFrameCount >= 2
    }

    private companion object {
        const val UNKNOWN_DESTINATION = "UNKNOWN"
    }
}
