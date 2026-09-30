package mx.tec.a01739511.aprendizajevial.core.performance

/** Completed measurement for one navigation request and its screen presentation. */
data class PerformanceMeasurement(
    val destination: String,
    val requestedAtNanos: Long,
    val presentedAtNanos: Long,
    val durationNanos: Long
)

/** Immutable view of the measurements collected so far. */
data class PerformanceSnapshot(
    val measurements: List<PerformanceMeasurement> = emptyList(),
    val unmatchedPresentationCount: Int = 0
)

/** Platform-independent boundary for observing navigation-to-presentation latency. */
interface PerformanceMonitor {
    fun navigationRequested(destination: String, timestampNanos: Long)

    fun screenPresented(destination: String, timestampNanos: Long)

    fun snapshot(): PerformanceSnapshot
}

private const val DEFAULT_MAX_MEASUREMENTS = 256

/** Thread-safe in-memory monitor suitable for tests and local instrumentation. */
class InMemoryPerformanceMonitor(
    private val maxMeasurements: Int = DEFAULT_MAX_MEASUREMENTS
) : PerformanceMonitor {
    init {
        require(maxMeasurements > 0) { "maxMeasurements must be positive." }
    }

    private val lock = Any()
    private val pendingRequestsByDestination = mutableMapOf<String, ArrayDeque<Long>>()
    private val completedMeasurements = mutableListOf<PerformanceMeasurement>()
    private var unmatchedPresentationCount = 0

    override fun navigationRequested(destination: String, timestampNanos: Long) {
        synchronized(lock) {
            pendingRequestsByDestination
                .getOrPut(destination) { ArrayDeque() }
                .addLast(timestampNanos)
        }
    }

    override fun screenPresented(destination: String, timestampNanos: Long) {
        synchronized(lock) {
            val pendingRequests = pendingRequestsByDestination[destination]
            if (pendingRequests == null || pendingRequests.isEmpty()) {
                unmatchedPresentationCount += 1
                return
            }

            val requestedAtNanos = pendingRequests.removeFirst()
            if (pendingRequests.isEmpty()) {
                pendingRequestsByDestination.remove(destination)
            }

            completedMeasurements += PerformanceMeasurement(
                destination = destination,
                requestedAtNanos = requestedAtNanos,
                presentedAtNanos = timestampNanos,
                durationNanos = timestampNanos - requestedAtNanos
            )
            if (completedMeasurements.size > maxMeasurements) {
                completedMeasurements.removeAt(0)
            }
        }
    }

    override fun snapshot(): PerformanceSnapshot = synchronized(lock) {
        PerformanceSnapshot(
            measurements = completedMeasurements.toList(),
            unmatchedPresentationCount = unmatchedPresentationCount
        )
    }
}

/** No-op implementation for builds or environments where instrumentation is disabled. */
object NoOpPerformanceMonitor : PerformanceMonitor {
    override fun navigationRequested(destination: String, timestampNanos: Long) = Unit

    override fun screenPresented(destination: String, timestampNanos: Long) = Unit

    override fun snapshot(): PerformanceSnapshot = PerformanceSnapshot()
}
