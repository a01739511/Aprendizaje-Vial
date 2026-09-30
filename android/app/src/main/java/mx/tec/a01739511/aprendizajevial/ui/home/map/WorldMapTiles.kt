package mx.tec.a01739511.aprendizajevial.ui.home.map

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

/** Static map layers addressed by the same world tile grid. */
enum class MapTileLayer(val manifestId: String) {
    FRAME("frame"),
    ROADS("roads"),
    STATIC_OBJECTS("static_objects")
}

/** Versioned identity of one tile in world space. */
data class MapTileKey(
    val mapVersion: String,
    val layer: MapTileLayer,
    val lod: Int,
    val column: Int,
    val row: Int,
    val tilePixelSize: Int,
    val paddingWorld: Double,
    /** Hash of the produced tile/index resource; null is valid for data-only tiles. */
    val resourceHash: String? = null
) {
    init {
        require(mapVersion.isNotBlank()) { "Map version must not be blank." }
        require(column >= 0 && row >= 0) { "Tile coordinates must not be negative." }
        require(tilePixelSize > 0) { "Tile pixel size must be positive." }
        require(paddingWorld.isFinite() && paddingWorld >= 0.0) {
            "Tile padding must be finite and non-negative."
        }
        require(resourceHash == null || resourceHash.matches(RESOURCE_HASH_PATTERN)) {
            "Tile resource hash must be null or a 64-character hexadecimal hash."
        }
    }

    companion object {
        private val RESOURCE_HASH_PATTERN = Regex("[0-9a-fA-F]{64}")

        fun isValidResourceHash(value: String): Boolean =
            value.matches(RESOURCE_HASH_PATTERN)
    }
}

/** Validated world-space grid shared by all static map layers. */
data class WorldTileGrid(
    val worldWidth: Double,
    val worldHeight: Double,
    val baseTileWorldSize: Double,
    val tilePixelSize: Int,
    val paddingWorld: Double,
    val minimumLod: Int,
    val maximumLod: Int
) {
    init {
        require(worldWidth.isFinite() && worldWidth > 0.0) {
            "World width must be finite and positive."
        }
        require(worldHeight.isFinite() && worldHeight > 0.0) {
            "World height must be finite and positive."
        }
        require(baseTileWorldSize.isFinite() && baseTileWorldSize > 0.0) {
            "Base tile world size must be finite and positive."
        }
        require(tilePixelSize > 0) { "Tile pixel size must be positive." }
        require(paddingWorld.isFinite() && paddingWorld >= 0.0) {
            "Tile padding must be finite and non-negative."
        }
        require(maximumLod >= minimumLod) {
            "Maximum LOD must be at least minimum LOD."
        }
    }

    fun tileWorldSize(lod: Int): Double {
        require(lod in minimumLod..maximumLod) {
            "LOD $lod is outside $minimumLod..$maximumLod."
        }
        return baseTileWorldSize / 2.0.pow(lod)
    }

    fun columnCount(lod: Int): Int = ceil(worldWidth / tileWorldSize(lod)).toInt()

    fun rowCount(lod: Int): Int = ceil(worldHeight / tileWorldSize(lod)).toInt()
}

/** Deterministic selector from a world viewport to versioned tile identities. */
object WorldMapTileSelection {
    fun select(
        viewport: MapWorldBounds,
        grid: WorldTileGrid,
        mapVersion: String,
        layer: MapTileLayer,
        lod: Int,
        resourceHash: String? = null
    ): List<MapTileKey> {
        val tileWorldSize = grid.tileWorldSize(lod)
        val clipped = MapWorldBounds(
            left = (viewport.left - grid.paddingWorld).coerceIn(0.0, grid.worldWidth),
            top = (viewport.top - grid.paddingWorld).coerceIn(0.0, grid.worldHeight),
            right = (viewport.right + grid.paddingWorld).coerceIn(0.0, grid.worldWidth),
            bottom = (viewport.bottom + grid.paddingWorld).coerceIn(0.0, grid.worldHeight)
        )
        if (clipped.right <= clipped.left || clipped.bottom <= clipped.top) return emptyList()

        val firstColumn = floor(clipped.left / tileWorldSize).toInt()
        val lastColumn = ceil(clipped.right / tileWorldSize).toInt() - 1
        val firstRow = floor(clipped.top / tileWorldSize).toInt()
        val lastRow = ceil(clipped.bottom / tileWorldSize).toInt() - 1
        val maxColumn = grid.columnCount(lod) - 1
        val maxRow = grid.rowCount(lod) - 1

        return buildList {
            for (row in firstRow..lastRow) {
                for (column in firstColumn..lastColumn) {
                    if (column in 0..maxColumn && row in 0..maxRow) {
                        add(
                            MapTileKey(
                                mapVersion = mapVersion,
                                layer = layer,
                                lod = lod,
                                column = column,
                                row = row,
                                tilePixelSize = grid.tilePixelSize,
                                paddingWorld = grid.paddingWorld,
                                resourceHash = resourceHash
                            )
                        )
                    }
                }
            }
        }
    }
}

enum class MapTileCachePolicy {
    MEMORY,
    DISK,
    NONE
}

/** Versioned production metadata for one layer at one LOD. */
data class MapLayerLodManifest(
    val lod: Int,
    val columns: Int,
    val rows: Int,
    val bounds: MapWorldBounds,
    val tilePixelSize: Int,
    val paddingWorld: Double,
    val format: String,
    val totalBytes: Long,
    val indexSha256: String
) {
    init {
        require(columns > 0 && rows > 0) {
            "LOD $lod must have positive column and row counts."
        }
        require(bounds.right > bounds.left && bounds.bottom > bounds.top) {
            "LOD $lod bounds must have positive area."
        }
        require(tilePixelSize > 0) {
            "LOD $lod tile pixel size must be positive."
        }
        require(paddingWorld.isFinite() && paddingWorld >= 0.0) {
            "LOD $lod padding must be finite and non-negative."
        }
        require(format.isNotBlank()) { "LOD $lod format must not be blank." }
        require(totalBytes >= 0L) { "LOD $lod total bytes must not be negative." }
        require(indexSha256.matches(Regex("[0-9a-fA-F]{64}"))) {
            "LOD $lod indexSha256 must be a 64-character hexadecimal hash."
        }
    }
}

/** Data-only manifest entry for one independently versioned static layer. */
data class MapLayerManifest(
    val layer: MapTileLayer,
    val source: String,
    val renderer: String,
    val version: String,
    val cachePolicy: MapTileCachePolicy,
    val lods: List<MapLayerLodManifest> = emptyList(),
    val byteBudget: Long? = null
) {
    init {
        require(source.isNotBlank()) { "Layer source must not be blank." }
        require(renderer.isNotBlank()) { "Layer renderer must not be blank." }
        require(version.isNotBlank()) { "Layer version must not be blank." }
        require(lods.map(MapLayerLodManifest::lod).toSet().size == lods.size) {
            "A layer manifest cannot repeat a LOD."
        }
        require(byteBudget == null || byteBudget >= 0L) {
            "Layer byte budget must not be negative."
        }
    }

    fun lod(level: Int): MapLayerLodManifest =
        lods.firstOrNull { it.lod == level }
            ?: error("Layer ${layer.manifestId} has no LOD $level.")
}

/** Stable slot metadata consumed by a future data-driven object renderer. */
data class MapResourceSlot(
    val id: String,
    val bounds: MapWorldBounds,
    val zOrder: Int,
    val version: String,
    val family: String,
    /** Null means the slot is planned but has no artwork to render yet. */
    val artworkKey: String? = null
) {
    init {
        require(id.isNotBlank()) { "Resource slot ID must not be blank." }
        require(bounds.right > bounds.left && bounds.bottom > bounds.top) {
            "Resource slot bounds must have positive area."
        }
        require(version.isNotBlank()) { "Resource slot version must not be blank." }
        require(family.isNotBlank()) { "Resource slot family must not be blank." }
        require(artworkKey == null || artworkKey.isNotBlank()) {
            "Resource slot artwork key must be null or non-blank."
        }
    }

    val hasArtwork: Boolean
        get() = artworkKey != null
}

/** Versioned data contract for the shared world grid and static layers. */
data class WorldMapManifest(
    val mapVersion: String,
    val grid: WorldTileGrid,
    val layers: List<MapLayerManifest>,
    val slots: List<MapResourceSlot>
) {
    init {
        require(mapVersion.isNotBlank()) { "Map version must not be blank." }
        require(layers.map(MapLayerManifest::layer).toSet().size == layers.size) {
            "A map manifest cannot repeat a layer."
        }
        require(slots.map(MapResourceSlot::id).toSet().size == slots.size) {
            "A map manifest cannot repeat a resource slot ID."
        }
    }

    fun layer(layer: MapTileLayer): MapLayerManifest =
        layers.firstOrNull { it.layer == layer }
            ?: error("Map manifest has no layer ${layer.manifestId}.")

    fun slot(id: String): MapResourceSlot =
        slots.firstOrNull { it.id == id }
            ?: error("Map manifest has no resource slot $id.")
}
