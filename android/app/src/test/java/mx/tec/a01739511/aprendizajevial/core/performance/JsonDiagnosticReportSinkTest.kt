package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class JsonDiagnosticReportSinkTest {
    @Test
    fun rawMapReportUsesVersionedStableShapeForFramesDurationsAndStates() {
        val directory = Files.createTempDirectory("diagnostic-map-report-test").toFile()
        val report = DiagnosticRunReport(
            metadata = DiagnosticRunMetadata(
                runId = "map-baseline-1",
                scenario = DiagnosticScenarioCatalog.INDIVIDUAL_MAP_RENDERER_BASELINE_NAME,
                apkVersion = "test-apk",
                deviceModel = "test-device",
                apiLevel = 36,
                orientation = "landscape",
                refreshRateHz = 60f,
                warmupIterations = 1,
                measuredIterations = 1,
                cacheState = DiagnosticCacheState.COLD
            ),
            samples = listOf(
                DiagnosticSample(
                    iteration = 0,
                    phase = MapDiagnosticGestureState.PAN_LOW,
                    startedAtNanos = 100L,
                    endedAtNanos = 140L,
                    frameOverrunNanos = 5L,
                    frameDurationCpuNanos = 40L
                )
            )
        )

        try {
            JsonDiagnosticReportSink(directory, filePrefix = "baseline-map").write(report)

            val output = File(directory, "baseline-map-map-baseline-1.json").readText()
            assertTrue(output.contains("\"schemaVersion\": 1"))
            assertTrue(output.contains("\"samples\": ["))
            assertTrue(output.contains("\"phase\": \"PAN_LOW\""))
            assertTrue(output.contains("\"startedAtNanos\": 100"))
            assertTrue(output.contains("\"endedAtNanos\": 140"))
            assertTrue(output.contains("\"frameDurationCpuNanos\": 40"))
            assertTrue(output.contains("\"frameOverrunNanos\": 5"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rawReportSinkSerializesTheExecutionModeInMetadata() {
        val directory = Files.createTempDirectory("diagnostic-report-test").toFile()
        val report = DiagnosticRunReport(
            metadata = DiagnosticRunMetadata(
                runId = "run-1",
                scenario = "HOME_TO_MULTIPLAYER",
                apkVersion = "test-apk",
                deviceModel = "test-device",
                apiLevel = 36,
                orientation = "portrait",
                refreshRateHz = 60f,
                warmupIterations = 0,
                measuredIterations = 1,
                cacheState = DiagnosticCacheState.COLD,
                executionMode = DiagnosticExecutionMode.ACCEPTANCE
            ),
            samples = listOf(
                DiagnosticSample(
                    iteration = 0,
                    phase = "TRANSITION",
                    startedAtNanos = 10L,
                    endedAtNanos = 20L
                )
            )
        )

        try {
            JsonDiagnosticReportSink(directory, filePrefix = "raw").write(report)

            val output = File(directory, "raw-run-1.json").readText()
            assertTrue(output.contains("\"executionMode\": \"ACCEPTANCE\""))
        } finally {
            directory.deleteRecursively()
        }
    }
}
