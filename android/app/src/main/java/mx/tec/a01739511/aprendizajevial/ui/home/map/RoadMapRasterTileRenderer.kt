package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

/** Renders one transparent raster tile off the UI thread from the vector source. */
class RoadMapRasterTileRenderer(
    private val pixelSize: Int = RasterMapTileSelection.TilePixelSize
) {
    init {
        require(pixelSize == RasterMapTileSelection.TilePixelSize) {
            "Raster tiles must use the shared pixel size."
        }
    }

    fun render(roadMap: RoadMap, key: RasterMapTileKey): Bitmap {
        val spec = RasterMapTileSelection.specFor(key)
        val bitmap = Bitmap.createBitmap(
            pixelSize,
            pixelSize,
            Bitmap.Config.ARGB_8888
        )
        val scale = 2.0.pow(key.level).toFloat()
        val subset = roadMap.rasterSubset(spec)
        val drawScope = CanvasDrawScope()
        drawScope.draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(AndroidCanvas(bitmap)),
            size = Size(pixelSize.toFloat(), pixelSize.toFloat())
        ) {
            withTransform({
                translate(
                    left = -spec.worldLeft.toFloat() * scale,
                    top = -spec.worldTop.toFloat() * scale
                )
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawRoadMap(subset)
            }
        }
        return bitmap
    }

    private fun RoadMap.rasterSubset(spec: RasterMapTileSpec): RoadMap {
        val tileRight = spec.worldLeft + spec.worldSize
        val tileBottom = spec.worldTop + spec.worldSize
        val firstColumn = floor(
            (spec.worldLeft - RoadMapTileSize) / RoadMapTileSize
        ).toInt().coerceAtLeast(0)
        val lastColumn = ceil(
            (tileRight + RoadMapTileSize) / RoadMapTileSize
        ).toInt().minus(1).coerceAtMost(columns - 1)
        val firstRow = floor(
            (spec.worldTop - RoadMapTileSize) / RoadMapTileSize
        ).toInt().coerceAtLeast(0)
        val lastRow = ceil(
            (tileBottom + RoadMapTileSize) / RoadMapTileSize
        ).toInt().minus(1).coerceAtMost(rows - 1)
        val piecesInHalo = pieces.filter { piece ->
            piece.cell.column in firstColumn..lastColumn &&
                piece.cell.row in firstRow..lastRow
        }
        val cellsInHalo = piecesInHalo.map(RoadPiece::cell).toSet()
        return copy(
            pieces = piecesInHalo,
            routes = routes.filter { route ->
                route.steps.any { step -> step.cell in cellsInHalo }
            }
        )
    }
}
