package mx.tec.a01739511.aprendizajevial.core.performance

import android.os.Build
import android.os.Handler
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi

/**
 * Android adapter that feeds Window frame metrics into the platform-neutral
 * navigation recorder. It is constructed only for an explicitly enabled run.
 */
@RequiresApi(Build.VERSION_CODES.O)
class AndroidNavigationFrameMetricsRecorder(
    private val window: Window,
    private val handler: Handler,
    private val delegate: NavigationDiagnosticRecorder,
    refreshRateHz: Float
) : NavigationDiagnosticRecorder {
    private val frameBudgetNanos = (1_000_000_000.0 / refreshRateHz)
        .toLong()
        .coerceAtLeast(1L)
    private var closed = false

    private val frameMetricsListener = Window.OnFrameMetricsAvailableListener {
            _, frameMetrics, _ ->
        if (closed) return@OnFrameMetricsAvailableListener
        val intendedVsyncNanos = frameMetrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        val totalDurationNanos = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
        if (intendedVsyncNanos < 0L || totalDurationNanos < 0L) return@OnFrameMetricsAvailableListener
        delegate.frameRendered(
            DiagnosticFrame(
                timestampNanos = intendedVsyncNanos,
                frameDurationCpuNanos = totalDurationNanos,
                frameOverrunNanos = totalDurationNanos - frameBudgetNanos
            )
        )
    }

    init {
        require(refreshRateHz.isFinite() && refreshRateHz > 0f) {
            "refreshRateHz must be finite and positive."
        }
        window.addOnFrameMetricsAvailableListener(frameMetricsListener, handler)
    }

    override fun navigationRequested(destination: String, timestampNanos: Long) {
        if (!closed) delegate.navigationRequested(destination, timestampNanos)
    }

    override fun screenPresented(destination: String, timestampNanos: Long) {
        if (!closed) delegate.screenPresented(destination, timestampNanos)
    }

    override fun frameRendered(frame: DiagnosticFrame) {
        if (!closed) delegate.frameRendered(frame)
    }

    override fun close() {
        if (closed) return
        closed = true
        window.removeOnFrameMetricsAvailableListener(frameMetricsListener)
        delegate.close()
    }
}
