package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportCollectorTest {
    @Test
    fun independentRunsRetainOnlyTheirOwnRawSamplesAndMetadata() {
        val collector = InMemoryDiagnosticReportCollector()
        val firstMetadata = metadata(runId = "run-1", scenario = "home-to-multiplayer")
        val secondMetadata = metadata(runId = "run-2", scenario = "setup-to-minigames")
        val firstRun = collector.startRun(firstMetadata)
        val secondRun = collector.startRun(secondMetadata)

        firstRun.record(sample(iteration = 0, phase = "navigation-request", startedAtNanos = 100L))
        secondRun.record(sample(iteration = 0, phase = "navigation-request", startedAtNanos = 700L))

        assertEquals(firstMetadata, firstRun.snapshot().metadata)
        assertEquals(listOf(sample(iteration = 0, phase = "navigation-request", startedAtNanos = 100L)), firstRun.snapshot().samples)
        assertEquals(secondMetadata, secondRun.snapshot().metadata)
        assertEquals(listOf(sample(iteration = 0, phase = "navigation-request", startedAtNanos = 700L)), secondRun.snapshot().samples)
    }

    @Test
    fun snapshotIsIsolatedAndRemainsStableAfterLaterRecording() {
        val run = InMemoryDiagnosticReportCollector().startRun(metadata("run-1", "map-pan"))
        run.record(sample(iteration = 0, phase = "gesture", startedAtNanos = 100L))

        val firstSnapshot = run.snapshot()
        run.record(sample(iteration = 1, phase = "frame", startedAtNanos = 200L))
        val secondSnapshot = run.snapshot()

        assertEquals(1, firstSnapshot.samples.size)
        assertEquals(2, secondSnapshot.samples.size)
        assertNotSame(firstSnapshot.samples, secondSnapshot.samples)
        assertTrue(firstSnapshot.samples.none { it.iteration == 1 })
    }

    @Test
    fun closingRunPreventsAdditionalSamplesWithoutChangingItsSnapshot() {
        val run = InMemoryDiagnosticReportCollector().startRun(metadata("run-1", "pattern-continuity"))
        run.record(sample(iteration = 0, phase = "before-switch", startedAtNanos = 100L))
        run.close()

        assertEquals(1, run.snapshot().samples.size)
        assertTrue(run.isClosed)
        assertThrows(IllegalStateException::class.java) {
            run.record(sample(iteration = 1, phase = "after-close", startedAtNanos = 200L))
        }
    }

    private fun metadata(runId: String, scenario: String) = DiagnosticRunMetadata(
        runId = runId,
        scenario = scenario,
        apkVersion = "debug",
        deviceModel = "test-device",
        apiLevel = 35,
        orientation = "portrait",
        refreshRateHz = 60f,
        warmupIterations = 1,
        measuredIterations = 10,
        cacheState = DiagnosticCacheState.COLD
    )

    private fun sample(iteration: Int, phase: String, startedAtNanos: Long) = DiagnosticSample(
        iteration = iteration,
        phase = phase,
        startedAtNanos = startedAtNanos,
        endedAtNanos = startedAtNanos + 50L
    )
}
