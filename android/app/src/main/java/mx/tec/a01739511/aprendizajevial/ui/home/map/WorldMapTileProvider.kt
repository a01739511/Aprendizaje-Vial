package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.atomic.AtomicLong
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.MapTileCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState

/** Storage boundary kept independent from scheduling and tile materialization. */
interface WorldMapTileStore<T : Any> {
    fun get(key: MapTileKey): T?

    fun put(key: MapTileKey, value: T)

    fun remove(key: MapTileKey): T?
}

/** Adapter that gives the generic provider a byte-bounded tile cache. */
class MapTileCacheWorldMapTileStore<T : Any>(
    private val cache: MapTileCache<T>
) : WorldMapTileStore<T> {
    override fun get(key: MapTileKey): T? = cache.get(cacheKey(key))

    override fun put(key: MapTileKey, value: T) {
        cache.put(cacheKey(key), value)
    }

    override fun remove(key: MapTileKey): T? = cache.remove(cacheKey(key))

    private fun cacheKey(key: MapTileKey): CacheKey = CacheKey.of(
        namespace = "world-map-tile",
        resourceId = listOf(
            key.mapVersion,
            key.layer.manifestId,
            key.lod.toString(),
            key.column.toString(),
            key.row.toString(),
            key.tilePixelSize.toString(),
            key.paddingWorld.toString(),
            key.resourceHash.orEmpty()
        ).joinToString("|").replace(":", "%3A")
    )
}

/** Materialization boundary for raster, vector, or generated tile payloads. */
fun interface WorldMapTileMaterializer<T : Any> {
    fun materialize(key: MapTileKey): T
}

/** Generic asynchronous tile boundary shared by static map layers. */
interface WorldMapTileProvider<T : Any> : AutoCloseable {
    fun request(
        key: MapTileKey,
        priority: TaskPriority = TaskPriority.VISIBLE
    ): ResourceState<T>

    fun state(key: MapTileKey): ResourceState<T>

    fun cancel(key: MapTileKey): Boolean

    fun invalidate(mapVersion: String): Int

    /** Invalidates only produced tiles whose content hash changed. */
    fun invalidateResource(mapVersion: String, resourceHash: String): Int =
        invalidate(mapVersion)

    override fun close()
}

/** Reads one already-produced tile; it never receives a vector scene. */
fun interface PrebuiltWorldMapTileSource<T : Any> {
    fun load(key: MapTileKey): T
}

/** Signals that one tile is not present in a packaged bundle. */
class PrebuiltWorldMapTileUnavailableException(message: String) : RuntimeException(message)

/** Stable asset path contract shared by offline tile producers and Android consumers. */
object PrebuiltWorldMapTileAssetPath {
    fun forKey(
        bundleRoot: String,
        key: MapTileKey,
        fileExtension: String = "png"
    ): String {
        val normalizedRoot = bundleRoot.trim('/').replace('\\', '/')
        require(normalizedRoot.isNotBlank()) { "The packaged tile bundle root cannot be blank." }
        val normalizedExtension = fileExtension.trim().removePrefix(".").lowercase()
        require(normalizedExtension.matches(Regex("[a-z0-9]+"))) {
            "The packaged tile file extension must be alphanumeric."
        }
        return "$normalizedRoot/lod-${key.lod}/tile-c${key.column.toString().padStart(4, '0')}-r${key.row.toString().padStart(4, '0')}.$normalizedExtension"
    }
}

/** Asset roots for the independently produced static map layers. */
object OfflineMapTileBundleRoots {
    const val FRAME = "individual-map/tiles/frame/frame"
    const val ROADS = "individual-map/tiles/roads/roads"
    const val STATIC_OBJECTS = "individual-map/tiles/static_objects/static_objects"

    const val TILE_PIXEL_SIZE = 256
    const val PADDING_WORLD = 64.0

    /** LODs physically shipped in the current offline bundles. */
    const val MINIMUM_LOD = -4
    const val MAXIMUM_LOD = 1
}

/** Independently generated, full-city artwork tiles from the source PNG. */
object IllustratedMapTileBundle {
    const val ROOT = "individual-map/tiles/illustrated/illustrated"
    const val FILE_EXTENSION = "webp"
    const val OVERVIEW_ASSET = "$ROOT/map-overview.webp"
    const val MAP_VERSION = "individual-terra-illustrated-v4"
    const val TILE_PIXEL_SIZE = 512
    const val PADDING_WORLD = 64.0
    const val MINIMUM_LOD = -4
    const val MAXIMUM_LOD = 0
}

/** Adapts a packaged path reader to the public prebuilt-tile source contract. */
class PackagedWorldMapTileSource<T : Any>(
    private val bundleRoot: String,
    private val fileExtension: String = "png",
    private val read: (path: String) -> T?
) : PrebuiltWorldMapTileSource<T> {
    override fun load(key: MapTileKey): T = read(
        PrebuiltWorldMapTileAssetPath.forKey(bundleRoot, key, fileExtension)
    )
        ?: throw PrebuiltWorldMapTileUnavailableException(
            "Packaged tile is unavailable for $key in $bundleRoot."
        )
}

/** Uses a prebuilt tile when available and falls back only for the missing tile. */
class FallbackPrebuiltWorldMapTileSource<T : Any>(
    private val primary: PrebuiltWorldMapTileSource<T>,
    private val fallback: PrebuiltWorldMapTileSource<T>
) : PrebuiltWorldMapTileSource<T> {
    override fun load(key: MapTileKey): T = try {
        primary.load(key)
    } catch (_: PrebuiltWorldMapTileUnavailableException) {
        fallback.load(key)
    }
}

/** Provider for build-produced tiles, reusing the generic cache and scheduler. */
class PrebuiltWorldMapTileProvider<T : Any>(
    scheduler: AppTaskScheduler,
    store: WorldMapTileStore<T>,
    source: PrebuiltWorldMapTileSource<T>
) : WorldMapTileProvider<T> by DefaultWorldMapTileProvider(
    scheduler = scheduler,
    store = store,
    materialize = source::load
)

/** Schedules one materialization per tile key and rejects stale completions. */
class DefaultWorldMapTileProvider<T : Any>(
    private val scheduler: AppTaskScheduler,
    private val store: WorldMapTileStore<T>,
    private val materialize: WorldMapTileMaterializer<T>
) : WorldMapTileProvider<T> {
    private val lock = Any()
    private val scope = scheduler.createScope()
    private val sequence = AtomicLong()
    private val states = mutableMapOf<MapTileKey, ResourceState<T>>()
    private val active = mutableMapOf<MapTileKey, ActiveRequest<T>>()
    private val knownKeys = mutableSetOf<MapTileKey>()
    private var closed = false

    override fun request(key: MapTileKey, priority: TaskPriority): ResourceState<T> {
        synchronized(lock) {
            check(!closed) { "World map tile provider is closed." }
            knownKeys += key
        }
        store.get(key)?.let { cached ->
            synchronized(lock) {
                active.remove(key)?.task?.cancel()
                // The store is the sole owner of ready content. Keeping a
                // second reference here would bypass its byte-bounded eviction.
                states.remove(key)
            }
            return ResourceState.Ready(cached)
        }

        val (request, shouldSchedule) = synchronized(lock) {
            active[key]?.let { return@synchronized it to false }

            val next = ActiveRequest<T>(
                sequence = sequence.incrementAndGet()
            )
            active[key] = next
            states[key] = ResourceState.Loading(states[key]?.content)
            next to true
        }
        if (!shouldSchedule) return state(key)

        val task = scheduler.submit(
            key = TaskKey("world-map-tile-$key"),
            priority = priority,
            scope = scope
        ) {
            materialize.materialize(key)
        }
        task.onComplete { result -> complete(key, request.sequence, result) }
        synchronized(lock) {
            val current = active[key]
            if (current?.sequence == request.sequence && !closed) {
                active[key] = current.copy(task = task)
            } else {
                task.cancel()
            }
        }
        return state(key)
    }

    override fun state(key: MapTileKey): ResourceState<T> {
        store.get(key)?.let { return ResourceState.Ready(it) }
        return synchronized(lock) { states[key] ?: ResourceState.Idle }
    }

    override fun cancel(key: MapTileKey): Boolean {
        val request = synchronized(lock) {
            val removed = active.remove(key)
            states[key] = ResourceState.Idle
            removed
        }
        return request?.task?.cancel() ?: false
    }

    override fun invalidate(mapVersion: String): Int {
        require(mapVersion.isNotBlank()) { "The map version cannot be blank." }
        return invalidateKeys { it.mapVersion == mapVersion }
    }

    override fun invalidateResource(mapVersion: String, resourceHash: String): Int {
        require(mapVersion.isNotBlank()) { "The map version cannot be blank." }
        require(MapTileKey.isValidResourceHash(resourceHash)) {
            "The tile resource hash must be a 64-character hexadecimal hash."
        }
        return invalidateKeys {
            it.mapVersion == mapVersion && it.resourceHash == resourceHash
        }
    }

    private fun invalidateKeys(predicate: (MapTileKey) -> Boolean): Int {
        val (invalidatedCount, requests) = synchronized(lock) {
            val matchingKeys = knownKeys.filter(predicate)
            val pending = matchingKeys.mapNotNull { active.remove(it)?.task }
            matchingKeys.forEach {
                states.remove(it)
                knownKeys.remove(it)
                store.remove(it)
            }
            matchingKeys.size to pending
        }
        requests.forEach { it.cancel() }
        return invalidatedCount
    }

    override fun close() {
        val requests = synchronized(lock) {
            if (closed) return
            closed = true
            val pending = active.values.toList()
            active.clear()
            states.clear()
            knownKeys.clear()
            pending
        }
        scope.cancel()
        requests.forEach { it.task?.cancel() }
    }

    private fun complete(
        key: MapTileKey,
        requestSequence: Long,
        result: TaskResult<T>
    ) {
        synchronized(lock) {
            val current = active[key]
            if (closed || current?.sequence != requestSequence) return

            when (result) {
                is TaskResult.Success -> {
                    store.put(key, result.value)
                    // Ready values live in the bounded store only. The state
                    // map tracks pending and failed requests, never bitmaps.
                    states.remove(key)
                }
                is TaskResult.Failure -> states[key] = ResourceState.Failed(result.error)
                TaskResult.Cancelled -> states[key] = ResourceState.Idle
            }
            active.remove(key)
        }
    }

    private data class ActiveRequest<T : Any>(
        val sequence: Long,
        val task: TaskHandle<T>? = null
    )
}
