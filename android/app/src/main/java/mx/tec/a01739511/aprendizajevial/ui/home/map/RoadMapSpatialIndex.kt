package mx.tec.a01739511.aprendizajevial.ui.home.map

import kotlin.math.floor

data class VectorMapHit(val piece: RoadPiece) {
    val cell: MapCell
        get() = piece.cell
}

/** Vector interaction index retained independently from any raster presentation. */
class RoadMapSpatialIndex(frame: StaticMapFrame) {
    private val piecesByCell = frame.map.pieces.associateBy(RoadPiece::cell)

    fun hitTest(
        screenPoint: MapPoint,
        viewport: MapViewport,
        touchTolerancePixels: Double
    ): VectorMapHit? {
        require(touchTolerancePixels.isFinite() && touchTolerancePixels >= 0.0) {
            "Touch tolerance must be finite and non-negative."
        }

        val worldPoint = viewport.worldPointFor(screenPoint)
        val worldTolerance = touchTolerancePixels / viewport.scale
        val tileSize = RoadMapTileSize.toDouble()
        val candidateColumns = candidateRange(worldPoint.x, worldTolerance, tileSize)
        val candidateRows = candidateRange(worldPoint.y, worldTolerance, tileSize)
        val toleranceSquared = worldTolerance * worldTolerance

        return buildList {
            for (row in candidateRows) {
                for (column in candidateColumns) {
                    val piece = piecesByCell[MapCell(column, row)] ?: continue
                    val distanceSquared = squaredDistanceToCell(
                        point = worldPoint,
                        cell = piece.cell,
                        tileSize = tileSize
                    )
                    if (distanceSquared <= toleranceSquared) {
                        add(Candidate(VectorMapHit(piece), distanceSquared))
                    }
                }
            }
        }.minWithOrNull(candidateOrder)?.hit
    }

    private data class Candidate(
        val hit: VectorMapHit,
        val distanceSquared: Double
    )

    private companion object {
        val candidateOrder: Comparator<Candidate> =
            compareBy<Candidate> { it.distanceSquared }
                .thenBy { it.hit.cell.row }
                .thenBy { it.hit.cell.column }

        fun candidateRange(
            coordinate: Double,
            tolerance: Double,
            tileSize: Double
        ): IntRange =
            floor((coordinate - tolerance) / tileSize).toInt()..
                floor((coordinate + tolerance) / tileSize).toInt()

        fun squaredDistanceToCell(
            point: MapPoint,
            cell: MapCell,
            tileSize: Double
        ): Double {
            val left = cell.column * tileSize
            val top = cell.row * tileSize
            val right = left + tileSize
            val bottom = top + tileSize
            val deltaX = when {
                point.x < left -> left - point.x
                point.x > right -> point.x - right
                else -> 0.0
            }
            val deltaY = when {
                point.y < top -> top - point.y
                point.y > bottom -> point.y - bottom
                else -> 0.0
            }
            return deltaX * deltaX + deltaY * deltaY
        }
    }
}
