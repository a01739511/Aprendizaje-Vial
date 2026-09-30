package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.util.Log
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoadMapVectorArrowBatchingTest {
    @Test
    fun batchingStraightArrowsPreservesTheVectorMapGeometry() {
        val map = RoadMap(
            columns = 3,
            rows = 1,
            pieces = listOf(
                RoadPiece(RoadPieceCatalog.straightOneWay1Lane, MapCell(0, 0)),
                RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(1, 0)),
                RoadPiece(RoadPieceCatalog.roundabout4Way, MapCell(2, 0))
            )
        )

        val original = render(
            map,
            batchStraightArrows = false,
            batchRoadDashes = false
        )
        val batched = render(
            map,
            batchStraightArrows = true,
            batchRoadDashes = true
        )

        val originalPixels = original.pixels()
        val batchedPixels = batched.pixels()
        var changedPixels = 0
        var maximumChannelDifference = 0
        originalPixels.indices.forEach { index ->
            val before = originalPixels[index]
            val after = batchedPixels[index]
            if (before == after) return@forEach
            changedPixels += 1
            for (shift in intArrayOf(0, 8, 16, 24)) {
                val beforeChannel = (before ushr shift) and 0xff
                val afterChannel = (after ushr shift) and 0xff
                maximumChannelDifference = maxOf(
                    maximumChannelDifference,
                    kotlin.math.abs(beforeChannel - afterChannel)
                )
            }
        }
        Log.i(
            "RoadMapVectorArrowBatchingTest",
            "Changed pixels: $changedPixels/${originalPixels.size}; " +
                "maximum channel delta: $maximumChannelDifference"
        )
        assertTrue(
            "Batched vector arrows should preserve nearly all pixels.",
            changedPixels < originalPixels.size / 100
        )
        assertTrue("Arrow edge antialiasing changed too much.", maximumChannelDifference <= 3)
    }

    private fun render(
        map: RoadMap,
        batchStraightArrows: Boolean,
        batchRoadDashes: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(
            (map.columns * RoadMapTileSize).toInt(),
            (map.rows * RoadMapTileSize).toInt(),
            Bitmap.Config.ARGB_8888
        )
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(AndroidCanvas(bitmap)),
            size = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
        ) {
            drawRoadMap(
                map,
                batchStraightArrows = batchStraightArrows,
                batchRoadDashes = batchRoadDashes
            )
        }
        return bitmap
    }

    private fun Bitmap.pixels(): IntArray = IntArray(width * height).also { pixels ->
        getPixels(pixels, 0, width, 0, 0, width, height)
    }
}
