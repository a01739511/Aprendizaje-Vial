package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationDiagnosticRecorderTest {
    @Test
    fun recordsIndependentFrameWindowsForEachNavigationTransition() {
        val collector = InMemoryDiagnosticReportCollector()
        val reports = mutableListOf<DiagnosticRunReport>()
        val recorder = InMemoryNavigationDiagnosticRecorder(
            collector = collector,
            metadataFactory = { runId, scenario ->
                DiagnosticRunMetadata(
                    runId = runId,
                    scenario = scenario,
                    apkVersion = "test",
                    deviceModel = "test-device",
                    apiLevel = 36,
                    orientation = "landscape",
                    refreshRateHz = 60f,
                    warmupIterations = 5,
                    measuredIterations = 10,
                    cacheState = DiagnosticCacheState.WARM
                )
            },
            runIdFactory = { "run-${reports.size + 1}" },
            reportSink = DiagnosticReportSink { reports += it }
        )

        recorder.screenPresented("HOME", 100L)
        recorder.frameRendered(DiagnosticFrame(80L, 16L, -1L))
        recorder.navigationRequested("MULTIPLAYER_SETUP", 110L)
        recorder.frameRendered(DiagnosticFrame(120L, 16L, 0L))
        recorder.screenPresented("MULTIPLAYER_SETUP", 130L)
        recorder.frameRendered(DiagnosticFrame(140L, 16L, 0L))
        recorder.frameRendered(DiagnosticFrame(150L, 16L, 0L))

        recorder.navigationRequested("MINIGAMES", 160L)
        recorder.frameRendered(DiagnosticFrame(170L, 16L, 0L))
        recorder.screenPresented("MINIGAMES", 180L)
        recorder.frameRendered(DiagnosticFrame(190L, 16L, 0L))
        recorder.frameRendered(DiagnosticFrame(200L, 16L, 0L))

        recorder.navigationRequested("GAMEPLAY", 210L)
        recorder.frameRendered(DiagnosticFrame(220L, 16L, 0L))
        recorder.screenPresented("GAMEPLAY", 230L)
        recorder.frameRendered(DiagnosticFrame(240L, 16L, 0L))
        recorder.frameRendered(DiagnosticFrame(250L, 16L, 0L))

        assertEquals(
            listOf(
                DiagnosticScenarioCatalog.HOME_TO_MULTIPLAYER_SETUP,
                DiagnosticScenarioCatalog.MULTIPLAYER_SETUP_TO_MINIGAMES,
                DiagnosticScenarioCatalog.MINIGAMES_TO_GAMEPLAY
            ),
            reports.map { it.metadata.scenario }
        )
        assertTrue(reports.all { it.samples.isNotEmpty() })
        assertTrue(reports.all { report ->
            report.samples.any { it.phase == DiagnosticFramePhase.ORIGIN_BEFORE_REQUEST } &&
                report.samples.any { it.phase == DiagnosticFramePhase.DESTINATION_AFTER_PRESENTATION }
        })
        assertEquals(listOf("run-1", "run-2", "run-3"), reports.map { it.metadata.runId })
    }
}
