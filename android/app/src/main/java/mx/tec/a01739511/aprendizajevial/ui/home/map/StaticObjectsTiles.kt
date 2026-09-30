package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.cache.MapTileCache

/** Data-only static-object tile; an empty slot list means transparent output. */
data class StaticObjectsTile(
    val key: MapTileKey,
    val slots: List<MapResourceSlot>
) {
    init {
        require(key.layer == MapTileLayer.STATIC_OBJECTS) {
            "Static-object tiles must use the static_objects layer."
        }
    }

    val isTransparent: Boolean
        get() = slots.isEmpty()

    companion object {
        fun empty(key: MapTileKey): StaticObjectsTile = StaticObjectsTile(
            key = key,
            slots = emptyList()
        )
    }
}

/** Versioned data catalog for future buildings and place artwork. */
class StaticObjectsSlotCatalog(
    val mapVersion: String,
    val slots: List<MapResourceSlot>
) {
    init {
        require(mapVersion.isNotBlank()) { "Static-object map version must not be blank." }
        require(slots.map(MapResourceSlot::id).toSet().size == slots.size) {
            "Static-object catalog cannot repeat a slot ID."
        }
    }

    fun find(id: String): MapResourceSlot? = slots.firstOrNull { it.id == id }

}

/** Resolves catalog bounds into the slots intersecting one world tile. */
class StaticObjectsSlotLayout(
    private val catalog: StaticObjectsSlotCatalog,
    private val grid: WorldTileGrid
) {
    fun tileFor(key: MapTileKey): StaticObjectsTile {
        require(key.layer == MapTileLayer.STATIC_OBJECTS) {
            "Static-object catalogs only materialize static_objects tiles."
        }
        require(key.mapVersion == catalog.mapVersion) {
            "Static-object tile version does not match the catalog."
        }
        val tileWorldSize = grid.tileWorldSize(key.lod)
        val left = key.column * tileWorldSize
        val top = key.row * tileWorldSize
        val tileBounds = MapWorldBounds(
            left = (left - grid.paddingWorld).coerceIn(0.0, grid.worldWidth),
            top = (top - grid.paddingWorld).coerceIn(0.0, grid.worldHeight),
            right = (left + tileWorldSize + grid.paddingWorld)
                .coerceIn(0.0, grid.worldWidth),
            bottom = (top + tileWorldSize + grid.paddingWorld)
                .coerceIn(0.0, grid.worldHeight)
        )
        val matchingSlots = catalog.slots
            .filter { slot ->
                slot.hasArtwork &&
                slot.bounds.right > tileBounds.left &&
                    slot.bounds.left < tileBounds.right &&
                    slot.bounds.bottom > tileBounds.top &&
                    slot.bounds.top < tileBounds.bottom
            }
            .sortedWith(compareBy<MapResourceSlot> { it.zOrder }.thenBy { it.id })
        return StaticObjectsTile(key = key, slots = matchingSlots)
    }
}

/** Adapter for the generic provider; no bitmap or artwork is required yet. */
class StaticObjectsTileMaterializer(
    private val layout: StaticObjectsSlotLayout
) : WorldMapTileMaterializer<StaticObjectsTile> {
    override fun materialize(key: MapTileKey): StaticObjectsTile = layout.tileFor(key)
}

/** Generic async provider for the transparent-now, data-driven object layer. */
class StaticObjectsTileProvider(
    scheduler: AppTaskScheduler,
    cache: MapTileCache<StaticObjectsTile>,
    catalog: StaticObjectsSlotCatalog,
    grid: WorldTileGrid
) : WorldMapTileProvider<StaticObjectsTile> by DefaultWorldMapTileProvider(
    scheduler = scheduler,
    store = MapTileCacheWorldMapTileStore(cache),
    materialize = StaticObjectsTileMaterializer(StaticObjectsSlotLayout(catalog, grid))
)
