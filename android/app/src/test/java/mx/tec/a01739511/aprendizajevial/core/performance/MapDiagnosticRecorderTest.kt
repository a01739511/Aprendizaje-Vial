package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapDiagnosticRecorderTest {
    @Test
    fun preservesSamplesForEveryMapGestureStateAndRunMetadata() {
        val metadata = DiagnosticRunMetadata(
            runId = "map-run-1",
            scenario = "map-gesture-sequence",
            apkVersion = "test-apk",
            deviceModel = "test-device",
            apiLevel = 36,
            orientation = "landscape",
            refreshRateHz = 60f,
            warmupIterations = 2,
            measuredIterations = 7,
            cacheState = DiagnosticCacheState.WARM
        )
        val reports = mutableListOf<DiagnosticRunReport>()
        val recorder = InMemoryMapDiagnosticRecorder(
            collector = InMemoryDiagnosticReportCollector(),
            reportSink = DiagnosticReportSink { reports += it }
        )

        recorder.mapPresented(metadata)
        val states = listOf(
            MapDiagnosticGestureState.FIT_BASELINE,
            MapDiagnosticGestureState.ZOOM_IN_GRADUAL,
            MapDiagnosticGestureState.PAN_LOW,
            MapDiagnosticGestureState.PAN_MEDIUM,
            MapDiagnosticGestureState.PAN_HIGH,
            MapDiagnosticGestureState.ZOOM_OUT_GRADUAL,
            MapDiagnosticGestureState.ZOOM_PAN_ALTERNATING
        )
        states.forEachIndexed { index, state ->
            val timestampNanos = (index + 1) * 1_000L
            recorder.gestureStateChanged(state, timestampNanos)
            recorder.frameRendered(
                DiagnosticFrame(
                    timestampNanos = timestampNanos + 10L,
                    frameDurationCpuNanos = 16L,
                    frameOverrunNanos = 0L
                )
            )
            recorder.gestureEnded(timestampNanos + 20L)
        }

        recorder.close()

        assertEquals(1, reports.size)
        assertEquals(metadata, reports.single().metadata)
        assertEquals(states, reports.single().samples.map { it.phase })
        assertTrue(reports.single().samples.all { it.frameDurationCpuNanos == 16L })
    }
}
