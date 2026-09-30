package mx.tec.a01739511.aprendizajevial.ui.home.map

/**
 * Generated pilot residency index for the eight published grid lots.
 *
 * The bounds are the v6 catalog's one-cell lots, not screen coordinates.  A
 * tile is resident when it intersects one of these bounds (plus the normal
 * tile padding), at every shipped LOD.  This keeps the finite artwork atlas
 * available while leaving road/frame caches and transforms untouched.
 */
object StaticObjectsTileResidency {
    private const val CELL = 1_024.0

    /** Explicit upper bound for decoded static-object bitmaps. */
    const val MAX_DECODED_BYTES: Long = 96L * 1024L * 1024L

    val pilotLotBounds: List<MapWorldBounds> = listOf(
        MapWorldBounds(512.0, 512.0, 1_536.0, 1_536.0),
        MapWorldBounds(6_656.0, 512.0, 7_680.0, 1_536.0),
        MapWorldBounds(13_824.0, 512.0, 14_848.0, 1_536.0),
        MapWorldBounds(3_584.0, 2_560.0, 4_608.0, 3_584.0),
        MapWorldBounds(10_752.0, 2_560.0, 11_776.0, 3_584.0),
        MapWorldBounds(512.0, 6_656.0, 1_536.0, 7_680.0),
        MapWorldBounds(5_632.0, 7_680.0, 6_656.0, 8_704.0),
        MapWorldBounds(15_872.0, 9_728.0, 16_896.0, 10_752.0)
    ).also { bounds ->
        require(bounds.size == 8)
        require(bounds.all { it.right - it.left == CELL && it.bottom - it.top == CELL })
    }

    fun keys(
        grid: WorldTileGrid,
        mapVersion: String,
        resourceHash: String? = null
    ): Set<MapTileKey> = buildSet {
        for (lod in grid.minimumLod..grid.maximumLod) {
            pilotLotBounds.forEach { lot ->
                addAll(
                    WorldMapTileSelection.select(
                        viewport = lot,
                        grid = grid,
                        mapVersion = mapVersion,
                        layer = MapTileLayer.STATIC_OBJECTS,
                        lod = lod,
                        resourceHash = resourceHash
                    )
                )
            }
        }
    }
}
