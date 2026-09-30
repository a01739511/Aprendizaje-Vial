package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.graphics.Bitmap
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.LruMapTileCache

data class RasterMapFrame<V : Any>(
    val keys: List<RasterMapTileKey>,
    val tiles: Map<RasterMapTileKey, V>,
    val generation: Long = 0L
) {
    init {
        require(generation >= 0L) { "Raster-map generations cannot be negative." }
    }

    val isComplete: Boolean
        get() = keys.all { it in tiles }
}

/** Publishes only complete raster tile generations. */
class RasterMapFrameStore<V : Any> {
    private var frame = RasterMapFrame<V>(keys = emptyList(), tiles = emptyMap())

    @Synchronized
    fun current(): RasterMapFrame<V> = frame

    @Synchronized
    fun publish(
        keys: Collection<RasterMapTileKey>,
        loadedTiles: Map<RasterMapTileKey, V>
    ): RasterMapFrame<V> {
        val normalizedKeys = keys.distinct()
        if (normalizedKeys.all { it in loadedTiles }) {
            frame = RasterMapFrame(
                keys = normalizedKeys,
                tiles = normalizedKeys.associateWith { loadedTiles.getValue(it) },
                generation = frame.generation + 1L
            )
        }
        return frame
    }
}

/** Bounded decoded-tile cache shared by raster frame generations. */
class RoadMapRasterTileStore(
    maxBytes: Long = 48L * 1024L * 1024L,
    private val renderer: RoadMapRasterTileRenderer = RoadMapRasterTileRenderer(),
    private val prebuiltSource: PrebuiltWorldMapTileSource<Bitmap>? = null
) : AutoCloseable {
    private val cache = LruMapTileCache<Bitmap>(maxBytes) { bitmap ->
        bitmap.allocationByteCount.toLong()
    }

    fun getOrRender(roadMap: RoadMap, key: RasterMapTileKey): Bitmap {
        cache.get(cacheKey(key))?.let { return it }
        return synchronized(cache) {
            cache.get(cacheKey(key)) ?: (loadPrebuilt(key) ?: renderer.render(roadMap, key)).also {
                cache.put(cacheKey(key), it)
            }
        }
    }

    override fun close() {
        cache.clear()
    }

    private fun cacheKey(key: RasterMapTileKey): CacheKey = CacheKey.of(
        namespace = "road-map-raster-tile",
        resourceId = "${key.level},${key.column},${key.row}"
    )

    private fun loadPrebuilt(key: RasterMapTileKey): Bitmap? = try {
        prebuiltSource?.load(
            MapTileKey(
                mapVersion = "individual-terra-v1",
                layer = MapTileLayer.ROADS,
                lod = key.level,
                column = key.column,
                row = key.row,
                tilePixelSize = 256,
                paddingWorld = 64.0
            )
        )
    } catch (_: PrebuiltWorldMapTileUnavailableException) {
        null
    }
}
