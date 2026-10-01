package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IllustratedMapBundleAssetContractTest {
    @Test
    fun packagedManifestAndAllWebpTilesMatchTheRuntimeBundleContract() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manifestText = context.assets
            .open("${IllustratedMapTileBundle.ROOT}/illustrated-map-manifest.json")
            .bufferedReader()
            .use { it.readText() }
        val manifest = JSONObject(manifestText)
        val grid = IndividualMapConfiguration.illustratedTileGrid

        assertEquals(1, manifest.getInt("schemaVersion"))
        assertEquals(IllustratedMapTileBundle.MAP_VERSION, manifest.getString("mapVersion"))
        assertEquals(IllustratedMapTileBundle.TILE_PIXEL_SIZE, manifest.getInt("tilePixelSize"))
        assertEquals(IllustratedMapTileBundle.PADDING_WORLD, manifest.getDouble("paddingWorld"), 0.0)
        assertEquals(IllustratedMapTileBundle.MINIMUM_LOD, manifest.getInt("minimumLod"))
        assertEquals(IllustratedMapTileBundle.MAXIMUM_LOD, manifest.getInt("maximumLod"))
        assertEquals(manifest.getDouble("worldWidth"), grid.worldWidth, 0.0)
        assertEquals(manifest.getDouble("worldHeight"), grid.worldHeight, 0.0)

        val overview = manifest.getJSONObject("overview")
        val overviewOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(IllustratedMapTileBundle.OVERVIEW_ASSET).use { input ->
            BitmapFactory.decodeStream(input, null, overviewOptions)
        }
        assertEquals(overview.getJSONArray("size").getInt(0), overviewOptions.outWidth)
        assertEquals(overview.getJSONArray("size").getInt(1), overviewOptions.outHeight)

        val lods = manifest.getJSONArray("lods")
        var observedTileCount = 0
        for (lodIndex in 0 until lods.length()) {
            val lodManifest = lods.getJSONObject(lodIndex)
            val lod = lodManifest.getInt("lod")
            val columns = lodManifest.getInt("columns")
            val rows = lodManifest.getInt("rows")
            assertEquals(columns * rows, lodManifest.getInt("tileCount"))

            for (row in 0 until rows) {
                for (column in 0 until columns) {
                    val key = MapTileKey(
                        mapVersion = IllustratedMapTileBundle.MAP_VERSION,
                        layer = MapTileLayer.STATIC_OBJECTS,
                        lod = lod,
                        column = column,
                        row = row,
                        tilePixelSize = IllustratedMapTileBundle.TILE_PIXEL_SIZE,
                        paddingWorld = IllustratedMapTileBundle.PADDING_WORLD
                    )
                    val assetPath = PrebuiltWorldMapTileAssetPath.forKey(
                        bundleRoot = IllustratedMapTileBundle.ROOT,
                        key = key,
                        fileExtension = IllustratedMapTileBundle.FILE_EXTENSION
                    )
                    context.assets.open(assetPath).use { input ->
                        if (column == 0 && row == 0) {
                            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeStream(input, null, options)
                            assertTrue("Tile $assetPath must be a decodable image", options.outWidth > 0 && options.outHeight > 0)
                        }
                    }
                    observedTileCount++
                }
            }
        }

        assertEquals(manifest.getInt("tileCount"), observedTileCount)
        assertEquals(311, observedTileCount)
    }

    @Test
    fun packagedIllustratedBundleContainsOnlyTheExpectedManifestAndWebpFiles() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val manifest = assets.open(
            "${IllustratedMapTileBundle.ROOT}/illustrated-map-manifest.json"
        ).bufferedReader().use { JSONObject(it.readText()) }
        val expectedPaths = mutableSetOf(
            "${IllustratedMapTileBundle.ROOT}/illustrated-map-manifest.json",
            IllustratedMapTileBundle.OVERVIEW_ASSET
        )
        val lods = manifest.getJSONArray("lods")
        for (lodIndex in 0 until lods.length()) {
            val lod = lods.getJSONObject(lodIndex)
            for (row in 0 until lod.getInt("rows")) {
                for (column in 0 until lod.getInt("columns")) {
                    val key = MapTileKey(
                        mapVersion = IllustratedMapTileBundle.MAP_VERSION,
                        layer = MapTileLayer.STATIC_OBJECTS,
                        lod = lod.getInt("lod"),
                        column = column,
                        row = row,
                        tilePixelSize = IllustratedMapTileBundle.TILE_PIXEL_SIZE,
                        paddingWorld = IllustratedMapTileBundle.PADDING_WORLD
                    )
                    expectedPaths += PrebuiltWorldMapTileAssetPath.forKey(
                        bundleRoot = IllustratedMapTileBundle.ROOT,
                        key = key,
                        fileExtension = IllustratedMapTileBundle.FILE_EXTENSION
                    )
                }
            }
        }

        val actualPaths = listFilesRecursively(assets, IllustratedMapTileBundle.ROOT).toSet()
        val unexpected = actualPaths - expectedPaths
        val missing = expectedPaths - actualPaths
        assertTrue(
            "Illustrated bundle contains ${unexpected.count { it.endsWith(".png") }} " +
                "unreferenced PNG copies and ${unexpected.count { !it.endsWith(".png") }} " +
                "other unexpected files",
            unexpected.isEmpty()
        )
        assertTrue(
            "Illustrated bundle is missing ${missing.size} expected files",
            missing.isEmpty()
        )
    }

    private fun listFilesRecursively(assets: AssetManager, directory: String): List<String> =
        assets.list(directory).orEmpty().flatMap { name ->
            val path = "$directory/$name"
            val children = assets.list(path).orEmpty()
            if (children.isEmpty()) listOf(path) else listFilesRecursively(assets, path)
        }
}
