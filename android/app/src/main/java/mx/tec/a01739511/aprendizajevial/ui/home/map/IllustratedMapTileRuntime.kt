package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState

/** Visible, decoded image tiles published as one immutable viewport snapshot. */
internal data class IllustratedMapTileSnapshot<T : Any>(
    val visibleKeys: List<MapTileKey>,
    val prefetchKeys: List<MapTileKey>,
    val readyTiles: Map<MapTileKey, T>,
    val failedKeys: Set<MapTileKey>
) {
    val isComplete: Boolean
        get() = readyTiles.keys.containsAll(visibleKeys)

    val isSettled: Boolean
        get() = (readyTiles.keys + failedKeys).containsAll(visibleKeys)
}

/** Whole-viewport publication decision consumed by the illustrated renderer. */
internal data class IllustratedMapViewportPublication<T : Any>(
    val snapshot: IllustratedMapTileSnapshot<T>?,
    val usesOverviewFallback: Boolean
)

/**
 * Publishes only a complete viewport. A settled failure keeps the prior
 * complete viewport and lets the full overview cover missing visible tiles.
 * A null result means the candidate is still loading or has no visible tiles.
 */
internal fun <T : Any> resolveIllustratedMapViewportPublication(
    previousCompleteSnapshot: IllustratedMapTileSnapshot<T>?,
    candidate: IllustratedMapTileSnapshot<T>
): IllustratedMapViewportPublication<T>? {
    require(previousCompleteSnapshot == null || previousCompleteSnapshot.isComplete) {
        "Only a complete illustrated-map viewport may be retained."
    }
    if (candidate.visibleKeys.isEmpty()) return null

    return when {
        candidate.isComplete -> IllustratedMapViewportPublication(
            snapshot = candidate,
            usesOverviewFallback = false
        )
        candidate.isSettled -> IllustratedMapViewportPublication(
            snapshot = previousCompleteSnapshot,
            usesOverviewFallback = true
        )
        else -> null
    }
}

/** Requests only viewport artwork through the app's shared scheduler/cache. */
internal class IllustratedMapTileRuntime<T : Any>(
    private val provider: WorldMapTileProvider<T>,
    private val grid: WorldTileGrid,
    private val mapVersion: String,
    private val variant: MapTileVariant,
    private val releaseResources: () -> Unit = {},
    private val selectionController: HysteresisWorldMapTileSelectionController =
        HysteresisWorldMapTileSelectionController()
) : AutoCloseable {
    private val requestedKeys = mutableSetOf<MapTileKey>()
    private var previousPrefetchKeys = emptySet<MapTileKey>()
    private var closed = false

    @Synchronized
    fun update(
        viewport: MapWorldBounds,
        contentScale: Double
    ): IllustratedMapTileSnapshot<T> {
        check(!closed) { "Illustrated-map tile runtime is closed." }

        val visibleKeys = selectWithCoverage(viewport, contentScale)
        val nearbyKeys = StaticObjectsTilePrefetchSelection.select(
            visibleKeys = visibleKeys,
            grid = grid,
            maxTiles = variant.maxPrefetchTiles
        )
        val nextResolutionKeys = selectNextResolutionPrefetch(
            viewport = viewport,
            visibleKeys = visibleKeys
        )
        val prefetchKeys = (nextResolutionKeys + nearbyKeys).distinct()
        val visibleSet = visibleKeys.toSet()
        val prefetchSet = prefetchKeys.toSet()
        val priorityBumps = visibleSet.intersect(previousPrefetchKeys)
        val abandoned = requestedKeys - visibleSet - prefetchSet
        (abandoned + priorityBumps).forEach(provider::cancel)
        requestedKeys.removeAll(abandoned + priorityBumps)

        visibleKeys.forEach { key ->
            provider.request(key, TaskPriority.VISIBLE)
            requestedKeys += key
        }
        prefetchKeys.forEach { key ->
            provider.request(key, TaskPriority.PREFETCH)
            requestedKeys += key
        }
        previousPrefetchKeys = prefetchSet

        val readyTiles = mutableMapOf<MapTileKey, T>()
        val failedKeys = mutableSetOf<MapTileKey>()
        visibleKeys.forEach { key ->
            when (val state = provider.state(key)) {
                is ResourceState.Ready -> readyTiles[key] = state.content
                is ResourceState.Failed -> failedKeys += key
                else -> Unit
            }
        }
        return IllustratedMapTileSnapshot(
            visibleKeys = visibleKeys,
            prefetchKeys = prefetchKeys,
            readyTiles = readyTiles,
            failedKeys = failedKeys
        )
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        selectionController.clear()
        requestedKeys.forEach(provider::cancel)
        requestedKeys.clear()
        previousPrefetchKeys = emptySet()
        try {
            provider.close()
        } finally {
            releaseResources()
        }
    }

    private fun selectWithCoverage(
        viewport: MapWorldBounds,
        contentScale: Double
    ): List<MapTileKey> {
        var selected = selectionController.select(
            viewport = viewport,
            grid = grid,
            mapVersion = mapVersion,
            layer = MapTileLayer.STATIC_OBJECTS,
            contentScale = contentScale,
            maximumLod = grid.maximumLod
        )
        while (selected.size > variant.maxVisibleTiles) {
            val currentLod = selected.firstOrNull()?.lod ?: break
            if (currentLod <= grid.minimumLod) break
            selected = selectionController.select(
                viewport = viewport,
                grid = grid,
                mapVersion = mapVersion,
                layer = MapTileLayer.STATIC_OBJECTS,
                contentScale = contentScale,
                maximumLod = currentLod - 1
            )
        }
        return selected
    }

    /** Warms the next sharper LOD across and just beyond the settled viewport. */
    private fun selectNextResolutionPrefetch(
        viewport: MapWorldBounds,
        visibleKeys: List<MapTileKey>
    ): List<MapTileKey> {
        val currentLod = visibleKeys.firstOrNull()?.lod ?: return emptyList()
        val nextLod = currentLod + 1
        if (nextLod > grid.maximumLod) return emptyList()

        val marginX = (viewport.right - viewport.left) * 2.0
        val marginY = (viewport.bottom - viewport.top) * 2.0
        val expandedViewport = MapWorldBounds(
            left = (viewport.left - marginX).coerceAtLeast(0.0),
            top = (viewport.top - marginY).coerceAtLeast(0.0),
            right = (viewport.right + marginX).coerceAtMost(grid.worldWidth),
            bottom = (viewport.bottom + marginY).coerceAtMost(grid.worldHeight)
        )
        val candidates = WorldMapTileSelection.select(
            viewport = expandedViewport,
            grid = grid,
            mapVersion = mapVersion,
            layer = MapTileLayer.STATIC_OBJECTS,
            lod = nextLod
        )
        val centerX = (viewport.left + viewport.right) * 0.5
        val centerY = (viewport.top + viewport.bottom) * 0.5
        val safeCacheTileCount = (variant.cacheByteBudget / (1_400_000L * 3L / 2L))
            .toInt()
            .coerceAtLeast(2)
        val prefetchLimit = maxOf(
            variant.maxPrefetchTiles * 2,
            minOf(safeCacheTileCount, variant.maxVisibleTiles * 2, 32)
        ).coerceAtMost(32)
        return candidates
            .sortedBy { key ->
                val tileSize = grid.tileWorldSize(key.lod)
                val tileCenterX = (key.column + 0.5) * tileSize
                val tileCenterY = (key.row + 0.5) * tileSize
                val deltaX = tileCenterX - centerX
                val deltaY = tileCenterY - centerY
                deltaX * deltaX + deltaY * deltaY
            }
            .take(prefetchLimit)
    }
}
