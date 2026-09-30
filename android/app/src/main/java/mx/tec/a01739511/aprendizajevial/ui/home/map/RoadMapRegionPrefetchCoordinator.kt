package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState

enum class MapPanDirection {
    NONE,
    LEFT,
    RIGHT,
    UP,
    DOWN
}

/** Coordinates visible region loads with lower-priority region prefetches. */
class RoadMapRegionPrefetchCoordinator(
    private val repository: RoadMapRegionRepository
) : RoadMapRegionLoadCoordinator {
    private val lock = Any()
    private val activeRequests = mutableSetOf<MapRegionId>()
    private val activePrefetchRequests = mutableSetOf<MapRegionId>()
    private val activeNearbyRequests = mutableSetOf<MapRegionId>()
    private val movementTracker = SustainedMapDirectionTracker()
    private var closed = false

    override fun updateViewport(regionIds: Collection<MapRegionId>) {
        update(visibleRegions = regionIds, prefetchRegions = emptyList())
    }

    fun update(
        visibleRegions: Collection<MapRegionId>,
        prefetchRegions: Collection<MapRegionId>
    ) {
        val visible = visibleRegions.toSet()
        val movementDirection = observeSustainedMovement(visible)
        val desiredNearby = prefetchRegions.asSequence()
            .filterNot(visible::contains)
            .filter { it.isAheadOf(visible, movementDirection) }
            .toSet()
        val desiredPrefetch = prefetchRegions.asSequence()
            .filterNot(visible::contains)
            .filterNot(desiredNearby::contains)
            .toSet()
        if (!reconcileRequests(visible, desiredNearby, desiredPrefetch)) return
        visible.forEach { requestIfNeeded(it, TaskPriority.VISIBLE) }
        desiredNearby.forEach { requestIfNeeded(it, TaskPriority.NEARBY) }
        desiredPrefetch.forEach { requestIfNeeded(it, TaskPriority.PREFETCH) }
    }

    private fun reconcileRequests(
        visible: Set<MapRegionId>,
        desiredNearby: Set<MapRegionId>,
        desiredPrefetch: Set<MapRegionId>
    ): Boolean = synchronized(lock) {
        if (closed) return@synchronized false
        pruneCompletedRequests()

        val desiredRequests = visible + desiredNearby + desiredPrefetch
        val promotedPrefetch = activePrefetchRequests.intersect(visible + desiredNearby)
        val promotedNearby = activeNearbyRequests.intersect(visible)
        val staleRequests = activeRequests - desiredRequests
        activeRequests.removeAll(staleRequests)
        activePrefetchRequests.removeAll(staleRequests)
        activeNearbyRequests.removeAll(staleRequests)
        val promotedRequests = promotedPrefetch + promotedNearby
        activeRequests.removeAll(promotedRequests)
        activePrefetchRequests.removeAll(promotedRequests)
        activeNearbyRequests.removeAll(promotedRequests)
        staleRequests.forEach { id ->
            if (repository.state(id) is ResourceState.Loading) repository.cancel(id)
        }
        promotedRequests.forEach { id ->
            if (repository.state(id) is ResourceState.Loading) repository.cancel(id)
        }
        true
    }

    private fun requestIfNeeded(id: MapRegionId, priority: TaskPriority) {
        synchronized(lock) {
            if (closed || id in activeRequests) return
            if (repository.state(id) is ResourceState.Loading) {
                activeRequests += id
                when (priority) {
                    TaskPriority.NEARBY -> activeNearbyRequests += id
                    TaskPriority.PREFETCH -> activePrefetchRequests += id
                    else -> Unit
                }
                return
            }

            val state = repository.request(id, priority)
            if (state is ResourceState.Loading) {
                activeRequests += id
                when (priority) {
                    TaskPriority.NEARBY -> activeNearbyRequests += id
                    TaskPriority.PREFETCH -> activePrefetchRequests += id
                    else -> Unit
                }
            }
        }
    }

    private fun pruneCompletedRequests() {
        val completed = activeRequests.filter { repository.state(it) !is ResourceState.Loading }
        activeRequests.removeAll(completed.toSet())
        activePrefetchRequests.removeAll(completed.toSet())
        activeNearbyRequests.removeAll(completed.toSet())
    }

    private fun observeSustainedMovement(
        visible: Set<MapRegionId>
    ): MapPanDirection = synchronized(lock) { movementTracker.observe(visible) }

    private fun MapRegionId.isAheadOf(
        visible: Set<MapRegionId>,
        direction: MapPanDirection
    ): Boolean {
        if (visible.isEmpty()) return false
        return when (direction) {
            MapPanDirection.RIGHT -> column > visible.maxOf(MapRegionId::column)
            MapPanDirection.LEFT -> column < visible.minOf(MapRegionId::column)
            MapPanDirection.DOWN -> row > visible.maxOf(MapRegionId::row)
            MapPanDirection.UP -> row < visible.minOf(MapRegionId::row)
            MapPanDirection.NONE -> false
        }
    }

    override fun close() {
        val pendingPrefetch = synchronized(lock) {
            if (closed) return
            closed = true
            val pending = (activePrefetchRequests + activeNearbyRequests).filter { id ->
                id in activeRequests && repository.state(id) is ResourceState.Loading
            }
            activePrefetchRequests.clear()
            activeNearbyRequests.clear()
            activeRequests.removeAll(pending.toSet())
            pending
        }
        pendingPrefetch.forEach(repository::cancel)
    }
}

private class SustainedMapDirectionTracker {
    private var previousVisibleRegions: Set<MapRegionId>? = null
    private var previousDirection = MapPanDirection.NONE
    private var sustainedSteps = 0

    fun observe(visible: Set<MapRegionId>): MapPanDirection {
        val previous = previousVisibleRegions
        previousVisibleRegions = visible
        if (previous == null || previous.isEmpty() || visible.isEmpty()) {
            reset()
            return MapPanDirection.NONE
        }

        val direction = directionBetween(previous, visible)
        if (direction == MapPanDirection.NONE) {
            reset()
            return MapPanDirection.NONE
        }
        sustainedSteps = if (direction == previousDirection) sustainedSteps + 1 else 1
        previousDirection = direction
        return if (sustainedSteps >= 2) direction else MapPanDirection.NONE
    }

    private fun reset() {
        previousDirection = MapPanDirection.NONE
        sustainedSteps = 0
    }

    private fun directionBetween(
        previous: Set<MapRegionId>,
        current: Set<MapRegionId>
    ): MapPanDirection {
        val deltaColumn = current.map { it.column }.average() -
            previous.map { it.column }.average()
        val deltaRow = current.map { it.row }.average() -
            previous.map { it.row }.average()

        return if (kotlin.math.abs(deltaColumn) >= kotlin.math.abs(deltaRow)) {
            when {
                deltaColumn > 0.0 -> MapPanDirection.RIGHT
                deltaColumn < 0.0 -> MapPanDirection.LEFT
                else -> MapPanDirection.NONE
            }
        } else {
            when {
                deltaRow > 0.0 -> MapPanDirection.DOWN
                deltaRow < 0.0 -> MapPanDirection.UP
                else -> MapPanDirection.NONE
            }
        }
    }
}
