package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.os.Trace
import java.util.LinkedHashMap
import kotlin.math.abs
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.cache.MapTileCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState

private inline fun <T> traceStaticObjectsPhase(
    name: String,
    block: () -> T
): T {
    var tracingStarted = false
    try {
        Trace.beginSection(name)
        tracingStarted = true
    } catch (_: RuntimeException) {
        // Local JVM tests do not provide android.os.Trace; keep diagnostics non-functional there.
    }
    return try {
        block()
    } finally {
        if (tracingStarted) {
            Trace.endSection()
        }
    }
}

/** Prebuilt static-object tiles backed by the shared map cache and scheduler. */
class StaticObjectsRasterTileProvider<T : Any>(
    scheduler: AppTaskScheduler,
    store: WorldMapTileStore<T>,
    source: PrebuiltWorldMapTileSource<T>
) : WorldMapTileProvider<T> by PrebuiltWorldMapTileProvider(
    scheduler = scheduler,
    store = store,
    source = TracedStaticObjectsTileSource(source)
) {
    constructor(
        scheduler: AppTaskScheduler,
        cache: MapTileCache<T>,
        source: PrebuiltWorldMapTileSource<T>
    ) : this(
        scheduler = scheduler,
        store = MapTileCacheWorldMapTileStore(cache),
        source = source
    )
}

/** Byte-bounded LRU store with optional pins for a small explicit tile subset. */
class PinnedStaticObjectsTileStore<T : Any>(
    private val maxBytes: Long,
    private val byteCost: (T) -> Long,
    pinnedKeys: Collection<MapTileKey>
) : WorldMapTileStore<T> {
    private val entries = LinkedHashMap<MapTileKey, T>(16, 0.75f, true)
    private val pinned = pinnedKeys.toSet()
    private var currentBytes = 0L

    init {
        require(maxBytes > 0L) { "Static-object residency budget must be positive." }
        require(pinned.all { it.layer == MapTileLayer.STATIC_OBJECTS }) {
            "Only static-object tiles may be pinned."
        }
    }

    @Synchronized
    override fun get(key: MapTileKey): T? = entries[key]

    @Synchronized
    override fun put(key: MapTileKey, value: T) {
        require(key.layer == MapTileLayer.STATIC_OBJECTS) {
            "Static-object residency cannot store another layer."
        }
        val cost = byteCost(value).also {
            require(it >= 0L) { "Static-object tile byte cost cannot be negative." }
        }
        entries.remove(key)?.let { currentBytes -= byteCost(it) }
        entries[key] = value
        currentBytes += cost
        trimUnpinned()
        check(currentBytes <= maxBytes) {
            "Static-object pinned residency exceeds its explicit byte budget: " +
                "$currentBytes > $maxBytes"
        }
    }

    @Synchronized
    override fun remove(key: MapTileKey): T? {
        if (key in pinned) return null
        return entries.remove(key)?.also { currentBytes -= byteCost(it) }
    }

    @Synchronized
    fun contains(key: MapTileKey): Boolean = entries.containsKey(key)

    @Synchronized
    fun currentByteCount(): Long = currentBytes

    @Synchronized
    fun clear() {
        entries.clear()
        currentBytes = 0L
    }

    fun isPinned(key: MapTileKey): Boolean = key in pinned

    private fun trimUnpinned() {
        val iterator = entries.entries.iterator()
        while (currentBytes > maxBytes && iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key in pinned) continue
            currentBytes -= byteCost(entry.value)
            iterator.remove()
        }
    }
}

private class TracedStaticObjectsTileSource<T : Any>(
    private val delegate: PrebuiltWorldMapTileSource<T>
) : PrebuiltWorldMapTileSource<T> {
    override fun load(key: MapTileKey): T {
        return traceStaticObjectsPhase(
            name = "AprendizajeVial.map.static-objects-decode"
        ) {
            delegate.load(key)
        }
    }
}

/** One selected static-object generation exposed to the future compositor. */
data class StaticObjectsTileSnapshot<T : Any>(
    val lod: Int?,
    val visibleKeys: List<MapTileKey>,
    val prefetchKeys: List<MapTileKey>,
    val readyTiles: Map<MapTileKey, T>,
    val failedKeys: Set<MapTileKey> = emptySet(),
    /** All artwork keys retained across viewport changes. */
    val residentKeys: List<MapTileKey> = emptyList()
) {
    init {
        require(visibleKeys.all { it.layer == MapTileLayer.STATIC_OBJECTS }) {
            "Static-object snapshots may only contain static_objects tiles."
        }
        require(prefetchKeys.all { it.layer == MapTileLayer.STATIC_OBJECTS }) {
            "Static-object prefetch may only contain static_objects tiles."
        }
        require(prefetchKeys.none { it in visibleKeys }) {
            "A static-object tile cannot be visible and prefetched at once."
        }
        require(readyTiles.keys.all { it in visibleKeys }) {
            "A static-object snapshot cannot publish a non-visible tile."
        }
        require(failedKeys.all { it in visibleKeys }) {
            "A static-object snapshot cannot fail a non-visible tile."
        }
        require(residentKeys.all { it.layer == MapTileLayer.STATIC_OBJECTS }) {
            "Static-object residency may only contain static_objects tiles."
        }
        require(readyTiles.keys.none { it in failedKeys }) {
            "A static-object tile cannot be ready and failed at once."
        }
        require(lod == null || visibleKeys.all { it.lod == lod }) {
            "A static-object snapshot must use one LOD."
        }
    }

    val isComplete: Boolean
        get() = readyTiles.keys.containsAll(visibleKeys)

    val isSettled: Boolean
        get() = (readyTiles.keys + failedKeys).containsAll(visibleKeys)
}

/** Selects deterministic neighboring world tiles for bounded background loading. */
object StaticObjectsTilePrefetchSelection {
    fun select(
        visibleKeys: Collection<MapTileKey>,
        grid: WorldTileGrid,
        maxTiles: Int
    ): List<MapTileKey> {
        require(maxTiles >= 0) { "The static-object prefetch limit cannot be negative." }
        if (maxTiles == 0 || visibleKeys.isEmpty()) return emptyList()

        val visible = visibleKeys.toSet()
        val first = visible.first()
        require(visible.all { key ->
            key.layer == MapTileLayer.STATIC_OBJECTS &&
                key.mapVersion == first.mapVersion &&
                key.lod == first.lod &&
                key.tilePixelSize == first.tilePixelSize &&
                key.paddingWorld == first.paddingWorld &&
                key.resourceHash == first.resourceHash
        }) {
            "Static-object prefetch keys must share one versioned LOD grid."
        }

        val maxColumn = grid.columnCount(first.lod) - 1
        val maxRow = grid.rowCount(first.lod) - 1
        val visibleColumns = visible.map(MapTileKey::column).toSet()
        val visibleRows = visible.map(MapTileKey::row).toSet()
        return visible
            .asSequence()
            .flatMap { key ->
                neighborOffsets.asSequence().map { (columnOffset, rowOffset) ->
                    Triple(
                        key,
                        key.column + columnOffset,
                        key.row + rowOffset
                    )
                }
            }
            .filter { (_, column, row) ->
                column in 0..maxColumn && row in 0..maxRow
            }
            .map { (key, column, row) ->
                key.copy(column = column, row = row)
            }
            .filter { it !in visible }
            .distinct()
            .sortedWith(
                compareBy<MapTileKey> {
                    val distanceToVisibleColumn = visibleColumns.minOf { column ->
                        abs(it.column - column)
                    }
                    val distanceToVisibleRow = visibleRows.minOf { row ->
                        abs(it.row - row)
                    }
                    distanceToVisibleColumn + distanceToVisibleRow
                }
                    .thenBy(MapTileKey::row)
                    .thenBy(MapTileKey::column)
            )
            .take(maxTiles)
            .toList()
    }

    private val neighborOffsets = listOf(
        -1 to -1,
        0 to -1,
        1 to -1,
        -1 to 0,
        1 to 0,
        -1 to 1,
        0 to 1,
        1 to 1
    )
}

/** Connects static-object tile selection, provider loading, cache, and prefetch. */
class StaticObjectsTileRuntime<T : Any>(
    private val provider: WorldMapTileProvider<T>,
    private val grid: WorldTileGrid,
    private val mapVersion: String,
    private val variant: MapTileVariant,
    private val selectionController: HysteresisWorldMapTileSelectionController =
        HysteresisWorldMapTileSelectionController(),
    private val resourceHash: String? = null,
    residentKeys: Collection<MapTileKey> = emptyList(),
    private val releaseResources: () -> Unit = {}
) : AutoCloseable {
    private var closed = false
    private val residentKeys = residentKeys.toSet().also { keys ->
        require(keys.all { it.layer == MapTileLayer.STATIC_OBJECTS }) {
            "Static-object residency may only contain static_objects tiles."
        }
        require(keys.all { it.mapVersion == mapVersion }) {
            "Static-object residency keys must use the runtime map version."
        }
        require(keys.all { it.tilePixelSize == grid.tilePixelSize }) {
            "Static-object residency keys must use the runtime tile size."
        }
        require(keys.all { it.paddingWorld == grid.paddingWorld }) {
            "Static-object residency keys must use the runtime tile padding."
        }
        require(keys.all { it.resourceHash == resourceHash }) {
            "Static-object residency keys must use the runtime resource hash."
        }
    }

    @Synchronized
    fun update(
        viewport: MapWorldBounds,
        contentScale: Double
    ): StaticObjectsTileSnapshot<T> {
        check(!closed) { "The static-object tile runtime is closed." }
        val visibleKeys = traceStaticObjectsPhase(
            name = "AprendizajeVial.map.static-objects-lod-selection"
        ) {
            selectWithCompleteCoverage(viewport, contentScale)
        }
        val prefetchKeys = traceStaticObjectsPhase(
            name = "AprendizajeVial.map.static-objects-prefetch-selection"
        ) {
            StaticObjectsTilePrefetchSelection.select(
                visibleKeys = visibleKeys,
                grid = grid,
                maxTiles = variant.maxPrefetchTiles
            )
        }
        traceStaticObjectsPhase(name = "AprendizajeVial.map.static-objects-request") {
            // The residency index covers every pilot lot and LOD. It is cache
            // metadata, not a preload list: decoding it all here stalls map
            // entry and exceeds the bitmap budget on ordinary devices.
            visibleKeys.forEach { key -> provider.request(key, TaskPriority.VISIBLE) }
            prefetchKeys.forEach { key -> provider.request(key, TaskPriority.PREFETCH) }
        }

        val readyTiles = mutableMapOf<MapTileKey, T>()
        val failedKeys = mutableSetOf<MapTileKey>()
        visibleKeys.forEach { key ->
            val state = provider.state(key)
            when (state) {
                is ResourceState.Ready -> readyTiles[key] = state.content
                is ResourceState.Failed -> failedKeys += key
                else -> Unit
            }
        }

        return traceStaticObjectsPhase(name = "AprendizajeVial.map.static-objects-publication") {
            StaticObjectsTileSnapshot(
                lod = visibleKeys.firstOrNull()?.lod,
                visibleKeys = visibleKeys,
                prefetchKeys = prefetchKeys,
                readyTiles = readyTiles,
                failedKeys = failedKeys,
                residentKeys = residentKeys.toList().sortedWith(compareBy(MapTileKey::lod, MapTileKey::row, MapTileKey::column))
            )
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        selectionController.clear()
        try {
            provider.close()
        } finally {
            releaseResources()
        }
    }

    /**
     * Selects a complete viewport at the best available LOD that fits the
     * device's visible-tile budget.  A tile budget is a quality constraint,
     * never a reason to drop the tail of a row-major selection: when even the
     * coarsest available LOD is larger than the budget, all of its tiles are
     * published so the viewport remains covered.
     */
    private fun selectWithCompleteCoverage(
        viewport: MapWorldBounds,
        contentScale: Double
    ): List<MapTileKey> {
        val maximumLod = variant.resolveMaximumLod(
            availableMinimumLod = grid.minimumLod,
            availableMaximumLod = grid.maximumLod
        )
        var selected = selectionController.select(
            viewport = viewport,
            grid = grid,
            mapVersion = mapVersion,
            layer = MapTileLayer.STATIC_OBJECTS,
            contentScale = contentScale,
            resourceHash = resourceHash,
            maximumLod = maximumLod
        )

        // Lower LODs cover more world per tile. Re-select the same viewport
        // with a lower upper bound until the complete selection fits.
        while (selected.size > variant.maxVisibleTiles) {
            val currentLod = selected.firstOrNull()?.lod ?: break
            if (currentLod <= grid.minimumLod) break
            selected = selectionController.select(
                viewport = viewport,
                grid = grid,
                mapVersion = mapVersion,
                layer = MapTileLayer.STATIC_OBJECTS,
                contentScale = contentScale,
                resourceHash = resourceHash,
                maximumLod = currentLod - 1
            )
        }
        return selected
    }
}
