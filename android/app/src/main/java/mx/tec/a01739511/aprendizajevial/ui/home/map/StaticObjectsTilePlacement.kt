package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Resolves one padded static-object bitmap into the shared world coordinate system. */
object StaticObjectsTilePlacement {
    fun destinationFor(
        key: MapTileKey,
        bitmapWidth: Int,
        bitmapHeight: Int,
        grid: WorldTileGrid
    ): MapWorldBounds {
        require(key.layer == MapTileLayer.STATIC_OBJECTS) {
            "Static-object placement requires the static_objects layer."
        }
        require(key.tilePixelSize == grid.tilePixelSize) {
            "Static-object tile pixels must match the world grid."
        }
        require(key.paddingWorld == grid.paddingWorld) {
            "Static-object tile padding must match the world grid."
        }
        require(bitmapWidth > 0 && bitmapHeight > 0) {
            "Static-object bitmap dimensions must be positive."
        }

        val tileWorldSize = grid.tileWorldSize(key.lod)
        val worldPerPixel = tileWorldSize / grid.tilePixelSize.toDouble()
        val left = key.column * tileWorldSize - grid.paddingWorld
        val top = key.row * tileWorldSize - grid.paddingWorld
        return MapWorldBounds(
            left = left,
            top = top,
            right = left + bitmapWidth * worldPerPixel,
            bottom = top + bitmapHeight * worldPerPixel
        )
    }
}
