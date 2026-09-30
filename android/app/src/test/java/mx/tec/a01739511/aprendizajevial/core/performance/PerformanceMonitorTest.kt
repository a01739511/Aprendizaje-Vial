package mx.tec.a01739511.aprendizajevial.core.performance

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceMonitorTest {
    @Test
    fun completedNavigationKeepsTheRequestPresentationAndDuration() {
        val monitor = InMemoryPerformanceMonitor()

        monitor.navigationRequested(destination = "individual", timestampNanos = 100L)
        monitor.screenPresented(destination = "individual", timestampNanos = 275L)

        assertEquals(
            listOf(
                PerformanceMeasurement(
                    destination = "individual",
                    requestedAtNanos = 100L,
                    presentedAtNanos = 275L,
                    durationNanos = 175L
                )
            ),
            monitor.snapshot().measurements
        )
    }

    @Test
    fun presentationsMatchTheOldestOutstandingRequestForTheirDestination() {
        val monitor = InMemoryPerformanceMonitor()

        monitor.navigationRequested(destination = "home", timestampNanos = 10L)
        monitor.navigationRequested(destination = "store", timestampNanos = 20L)
        monitor.navigationRequested(destination = "home", timestampNanos = 30L)

        monitor.screenPresented(destination = "home", timestampNanos = 40L)
        monitor.screenPresented(destination = "home", timestampNanos = 70L)
        monitor.screenPresented(destination = "store", timestampNanos = 90L)

        assertEquals(
            listOf(
                PerformanceMeasurement("home", 10L, 40L, 30L),
                PerformanceMeasurement("home", 30L, 70L, 40L),
                PerformanceMeasurement("store", 20L, 90L, 70L)
            ),
            monitor.snapshot().measurements
        )
    }

    @Test
    fun presentationWithoutARequestIsRecordedWithoutBreakingTheMonitor() {
        val monitor = InMemoryPerformanceMonitor()

        monitor.screenPresented(destination = "home", timestampNanos = 500L)

        val snapshot = monitor.snapshot()
        assertTrue(snapshot.measurements.isEmpty())
        assertEquals(1, snapshot.unmatchedPresentationCount)
    }

    @Test
    fun noOpMonitorAcceptsEventsAndAlwaysReturnsAnEmptySnapshot() {
        val monitor: PerformanceMonitor = NoOpPerformanceMonitor

        monitor.navigationRequested(destination = "home", timestampNanos = 100L)
        monitor.screenPresented(destination = "home", timestampNanos = 200L)

        assertEquals(PerformanceSnapshot(), monitor.snapshot())
    }

    @Test
    fun inMemoryMonitorPreservesAllCompletedMeasurementsAcrossConcurrentEvents() {
        val monitor = InMemoryPerformanceMonitor()
        val eventCount = 100
        val start = CountDownLatch(1)
        val finished = CountDownLatch(eventCount)
        val executor = Executors.newFixedThreadPool(8)

        try {
            repeat(eventCount) { index ->
                executor.execute {
                    try {
                        start.await()
                        val destination = "screen-$index"
                        monitor.navigationRequested(destination, index.toLong())
                        monitor.screenPresented(destination, (index + 1_000).toLong())
                    } finally {
                        finished.countDown()
                    }
                }
            }
            start.countDown()

            assertTrue(finished.await(2, TimeUnit.SECONDS))
            val snapshot = monitor.snapshot()
            assertEquals(eventCount, snapshot.measurements.size)
            assertEquals(0, snapshot.unmatchedPresentationCount)
        } finally {
            executor.shutdownNow()
        }
    }
}
