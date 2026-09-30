package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException

/** Reads one decoded bitmap asset from an Android tile bundle. */
class AssetBitmapWorldMapTileSource(
    assets: AssetManager,
    bundleRoot: String,
    fileExtension: String = "png"
) : PrebuiltWorldMapTileSource<Bitmap> {
    private val packagedSource = PackagedWorldMapTileSource<Bitmap>(
        bundleRoot = bundleRoot,
        fileExtension = fileExtension,
        read = { path ->
            try {
                assets.open(path).use { input -> BitmapFactory.decodeStream(input) }
            } catch (_: IOException) {
                null
            }
        }
    )

    override fun load(key: MapTileKey): Bitmap = packagedSource.load(key)
}
