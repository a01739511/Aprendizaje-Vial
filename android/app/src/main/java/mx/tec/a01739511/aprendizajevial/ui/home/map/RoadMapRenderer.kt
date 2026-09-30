package mx.tec.a01739511.aprendizajevial.ui.home.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius as ComposeCornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

const val RoadMapTileSize = 1024f

private const val RoadWidth = 300f
private const val RoadHalfWidth = RoadWidth / 2f
private const val RoadLaneWidth = 150f
private const val RoadCenter = RoadMapTileSize / 2f
private const val RoadDashLength = 60f
private const val RoadDashGap = 55f
private const val RoadDashPeriod = RoadDashLength + RoadDashGap
// A complete straight tile has nine standard dashes. This adjusted gap lets
// neighbouring tiles share one phase without creating a clipped last dash.
private val StandardStreetDashGap =
    (RoadMapTileSize - 9f * RoadDashLength) / 8f
private const val MinimumRoadDashGap = 40f
private const val RoundaboutLaneDashLength = 60f
private const val RoundaboutLaneDashGap = 120f
private const val EdgeWidth = 12f
private const val MarkingWidth = 12f
private const val CornerRadius = 256f
private const val CornerStraightLength = RoadCenter - CornerRadius
private val CornerArcLength = (kotlin.math.PI.toFloat() / 2f) * CornerRadius
private val CornerPathLength = CornerStraightLength + CornerArcLength + CornerRadius
// The ring is exactly two 150-unit lanes. The larger diameter leaves a
// visible outer arc even when a connected approach has four lanes.
private const val RoundaboutOuterRadius = 480f
private const val RoundaboutIslandRadius = 180f
private const val DeadEndCapCenterY = RoadMapTileSize - RoadHalfWidth
private const val LaneDropTaperStartY = 256f
private const val LaneDropTaperEndY = 768f
// These corner branches leave the main avenue inside the preceding junction
// tile. The fixed endpoints keep every taper clear of the adjacent arms.
private const val ThreePortLaneDropTaperStartY = -208f
private const val ThreePortLaneDropTaperEndY = 336f
private const val CenterDividerOffset = 10f
private const val CenterDividerWidth = 8f
// Pavement arrows are symbols, not road-width strokes. These normalized
// values keep the arrow close to the proportions of a real lane-use marking.
private const val PavementArrowShaftWidth = 16f
private const val PavementArrowHeadHalfWidth = 24f
private const val PavementArrowHeadLength = 36f
private const val PavementArrowHeadBaseOffset = 36f
private const val PavementArrowBodyEndOffset = 72f
private const val RoadBoundaryJoinOverlap = 8f
private const val TrafficIslandWidth = 80f
private const val TrafficIslandTop = 256f

// This interior taper remains the visual pilot for the closed T contour; the
// reviewed endpoint alignment is shared by every qualifying short taper.
// This is an actual one of the avenue-corner connections in Union 35.
private val CanonicalShortTaperPilotCell = MapCell(3, 9)
private val CanonicalShortTaperPilotPort = RoadPort.WEST

private fun isThreePortLaneDropJunction(piece: RoadPiece): Boolean =
    piece.definition.kind == RoadPieceKind.LANE_DROP_2_TO_1 &&
        piece.definition.localPorts.size == 3 &&
        RoadPort.NORTH in piece.definition.localPorts &&
        RoadPort.SOUTH in piece.definition.localPorts &&
        (RoadPort.EAST in piece.definition.localPorts) !=
            (RoadPort.WEST in piece.definition.localPorts)

/**
 * A square avenue corner is an intersection whose wide arms turn and whose
 * remaining arms are local roads.  The rounded corner piece is deliberately
 * excluded: it has no outside connection and therefore needs no taper.
 */
private fun isConnectedAvenueCorner(piece: RoadPiece): Boolean {
    if (piece.definition.kind != RoadPieceKind.INTERSECTION_T &&
        piece.definition.kind != RoadPieceKind.INTERSECTION_4_WAY
    ) {
        return false
    }
    val widePorts = piece.definition.localPorts.filter { localPort ->
        piece.definition.trafficProfile.laneCountAt(localPort) == 4
    }
    return widePorts.size >= 2 && widePorts.any { first ->
        widePorts.any { second ->
            first != second && first.opposite() != second
        }
    }
}

private fun shouldTaperConnectedAvenueArm(
    roadMap: RoadMap,
    piece: RoadPiece,
    localPort: RoadPort,
    armHalfWidth: Float,
    conflictHalfWidth: Float
): Boolean = isConnectedAvenueCorner(piece) &&
    armHalfWidth < conflictHalfWidth &&
    !roadMap.hasThreePortLaneDropNeighbor(piece, localPort)

private fun isCanonicalShortTaperPilot(
    piece: RoadPiece,
    localPort: RoadPort
): Boolean = piece.cell == CanonicalShortTaperPilotCell &&
    localPort == CanonicalShortTaperPilotPort

private fun hasShortCornerTaper(roadMap: RoadMap, piece: RoadPiece): Boolean {
    if (!isConnectedAvenueCorner(piece)) return false
    return piece.definition.localPorts.any { localPort ->
        val armHalfWidth = intersectionArmHalfWidth(piece, localPort)
        val conflictHalfWidth = if (
            localPort == RoadPort.NORTH || localPort == RoadPort.SOUTH
        ) {
            intersectionVerticalHalfWidth(piece)
        } else {
            intersectionHorizontalHalfWidth(piece)
        }
        shouldTaperConnectedAvenueArm(
            roadMap = roadMap,
            piece = piece,
            localPort = localPort,
            armHalfWidth = armHalfWidth,
            conflictHalfWidth = conflictHalfWidth
        )
    }
}

private fun threePortLaneDropBranchPort(piece: RoadPiece): RoadPort =
    piece.definition.localPorts.first {
        it != RoadPort.NORTH && it != RoadPort.SOUTH
    }

/** Coordinate in the upstream tile where a corner taper begins. */
private fun threePortLaneDropNeighborClip(localPort: RoadPort): Float = when (localPort) {
    RoadPort.NORTH, RoadPort.WEST -> -ThreePortLaneDropTaperStartY
    RoadPort.SOUTH, RoadPort.EAST -> RoadMapTileSize + ThreePortLaneDropTaperStartY
}
private const val TrafficIslandBottom = 768f
private const val TrafficIslandRadius = TrafficIslandWidth / 2f
private const val CrosswalkStartY = 413f
private const val CrosswalkStripeLength = 200f
private const val CrosswalkStripeWidth = 20f
private const val CrosswalkStripeGap = CrosswalkStripeWidth
private const val CrosswalkStripeCount = 7
private const val CrosswalkEndY = CrosswalkStartY + CrosswalkStripeLength
private val MergeRampGeometry = RoadGeometryCatalog.mergeRamp
private val MergeRampOriginX = MergeRampGeometry.originX
private val MergeRampOriginY = MergeRampGeometry.originY
private val MergeRampOuterRadius = MergeRampGeometry.radius + RoadLaneWidth / 2f
private val MergeRampInnerRadius = MergeRampGeometry.radius - RoadLaneWidth / 2f
private val MergeRampStartAngleDegrees = MergeRampGeometry.startAngleDegrees
private val MergeRampEndAngleDegrees = MergeRampGeometry.endAngleDegrees
private val MergeRampUpperJoinAngleDegrees = -Math.toDegrees(
    kotlin.math.acos(
        ((RoadCenter + RoadHalfWidth - MergeRampOriginX) / MergeRampOuterRadius).toDouble()
    )
).toFloat()
private val MergeRampLowerJoinAngleDegrees = -Math.toDegrees(
    kotlin.math.acos(
        ((RoadCenter + RoadHalfWidth - MergeRampOriginX) / MergeRampInnerRadius).toDouble()
    )
).toFloat()
private const val RoundaboutApproachArrowScale = RoadArrowGeometry.Scale

private val RoadSurface = Color(0xFF4F4D4B)
private val RoadMarking = Color(0xFFF2EEE7)
private val RoadYellow = Color(0xFFF2CF17)
// Dominant meadow-green sampled from the approved 2D Soft-Volume sketch.
val RoadMapContainerColor = Color(0xFF94C037)
private val RoadGround = RoadMapContainerColor

/** Coalesces pavement-dash segments by color for one center-marking pass. */
private class RoadDashCollector {
    private val pathsByColor = linkedMapOf<Color, Path>()

    fun add(color: Color, start: Offset, end: Offset) {
        val path = pathsByColor.getOrPut(color) { Path() }
        path.moveTo(start.x, start.y)
        path.lineTo(end.x, end.y)
    }

    fun draw(drawScope: DrawScope) {
        pathsByColor.forEach { (color, path) ->
            drawScope.drawPath(
                path = path,
                color = color,
                style = Stroke(width = MarkingWidth, cap = StrokeCap.Butt)
            )
        }
    }
}

private enum class RoadDashMode {
    COLLECT,
    LEGACY
}

private val activeRoadDashCollector = ThreadLocal<RoadDashCollector?>()
private val activeRoadDashMode = ThreadLocal<RoadDashMode?>()

/**
 * Renders the map in explicit passes. Pieces describe topology and local
 * geometry; no bitmap edge is used as a join. This keeps adjacent pieces
 * continuous even when the whole map is scaled by Compose.
 */
fun DrawScope.drawRoadMap(
    roadMap: RoadMap,
    batchStraightArrows: Boolean = true,
    batchRoadDashes: Boolean = true
) {
    roadMap.pieces.forEach { piece ->
        withPieceTransform(piece) { drawRoadSurface(roadMap, piece) }
    }
    roadMap.pieces.forEach { piece ->
        withPieceTransform(piece) { drawRoadEdges(roadMap, piece) }
    }
    val routedCells = roadMap.routes
        .flatMap { route -> route.steps.map(RoadRouteStep::cell) }
        .toSet()

    val previousDashCollector = activeRoadDashCollector.get()
    val previousDashMode = activeRoadDashMode.get()
    val dashCollector = if (batchRoadDashes) RoadDashCollector() else null
    activeRoadDashCollector.set(dashCollector)
    activeRoadDashMode.set(if (batchRoadDashes) RoadDashMode.COLLECT else RoadDashMode.LEGACY)
    try {
        roadMap.pieces.filter { it.cell !in routedCells }.forEach { piece ->
            withPieceTransform(piece) {
                drawCenterMarkings(
                    roadMap = roadMap,
                    piece = piece,
                    clockwiseQuarterTurns = piece.clockwiseQuarterTurns,
                    globalOrigin = Offset(
                        x = piece.cell.column * RoadMapTileSize,
                        y = piece.cell.row * RoadMapTileSize
                    )
                )
            }
        }
    } finally {
        activeRoadDashCollector.set(previousDashCollector)
        activeRoadDashMode.set(previousDashMode)
    }
    dashCollector?.draw(this)
    roadMap.routes.forEach { route -> drawRouteMarkings(roadMap, route) }
    // The controlled taper has a white guide that meets its yellow contour.
    // Repaint that contour after every marking pass so antialiasing cannot
    // leave a white pixel on top of the road edge.
    roadMap.pieces.filter(::isThreePortLaneDropJunction).forEach { piece ->
        withPieceTransform(piece) {
            drawThreePortLaneDropEdges(
                roadMap = roadMap,
                piece = piece
            )
        }
    }
    // The short corner taper also has white solid guides. Repaint every
    // affected contour after those guides so a guide can never cover yellow
    // at a shared endpoint with a side road.
    roadMap.pieces.filter { piece -> hasShortCornerTaper(roadMap, piece) }.forEach { piece ->
        withPieceTransform(piece) { drawRoadEdges(roadMap, piece) }
    }
    val straightArrowPath = Path()
    roadMap.pieces.forEach { piece ->
        val pieceArrows = piece.definition.localArrows.filterNot { arrow ->
            isUpstreamTransitionArrow(roadMap, piece, arrow)
        }
        val approachArrows = if (
            piece.definition.kind == RoadPieceKind.ROUNDABOUT_3_WAY ||
            piece.definition.kind == RoadPieceKind.ROUNDABOUT_4_WAY
        ) {
            roundaboutApproachArrows(roadMap, piece)
        } else {
            emptyList()
        }
        if (batchStraightArrows) {
            (pieceArrows + approachArrows)
                .filter { it.kind == RoadArrowKind.STRAIGHT }
                .forEach { arrow -> straightArrowPath.addStraightDirectionalArrow(piece, arrow) }
            withPieceTransform(piece) {
                drawDirectionalArrows(
                    arrows = (pieceArrows + approachArrows)
                        .filter { it.kind == RoadArrowKind.CURVED }
                )
            }
        } else {
            withPieceTransform(piece) {
                drawDirectionalArrows(pieceArrows)
                drawDirectionalArrows(approachArrows)
            }
        }
    }
    if (batchStraightArrows && !straightArrowPath.isEmpty) {
        drawPath(path = straightArrowPath, color = RoadMarking)
    }
}

private fun DrawScope.withPieceTransform(piece: RoadPiece, block: DrawScope.() -> Unit) {
    withTransform({
        translate(
            left = piece.cell.column * RoadMapTileSize,
            top = piece.cell.row * RoadMapTileSize
        )
        rotate(
            degrees = piece.clockwiseQuarterTurns.mod(4) * 90f,
            pivot = Offset(RoadCenter, RoadCenter)
        )
    }, block)
}

private fun DrawScope.drawRoadSurface(roadMap: RoadMap, piece: RoadPiece) {
    when (piece.definition.kind) {
        RoadPieceKind.STRAIGHT,
        RoadPieceKind.PEDESTRIAN_CROSSING -> drawStraightSurface(roadMap, piece)

        RoadPieceKind.LANE_DROP_2_TO_1,
        RoadPieceKind.LANE_GAIN_1_TO_2,
        RoadPieceKind.LANE_DROP_3_TO_2,
        RoadPieceKind.LANE_GAIN_2_TO_3,
        RoadPieceKind.LANE_GAIN_3_TO_4 -> {
            if (isThreePortLaneDropJunction(piece)) {
                drawThreePortLaneDropSurface(roadMap, piece)
            } else {
                drawPath(
                    path = laneTransitionSurfacePath(
                        piece = piece,
                        extendNorth = roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH),
                        extendSouth = roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)
                    ),
                    color = RoadSurface
                )
            }
        }

        RoadPieceKind.TRAFFIC_ISLAND -> {
            drawStraightSurface(roadMap, piece)
            drawRoundRect(
                color = RoadGround,
                topLeft = Offset(RoadCenter - TrafficIslandWidth / 2f, TrafficIslandTop),
                size = Size(TrafficIslandWidth, TrafficIslandBottom - TrafficIslandTop),
                cornerRadius = ComposeCornerRadius(TrafficIslandRadius, TrafficIslandRadius)
            )
        }

        RoadPieceKind.DEAD_END -> {
            val roadStart = RoadCenter - pieceRoadHalfWidth(piece)
            drawRect(
                color = RoadSurface,
                topLeft = Offset(roadStart, 0f),
                size = Size(pieceRoadWidth(piece), DeadEndCapCenterY)
            )
            drawCircle(
                color = RoadSurface,
                radius = pieceRoadHalfWidth(piece),
                center = Offset(RoadCenter, DeadEndCapCenterY)
            )
            if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
                // Overlap the connected port so the terminal piece cannot
                // rasterize a horizontal seam against its straight neighbor.
                drawRect(
                    color = RoadSurface,
                    topLeft = Offset(roadStart, -RoadBoundaryJoinOverlap),
                    size = Size(pieceRoadWidth(piece), RoadBoundaryJoinOverlap * 2f)
                )
            }
        }

        RoadPieceKind.INTERSECTION_4_WAY -> {
            val verticalHalfWidth = intersectionVerticalHalfWidth(piece)
            val horizontalHalfWidth = intersectionHorizontalHalfWidth(piece)
            val northY = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
                    threePortLaneDropNeighborClip(RoadPort.NORTH)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) ->
                    -RoadBoundaryJoinOverlap
                else -> 0f
            }
            val southY = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.SOUTH) ->
                    threePortLaneDropNeighborClip(RoadPort.SOUTH)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH) ->
                    RoadMapTileSize + RoadBoundaryJoinOverlap
                else -> RoadMapTileSize
            }
            val westX = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST) ->
                    threePortLaneDropNeighborClip(RoadPort.WEST)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST) ->
                    -RoadBoundaryJoinOverlap
                else -> 0f
            }
            val eastX = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
                    threePortLaneDropNeighborClip(RoadPort.EAST)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST) ->
                    RoadMapTileSize + RoadBoundaryJoinOverlap
                else -> RoadMapTileSize
            }
            drawIntersectionFourWaySurface(
                roadMap = roadMap,
                piece = piece,
                northY = northY,
                southY = southY,
                westX = westX,
                eastX = eastX,
                verticalHalfWidth = verticalHalfWidth,
                horizontalHalfWidth = horizontalHalfWidth
            )
        }

        RoadPieceKind.INTERSECTION_T -> {
            val verticalHalfWidth = intersectionArmHalfWidth(piece, RoadPort.NORTH)
            val horizontalHalfWidth = intersectionHorizontalHalfWidth(piece)
            val northY = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
                    threePortLaneDropNeighborClip(RoadPort.NORTH)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) ->
                    -RoadBoundaryJoinOverlap
                else -> 0f
            }
            val westX = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST) ->
                    threePortLaneDropNeighborClip(RoadPort.WEST)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST) ->
                    -RoadBoundaryJoinOverlap
                else -> 0f
            }
            val eastX = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
                    threePortLaneDropNeighborClip(RoadPort.EAST)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST) ->
                    RoadMapTileSize + RoadBoundaryJoinOverlap
                else -> RoadMapTileSize
            }
            drawIntersectionTSurface(
                roadMap = roadMap,
                piece = piece,
                northY = northY,
                westX = westX,
                eastX = eastX,
                verticalHalfWidth = verticalHalfWidth,
                horizontalHalfWidth = horizontalHalfWidth
            )
        }

        RoadPieceKind.CORNER_90 -> drawPath(
            path = corner90SurfacePath(piece),
            color = RoadSurface
        )

        RoadPieceKind.CORNER_90_LEFT -> drawPath(
            path = corner90LeftSurfacePath(piece),
            color = RoadSurface
        )

        RoadPieceKind.ROUNDABOUT_4_WAY -> {
            val center = Offset(RoadCenter, RoadCenter)
            val northStart = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            val southEnd = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)) {
                RoadMapTileSize + RoadBoundaryJoinOverlap
            } else {
                RoadMapTileSize
            }
            val westStart = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            val eastEnd = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
                RoadMapTileSize + RoadBoundaryJoinOverlap
            } else {
                RoadMapTileSize
            }
            drawCircle(RoadSurface, radius = RoundaboutOuterRadius, center = center)
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.NORTH,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.NORTH),
                start = northStart,
                end = RoadCenter
            )
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.SOUTH,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.SOUTH),
                start = RoadCenter,
                end = southEnd
            )
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.WEST,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.WEST),
                start = westStart,
                end = RoadCenter
            )
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.EAST,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.EAST),
                start = RoadCenter,
                end = eastEnd
            )
            drawCircle(RoadGround, radius = RoundaboutIslandRadius, center = center)
        }

        RoadPieceKind.ROUNDABOUT_3_WAY -> {
            val center = Offset(RoadCenter, RoadCenter)
            val northStart = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            val westStart = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            val eastEnd = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
                RoadMapTileSize + RoadBoundaryJoinOverlap
            } else {
                RoadMapTileSize
            }
            drawCircle(RoadSurface, radius = RoundaboutOuterRadius, center = center)
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.NORTH,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.NORTH),
                start = northStart,
                end = RoadCenter
            )
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.WEST,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.WEST),
                start = westStart,
                end = RoadCenter
            )
            drawRoundaboutArmSurface(
                localArmPort = RoadPort.EAST,
                halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.EAST),
                start = RoadCenter,
                end = eastEnd
            )
            drawCircle(RoadGround, radius = RoundaboutIslandRadius, center = center)
        }

        RoadPieceKind.MERGE_3_WAY,
        RoadPieceKind.DIVERGE_3_WAY -> {
            drawPath(path = mergeRampSurfacePath(), color = RoadSurface)
            if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
                // Extend the asphalt a few normalized units into the
                // connected east port, eliminating a raster seam at the
                // shared tile boundary.
                val outerPort = mergeRampPointAtAngle(
                    MergeRampOuterRadius,
                    MergeRampStartAngleDegrees
                )
                val innerPort = mergeRampPointAtAngle(
                    MergeRampInnerRadius,
                    MergeRampStartAngleDegrees
                )
                drawRect(
                    color = RoadSurface,
                    topLeft = Offset(
                        RoadMapTileSize - RoadBoundaryJoinOverlap,
                        outerPort.y
                    ),
                    size = Size(
                        RoadBoundaryJoinOverlap * 2f,
                        innerPort.y - outerPort.y
                    )
                )
            }
            // Overdraw the main carriageway after the ramp so its interior
            // boundary cannot leave a raster seam in the shared asphalt.
            drawRect(
                color = RoadSurface,
                topLeft = Offset(RoadCenter - RoadHalfWidth, 0f),
                size = Size(RoadWidth, RoadMapTileSize)
            )
        }
    }
}

private fun intersectionArmHalfWidth(piece: RoadPiece, localPort: RoadPort): Float =
    piece.definition.trafficProfile.laneCountAt(localPort) * RoadLaneWidth / 2f

private fun intersectionVerticalHalfWidth(piece: RoadPiece): Float = listOf(
    RoadPort.NORTH,
    RoadPort.SOUTH
).filter { it in piece.definition.localPorts }
    .maxOf { intersectionArmHalfWidth(piece, it) }

private fun intersectionHorizontalHalfWidth(piece: RoadPiece): Float = listOf(
    RoadPort.EAST,
    RoadPort.WEST
).filter { it in piece.definition.localPorts }
    .maxOf { intersectionArmHalfWidth(piece, it) }

/**
 * Builds a mixed-width junction as the union of its arm surfaces and its
 * conflict area.  The width at each tile boundary comes from that arm's
 * profile, so an L1 branch meets an A2 avenue without a false lane jump.
 */
private fun DrawScope.drawIntersectionFourWaySurface(
    roadMap: RoadMap,
    piece: RoadPiece,
    northY: Float,
    southY: Float,
    westX: Float,
    eastX: Float,
    verticalHalfWidth: Float,
    horizontalHalfWidth: Float
) {
    val northHalf = intersectionArmHalfWidth(piece, RoadPort.NORTH)
    val southHalf = intersectionArmHalfWidth(piece, RoadPort.SOUTH)
    val westHalf = intersectionArmHalfWidth(piece, RoadPort.WEST)
    val eastHalf = intersectionArmHalfWidth(piece, RoadPort.EAST)

    drawRect(
        color = RoadSurface,
        topLeft = Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
        size = Size(verticalHalfWidth * 2f, horizontalHalfWidth * 2f)
    )
    val northTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.NORTH, northHalf, verticalHalfWidth
    )
    if (northTaper) {
        drawPath(
            path = Path().apply {
                moveTo(RoadCenter - northHalf, northY)
                lineTo(RoadCenter + northHalf, northY)
                lineTo(
                    RoadCenter + verticalHalfWidth,
                    RoadCenter - horizontalHalfWidth + RoadBoundaryJoinOverlap
                )
                lineTo(
                    RoadCenter - verticalHalfWidth,
                    RoadCenter - horizontalHalfWidth + RoadBoundaryJoinOverlap
                )
                close()
            },
            color = RoadSurface
        )
    } else {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(RoadCenter - northHalf, northY),
            size = Size(
                northHalf * 2f,
                RoadCenter - northY + RoadBoundaryJoinOverlap
            )
        )
    }

    val southTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.SOUTH, southHalf, verticalHalfWidth
    )
    if (southTaper) {
        drawPath(
            path = Path().apply {
                moveTo(
                    RoadCenter - verticalHalfWidth,
                    RoadCenter + horizontalHalfWidth - RoadBoundaryJoinOverlap
                )
                lineTo(
                    RoadCenter + verticalHalfWidth,
                    RoadCenter + horizontalHalfWidth - RoadBoundaryJoinOverlap
                )
                lineTo(RoadCenter + southHalf, southY)
                lineTo(RoadCenter - southHalf, southY)
                close()
            },
            color = RoadSurface
        )
    } else {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(
                RoadCenter - southHalf,
                RoadCenter - RoadBoundaryJoinOverlap
            ),
            size = Size(
                southHalf * 2f,
                southY - RoadCenter + RoadBoundaryJoinOverlap
            )
        )
    }

    val westTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.WEST, westHalf, horizontalHalfWidth
    )
    if (westTaper) {
        drawPath(
            path = Path().apply {
                moveTo(westX, RoadCenter - westHalf)
                lineTo(westX, RoadCenter + westHalf)
                lineTo(
                    RoadCenter - verticalHalfWidth + RoadBoundaryJoinOverlap,
                    RoadCenter + horizontalHalfWidth
                )
                lineTo(
                    RoadCenter - verticalHalfWidth + RoadBoundaryJoinOverlap,
                    RoadCenter - horizontalHalfWidth
                )
                close()
            },
            color = RoadSurface
        )
    } else {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(westX, RoadCenter - westHalf),
            size = Size(
                RoadCenter - westX + RoadBoundaryJoinOverlap,
                westHalf * 2f
            )
        )
    }

    val eastTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.EAST, eastHalf, horizontalHalfWidth
    )
    if (eastTaper) {
        drawPath(
            path = Path().apply {
                moveTo(
                    RoadCenter + verticalHalfWidth - RoadBoundaryJoinOverlap,
                    RoadCenter - horizontalHalfWidth
                )
                lineTo(
                    RoadCenter + verticalHalfWidth - RoadBoundaryJoinOverlap,
                    RoadCenter + horizontalHalfWidth
                )
                lineTo(eastX, RoadCenter + eastHalf)
                lineTo(eastX, RoadCenter - eastHalf)
                close()
            },
            color = RoadSurface
        )
    } else {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(
                RoadCenter - RoadBoundaryJoinOverlap,
                RoadCenter - eastHalf
            ),
            size = Size(
                eastX - RoadCenter + RoadBoundaryJoinOverlap,
                eastHalf * 2f
            )
        )
    }
}

private fun DrawScope.drawIntersectionTSurface(
    roadMap: RoadMap,
    piece: RoadPiece,
    northY: Float,
    westX: Float,
    eastX: Float,
    verticalHalfWidth: Float,
    horizontalHalfWidth: Float
) {
    val northHalf = intersectionArmHalfWidth(piece, RoadPort.NORTH)
    val westHalf = intersectionArmHalfWidth(piece, RoadPort.WEST)
    val eastHalf = intersectionArmHalfWidth(piece, RoadPort.EAST)
    val canonicalWestTaper = isCanonicalShortTaperPilot(piece, RoadPort.WEST) &&
        shouldTaperConnectedAvenueArm(
            roadMap = roadMap,
            piece = piece,
            localPort = RoadPort.WEST,
            armHalfWidth = westHalf,
            conflictHalfWidth = horizontalHalfWidth
        )

    if (canonicalWestTaper) {
        // This is the reviewed pilot only.  The upper road, the inverse
        // trapezoid and the eastern arm are one closed surface instead of
        // three adjacent fills.  That removes the sub-pixel ground seam at
        // their shared boundaries when Compose scales the complete map.
        drawPath(
            path = canonicalWestTaperContour(
                northStart = northY,
                westStart = westX,
                eastEnd = eastX,
                northHalf = northHalf,
                westHalf = westHalf,
                eastHalf = eastHalf,
                verticalHalfWidth = verticalHalfWidth,
                horizontalHalfWidth = horizontalHalfWidth
            ),
            color = RoadSurface
        )
        return
    }

    drawRect(
        color = RoadSurface,
        topLeft = Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
        size = Size(verticalHalfWidth * 2f, horizontalHalfWidth * 2f)
    )
    drawRect(
        color = RoadSurface,
        topLeft = Offset(RoadCenter - northHalf, northY),
        size = Size(
            northHalf * 2f,
            RoadCenter - northY + RoadBoundaryJoinOverlap
        )
    )
    val westTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.WEST, westHalf, horizontalHalfWidth
    )
    if (westTaper) {
        drawPath(
            path = Path().apply {
                moveTo(westX, RoadCenter - westHalf)
                lineTo(westX, RoadCenter + westHalf)
                lineTo(
                    RoadCenter - verticalHalfWidth + if (canonicalWestTaper) 0f else RoadBoundaryJoinOverlap,
                    RoadCenter + horizontalHalfWidth
                )
                lineTo(
                    RoadCenter - verticalHalfWidth + if (canonicalWestTaper) 0f else RoadBoundaryJoinOverlap,
                    RoadCenter - horizontalHalfWidth
                )
                close()
            },
            color = RoadSurface
        )
    } else {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(westX, RoadCenter - westHalf),
            size = Size(
                RoadCenter - westX + RoadBoundaryJoinOverlap,
                westHalf * 2f
            )
        )
    }
    val eastTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.EAST, eastHalf, horizontalHalfWidth
    )
    if (eastTaper) {
        drawPath(
            path = Path().apply {
                moveTo(
                    RoadCenter + verticalHalfWidth - RoadBoundaryJoinOverlap,
                    RoadCenter - horizontalHalfWidth
                )
                lineTo(
                    RoadCenter + verticalHalfWidth - RoadBoundaryJoinOverlap,
                    RoadCenter + horizontalHalfWidth
                )
                lineTo(eastX, RoadCenter + eastHalf)
                lineTo(eastX, RoadCenter - eastHalf)
                close()
            },
            color = RoadSurface
        )
    } else {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(
                RoadCenter - RoadBoundaryJoinOverlap,
                RoadCenter - eastHalf
            ),
            size = Size(
                eastX - RoadCenter + RoadBoundaryJoinOverlap,
                eastHalf * 2f
            )
        )
    }

}

/** Exterior contour for the single reviewed short-taper junction. */
private fun canonicalWestTaperContour(
    northStart: Float,
    westStart: Float,
    eastEnd: Float,
    northHalf: Float,
    westHalf: Float,
    eastHalf: Float,
    verticalHalfWidth: Float,
    horizontalHalfWidth: Float
): Path = Path().apply {
    moveTo(RoadCenter - northHalf, northStart)
    lineTo(RoadCenter + northHalf, northStart)
    lineTo(RoadCenter + northHalf, RoadCenter - horizontalHalfWidth)
    lineTo(eastEnd, RoadCenter - eastHalf)
    lineTo(eastEnd, RoadCenter + eastHalf)
    lineTo(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth)
    lineTo(westStart, RoadCenter + westHalf)
    lineTo(westStart, RoadCenter - westHalf)
    lineTo(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth)
    lineTo(RoadCenter - northHalf, RoadCenter - horizontalHalfWidth)
    close()
}

private fun DrawScope.drawRoadEdges(roadMap: RoadMap, piece: RoadPiece) {
    val kind = piece.definition.kind
    val roadStart = RoadCenter - RoadHalfWidth
    val roadEnd = RoadCenter + RoadHalfWidth
    when (kind) {
        RoadPieceKind.STRAIGHT,
        RoadPieceKind.PEDESTRIAN_CROSSING -> {
            val pieceRoadStart = straightSideEdgeX(piece, leftSide = true)
            val pieceRoadEnd = straightSideEdgeX(piece, leftSide = false)
            val localStart = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
                    threePortLaneDropNeighborClip(RoadPort.NORTH)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) ->
                    -RoadBoundaryJoinOverlap
                else -> 0f
            }
            val localEnd = when {
                roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.SOUTH) ->
                    threePortLaneDropNeighborClip(RoadPort.SOUTH)
                roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH) ->
                    RoadMapTileSize + RoadBoundaryJoinOverlap
                else -> RoadMapTileSize
            }
            drawLine(RoadYellow, Offset(pieceRoadStart, localStart), Offset(pieceRoadStart, localEnd), EdgeWidth)
            drawLine(RoadYellow, Offset(pieceRoadEnd, localStart), Offset(pieceRoadEnd, localEnd), EdgeWidth)
        }

        RoadPieceKind.DEAD_END -> {
            val pieceRoadStart = RoadCenter - pieceRoadHalfWidth(piece)
            val pieceRoadEnd = RoadCenter + pieceRoadHalfWidth(piece)
            val localStart = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            drawLine(
                RoadYellow,
                Offset(pieceRoadStart, localStart),
                Offset(pieceRoadStart, DeadEndCapCenterY),
                EdgeWidth
            )
            drawLine(
                RoadYellow,
                Offset(pieceRoadEnd, localStart),
                Offset(pieceRoadEnd, DeadEndCapCenterY),
                EdgeWidth
            )
            drawPath(
                path = deadEndCapPath(pieceRoadHalfWidth(piece)),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            )
        }

        RoadPieceKind.INTERSECTION_4_WAY -> {
            drawIntersectionFourWayEdges(roadMap, piece)
        }

        RoadPieceKind.INTERSECTION_T -> {
            drawIntersectionTEdges(roadMap, piece)
        }

        RoadPieceKind.CORNER_90 -> {
            // The road is a closed annular-sector surface. Its inner and outer
            // radii are explicit, so the bend cannot become wider than the
            // straight piece during rasterization.
            drawPath(
                path = corner90OuterBoundaryPath(piece),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            )
            drawPath(
                path = corner90InnerBoundaryPath(piece),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            )
            hideConnectedCornerCaps(roadMap, piece)
            restoreConnectedCornerBoundaries(roadMap, piece)
        }

        RoadPieceKind.ROUNDABOUT_4_WAY -> {
            // Each arc and its two access edges share one continuous path.
            // This removes antialiased seams where a curve meets a straight.
            drawPath(
                path = roundaboutOuterBoundaryPath(roadMap, piece),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            )
            drawCircle(
                color = RoadYellow,
                radius = RoundaboutIslandRadius,
                center = Offset(RoadCenter, RoadCenter),
                style = Stroke(width = EdgeWidth)
            )
            drawRoundaboutBoundaryJoinExtensions(
                roadMap = roadMap,
                piece = piece,
                extendNorth = roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH),
                extendEast = roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST),
                extendSouth = roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH),
                extendWest = roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST)
            )
        }

        RoadPieceKind.ROUNDABOUT_3_WAY -> {
            drawPath(
                path = roundabout3WayOuterBoundaryPath(roadMap, piece),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
            )
            drawCircle(
                color = RoadYellow,
                radius = RoundaboutIslandRadius,
                center = Offset(RoadCenter, RoadCenter),
                style = Stroke(width = EdgeWidth)
            )
            drawRoundaboutBoundaryJoinExtensions(
                roadMap = roadMap,
                piece = piece,
                extendNorth = roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH),
                extendEast = roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST),
                extendSouth = false,
                extendWest = roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST)
            )
        }

        RoadPieceKind.MERGE_3_WAY,
        RoadPieceKind.DIVERGE_3_WAY -> {
            // The outer edge is one continuous contour. The main-road right
            // edge opens into the ramp and resumes after the lateral
            // connection, while the left edge remains uninterrupted.
            drawLine(RoadYellow, Offset(roadStart, 0f), Offset(roadStart, RoadMapTileSize), EdgeWidth)
            drawPath(
                path = mergeUpperBoundaryPath(),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
            )
            drawPath(
                path = mergeLowerBoundaryPath(),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
            )
            if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
                drawLine(
                    RoadYellow,
                    mergeRampPointAtAngle(MergeRampOuterRadius, MergeRampStartAngleDegrees),
                    Offset(
                        RoadMapTileSize + RoadBoundaryJoinOverlap,
                        mergeRampPointAtAngle(MergeRampOuterRadius, MergeRampStartAngleDegrees).y
                    ),
                    EdgeWidth
                )
                drawLine(
                    RoadYellow,
                    mergeRampPointAtAngle(MergeRampInnerRadius, MergeRampStartAngleDegrees),
                    Offset(
                        RoadMapTileSize + RoadBoundaryJoinOverlap,
                        mergeRampPointAtAngle(MergeRampInnerRadius, MergeRampStartAngleDegrees).y
                    ),
                    EdgeWidth
                )
            }
        }

        RoadPieceKind.CORNER_90_LEFT -> {
            drawPath(
                path = corner90LeftOuterBoundaryPath(piece),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            )
            drawPath(
                path = corner90LeftInnerBoundaryPath(piece),
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            )
            hideConnectedCornerCaps(roadMap, piece)
            restoreConnectedCornerBoundaries(roadMap, piece)
        }

        RoadPieceKind.LANE_DROP_2_TO_1,
        RoadPieceKind.LANE_GAIN_1_TO_2,
        RoadPieceKind.LANE_DROP_3_TO_2,
        RoadPieceKind.LANE_GAIN_2_TO_3,
        RoadPieceKind.LANE_GAIN_3_TO_4 -> {
            if (isThreePortLaneDropJunction(piece)) {
                drawThreePortLaneDropEdges(
                    roadMap = roadMap,
                    piece = piece
                )
            } else {
                val extendNorth = roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)
                val extendSouth = roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)
                drawPath(
                    path = laneTransitionEdgePath(
                        piece = piece,
                        leftSide = true,
                        extendNorth = extendNorth,
                        extendSouth = extendSouth
                    ),
                    color = RoadYellow,
                    style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
                )
                drawPath(
                    path = laneTransitionEdgePath(
                        piece = piece,
                        leftSide = false,
                        extendNorth = extendNorth,
                        extendSouth = extendSouth
                    ),
                    color = RoadYellow,
                    style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
                )
            }
        }

        RoadPieceKind.TRAFFIC_ISLAND -> {
            val localStart = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            val localEnd = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)) {
                RoadMapTileSize + RoadBoundaryJoinOverlap
            } else {
                RoadMapTileSize
            }
            drawLine(RoadYellow, Offset(roadStart, localStart), Offset(roadStart, localEnd), EdgeWidth)
            drawLine(RoadYellow, Offset(roadEnd, localStart), Offset(roadEnd, localEnd), EdgeWidth)
            drawRoundRect(
                color = RoadYellow,
                topLeft = Offset(RoadCenter - TrafficIslandWidth / 2f, TrafficIslandTop),
                size = Size(TrafficIslandWidth, TrafficIslandBottom - TrafficIslandTop),
                cornerRadius = ComposeCornerRadius(TrafficIslandRadius, TrafficIslandRadius),
                style = Stroke(width = EdgeWidth)
            )
        }

    }
}

/** Yellow boundaries for a four-way junction with independently sized arms. */
private fun DrawScope.drawIntersectionFourWayEdges(roadMap: RoadMap, piece: RoadPiece) {
    val verticalHalfWidth = intersectionVerticalHalfWidth(piece)
    val horizontalHalfWidth = intersectionHorizontalHalfWidth(piece)
    val northHalf = intersectionArmHalfWidth(piece, RoadPort.NORTH)
    val southHalf = intersectionArmHalfWidth(piece, RoadPort.SOUTH)
    val westHalf = intersectionArmHalfWidth(piece, RoadPort.WEST)
    val eastHalf = intersectionArmHalfWidth(piece, RoadPort.EAST)
    val northStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
            threePortLaneDropNeighborClip(RoadPort.NORTH)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) ->
            -RoadBoundaryJoinOverlap
        else -> 0f
    }
    val southEnd = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.SOUTH) ->
            threePortLaneDropNeighborClip(RoadPort.SOUTH)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH) ->
            RoadMapTileSize + RoadBoundaryJoinOverlap
        else -> RoadMapTileSize
    }
    val westStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST) ->
            threePortLaneDropNeighborClip(RoadPort.WEST)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST) ->
            -RoadBoundaryJoinOverlap
        else -> 0f
    }
    val eastEnd = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
            threePortLaneDropNeighborClip(RoadPort.EAST)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST) ->
            RoadMapTileSize + RoadBoundaryJoinOverlap
        else -> RoadMapTileSize
    }
    val northTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.NORTH, northHalf, verticalHalfWidth
    )
    if (northTaper) {
        drawLine(RoadYellow, Offset(RoadCenter - northHalf, northStart),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        drawLine(RoadYellow, Offset(RoadCenter + northHalf, northStart),
            Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        reinforceYellowTaperVertex(Offset(RoadCenter - northHalf, northStart))
        reinforceYellowTaperVertex(Offset(RoadCenter + northHalf, northStart))
        reinforceYellowTaperVertex(
            Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth)
        )
        reinforceYellowTaperVertex(
            Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth)
        )
    } else {
        drawLine(RoadYellow, Offset(RoadCenter - northHalf, northStart),
            Offset(RoadCenter - northHalf, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(RoadCenter + northHalf, northStart),
            Offset(RoadCenter + northHalf, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }

    val southTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.SOUTH, southHalf, verticalHalfWidth
    )
    if (southTaper) {
        drawLine(RoadYellow, Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            Offset(RoadCenter - southHalf, southEnd),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            Offset(RoadCenter + southHalf, southEnd),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        reinforceYellowTaperVertex(Offset(RoadCenter - southHalf, southEnd))
        reinforceYellowTaperVertex(Offset(RoadCenter + southHalf, southEnd))
        reinforceYellowTaperVertex(
            Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth)
        )
        reinforceYellowTaperVertex(
            Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth)
        )
    } else {
        drawLine(RoadYellow, Offset(RoadCenter - southHalf, RoadCenter + horizontalHalfWidth),
            Offset(RoadCenter - southHalf, southEnd),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(RoadCenter + southHalf, RoadCenter + horizontalHalfWidth),
            Offset(RoadCenter + southHalf, southEnd),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }

    val westTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.WEST, westHalf, horizontalHalfWidth
    )
    if (westTaper) {
        drawLine(RoadYellow, Offset(westStart, RoadCenter - westHalf),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        drawLine(RoadYellow, Offset(westStart, RoadCenter + westHalf),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        reinforceYellowTaperVertex(Offset(westStart, RoadCenter - westHalf))
        reinforceYellowTaperVertex(Offset(westStart, RoadCenter + westHalf))
        reinforceYellowTaperVertex(
            Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth)
        )
        reinforceYellowTaperVertex(
            Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth)
        )
    } else {
        drawLine(RoadYellow, Offset(westStart, RoadCenter - westHalf),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter - westHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(westStart, RoadCenter + westHalf),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter + westHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }

    val eastTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.EAST, eastHalf, horizontalHalfWidth
    )
    if (eastTaper) {
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            Offset(eastEnd, RoadCenter - eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            Offset(eastEnd, RoadCenter + eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        reinforceYellowTaperVertex(Offset(eastEnd, RoadCenter - eastHalf))
        reinforceYellowTaperVertex(Offset(eastEnd, RoadCenter + eastHalf))
        reinforceYellowTaperVertex(
            Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth)
        )
        reinforceYellowTaperVertex(
            Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth)
        )
    } else {
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter - eastHalf),
            Offset(eastEnd, RoadCenter - eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter + eastHalf),
            Offset(eastEnd, RoadCenter + eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }

    // A mixed-width four-way junction is the union of its four arms and the
    // central conflict area.  When an arm is narrower than the opposite arm,
    // the outer contour has a short step at the conflict-area boundary; a
    // single straight stroke would either cross empty ground or leave a gap.
    if (northHalf < verticalHalfWidth && !northTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - northHalf, RoadCenter - horizontalHalfWidth),
            end = Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter + northHalf, RoadCenter - horizontalHalfWidth),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }
    if (southHalf < verticalHalfWidth && !southTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - southHalf, RoadCenter + horizontalHalfWidth),
            end = Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter + southHalf, RoadCenter + horizontalHalfWidth),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }
    if (westHalf < horizontalHalfWidth && !westTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - verticalHalfWidth, RoadCenter - westHalf),
            end = Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - verticalHalfWidth, RoadCenter + westHalf),
            end = Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }
    if (eastHalf < horizontalHalfWidth && !eastTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter + verticalHalfWidth, RoadCenter - eastHalf),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter + verticalHalfWidth, RoadCenter + eastHalf),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }

    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH)
    ) {
        reinforceYellowVerticalJoin(Offset(RoadCenter - northHalf, 0f))
        reinforceYellowVerticalJoin(Offset(RoadCenter + northHalf, 0f))
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.SOUTH)
    ) {
        reinforceYellowVerticalJoin(Offset(RoadCenter - southHalf, RoadMapTileSize))
        reinforceYellowVerticalJoin(Offset(RoadCenter + southHalf, RoadMapTileSize))
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST)
    ) {
        reinforceYellowHorizontalJoin(Offset(0f, RoadCenter - westHalf))
        reinforceYellowHorizontalJoin(Offset(0f, RoadCenter + westHalf))
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST)
    ) {
        reinforceYellowHorizontalJoin(Offset(RoadMapTileSize, RoadCenter - eastHalf))
        reinforceYellowHorizontalJoin(Offset(RoadMapTileSize, RoadCenter + eastHalf))
    }
}

/** Yellow boundaries for the standard local-N / local-E / local-W T shape. */
private fun DrawScope.drawIntersectionTEdges(roadMap: RoadMap, piece: RoadPiece) {
    val verticalHalfWidth = intersectionArmHalfWidth(piece, RoadPort.NORTH)
    val horizontalHalfWidth = intersectionHorizontalHalfWidth(piece)
    val northHalf = verticalHalfWidth
    val westHalf = intersectionArmHalfWidth(piece, RoadPort.WEST)
    val eastHalf = intersectionArmHalfWidth(piece, RoadPort.EAST)
    val northStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
            threePortLaneDropNeighborClip(RoadPort.NORTH)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) ->
            -RoadBoundaryJoinOverlap
        else -> 0f
    }
    val westStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST) ->
            threePortLaneDropNeighborClip(RoadPort.WEST)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST) ->
            -RoadBoundaryJoinOverlap
        else -> 0f
    }
    val eastEnd = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
            threePortLaneDropNeighborClip(RoadPort.EAST)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST) ->
            RoadMapTileSize + RoadBoundaryJoinOverlap
        else -> RoadMapTileSize
    }
    val westTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.WEST, westHalf, horizontalHalfWidth
    )
    val canonicalWestTaper = isCanonicalShortTaperPilot(piece, RoadPort.WEST) && westTaper
    if (!canonicalWestTaper) {
        drawLine(RoadYellow, Offset(RoadCenter - northHalf, northStart),
            Offset(RoadCenter - northHalf, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(RoadCenter + northHalf, northStart),
            Offset(RoadCenter + northHalf, RoadCenter - horizontalHalfWidth),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }
    if (westTaper) {
        if (canonicalWestTaper) {
            // Keep each connected road port open: closing the contour would
            // paint unwanted transverse yellow lines.  The diagonal and the
            // white guide must share the exact same endpoint; the neighbouring
            // straight tile already supplies the join overlap.
            val connectedWestEnd = westStart
            val connectedEastEnd = if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
                eastEnd + RoadBoundaryJoinOverlap
            } else {
                eastEnd
            }
            drawPath(
                path = Path().apply {
                    moveTo(RoadCenter - northHalf, northStart)
                    lineTo(RoadCenter - northHalf, RoadCenter - horizontalHalfWidth)
                    lineTo(connectedWestEnd, RoadCenter - westHalf)
                },
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
            )
            drawPath(
                path = Path().apply {
                    moveTo(RoadCenter + northHalf, northStart)
                    lineTo(RoadCenter + northHalf, RoadCenter - horizontalHalfWidth)
                    lineTo(connectedEastEnd, RoadCenter - eastHalf)
                },
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
            )
            drawPath(
                path = Path().apply {
                    moveTo(connectedWestEnd, RoadCenter + westHalf)
                    lineTo(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth)
                    lineTo(connectedEastEnd, RoadCenter + eastHalf)
                },
                color = RoadYellow,
                style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
            )
        } else {
            drawLine(RoadYellow, Offset(westStart, RoadCenter - westHalf),
                Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
                strokeWidth = EdgeWidth, cap = StrokeCap.Square)
            drawLine(RoadYellow, Offset(westStart, RoadCenter + westHalf),
                Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
                strokeWidth = EdgeWidth, cap = StrokeCap.Square)
            reinforceYellowTaperVertex(Offset(westStart, RoadCenter - westHalf))
            reinforceYellowTaperVertex(Offset(westStart, RoadCenter + westHalf))
            reinforceYellowTaperVertex(
                Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth)
            )
            reinforceYellowTaperVertex(
                Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth)
            )
        }
    } else {
        drawLine(RoadYellow, Offset(westStart, RoadCenter - westHalf),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter - westHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(westStart, RoadCenter + westHalf),
            Offset(RoadCenter - verticalHalfWidth, RoadCenter + westHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }

    val eastTaper = shouldTaperConnectedAvenueArm(
        roadMap, piece, RoadPort.EAST, eastHalf, horizontalHalfWidth
    )
    if (eastTaper) {
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            Offset(eastEnd, RoadCenter - eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            Offset(eastEnd, RoadCenter + eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Square)
        reinforceYellowTaperVertex(Offset(eastEnd, RoadCenter - eastHalf))
        reinforceYellowTaperVertex(Offset(eastEnd, RoadCenter + eastHalf))
        reinforceYellowTaperVertex(
            Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth)
        )
        reinforceYellowTaperVertex(
            Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth)
        )
    } else {
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter - eastHalf),
            Offset(eastEnd, RoadCenter - eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(RoadCenter + verticalHalfWidth, RoadCenter + eastHalf),
            Offset(eastEnd, RoadCenter + eastHalf),
            strokeWidth = EdgeWidth, cap = StrokeCap.Butt)
    }
    if (!canonicalWestTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }

    // The conflict area is as wide as the largest horizontal arm, but the
    // two arms can have different widths.  The old full-width bottom stroke
    // crossed empty ground whenever one arm was narrower than the other.
    // Complete the actual union boundary with the two visible step corners.
    if (westHalf < horizontalHalfWidth && !westTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            end = Offset(RoadCenter - verticalHalfWidth, RoadCenter - westHalf),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter - verticalHalfWidth, RoadCenter + westHalf),
            end = Offset(RoadCenter - verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }
    if (eastHalf < horizontalHalfWidth && !eastTaper) {
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter + verticalHalfWidth, RoadCenter - horizontalHalfWidth),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter - eastHalf),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = RoadYellow,
            start = Offset(RoadCenter + verticalHalfWidth, RoadCenter + eastHalf),
            end = Offset(RoadCenter + verticalHalfWidth, RoadCenter + horizontalHalfWidth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Butt
        )
    }

    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH)
    ) {
        reinforceYellowVerticalJoin(Offset(RoadCenter - northHalf, 0f))
        reinforceYellowVerticalJoin(Offset(RoadCenter + northHalf, 0f))
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST)
    ) {
        reinforceYellowHorizontalJoin(Offset(0f, RoadCenter - westHalf))
        reinforceYellowHorizontalJoin(Offset(0f, RoadCenter + westHalf))
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST) &&
        !roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST)
    ) {
        reinforceYellowHorizontalJoin(Offset(RoadMapTileSize, RoadCenter - eastHalf))
        reinforceYellowHorizontalJoin(Offset(RoadMapTileSize, RoadCenter + eastHalf))
    }
}

/**
 * Repaints only the connected endpoint with a square-ended stroke. Since the
 * short stroke lies on top of the existing border on both sides, it removes
 * the one-pixel antialias seam without changing the border's visible width.
 */
private fun DrawScope.reinforceYellowVerticalJoin(center: Offset) {
    drawLine(
        color = RoadYellow,
        start = Offset(center.x, center.y - RoadBoundaryJoinOverlap),
        end = Offset(center.x, center.y + RoadBoundaryJoinOverlap),
        strokeWidth = EdgeWidth,
        cap = StrokeCap.Square
    )
}

private fun DrawScope.reinforceYellowHorizontalJoin(center: Offset) {
    drawLine(
        color = RoadYellow,
        start = Offset(center.x - RoadBoundaryJoinOverlap, center.y),
        end = Offset(center.x + RoadBoundaryJoinOverlap, center.y),
        strokeWidth = EdgeWidth,
        cap = StrokeCap.Square
    )
}

/**
 * Each endpoint of a short diagonal is a real contour vertex, not two
 * independent capped strokes. A small filled vertex gives both strokes the
 * same raster footprint at the shared point, including when the point lies
 * exactly on a neighbouring tile boundary.
 */
private fun DrawScope.reinforceYellowTaperVertex(point: Offset) {
    drawCircle(
        color = RoadYellow,
        radius = EdgeWidth / 2f + 0.5f,
        center = point
    )
}

/**
 * Extends only the straight boundary portions of a roundabout into connected
 * neighbours. The arc itself remains unchanged; this closes the exact shared
 * endpoint after a corner has had its perpendicular cap removed.
 */
private fun DrawScope.drawRoundaboutBoundaryJoinExtensions(
    roadMap: RoadMap,
    piece: RoadPiece,
    extendNorth: Boolean,
    extendEast: Boolean,
    extendSouth: Boolean,
    extendWest: Boolean
) {
    val extensionDepth = RoadBoundaryJoinOverlap * 2f
    if (extendNorth) {
        val halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.NORTH)
        val roadStart = RoadCenter - halfWidth
        val roadEnd = RoadCenter + halfWidth
        drawLine(
            RoadYellow,
            Offset(roadStart, -extensionDepth),
            Offset(roadStart, 0f),
            EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(roadEnd, -extensionDepth),
            Offset(roadEnd, 0f),
            EdgeWidth,
            cap = StrokeCap.Square
        )
    }
    if (extendEast) {
        val halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.EAST)
        val roadStart = RoadCenter - halfWidth
        val roadEnd = RoadCenter + halfWidth
        drawLine(
            RoadYellow,
            Offset(RoadMapTileSize, roadStart),
            Offset(RoadMapTileSize + extensionDepth, roadStart),
            EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(RoadMapTileSize, roadEnd),
            Offset(RoadMapTileSize + extensionDepth, roadEnd),
            EdgeWidth,
            cap = StrokeCap.Square
        )
    }
    if (extendSouth) {
        val halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.SOUTH)
        val roadStart = RoadCenter - halfWidth
        val roadEnd = RoadCenter + halfWidth
        drawLine(
            RoadYellow,
            Offset(roadStart, RoadMapTileSize),
            Offset(roadStart, RoadMapTileSize + extensionDepth),
            EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(roadEnd, RoadMapTileSize),
            Offset(roadEnd, RoadMapTileSize + extensionDepth),
            EdgeWidth,
            cap = StrokeCap.Square
        )
    }
    if (extendWest) {
        val halfWidth = roundaboutArmHalfWidth(roadMap, piece, RoadPort.WEST)
        val roadStart = RoadCenter - halfWidth
        val roadEnd = RoadCenter + halfWidth
        drawLine(
            RoadYellow,
            Offset(-extensionDepth, roadStart),
            Offset(0f, roadStart),
            EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(-extensionDepth, roadEnd),
            Offset(0f, roadEnd),
            EdgeWidth,
            cap = StrokeCap.Square
        )
    }
}

private fun DrawScope.drawCenterMarkings(
    roadMap: RoadMap,
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    val kind = piece.definition.kind
    val roadStart = RoadCenter - RoadHalfWidth
    val roadEnd = RoadCenter + RoadHalfWidth
    when (kind) {
        RoadPieceKind.STRAIGHT -> {
            drawStraightLaneMarkings(piece, clockwiseQuarterTurns, globalOrigin)
        }

        RoadPieceKind.INTERSECTION_4_WAY -> {
            drawIntersectionFourWayMarkings(roadMap, piece, clockwiseQuarterTurns, globalOrigin)
        }

        RoadPieceKind.INTERSECTION_T -> {
            // Center markings stop inside the conflict area and resume only
            // on the three real approaches of the T.
            drawIntersectionTMarkings(roadMap, piece, clockwiseQuarterTurns, globalOrigin)
        }

        RoadPieceKind.CORNER_90,
        RoadPieceKind.CORNER_90_LEFT -> {
            val pathLength = cornerPathLength(curveRadius(piece))
            val pointAtDistance: (Float) -> Offset = if (kind == RoadPieceKind.CORNER_90) {
                { distance -> corner90PointAtDistance(distance, curveRadius(piece)) }
            } else {
                { distance -> corner90LeftPointAtDistance(distance, curveRadius(piece)) }
            }
            val profile = piece.definition.trafficProfile
            if (profile.isOneWayAt(RoadPort.NORTH)) {
                // One-way corners use white lane dividers. The catalog does
                // not yet expose a one-way corner variant, but keeping this
                // branch explicit prevents a centerline from being painted
                // on a future one-way definition.
                drawCornerLaneDivider(
                    pointAtDistance = pointAtDistance,
                    pattern = profile.laneDividerPattern,
                    pathLength = pathLength
                )
            } else {
                drawCornerCenterline(
                    pattern = profile.centerlinePattern,
                    pointAtDistance = pointAtDistance,
                    pathLength = pathLength
                )
                val lanesPerDirection = maxOf(
                    profile.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_NORTH),
                    profile.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH)
                )
                for (boundaryIndex in 1 until lanesPerDirection) {
                    val offset = boundaryIndex * RoadLaneWidth
                    listOf(-offset, offset).forEach { laneOffset ->
                        drawCornerLaneDivider(
                            pointAtDistance = { distance ->
                                offsetCornerPointAtDistance(
                                    pointAtDistance,
                                    distance,
                                    laneOffset,
                                    pathLength
                                )
                            },
                            pattern = profile.laneDividerPattern,
                            pathLength = pathLength
                        )
                    }
                }
            }
        }

        RoadPieceKind.ROUNDABOUT_4_WAY -> {
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.NORTH, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.SOUTH, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.WEST, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.EAST, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutLaneDashes(roadMap, piece)
        }

        RoadPieceKind.ROUNDABOUT_3_WAY -> {
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.NORTH, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.WEST, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutArmMarkings(roadMap, piece, RoadPort.EAST, clockwiseQuarterTurns, globalOrigin)
            drawRoundaboutLaneDashes(roadMap, piece)
        }

        RoadPieceKind.MERGE_3_WAY,
        RoadPieceKind.DIVERGE_3_WAY -> {
            // The two-way main road keeps its centerline. The one-way ramp
            // has no centerline of its own; its direction is communicated by
            // the curved arrow declared by the piece definition.
            drawCenterlineVertical(
                pattern = piece.definition.trafficProfile.centerlinePattern,
                globalOrigin = globalOrigin,
                clockwiseQuarterTurns = clockwiseQuarterTurns,
                localStart = 0f,
                localEnd = RoadMapTileSize
            )
        }

        RoadPieceKind.LANE_DROP_2_TO_1,
        RoadPieceKind.LANE_GAIN_1_TO_2,
        RoadPieceKind.LANE_DROP_3_TO_2,
        RoadPieceKind.LANE_GAIN_2_TO_3,
        RoadPieceKind.LANE_GAIN_3_TO_4 -> {
            if (isThreePortLaneDropJunction(piece)) {
                drawThreePortLaneDropMarkings(piece, clockwiseQuarterTurns, globalOrigin)
            } else {
                drawLaneTransitionMarkings(piece, clockwiseQuarterTurns, globalOrigin)
            }
        }

        RoadPieceKind.TRAFFIC_ISLAND -> {
            drawLocalVerticalSolidLine(
                lineX = RoadCenter - CenterDividerOffset,
                localStart = 0f,
                localEnd = TrafficIslandTop
            )
            drawLocalVerticalSolidLine(
                lineX = RoadCenter + CenterDividerOffset,
                localStart = 0f,
                localEnd = TrafficIslandTop
            )
            drawLocalVerticalSolidLine(
                lineX = RoadCenter - CenterDividerOffset,
                localStart = TrafficIslandBottom,
                localEnd = RoadMapTileSize
            )
            drawLocalVerticalSolidLine(
                lineX = RoadCenter + CenterDividerOffset,
                localStart = TrafficIslandBottom,
                localEnd = RoadMapTileSize
            )
        }

        RoadPieceKind.PEDESTRIAN_CROSSING -> {
            drawPedestrianCrossingLaneMarkings(piece, clockwiseQuarterTurns, globalOrigin)
        }

        RoadPieceKind.DEAD_END -> {
            val profile = piece.definition.trafficProfile
            if (profile.isOneWayAt(RoadPort.NORTH)) {
                if (profile.laneCountAt(RoadPort.NORTH) > 1) {
                    drawLaneDividerVertical(
                        pattern = profile.laneDividerPattern,
                        globalOrigin = globalOrigin,
                        clockwiseQuarterTurns = clockwiseQuarterTurns,
                        localStart = 0f,
                        localEnd = DeadEndCapCenterY,
                        lineX = RoadCenter
                    )
                }
            } else {
                drawCenterlineVertical(
                    pattern = profile.centerlinePattern,
                    globalOrigin = globalOrigin,
                    clockwiseQuarterTurns = clockwiseQuarterTurns,
                    localStart = 0f,
                    localEnd = DeadEndCapCenterY
                )
            }
        }
    }
}

private fun DrawScope.drawCenterlineVertical(
    pattern: RoadCenterlinePattern,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float
) {
    when (pattern) {
        RoadCenterlinePattern.NONE -> Unit
        RoadCenterlinePattern.YELLOW_DASHED -> drawLocalVerticalDashes(
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            lineX = RoadCenter,
            color = RoadYellow
        )
        RoadCenterlinePattern.YELLOW_SOLID -> drawLocalVerticalSolidLine(
            lineX = RoadCenter,
            localStart = localStart,
            localEnd = localEnd,
            color = RoadYellow,
            strokeWidth = CenterDividerWidth
        )
        RoadCenterlinePattern.YELLOW_SOLID_DASHED -> {
            drawLocalVerticalSolidLine(
                lineX = RoadCenter - CenterDividerOffset,
                localStart = localStart,
                localEnd = localEnd,
                color = RoadYellow,
                strokeWidth = CenterDividerWidth
            )
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                localStart,
                localEnd,
                lineX = RoadCenter + CenterDividerOffset,
                color = RoadYellow
            )
        }
        RoadCenterlinePattern.YELLOW_DOUBLE_SOLID -> {
            listOf(RoadCenter - CenterDividerOffset, RoadCenter + CenterDividerOffset).forEach { lineX ->
                drawLocalVerticalSolidLine(
                    lineX = lineX,
                    localStart = localStart,
                    localEnd = localEnd,
                    color = RoadYellow,
                    strokeWidth = CenterDividerWidth
                )
            }
        }
    }
}

private fun DrawScope.drawCenterlineHorizontal(
    pattern: RoadCenterlinePattern,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float
) {
    when (pattern) {
        RoadCenterlinePattern.NONE -> Unit
        RoadCenterlinePattern.YELLOW_DASHED -> drawLocalHorizontalDashes(
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            lineY = RoadCenter,
            color = RoadYellow
        )
        RoadCenterlinePattern.YELLOW_SOLID -> drawLocalHorizontalSolidLine(
            lineY = RoadCenter,
            localStart = localStart,
            localEnd = localEnd,
            color = RoadYellow,
            strokeWidth = CenterDividerWidth
        )
        RoadCenterlinePattern.YELLOW_SOLID_DASHED -> {
            drawLocalHorizontalSolidLine(
                lineY = RoadCenter - CenterDividerOffset,
                localStart = localStart,
                localEnd = localEnd,
                color = RoadYellow,
                strokeWidth = CenterDividerWidth
            )
            drawLocalHorizontalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                localStart,
                localEnd,
                lineY = RoadCenter + CenterDividerOffset,
                color = RoadYellow
            )
        }
        RoadCenterlinePattern.YELLOW_DOUBLE_SOLID -> {
            listOf(RoadCenter - CenterDividerOffset, RoadCenter + CenterDividerOffset).forEach { lineY ->
                drawLocalHorizontalSolidLine(
                    lineY = lineY,
                    localStart = localStart,
                    localEnd = localEnd,
                    color = RoadYellow,
                    strokeWidth = CenterDividerWidth
                )
            }
        }
    }
}

private fun DrawScope.drawLaneDividerVertical(
    pattern: RoadLaneDividerPattern,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float,
    lineX: Float
) {
    when (pattern) {
        RoadLaneDividerPattern.NONE -> Unit
        RoadLaneDividerPattern.WHITE_DASHED -> drawLocalVerticalDashes(
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            lineX = lineX
        )
        RoadLaneDividerPattern.WHITE_SOLID -> drawLocalVerticalSolidLine(
            lineX = lineX,
            localStart = localStart,
            localEnd = localEnd,
            color = RoadMarking,
            strokeWidth = MarkingWidth
        )
        RoadLaneDividerPattern.WHITE_DOUBLE_SOLID -> listOf(
            lineX - CenterDividerOffset,
            lineX + CenterDividerOffset
        ).forEach { dividerX ->
            drawLocalVerticalSolidLine(
                lineX = dividerX,
                localStart = localStart,
                localEnd = localEnd,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        }
    }

}

private fun DrawScope.drawLaneDividerHorizontal(
    pattern: RoadLaneDividerPattern,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float,
    lineY: Float
) {
    when (pattern) {
        RoadLaneDividerPattern.NONE -> Unit
        RoadLaneDividerPattern.WHITE_DASHED -> drawLocalHorizontalDashes(
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            lineY = lineY
        )
        RoadLaneDividerPattern.WHITE_SOLID -> drawLocalHorizontalSolidLine(
            lineY = lineY,
            localStart = localStart,
            localEnd = localEnd,
            color = RoadMarking,
            strokeWidth = MarkingWidth
        )
        RoadLaneDividerPattern.WHITE_DOUBLE_SOLID -> listOf(
            lineY - CenterDividerOffset,
            lineY + CenterDividerOffset
        ).forEach { dividerY ->
            drawLocalHorizontalSolidLine(
                lineY = dividerY,
                localStart = localStart,
                localEnd = localEnd,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        }
    }
}

private fun DrawScope.drawCornerCenterline(
    pattern: RoadCenterlinePattern,
    pointAtDistance: (Float) -> Offset,
    pathLength: Float
) {
    when (pattern) {
        RoadCenterlinePattern.NONE -> Unit
        RoadCenterlinePattern.YELLOW_DASHED -> drawJustifiedPathDashes(
            pathLength = pathLength,
            visibleStart = 0f,
            visibleEnd = pathLength,
            pointAtDistance = pointAtDistance,
            dashGap = StandardStreetDashGap,
            color = RoadYellow
        )
        RoadCenterlinePattern.YELLOW_SOLID -> drawCornerPathLine(pointAtDistance, RoadYellow, pathLength = pathLength)
        RoadCenterlinePattern.YELLOW_SOLID_DASHED -> {
            drawCornerPathLine(
                pointAtDistance = { distance ->
                    offsetCornerPointAtDistance(
                        pointAtDistance,
                        distance,
                        -CenterDividerOffset,
                        pathLength
                    )
                },
                color = RoadYellow,
                pathLength = pathLength
            )
            drawJustifiedPathDashes(
                pathLength = pathLength,
                visibleStart = 0f,
                visibleEnd = pathLength,
                pointAtDistance = { distance ->
                    offsetCornerPointAtDistance(pointAtDistance, distance, CenterDividerOffset)
                },
                dashGap = StandardStreetDashGap,
                color = RoadYellow
            )
        }
        RoadCenterlinePattern.YELLOW_DOUBLE_SOLID -> listOf(
            -CenterDividerOffset,
            CenterDividerOffset
        ).forEach { offset ->
            drawCornerPathLine(
                pointAtDistance = { distance ->
                    offsetCornerPointAtDistance(pointAtDistance, distance, offset, pathLength)
                },
                color = RoadYellow,
                pathLength = pathLength
            )
        }
    }
}

private fun DrawScope.drawCornerLaneDivider(
    pointAtDistance: (Float) -> Offset,
    pattern: RoadLaneDividerPattern,
    pathLength: Float
) {
    when (pattern) {
        RoadLaneDividerPattern.NONE -> Unit
        RoadLaneDividerPattern.WHITE_DASHED -> drawJustifiedPathDashes(
            pathLength = pathLength,
            visibleStart = 0f,
            visibleEnd = pathLength,
            pointAtDistance = pointAtDistance,
            dashGap = StandardStreetDashGap,
            color = RoadMarking
        )
        RoadLaneDividerPattern.WHITE_SOLID -> drawCornerPathLine(
            pointAtDistance = pointAtDistance,
            color = RoadMarking,
            strokeWidth = MarkingWidth,
            pathLength = pathLength
        )
        RoadLaneDividerPattern.WHITE_DOUBLE_SOLID -> listOf(
            -CenterDividerOffset,
            CenterDividerOffset
        ).forEach { offset ->
            drawCornerPathLine(
                pointAtDistance = { distance ->
                    offsetCornerPointAtDistance(pointAtDistance, distance, offset, pathLength)
                },
                color = RoadMarking,
                strokeWidth = MarkingWidth,
                pathLength = pathLength
            )
        }
    }
}

private fun DrawScope.drawIntersectionFourWayMarkings(
    roadMap: RoadMap,
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    val profile = piece.definition.trafficProfile
    val verticalHalfWidth = intersectionVerticalHalfWidth(piece)
    val horizontalHalfWidth = intersectionHorizontalHalfWidth(piece)
    val northStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
            threePortLaneDropNeighborClip(RoadPort.NORTH)
        else -> 0f
    }
    drawIntersectionVerticalArmMarkings(
        profile, RoadPort.NORTH, globalOrigin, clockwiseQuarterTurns,
        northStart, RoadCenter - horizontalHalfWidth
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.NORTH,
        localStart = northStart,
        localEnd = RoadCenter - horizontalHalfWidth
    )
    val southEnd = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.SOUTH) ->
            threePortLaneDropNeighborClip(RoadPort.SOUTH)
        else -> RoadMapTileSize
    }
    drawIntersectionVerticalArmMarkings(
        profile, RoadPort.SOUTH, globalOrigin, clockwiseQuarterTurns,
        RoadCenter + horizontalHalfWidth, southEnd
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.SOUTH,
        localStart = RoadCenter + horizontalHalfWidth,
        localEnd = southEnd
    )
    val westStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST) ->
            threePortLaneDropNeighborClip(RoadPort.WEST)
        else -> 0f
    }
    drawIntersectionHorizontalArmMarkings(
        profile, RoadPort.WEST, globalOrigin, clockwiseQuarterTurns,
        westStart, RoadCenter - verticalHalfWidth
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.WEST,
        localStart = westStart,
        localEnd = RoadCenter - verticalHalfWidth
    )
    val eastEnd = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
            threePortLaneDropNeighborClip(RoadPort.EAST)
        else -> RoadMapTileSize
    }
    drawIntersectionHorizontalArmMarkings(
        profile, RoadPort.EAST, globalOrigin, clockwiseQuarterTurns,
        RoadCenter + verticalHalfWidth, eastEnd
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.EAST,
        localStart = RoadCenter + verticalHalfWidth,
        localEnd = eastEnd
    )
}

private fun DrawScope.drawIntersectionTMarkings(
    roadMap: RoadMap,
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    val profile = piece.definition.trafficProfile
    val verticalHalfWidth = intersectionArmHalfWidth(piece, RoadPort.NORTH)
    val horizontalHalfWidth = intersectionHorizontalHalfWidth(piece)
    val northStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
            threePortLaneDropNeighborClip(RoadPort.NORTH)
        else -> 0f
    }
    drawIntersectionVerticalArmMarkings(
        profile, RoadPort.NORTH, globalOrigin, clockwiseQuarterTurns,
        northStart, RoadCenter - horizontalHalfWidth
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.NORTH,
        localStart = northStart,
        localEnd = RoadCenter - horizontalHalfWidth
    )
    val westStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.WEST) ->
            threePortLaneDropNeighborClip(RoadPort.WEST)
        else -> 0f
    }
    drawIntersectionHorizontalArmMarkings(
        profile, RoadPort.WEST, globalOrigin, clockwiseQuarterTurns,
        westStart, RoadCenter - verticalHalfWidth
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.WEST,
        localStart = westStart,
        localEnd = RoadCenter - verticalHalfWidth
    )
    drawIntersectionHorizontalArmMarkings(
        profile, RoadPort.EAST, globalOrigin, clockwiseQuarterTurns,
        RoadCenter + verticalHalfWidth,
        when {
            roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
                threePortLaneDropNeighborClip(RoadPort.EAST)
            else -> RoadMapTileSize
        }
    )
    drawShortCornerTaperLaneGuides(
        roadMap = roadMap,
        piece = piece,
        port = RoadPort.EAST,
        localStart = RoadCenter + verticalHalfWidth,
        localEnd = when {
            roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.EAST) ->
                threePortLaneDropNeighborClip(RoadPort.EAST)
            else -> RoadMapTileSize
        }
    )
}

/**
 * Solid lane-change guides for the short, square avenue-corner taper. The
 * guide uses the same connected endpoint as the yellow contour. This keeps
 * the two markings raster-aligned at every quarter-turn and at every tile
 * join; the edge pass is ordered after this pass, so yellow remains on top.
 */
private fun DrawScope.drawShortCornerTaperLaneGuides(
    roadMap: RoadMap,
    piece: RoadPiece,
    port: RoadPort,
    localStart: Float,
    localEnd: Float
) {
    val armHalfWidth = intersectionArmHalfWidth(piece, port)
    val conflictHalfWidth = if (
        port == RoadPort.NORTH || port == RoadPort.SOUTH
    ) {
        intersectionVerticalHalfWidth(piece)
    } else {
        intersectionHorizontalHalfWidth(piece)
    }
    if (!shouldTaperConnectedAvenueArm(
            roadMap = roadMap,
            piece = piece,
            localPort = port,
            armHalfWidth = armHalfWidth,
            conflictHalfWidth = conflictHalfWidth
        ) || piece.definition.trafficProfile.laneDividerPattern == RoadLaneDividerPattern.NONE
    ) {
        return
    }

    val guideStart: Float
    val guideEnd: Float
    when (port) {
        RoadPort.NORTH,
        RoadPort.WEST -> {
            guideStart = if (roadMap.hasCompatibleNeighbor(piece, port)) {
                localStart - RoadBoundaryJoinOverlap
            } else {
                localStart
            }
            guideEnd = localEnd
        }
        RoadPort.SOUTH,
        RoadPort.EAST -> {
            guideStart = localStart
            guideEnd = if (roadMap.hasCompatibleNeighbor(piece, port)) {
                localEnd + RoadBoundaryJoinOverlap
            } else {
                localEnd
            }
        }
    }
    if (guideEnd <= guideStart) return

    when (port) {
        RoadPort.NORTH,
        RoadPort.SOUTH -> listOf(-RoadLaneWidth, RoadLaneWidth).forEach { lineX ->
            drawLocalVerticalSolidLine(
                lineX = RoadCenter + lineX,
                localStart = guideStart,
                localEnd = guideEnd,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        }
        RoadPort.WEST,
        RoadPort.EAST -> listOf(-RoadLaneWidth, RoadLaneWidth).forEach { lineY ->
            drawLocalHorizontalSolidLine(
                lineY = RoadCenter + lineY,
                localStart = guideStart,
                localEnd = guideEnd,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        }
    }
}

private fun DrawScope.drawIntersectionVerticalArmMarkings(
    profile: RoadTrafficProfile,
    port: RoadPort,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float
) {
    if (profile.isOneWayAt(port)) {
        val laneCount = profile.laneCountAt(port)
        for (boundaryIndex in 1 until laneCount) {
            val lineX = RoadCenter - laneCount * RoadLaneWidth / 2f +
                boundaryIndex * RoadLaneWidth
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                localStart,
                localEnd,
                lineX
            )
        }
        return
    }

    drawCenterlineVertical(
        profile.centerlinePattern,
        globalOrigin,
        clockwiseQuarterTurns,
        localStart,
        localEnd
    )
    val lanesToSouth = profile.lanesForDirectionAt(port, RoadTravelDirection.TO_SOUTH)
    val lanesToNorth = profile.lanesForDirectionAt(port, RoadTravelDirection.TO_NORTH)
    for (boundaryIndex in 1 until lanesToSouth) {
        drawLaneDividerVertical(
            profile.laneDividerPattern,
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            RoadCenter - boundaryIndex * RoadLaneWidth
        )
    }
    for (boundaryIndex in 1 until lanesToNorth) {
        drawLaneDividerVertical(
            profile.laneDividerPattern,
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            RoadCenter + boundaryIndex * RoadLaneWidth
        )
    }
}

private fun DrawScope.drawIntersectionHorizontalArmMarkings(
    profile: RoadTrafficProfile,
    port: RoadPort,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float
) {
    val laneCount = profile.laneCountAt(port)
    if (!profile.isOneWayAt(port)) {
        drawCenterlineHorizontal(
            profile.centerlinePattern,
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd
        )
    }
    for (boundaryIndex in 1 until maxOf(1, laneCount / 2)) {
        drawLaneDividerHorizontal(
            profile.laneDividerPattern,
            globalOrigin,
            clockwiseQuarterTurns,
            localStart,
            localEnd,
            RoadCenter - boundaryIndex * RoadLaneWidth
        )
        if (!profile.isOneWayAt(port)) {
            drawLaneDividerHorizontal(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                localStart,
                localEnd,
                RoadCenter + boundaryIndex * RoadLaneWidth
            )
        }
    }
}

private fun DrawScope.drawPedestrianCrossingLaneMarkings(
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    val profile = piece.definition.trafficProfile
    val beforeEnd = CrosswalkStartY
    val afterStart = CrosswalkEndY

    if (profile.isOneWayAt(RoadPort.NORTH)) {
        val leftWidth = straightSideWidth(piece, leftSide = true)
        for (boundaryIndex in 1 until profile.laneCountAt(RoadPort.NORTH)) {
            val lineX = RoadCenter - leftWidth + boundaryIndex * RoadLaneWidth
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                beforeEnd,
                lineX
            )
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                afterStart,
                RoadMapTileSize,
                lineX
            )
        }
    } else {
        drawCenterlineVertical(
            profile.centerlinePattern,
            globalOrigin,
            clockwiseQuarterTurns,
            0f,
            beforeEnd
        )
        drawCenterlineVertical(
            profile.centerlinePattern,
            globalOrigin,
            clockwiseQuarterTurns,
            afterStart,
            RoadMapTileSize
        )

        val lanesToSouth = profile.lanesForDirectionAt(
            RoadPort.NORTH,
            RoadTravelDirection.TO_SOUTH
        )
        val lanesToNorth = profile.lanesForDirectionAt(
            RoadPort.NORTH,
            RoadTravelDirection.TO_NORTH
        )
        for (boundaryIndex in 1 until lanesToSouth) {
            val lineX = RoadCenter - boundaryIndex * RoadLaneWidth
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                beforeEnd,
                lineX
            )
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                afterStart,
                RoadMapTileSize,
                lineX
            )
        }
        for (boundaryIndex in 1 until lanesToNorth) {
            val lineX = RoadCenter + boundaryIndex * RoadLaneWidth
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                beforeEnd,
                lineX
            )
            drawLaneDividerVertical(
                profile.laneDividerPattern,
                globalOrigin,
                clockwiseQuarterTurns,
                afterStart,
                RoadMapTileSize,
                lineX
            )
        }
    }

    drawPedestrianCrossingMarkings(piece)
}

private fun DrawScope.drawPedestrianCrossingMarkings(piece: RoadPiece) {
    val stripeCount = if (pieceRoadWidth(piece) <= RoadWidth) {
        CrosswalkStripeCount
    } else {
        maxOf(
            CrosswalkStripeCount,
            kotlin.math.floor(
                (pieceRoadWidth(piece) + CrosswalkStripeGap) /
                    (CrosswalkStripeWidth + CrosswalkStripeGap)
            ).toInt()
        )
    }
    val totalStripeFieldWidth = stripeCount * CrosswalkStripeWidth +
        (stripeCount - 1) * CrosswalkStripeGap
    val firstStripeX = RoadCenter - totalStripeFieldWidth / 2f
    repeat(stripeCount) { index ->
        val stripeLeft = firstStripeX +
            index * (CrosswalkStripeWidth + CrosswalkStripeGap)
        drawRect(
            color = RoadMarking,
            topLeft = Offset(stripeLeft, CrosswalkStartY),
            size = Size(CrosswalkStripeWidth, CrosswalkStripeLength)
        )
    }
}

private fun DrawScope.drawStraightLaneMarkings(
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    val profile = piece.definition.trafficProfile
    val laneCount = profile.laneCountAt(RoadPort.NORTH)

    if (profile.isOneWayAt(RoadPort.NORTH)) {
        val leftWidth = straightSideWidth(piece, leftSide = true)
        for (boundaryIndex in 1 until laneCount) {
            val lineX = RoadCenter - leftWidth + boundaryIndex * RoadLaneWidth
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                RoadMapTileSize,
                lineX = lineX
            )
        }
        return
    }

    drawCenterlineVertical(
        profile.centerlinePattern,
        globalOrigin,
        clockwiseQuarterTurns,
        0f,
        RoadMapTileSize
    )

    val lanesToSouth = profile.lanesForDirectionAt(
        RoadPort.NORTH,
        RoadTravelDirection.TO_SOUTH
    )
    val lanesToNorth = profile.lanesForDirectionAt(
        RoadPort.NORTH,
        RoadTravelDirection.TO_NORTH
    )

    for (boundaryIndex in 1 until lanesToSouth) {
        val lineX = RoadCenter - boundaryIndex * RoadLaneWidth
        drawLaneDividerVertical(
            profile.laneDividerPattern,
            globalOrigin,
            clockwiseQuarterTurns,
            0f,
            RoadMapTileSize,
            lineX
        )
    }

    for (boundaryIndex in 1 until lanesToNorth) {
        val lineX = RoadCenter + boundaryIndex * RoadLaneWidth
        drawLaneDividerVertical(
            profile.laneDividerPattern,
            globalOrigin,
            clockwiseQuarterTurns,
            0f,
            RoadMapTileSize,
            lineX
        )
    }
}

private fun DrawScope.drawLaneTransitionMarkings(
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY,
    paintFinalChangingEdge: Boolean = true,
    centerlineStartY: Float = 0f
) {
    val profile = piece.definition.trafficProfile

    if (profile.isOneWayAt(RoadPort.NORTH) && profile.isOneWayAt(RoadPort.SOUTH)) {
        drawOneWayLaneTransitionMarkings(
            piece = piece,
            profile = profile,
            clockwiseQuarterTurns = clockwiseQuarterTurns,
            globalOrigin = globalOrigin,
            taperStartY = taperStartY,
            taperEndY = taperEndY
        )
        return
    }

    drawCenterlineVertical(
        pattern = profile.centerlinePattern,
        globalOrigin = globalOrigin,
        clockwiseQuarterTurns = clockwiseQuarterTurns,
        localStart = centerlineStartY,
        localEnd = RoadMapTileSize
    )

    drawLaneTransitionSideMarkings(
        profile = profile,
        direction = RoadTravelDirection.TO_SOUTH,
        clockwiseQuarterTurns = clockwiseQuarterTurns,
        globalOrigin = globalOrigin,
        taperStartY = taperStartY,
        taperEndY = taperEndY
    )
    drawLaneTransitionSideMarkings(
        profile = profile,
        direction = RoadTravelDirection.TO_NORTH,
        clockwiseQuarterTurns = clockwiseQuarterTurns,
        globalOrigin = globalOrigin,
        taperStartY = taperStartY,
        taperEndY = taperEndY
    )

    // A transition guide meets the outer edge at one end of the taper. Paint
    // that edge last so antialiasing can never leave white on top of yellow.
    val northSouthboundLanes = profile.lanesForDirectionAt(
        RoadPort.NORTH,
        RoadTravelDirection.TO_SOUTH
    )
    val southSouthboundLanes = profile.lanesForDirectionAt(
        RoadPort.SOUTH,
        RoadTravelDirection.TO_SOUTH
    )
    if (paintFinalChangingEdge && northSouthboundLanes != southSouthboundLanes) {
        drawPath(
            path = laneTransitionEdgePath(
                piece = piece,
                leftSide = true,
                extendNorth = false,
                extendSouth = false,
                taperStartY = taperStartY,
                taperEndY = taperEndY
            ),
            color = RoadYellow,
            style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
        )
    }
}

/** Markings for a corner taper plus its one lateral branch. */
private fun DrawScope.drawThreePortLaneDropMarkings(
    piece: RoadPiece,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    drawLaneTransitionMarkings(
        piece = piece,
        clockwiseQuarterTurns = clockwiseQuarterTurns,
        globalOrigin = globalOrigin,
        taperStartY = ThreePortLaneDropTaperStartY,
        taperEndY = ThreePortLaneDropTaperEndY,
        // Continue into the upstream tile by the same join overlap used by
        // pavement and borders. This makes the yellow divider one continuous
        // stroke at the upper edge instead of two strokes with a raster gap.
        centerlineStartY = ThreePortLaneDropTaperStartY - RoadBoundaryJoinOverlap,
        // The special junction repaints both clipped yellow contours after
        // all markings. A second local edge here would restart at Y=0 and
        // recreate the unwanted vertical spike above the taper.
        paintFinalChangingEdge = false
    )

    when (threePortLaneDropBranchPort(piece)) {
        RoadPort.EAST -> drawCenterlineHorizontal(
            pattern = piece.definition.trafficProfile.centerlinePattern,
            globalOrigin = globalOrigin,
            clockwiseQuarterTurns = clockwiseQuarterTurns,
            localStart = laneDropJunctionBoundaryX(
                piece = piece,
                y = RoadCenter,
                leftSide = false,
                taperStartY = ThreePortLaneDropTaperStartY,
                taperEndY = ThreePortLaneDropTaperEndY
            ),
            localEnd = RoadMapTileSize
        )

        RoadPort.WEST -> drawCenterlineHorizontal(
            pattern = piece.definition.trafficProfile.centerlinePattern,
            globalOrigin = globalOrigin,
            clockwiseQuarterTurns = clockwiseQuarterTurns,
            localStart = 0f,
            localEnd = laneDropJunctionBoundaryX(
                piece = piece,
                y = RoadCenter,
                leftSide = true,
                taperStartY = ThreePortLaneDropTaperStartY,
                taperEndY = ThreePortLaneDropTaperEndY
            )
        )

        else -> error("El taper de esquina requiere una rama este u oeste")
    }
}

private fun DrawScope.drawOneWayLaneTransitionMarkings(
    piece: RoadPiece,
    profile: RoadTrafficProfile,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY
) {
    val north = profile.laneAllocationAt(RoadPort.NORTH)
    val south = profile.laneAllocationAt(RoadPort.SOUTH)

    drawOneWayLaneSideTransitionMarkings(
        northLaneCount = north.leftLaneCount,
        southLaneCount = south.leftLaneCount,
        sideSign = -1f,
        clockwiseQuarterTurns = clockwiseQuarterTurns,
        globalOrigin = globalOrigin,
        taperStartY = taperStartY,
        taperEndY = taperEndY
    )
    drawOneWayLaneSideTransitionMarkings(
        northLaneCount = north.rightLaneCount,
        southLaneCount = south.rightLaneCount,
        sideSign = 1f,
        clockwiseQuarterTurns = clockwiseQuarterTurns,
        globalOrigin = globalOrigin,
        taperStartY = taperStartY,
        taperEndY = taperEndY
    )

    val northHasCenterDivider = north.leftLaneCount > 0 && north.rightLaneCount > 0
    val southHasCenterDivider = south.leftLaneCount > 0 && south.rightLaneCount > 0
    when {
        northHasCenterDivider && southHasCenterDivider -> {
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                RoadMapTileSize,
                lineX = RoadCenter
            )
        }

        northHasCenterDivider -> {
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                taperStartY,
                lineX = RoadCenter
            )
            drawLocalVerticalSolidLine(
                lineX = RoadCenter,
                localStart = taperStartY,
                localEnd = taperEndY,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        }

        southHasCenterDivider -> {
            drawLocalVerticalSolidLine(
                lineX = RoadCenter,
                localStart = taperStartY,
                localEnd = taperEndY,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                taperEndY,
                RoadMapTileSize,
                lineX = RoadCenter
            )
        }
    }

    if (north.leftLaneCount != south.leftLaneCount) {
        drawPath(
            path = laneTransitionEdgePath(
                piece = piece,
                leftSide = true,
                extendNorth = false,
                extendSouth = false,
                taperStartY = taperStartY,
                taperEndY = taperEndY
            ),
            color = RoadYellow,
            style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
        )
    }
    if (north.rightLaneCount != south.rightLaneCount) {
        drawPath(
            path = laneTransitionEdgePath(
                piece = piece,
                leftSide = false,
                extendNorth = false,
                extendSouth = false,
                taperStartY = taperStartY,
                taperEndY = taperEndY
            ),
            color = RoadYellow,
            style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
        )
    }
}

private fun DrawScope.drawOneWayLaneSideTransitionMarkings(
    northLaneCount: Int,
    southLaneCount: Int,
    sideSign: Float,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY
) {
    // Boundaries that exist on both ends remain dashed. Boundaries in the
    // changing lane group become solid through the taper and either disappear
    // into the new edge or resume as dashes after an added lane opens.
    for (boundaryIndex in 1 until minOf(northLaneCount, southLaneCount)) {
        drawLocalVerticalDashes(
            globalOrigin,
            clockwiseQuarterTurns,
            0f,
            RoadMapTileSize,
            lineX = RoadCenter + sideSign * boundaryIndex * RoadLaneWidth
        )
    }

    val transitionStart = minOf(northLaneCount, southLaneCount)
    val transitionEnd = maxOf(northLaneCount, southLaneCount)
    for (boundaryIndex in transitionStart until transitionEnd) {
        if (boundaryIndex == 0) continue
        val lineX = RoadCenter + sideSign * boundaryIndex * RoadLaneWidth
        if (northLaneCount > southLaneCount) {
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                taperStartY,
                lineX = lineX
            )
            drawLocalVerticalSolidLine(
                lineX = lineX,
                localStart = taperStartY,
                localEnd = taperEndY,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        } else {
            drawLocalVerticalSolidLine(
                lineX = lineX,
                localStart = taperStartY,
                localEnd = taperEndY,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                taperEndY,
                RoadMapTileSize,
                lineX = lineX
            )
        }
    }
}

private fun DrawScope.drawLaneTransitionSideMarkings(
    profile: RoadTrafficProfile,
    direction: RoadTravelDirection,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY
) {
    val northLanes = profile.lanesForDirectionAt(RoadPort.NORTH, direction)
    val southLanes = profile.lanesForDirectionAt(RoadPort.SOUTH, direction)
    val sideSign = if (direction == RoadTravelDirection.TO_SOUTH) -1f else 1f

    // Dividers that remain present at both ports keep the normal dashed
    // pattern. A changing lane uses a solid white guide through the taper.
    for (boundaryIndex in 1 until minOf(northLanes, southLanes)) {
        drawLocalVerticalDashes(
            globalOrigin,
            clockwiseQuarterTurns,
            0f,
            RoadMapTileSize,
            lineX = RoadCenter + sideSign * boundaryIndex * RoadLaneWidth
        )
    }

    val transitionStart = minOf(northLanes, southLanes)
    val transitionEnd = maxOf(northLanes, southLanes)
    for (boundaryIndex in transitionStart until transitionEnd) {
        if (boundaryIndex <= 0) continue
        val lineX = RoadCenter + sideSign * boundaryIndex * RoadLaneWidth
        if (northLanes > southLanes) {
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                0f,
                taperStartY,
                lineX = lineX
            )
            drawLocalVerticalSolidLine(
                lineX = lineX,
                localStart = taperStartY,
                localEnd = taperEndY,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
        } else {
            drawLocalVerticalSolidLine(
                lineX = lineX,
                localStart = taperStartY,
                localEnd = taperEndY,
                color = RoadMarking,
                strokeWidth = MarkingWidth
            )
            drawLocalVerticalDashes(
                globalOrigin,
                clockwiseQuarterTurns,
                taperEndY,
                RoadMapTileSize,
                lineX = lineX
            )
        }
    }
}

private fun DrawScope.drawLocalVerticalSolidLine(
    lineX: Float,
    localStart: Float,
    localEnd: Float,
    color: Color = RoadYellow,
    strokeWidth: Float = CenterDividerWidth
) {
    drawLine(
        color = color,
        start = Offset(lineX, localStart),
        end = Offset(lineX, localEnd),
        strokeWidth = strokeWidth
    )
}

private fun DrawScope.drawLocalHorizontalSolidLine(
    lineY: Float,
    localStart: Float,
    localEnd: Float,
    color: Color = RoadYellow,
    strokeWidth: Float = CenterDividerWidth
) {
    drawLine(
        color = color,
        start = Offset(localStart, lineY),
        end = Offset(localEnd, lineY),
        strokeWidth = strokeWidth
    )
}

private fun DrawScope.drawDirectionalArrows(arrows: List<RoadArrowPlacement>) {
    arrows.forEach { arrow ->
        when (arrow.kind) {
            RoadArrowKind.STRAIGHT -> withTransform({
                translate(left = arrow.x, top = arrow.y)
                rotate(degrees = arrow.rotationDegrees, pivot = Offset.Zero)
                scale(scaleX = arrow.scale, scaleY = arrow.scale, pivot = Offset.Zero)
            }) {
                drawStraightDirectionalArrow()
            }

            RoadArrowKind.CURVED -> drawCurvedDirectionalArrow(arrow)
        }
    }
}

private val StraightDirectionalArrowPoints = listOf(
    Offset(0f, -PavementArrowHeadBaseOffset - PavementArrowHeadLength),
    Offset(-PavementArrowHeadHalfWidth, -PavementArrowHeadBaseOffset),
    Offset(-PavementArrowShaftWidth / 2f, -PavementArrowHeadBaseOffset),
    Offset(-PavementArrowShaftWidth / 2f, PavementArrowBodyEndOffset),
    Offset(PavementArrowShaftWidth / 2f, PavementArrowBodyEndOffset),
    Offset(PavementArrowShaftWidth / 2f, -PavementArrowHeadBaseOffset),
    Offset(PavementArrowHeadHalfWidth, -PavementArrowHeadBaseOffset)
)

/** Adds one solid arrow contour in map coordinates for a single batched draw. */
private fun Path.addStraightDirectionalArrow(piece: RoadPiece, arrow: RoadArrowPlacement) {
    StraightDirectionalArrowPoints.forEachIndexed { index, point ->
        val scaledPoint = Offset(point.x * arrow.scale, point.y * arrow.scale)
        val arrowRotatedPoint = when (arrow.rotationDegrees.mod(360f)) {
            90f -> Offset(-scaledPoint.y, scaledPoint.x)
            180f -> Offset(-scaledPoint.x, -scaledPoint.y)
            270f -> Offset(scaledPoint.y, -scaledPoint.x)
            0f -> scaledPoint
            else -> {
                val angle = Math.toRadians(arrow.rotationDegrees.toDouble())
                val cosine = kotlin.math.cos(angle).toFloat()
                val sine = kotlin.math.sin(angle).toFloat()
                Offset(
                    x = scaledPoint.x * cosine - scaledPoint.y * sine,
                    y = scaledPoint.x * sine + scaledPoint.y * cosine
                )
            }
        }
        val arrowLocalPoint = Offset(
            x = arrow.x + arrowRotatedPoint.x,
            y = arrow.y + arrowRotatedPoint.y
        )
        val tilePoint = rotateLocalPoint(arrowLocalPoint, piece.clockwiseQuarterTurns)
        val worldPoint = Offset(
            x = piece.cell.column * RoadMapTileSize + tilePoint.x,
            y = piece.cell.row * RoadMapTileSize + tilePoint.y
        )
        if (index == 0) moveTo(worldPoint.x, worldPoint.y) else lineTo(worldPoint.x, worldPoint.y)
    }
    close()
}

/**
 * The proof transition is entered from a wide junction.  That upstream
 * junction must not advertise movements on lanes that are immediately
 * absorbed; the surviving lanes receive their arrows inside the transition
 * piece, after the taper.
 */
private fun isUpstreamTransitionArrow(
    roadMap: RoadMap,
    piece: RoadPiece,
    arrow: RoadArrowPlacement
): Boolean {
    if (piece.definition.kind != RoadPieceKind.INTERSECTION_T &&
        piece.definition.kind != RoadPieceKind.INTERSECTION_4_WAY
    ) {
        return false
    }
    if (arrow.kind != RoadArrowKind.STRAIGHT) return false

    val transition = roadMap.pieces.firstOrNull { candidate ->
        if (!isThreePortLaneDropJunction(candidate)) return@firstOrNull false
        val sourceWorldPort = RoadPort.NORTH.rotate(candidate.clockwiseQuarterTurns)
        val upstreamCell = candidate.cell.neighborForRenderer(sourceWorldPort)
        piece.cell == upstreamCell
    } ?: return false

    // Work in the upstream piece's world orientation. The approach arm is the
    // side that points from the upstream piece to the transition. Do not draw
    // any arrow on that arm: the movement is advertised by the continuation
    // arrow placed in the downstream lane after the taper.
    val sourceWorldPort = RoadPort.NORTH.rotate(transition.clockwiseQuarterTurns)
    val approachWorldPort = sourceWorldPort.opposite()
    val worldPosition = rotateLocalPoint(
        point = Offset(arrow.x, arrow.y),
        clockwiseQuarterTurns = piece.clockwiseQuarterTurns
    )
    val armTolerance = 1f
    val isTransitionApproach = when (approachWorldPort) {
        RoadPort.NORTH -> kotlin.math.abs(worldPosition.y - RoadArrowGeometry.ApproachY) < armTolerance
        RoadPort.SOUTH -> kotlin.math.abs(
            worldPosition.y - (RoadMapTileSize - RoadArrowGeometry.ApproachY)
        ) < armTolerance
        RoadPort.WEST -> kotlin.math.abs(worldPosition.x - RoadArrowGeometry.ApproachY) < armTolerance
        RoadPort.EAST -> kotlin.math.abs(
            worldPosition.x - (RoadMapTileSize - RoadArrowGeometry.ApproachY)
        ) < armTolerance
    }
    if (!isTransitionApproach) return false

    return true
}

private fun rotateLocalPoint(point: Offset, clockwiseQuarterTurns: Int): Offset =
    when (clockwiseQuarterTurns.mod(4)) {
        0 -> point
        1 -> Offset(RoadMapTileSize - point.y, point.x)
        2 -> Offset(RoadMapTileSize - point.x, RoadMapTileSize - point.y)
        else -> Offset(point.y, RoadMapTileSize - point.x)
    }

/**
 * Resolves each approach arrow from its incoming street. Keeping these as
 * vector placements lets the renderer batch straight arrows without changing
 * their lane geometry or their relationship to the roundabout.
 */
private fun roundaboutApproachArrows(
    roadMap: RoadMap,
    roundabout: RoadPiece
) : List<RoadArrowPlacement> = buildList {
    roundabout.definition.localPorts.forEach { localArmPort ->
        val neighbor = roundaboutNeighborForArm(roadMap, roundabout, localArmPort)
        val worldArm = localArmPort.rotate(roundabout.clockwiseQuarterTurns)
        val neighborPort = worldArm.opposite()
        val neighborLocalPort = neighbor?.let {
            neighborPort.toLocalPort(it.clockwiseQuarterTurns)
        }
        val approachIsOneWay = neighbor?.let { candidate ->
            candidate.definition.trafficProfile.isOneWayAt(
                neighborPort.toLocalPort(candidate.clockwiseQuarterTurns)
            )
        } ?: false

        // A one-way approach must declare its movement explicitly because a
        // profile alone does not say whether it enters or exits the ring.
        if (approachIsOneWay) return@forEach

        val profile = neighbor?.definition?.trafficProfile ?: RoadTrafficProfile(
            laneCount = roundabout.definition.trafficProfile.laneCountAt(localArmPort),
            oneWay = false
        )
        val connectedPort = neighborLocalPort ?: RoadPort.NORTH
        val incomingLaneCount = maxOf(
            1,
            profile.lanesForDirectionAt(
                connectedPort,
                if (connectedPort == RoadPort.NORTH) {
                    RoadTravelDirection.TO_NORTH
                } else {
                    RoadTravelDirection.TO_SOUTH
                }
            )
        )
        addAll(
            roundaboutApproachArrows(
                localArmPort = localArmPort,
                armLength = roundaboutArmLength(
                    roundaboutArmHalfWidth(roadMap, roundabout, localArmPort)
                ),
                laneCount = incomingLaneCount
            )
        )
    }
}

private fun roundaboutApproachArrows(
    localArmPort: RoadPort,
    armLength: Float,
    laneCount: Int
): List<RoadArrowPlacement> {
    val arrowDistance = armLength -
        (PavementArrowHeadBaseOffset + PavementArrowHeadLength) * RoundaboutApproachArrowScale
    val laneCenters = laneCentersForApproach(laneCount)
    return when (localArmPort) {
        RoadPort.NORTH -> laneCenters.map { laneCenter ->
            RoadArrowPlacement(
                x = RoadCenter - laneCenter,
                y = arrowDistance,
                rotationDegrees = 180f,
                scale = RoundaboutApproachArrowScale
            )
        }
        RoadPort.EAST -> laneCenters.map { laneCenter ->
            RoadArrowPlacement(
                x = RoadMapTileSize - arrowDistance,
                y = RoadCenter - laneCenter,
                rotationDegrees = 270f,
                scale = RoundaboutApproachArrowScale
            )
        }
        RoadPort.SOUTH -> laneCenters.map { laneCenter ->
            RoadArrowPlacement(
                x = RoadCenter + laneCenter,
                y = RoadMapTileSize - arrowDistance,
                rotationDegrees = 0f,
                scale = RoundaboutApproachArrowScale
            )
        }
        RoadPort.WEST -> laneCenters.map { laneCenter ->
            RoadArrowPlacement(
                x = arrowDistance,
                y = RoadCenter + laneCenter,
                rotationDegrees = 90f,
                scale = RoundaboutApproachArrowScale
            )
        }
    }
}

private fun laneCentersForApproach(laneCount: Int): List<Float> =
    (0 until laneCount).map { index ->
        (index + 0.5f) * RoadLaneWidth
    }

/**
 * Draws the roundabout lane divider as explicit equal-length arc segments.
 * A canvas dash effect can restart or phase a closed circle unpredictably;
 * sampling by circumference keeps the dashes and gaps uniform on every arm
 * count and device scale.
 */
private fun DrawScope.drawRoundaboutLaneDashes(
    roadMap: RoadMap,
    roundabout: RoadPiece
) {
    val radius = (RoundaboutOuterRadius + RoundaboutIslandRadius) / 2f
    val circumference = (2f * kotlin.math.PI.toFloat() * radius)
    val desiredPeriod = RoundaboutLaneDashLength + RoundaboutLaneDashGap
    val dashCount = maxOf(1, kotlin.math.round(circumference / desiredPeriod).toInt())
    val dashPeriod = circumference / dashCount
    repeat(dashCount) { index ->
        val traveled = index * dashPeriod
        val dashLength = minOf(RoundaboutLaneDashLength, dashPeriod)
        val startAngle = -90f + Math.toDegrees((traveled / radius).toDouble()).toFloat()
        val sweepAngle = Math.toDegrees((dashLength / radius).toDouble()).toFloat()
        val path = Path().apply {
            arcTo(
                rect = Rect(
                    left = RoadCenter - radius,
                    top = RoadCenter - radius,
                    right = RoadCenter + radius,
                    bottom = RoadCenter + radius
                ),
                startAngleDegrees = startAngle,
                sweepAngleDegrees = sweepAngle,
                forceMoveTo = true
            )
        }
        drawPath(
            path = path,
            color = RoadMarking,
            style = Stroke(width = MarkingWidth, cap = StrokeCap.Butt)
        )
    }
}

/** Normalized through-lane pavement arrow, pointing north. */
private fun DrawScope.drawStraightDirectionalArrow() {
    // The shaft and head are one contour, not two touching fills. This keeps
    // the arrow solid after Compose applies any device-scale transform.
    drawPath(path = directionalArrowPath(), color = RoadMarking)
}

private fun directionalArrowPath(): Path = Path().apply {
    moveTo(0f, -PavementArrowHeadBaseOffset - PavementArrowHeadLength)
    lineTo(-PavementArrowHeadHalfWidth, -PavementArrowHeadBaseOffset)
    lineTo(-PavementArrowShaftWidth / 2f, -PavementArrowHeadBaseOffset)
    lineTo(-PavementArrowShaftWidth / 2f, PavementArrowBodyEndOffset)
    lineTo(PavementArrowShaftWidth / 2f, PavementArrowBodyEndOffset)
    lineTo(PavementArrowShaftWidth / 2f, -PavementArrowHeadBaseOffset)
    lineTo(PavementArrowHeadHalfWidth, -PavementArrowHeadBaseOffset)
    close()
}

/** Filled curved-stem pavement arrow sampled from its owning road circle. */
private fun DrawScope.drawCurvedDirectionalArrow(arrow: RoadArrowPlacement) {
    val directionIsDecreasing = arrow.curveEndAngleDegrees < arrow.curveStartAngleDegrees
    val centerlinePoints = mutableListOf<Offset>()
    var angle = arrow.curveStartAngleDegrees
    centerlinePoints += curvedArrowPoint(arrow, angle)
    val step = if (directionIsDecreasing) -3f else 3f
    while ((directionIsDecreasing && angle + step > arrow.curveEndAngleDegrees) ||
        (!directionIsDecreasing && angle + step < arrow.curveEndAngleDegrees)
    ) {
        angle += step
        centerlinePoints += curvedArrowPoint(arrow, angle)
    }
    val endPoint = curvedArrowPoint(arrow, arrow.curveEndAngleDegrees)
    centerlinePoints += endPoint

    val shaftHalfWidth = PavementArrowShaftWidth * arrow.scale / 2f
    val leftEdge = centerlinePoints.map { point ->
        val tangent = curvedArrowTangent(angleAt(point, arrow), directionIsDecreasing)
        point + Offset(-tangent.y, tangent.x) * shaftHalfWidth
    }
    val rightEdge = centerlinePoints.map { point ->
        val tangent = curvedArrowTangent(angleAt(point, arrow), directionIsDecreasing)
        point - Offset(-tangent.y, tangent.x) * shaftHalfWidth
    }
    val tangent = curvedArrowTangent(arrow.curveEndAngleDegrees, directionIsDecreasing)
    // Continue the same contour from the shaft's negative side, around the
    // shaft, and back through the positive side into the arrowhead. Since the
    // head and body share this one Path, there is no raster boundary between
    // them at any device scale.
    val headLength = PavementArrowHeadLength * arrow.scale
    val headWidth = PavementArrowHeadHalfWidth * arrow.scale
    val perpendicular = Offset(-tangent.y, tangent.x)
    val tip = endPoint + tangent * headLength
    val arrowPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(
            endPoint.x - perpendicular.x * headWidth,
            endPoint.y - perpendicular.y * headWidth
        )
        lineTo(
            endPoint.x - perpendicular.x * shaftHalfWidth,
            endPoint.y - perpendicular.y * shaftHalfWidth
        )
        rightEdge.asReversed().forEach { lineTo(it.x, it.y) }
        leftEdge.forEach { lineTo(it.x, it.y) }
        lineTo(
            endPoint.x + perpendicular.x * shaftHalfWidth,
            endPoint.y + perpendicular.y * shaftHalfWidth
        )
        lineTo(
            endPoint.x + perpendicular.x * headWidth,
            endPoint.y + perpendicular.y * headWidth
        )
        close()
    }
    drawPath(
        path = arrowPath,
        color = RoadMarking
    )
}

private fun angleAt(point: Offset, arrow: RoadArrowPlacement): Float {
    val geometry = requireNotNull(arrow.curveGeometry)
    val angle = Math.toDegrees(
        kotlin.math.atan2(
            (point.y - geometry.originY).toDouble(),
            (point.x - geometry.originX).toDouble()
        )
    ).toFloat()
    return angle
}

private fun curvedArrowTangent(angleDegrees: Float, directionIsDecreasing: Boolean): Offset {
    val radians = Math.toRadians(angleDegrees.toDouble())
    return if (directionIsDecreasing) {
        Offset(kotlin.math.sin(radians).toFloat(), -kotlin.math.cos(radians).toFloat())
    } else {
        Offset(-kotlin.math.sin(radians).toFloat(), kotlin.math.cos(radians).toFloat())
    }
}

private fun curvedArrowPoint(arrow: RoadArrowPlacement, angleDegrees: Float): Offset {
    val geometry = requireNotNull(arrow.curveGeometry) {
        "A curved road arrow must reference its road curve geometry."
    }
    val angle = Math.toRadians(angleDegrees.toDouble())
    return Offset(
        x = geometry.originX + kotlin.math.cos(angle).toFloat() * geometry.radius,
        y = geometry.originY + kotlin.math.sin(angle).toFloat() * geometry.radius
    )
}

/**
 * Returns true only when a local port continues into another piece. Edge and
 * surface overlap is topology-aware, so a join is covered for every geometry
 * that actually connects while an unconnected map boundary remains untouched.
 */
private fun RoadMap.hasCompatibleNeighbor(piece: RoadPiece, localPort: RoadPort): Boolean {
    val globalPort = localPort.rotate(piece.clockwiseQuarterTurns)
    val neighborCell = when (globalPort) {
        RoadPort.NORTH -> MapCell(piece.cell.column, piece.cell.row - 1)
        RoadPort.EAST -> MapCell(piece.cell.column + 1, piece.cell.row)
        RoadPort.SOUTH -> MapCell(piece.cell.column, piece.cell.row + 1)
        RoadPort.WEST -> MapCell(piece.cell.column - 1, piece.cell.row)
    }
    val neighbor = pieceAt(neighborCell) ?: return false
    return globalPort in piece.ports && globalPort.opposite() in neighbor.ports
}

/**
 * A taper that starts inside the previous tile is an exception to the normal
 * join rule. The exception applies only to the transition's source port. A
 * continuation or lateral branch must keep its ordinary full-tile join; using
 * the exception on those ports cuts the following street short.
 */
private fun RoadMap.hasThreePortLaneDropNeighbor(
    piece: RoadPiece,
    localPort: RoadPort
): Boolean {
    val globalPort = localPort.rotate(piece.clockwiseQuarterTurns)
    if (globalPort !in piece.ports) return false
    val neighbor = pieceAt(piece.cell.neighborForRenderer(globalPort)) ?: return false
    if (globalPort.opposite() !in neighbor.ports ||
        !isThreePortLaneDropJunction(neighbor)
    ) {
        return false
    }
    val neighborSourceWorldPort = RoadPort.NORTH.rotate(neighbor.clockwiseQuarterTurns)
    return neighborSourceWorldPort == globalPort.opposite()
}

/**
 * A stroked corner has a small perpendicular cap at each endpoint. When that
 * endpoint continues into another piece, the cap would look like a seam over
 * the connected road. Paint only that endpoint's interior back with asphalt;
 * the centerline pass runs afterwards and remains uninterrupted.
 */
private fun DrawScope.hideConnectedCornerCaps(roadMap: RoadMap, piece: RoadPiece) {
    // Keep the cover exactly as deep as the neighbour's join overlap. A
    // deeper cover would erase part of the neighbour's yellow edge and leave
    // a gray notch at the shared boundary after rasterization.
    val coverDepth = RoadBoundaryJoinOverlap
    val halfWidth = curveRoadHalfWidth(piece)
    val width = halfWidth * 2f
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(RoadCenter - halfWidth, 0f),
            size = Size(width, coverDepth)
        )
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(RoadMapTileSize - coverDepth, RoadCenter - halfWidth),
            size = Size(coverDepth, width)
        )
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)) {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(RoadCenter - halfWidth, RoadMapTileSize - coverDepth),
            size = Size(width, coverDepth)
        )
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST)) {
        drawRect(
            color = RoadSurface,
            topLeft = Offset(0f, RoadCenter - halfWidth),
            size = Size(coverDepth, width)
        )
    }
}

/**
 * The cap cover above intentionally paints asphalt over a connected corner's
 * endpoint. Repaint only the two longitudinal boundary lines in that cover,
 * so the neighbour's edge and this corner's edge form one continuous border.
 */
private fun DrawScope.restoreConnectedCornerBoundaries(roadMap: RoadMap, piece: RoadPiece) {
    val halfWidth = curveRoadHalfWidth(piece)
    val roadStart = RoadCenter - halfWidth
    val roadEnd = RoadCenter + halfWidth
    val coverDepth = RoadBoundaryJoinOverlap

    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)) {
        drawLine(
            RoadYellow,
            Offset(roadStart, 0f),
            Offset(roadStart, coverDepth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(roadEnd, 0f),
            Offset(roadEnd, coverDepth),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.EAST)) {
        drawLine(
            RoadYellow,
            Offset(RoadMapTileSize - coverDepth, roadStart),
            Offset(RoadMapTileSize, roadStart),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(RoadMapTileSize - coverDepth, roadEnd),
            Offset(RoadMapTileSize, roadEnd),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)) {
        drawLine(
            RoadYellow,
            Offset(roadStart, RoadMapTileSize - coverDepth),
            Offset(roadStart, RoadMapTileSize),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(roadEnd, RoadMapTileSize - coverDepth),
            Offset(roadEnd, RoadMapTileSize),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
    }
    if (roadMap.hasCompatibleNeighbor(piece, RoadPort.WEST)) {
        drawLine(
            RoadYellow,
            Offset(0f, roadStart),
            Offset(coverDepth, roadStart),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
        drawLine(
            RoadYellow,
            Offset(0f, roadEnd),
            Offset(coverDepth, roadEnd),
            strokeWidth = EdgeWidth,
            cap = StrokeCap.Square
        )
    }
}

private fun pieceRoadWidth(piece: RoadPiece): Float =
    piece.definition.trafficProfile.laneCount * RoadLaneWidth

private fun pieceRoadHalfWidth(piece: RoadPiece): Float = pieceRoadWidth(piece) / 2f

private fun DrawScope.drawStraightSurface(roadMap: RoadMap, piece: RoadPiece) {
    val leftWidth = straightSideWidth(piece, leftSide = true)
    val rightWidth = straightSideWidth(piece, leftSide = false)
    val localStart = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.NORTH) ->
            threePortLaneDropNeighborClip(RoadPort.NORTH)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH) ->
            -RoadBoundaryJoinOverlap
        else -> 0f
    }
    val localEnd = when {
        roadMap.hasThreePortLaneDropNeighbor(piece, RoadPort.SOUTH) ->
            threePortLaneDropNeighborClip(RoadPort.SOUTH)
        roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH) ->
            RoadMapTileSize + RoadBoundaryJoinOverlap
        else -> RoadMapTileSize
    }
    drawRect(
        color = RoadSurface,
        topLeft = Offset(RoadCenter - leftWidth, localStart),
        size = Size(leftWidth + rightWidth, localEnd - localStart)
    )
}

private fun straightSideWidth(piece: RoadPiece, leftSide: Boolean): Float {
    val profile = piece.definition.trafficProfile
    if (profile.isOneWayAt(RoadPort.NORTH)) {
        val allocation = profile.laneAllocationByPort[RoadPort.NORTH]
        if (allocation != null) {
            return (if (leftSide) allocation.leftLaneCount else allocation.rightLaneCount) * RoadLaneWidth
        }
        return pieceRoadHalfWidth(piece)
    }
    val direction = if (leftSide) {
        RoadTravelDirection.TO_SOUTH
    } else {
        RoadTravelDirection.TO_NORTH
    }
    return profile.lanesForDirectionAt(RoadPort.NORTH, direction) * RoadLaneWidth
}

private fun straightSideEdgeX(piece: RoadPiece, leftSide: Boolean): Float {
    val width = straightSideWidth(piece, leftSide)
    return if (leftSide) RoadCenter - width else RoadCenter + width
}

private fun laneTransitionSideWidth(
    piece: RoadPiece,
    port: RoadPort,
    leftSide: Boolean
): Float {
    val profile = piece.definition.trafficProfile
    if (profile.isOneWayAt(port)) {
        val allocation = profile.laneAllocationByPort[port]
        if (allocation != null) {
            return (if (leftSide) allocation.leftLaneCount else allocation.rightLaneCount) * RoadLaneWidth
        }
        return profile.laneCountAt(port) * RoadLaneWidth / 2f
    }
    val direction = if (leftSide) RoadTravelDirection.TO_SOUTH else RoadTravelDirection.TO_NORTH
    return profile.lanesForDirectionAt(port, direction) * RoadLaneWidth
}

private fun laneTransitionSurfacePath(
    piece: RoadPiece,
    extendNorth: Boolean,
    extendSouth: Boolean,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY
): Path = Path().apply {
    val northLeftWidth = laneTransitionSideWidth(piece, RoadPort.NORTH, leftSide = true)
    val northRightWidth = laneTransitionSideWidth(piece, RoadPort.NORTH, leftSide = false)
    val southLeftWidth = laneTransitionSideWidth(piece, RoadPort.SOUTH, leftSide = true)
    val southRightWidth = laneTransitionSideWidth(piece, RoadPort.SOUTH, leftSide = false)
    val northY = if (extendNorth) {
        // Overlap the previous tile before the diagonal begins. Without this
        // extra coverage, two adjacent surface fills can leave a one-pixel
        // horizontal seam at the shared top of an inverted taper.
        minOf(-RoadBoundaryJoinOverlap, taperStartY - RoadBoundaryJoinOverlap)
    } else {
        0f
    }
    val southY = if (extendSouth) RoadMapTileSize + RoadBoundaryJoinOverlap else RoadMapTileSize

    moveTo(RoadCenter - northLeftWidth, northY)
    lineTo(RoadCenter + northRightWidth, northY)
    // Keep the unchanged right edge vertical until the taper begins; the
    // previous path jumped directly to the end and left gray outside the
    // yellow boundary near the top-right corner.
    lineTo(RoadCenter + northRightWidth, taperStartY)
    lineTo(RoadCenter + southRightWidth, taperEndY)
    lineTo(RoadCenter + southRightWidth, southY)
    lineTo(RoadCenter - southLeftWidth, southY)
    lineTo(RoadCenter - southLeftWidth, taperEndY)
    lineTo(RoadCenter - northLeftWidth, taperStartY)
    close()
}

private fun laneTransitionEdgePath(
    piece: RoadPiece,
    leftSide: Boolean,
    extendNorth: Boolean,
    extendSouth: Boolean,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY
): Path = Path().apply {
    val northSideWidth = laneTransitionSideWidth(piece, RoadPort.NORTH, leftSide)
    val southSideWidth = laneTransitionSideWidth(piece, RoadPort.SOUTH, leftSide)
    val northY = if (extendNorth) {
        minOf(-RoadBoundaryJoinOverlap, taperStartY)
    } else {
        0f
    }
    val southY = if (extendSouth) RoadMapTileSize + RoadBoundaryJoinOverlap else RoadMapTileSize
    val sideSign = if (leftSide) -1f else 1f
    val northX = RoadCenter + sideSign * northSideWidth
    val southX = RoadCenter + sideSign * southSideWidth

    moveTo(northX, northY)
    lineTo(northX, taperStartY)
    lineTo(southX, taperEndY)
    lineTo(southX, southY)
}

/** Surface for a three-port corner junction that tapers N4 to S2. */
private fun DrawScope.drawThreePortLaneDropSurface(roadMap: RoadMap, piece: RoadPiece) {
    drawPath(
        path = laneTransitionSurfacePath(
            piece = piece,
            extendNorth = roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH),
            extendSouth = roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH),
            taperStartY = ThreePortLaneDropTaperStartY,
            taperEndY = ThreePortLaneDropTaperEndY
        ),
        color = RoadSurface
    )
    // Keep the branch as a second paint operation instead of combining
    // contours in one Path: their overlap is pavement, never a hole.
    when (val branchPort = threePortLaneDropBranchPort(piece)) {
        RoadPort.EAST -> {
            val branchHalf = laneTransitionSideWidth(piece, branchPort, leftSide = false)
            val branchEnd = if (roadMap.hasCompatibleNeighbor(piece, branchPort)) {
                RoadMapTileSize + RoadBoundaryJoinOverlap
            } else {
                RoadMapTileSize
            }
            drawRect(
                color = RoadSurface,
                topLeft = Offset(RoadCenter, RoadCenter - branchHalf),
                size = Size(branchEnd - RoadCenter, branchHalf * 2f)
            )
        }

        RoadPort.WEST -> {
            val branchHalf = laneTransitionSideWidth(piece, branchPort, leftSide = false)
            val branchStart = if (roadMap.hasCompatibleNeighbor(piece, branchPort)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            drawRect(
                color = RoadSurface,
                topLeft = Offset(branchStart, RoadCenter - branchHalf),
                size = Size(RoadCenter - branchStart, branchHalf * 2f)
            )
        }

        else -> error("El taper de esquina requiere una rama este u oeste")
    }
}

/** X coordinate where a taper boundary meets a horizontal branch. */
private fun laneDropJunctionBoundaryX(
    piece: RoadPiece,
    y: Float,
    leftSide: Boolean,
    taperStartY: Float = LaneDropTaperStartY,
    taperEndY: Float = LaneDropTaperEndY
): Float {
    val northWidth = laneTransitionSideWidth(piece, RoadPort.NORTH, leftSide)
    val southWidth = laneTransitionSideWidth(piece, RoadPort.SOUTH, leftSide)
    val width = when {
        y <= taperStartY -> northWidth
        y >= taperEndY -> southWidth
        else -> northWidth + (southWidth - northWidth) *
            ((y - taperStartY) / (taperEndY - taperStartY))
    }
    return RoadCenter + if (leftSide) -width else width
}

/** Yellow boundaries for the lateral arm of a corner lane-drop junction. */
private fun DrawScope.drawThreePortLaneDropEdges(
    roadMap: RoadMap,
    piece: RoadPiece
) {
    val extendNorth = roadMap.hasCompatibleNeighbor(piece, RoadPort.NORTH)
    val extendSouth = roadMap.hasCompatibleNeighbor(piece, RoadPort.SOUTH)

    listOf(true, false).forEach { leftSide ->
        drawPath(
            path = laneTransitionEdgePath(
                piece = piece,
                leftSide = leftSide,
                extendNorth = extendNorth,
                extendSouth = extendSouth,
                taperStartY = ThreePortLaneDropTaperStartY,
                taperEndY = ThreePortLaneDropTaperEndY
            ),
            color = RoadYellow,
            style = Stroke(width = EdgeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
        )
    }

    when (val branchPort = threePortLaneDropBranchPort(piece)) {
        RoadPort.EAST -> {
            val branchHalf = laneTransitionSideWidth(piece, branchPort, leftSide = false)
            val branchEnd = if (roadMap.hasCompatibleNeighbor(piece, branchPort)) {
                RoadMapTileSize + RoadBoundaryJoinOverlap
            } else {
                RoadMapTileSize
            }
            val upperY = RoadCenter - branchHalf
            val lowerY = RoadCenter + branchHalf
            drawLine(
                color = RoadYellow,
                start = Offset(
                    laneDropJunctionBoundaryX(
                        piece = piece,
                        y = upperY,
                        leftSide = false,
                        taperStartY = ThreePortLaneDropTaperStartY,
                        taperEndY = ThreePortLaneDropTaperEndY
                    ) - RoadBoundaryJoinOverlap,
                    upperY
                ),
                end = Offset(branchEnd, upperY),
                strokeWidth = EdgeWidth,
                cap = StrokeCap.Butt
            )
            drawLine(
                color = RoadYellow,
                start = Offset(
                    laneDropJunctionBoundaryX(
                        piece = piece,
                        y = lowerY,
                        leftSide = false,
                        taperStartY = ThreePortLaneDropTaperStartY,
                        taperEndY = ThreePortLaneDropTaperEndY
                    ) - RoadBoundaryJoinOverlap,
                    lowerY
                ),
                end = Offset(branchEnd, lowerY),
                strokeWidth = EdgeWidth,
                cap = StrokeCap.Butt
            )
            if (roadMap.hasCompatibleNeighbor(piece, branchPort)) {
                reinforceYellowHorizontalJoin(Offset(RoadMapTileSize, upperY))
                reinforceYellowHorizontalJoin(Offset(RoadMapTileSize, lowerY))
            }
        }

        RoadPort.WEST -> {
            val branchHalf = laneTransitionSideWidth(piece, branchPort, leftSide = false)
            val branchStart = if (roadMap.hasCompatibleNeighbor(piece, branchPort)) {
                -RoadBoundaryJoinOverlap
            } else {
                0f
            }
            val upperY = RoadCenter - branchHalf
            val lowerY = RoadCenter + branchHalf
            drawLine(
                color = RoadYellow,
                start = Offset(branchStart, upperY),
                end = Offset(
                    laneDropJunctionBoundaryX(
                        piece = piece,
                        y = upperY,
                        leftSide = true,
                        taperStartY = ThreePortLaneDropTaperStartY,
                        taperEndY = ThreePortLaneDropTaperEndY
                    ) + RoadBoundaryJoinOverlap,
                    upperY
                ),
                strokeWidth = EdgeWidth,
                cap = StrokeCap.Butt
            )
            drawLine(
                color = RoadYellow,
                start = Offset(branchStart, lowerY),
                end = Offset(
                    laneDropJunctionBoundaryX(
                        piece = piece,
                        y = lowerY,
                        leftSide = true,
                        taperStartY = ThreePortLaneDropTaperStartY,
                        taperEndY = ThreePortLaneDropTaperEndY
                    ) + RoadBoundaryJoinOverlap,
                    lowerY
                ),
                strokeWidth = EdgeWidth,
                cap = StrokeCap.Butt
            )
            if (roadMap.hasCompatibleNeighbor(piece, branchPort)) {
                reinforceYellowHorizontalJoin(Offset(0f, upperY))
                reinforceYellowHorizontalJoin(Offset(0f, lowerY))
            }
        }

        else -> error("El taper de esquina requiere una rama este u oeste")
    }
}

private fun mergeRampSurfacePath(): Path = Path().apply {
    val outerStart = mergeRampPointAtAngle(MergeRampOuterRadius, MergeRampStartAngleDegrees)
    val innerEnd = mergeRampPointAtAngle(MergeRampInnerRadius, MergeRampEndAngleDegrees)
    moveTo(outerStart.x, outerStart.y)
    addMergeRampArc(MergeRampOuterRadius, MergeRampStartAngleDegrees, MergeRampEndAngleDegrees)
    // The closing geometry stays inside the main carriageway. This gives the
    // two surfaces overlap instead of leaving an antialiased seam at x=662.
    lineTo(innerEnd.x, innerEnd.y)
    addMergeRampArc(MergeRampInnerRadius, MergeRampEndAngleDegrees, MergeRampStartAngleDegrees)
    close()
}

private fun mergeUpperBoundaryPath(): Path = Path().apply {
    moveTo(RoadCenter + RoadHalfWidth, 0f)
    lineTo(RoadCenter + RoadHalfWidth, mergeRampPointAtAngle(
        MergeRampOuterRadius,
        MergeRampUpperJoinAngleDegrees
    ).y)
    addMergeRampArc(
        MergeRampOuterRadius,
        MergeRampUpperJoinAngleDegrees,
        MergeRampStartAngleDegrees
    )
}

private fun mergeLowerBoundaryPath(): Path = Path().apply {
    moveTo(mergeRampPointAtAngle(MergeRampInnerRadius, MergeRampStartAngleDegrees).x,
        mergeRampPointAtAngle(MergeRampInnerRadius, MergeRampStartAngleDegrees).y)
    addMergeRampArc(
        MergeRampInnerRadius,
        MergeRampStartAngleDegrees,
        MergeRampLowerJoinAngleDegrees
    )
    lineTo(RoadCenter + RoadHalfWidth, RoadMapTileSize)
}

private fun Path.addMergeRampArc(radius: Float, startAngle: Float, endAngle: Float) {
    val stepDegrees = if (endAngle < startAngle) -3f else 3f
    var angle = startAngle + stepDegrees
    while ((stepDegrees < 0f && angle > endAngle) || (stepDegrees > 0f && angle < endAngle)) {
        val point = mergeRampPointAtAngle(radius, angle)
        lineTo(point.x, point.y)
        angle += stepDegrees
    }
    val endPoint = mergeRampPointAtAngle(radius, endAngle)
    lineTo(endPoint.x, endPoint.y)
}

private fun mergeRampPointAtAngle(radius: Float, angleDegrees: Float): Offset {
    val angle = Math.toRadians(angleDegrees.toDouble())
    return Offset(
        x = MergeRampOriginX + kotlin.math.cos(angle).toFloat() * radius,
        y = MergeRampOriginY + kotlin.math.sin(angle).toFloat() * radius
    )
}

/** Bottom semicircle that closes a one-port vertical road piece. */
private fun deadEndCapPath(radius: Float): Path = Path().apply {
    moveTo(RoadCenter - radius, DeadEndCapCenterY)
    var angle = 180f
    while (angle >= 0f) {
        val radians = Math.toRadians(angle.toDouble())
        lineTo(
            RoadCenter + kotlin.math.cos(radians).toFloat() * radius,
            DeadEndCapCenterY + kotlin.math.sin(radians).toFloat() * radius
        )
        angle -= 5f
    }
}

private fun roundaboutArmHalfWidth(
    roadMap: RoadMap,
    roundabout: RoadPiece,
    localArmPort: RoadPort
): Float {
    val neighbor = roundaboutNeighborForArm(roadMap, roundabout, localArmPort)
    val neighborPort = localArmPort
        .rotate(roundabout.clockwiseQuarterTurns)
        .opposite()
    val laneCount = neighbor?.definition?.trafficProfile?.laneCountAt(
        neighborPort.toLocalPort(neighbor.clockwiseQuarterTurns)
    ) ?: roundabout.definition.trafficProfile.laneCountAt(localArmPort)
    return laneCount * RoadLaneWidth / 2f
}

private fun DrawScope.drawRoundaboutArmSurface(
    localArmPort: RoadPort,
    halfWidth: Float,
    start: Float,
    end: Float
) {
    when (localArmPort) {
        RoadPort.NORTH,
        RoadPort.SOUTH -> drawRect(
            color = RoadSurface,
            topLeft = Offset(RoadCenter - halfWidth, start),
            size = Size(halfWidth * 2f, end - start)
        )
        RoadPort.WEST,
        RoadPort.EAST -> drawRect(
            color = RoadSurface,
            topLeft = Offset(start, RoadCenter - halfWidth),
            size = Size(end - start, halfWidth * 2f)
        )
    }
}

private fun roundaboutArmAngle(localArmPort: RoadPort): Float = when (localArmPort) {
    RoadPort.NORTH -> -90f
    RoadPort.EAST -> 0f
    RoadPort.SOUTH -> 90f
    RoadPort.WEST -> 180f
}

private fun roundaboutOpeningHalfAngle(halfWidth: Float): Float = Math.toDegrees(
    kotlin.math.asin(
        (halfWidth.coerceAtMost(RoundaboutOuterRadius - 1f) / RoundaboutOuterRadius).toDouble()
    )
).toFloat()

private fun roundaboutOuterBoundaryPoint(localArmPort: RoadPort, halfWidth: Float, side: Float): Offset =
    when (localArmPort) {
        RoadPort.NORTH -> Offset(RoadCenter + side * halfWidth, 0f)
        RoadPort.EAST -> Offset(RoadMapTileSize, RoadCenter + side * halfWidth)
        RoadPort.SOUTH -> Offset(RoadCenter + side * halfWidth, RoadMapTileSize)
        RoadPort.WEST -> Offset(0f, RoadCenter + side * halfWidth)
    }

private fun roundaboutArmSideAngle(
    localArmPort: RoadPort,
    opening: Float,
    side: Float
): Float = when (localArmPort) {
    RoadPort.NORTH,
    RoadPort.EAST -> roundaboutArmAngle(localArmPort) + side * opening
    RoadPort.SOUTH,
    RoadPort.WEST -> roundaboutArmAngle(localArmPort) - side * opening
}

/** Outer boundary of the roundabout plus each arm, with arm widths resolved
 * from the connected road instead of a fixed two-lane silhouette. */
private fun roundaboutOuterBoundaryPath(roadMap: RoadMap, roundabout: RoadPiece): Path = Path().apply {
    val localPorts = roundabout.definition.localPorts.sortedBy { roundaboutArmAngle(it) }

    localPorts.forEach { localArmPort ->
        val halfWidth = roundaboutArmHalfWidth(roadMap, roundabout, localArmPort)
        val armAngle = roundaboutArmAngle(localArmPort)
        val opening = roundaboutOpeningHalfAngle(halfWidth)
        val firstSideAngle = roundaboutArmSideAngle(localArmPort, opening, -1f)
        val secondSideAngle = roundaboutArmSideAngle(localArmPort, opening, 1f)
        moveTo(roundaboutOuterBoundaryPoint(localArmPort, halfWidth, -1f).x,
            roundaboutOuterBoundaryPoint(localArmPort, halfWidth, -1f).y)
        lineTo(roundaboutPointAtAngle(firstSideAngle).x,
            roundaboutPointAtAngle(firstSideAngle).y)
        moveTo(roundaboutPointAtAngle(secondSideAngle).x,
            roundaboutPointAtAngle(secondSideAngle).y)
        lineTo(roundaboutOuterBoundaryPoint(localArmPort, halfWidth, 1f).x,
            roundaboutOuterBoundaryPoint(localArmPort, halfWidth, 1f).y)
    }

    localPorts.forEachIndexed { index, localArmPort ->
        val nextArmPort = localPorts[(index + 1) % localPorts.size]
        val currentAngle = roundaboutArmAngle(localArmPort) +
            roundaboutOpeningHalfAngle(roundaboutArmHalfWidth(roadMap, roundabout, localArmPort))
        val nextAngle = roundaboutArmAngle(nextArmPort) -
            roundaboutOpeningHalfAngle(roundaboutArmHalfWidth(roadMap, roundabout, nextArmPort)) +
            if (index == localPorts.lastIndex) 360f else 0f
        moveTo(roundaboutPointAtAngle(currentAngle).x, roundaboutPointAtAngle(currentAngle).y)
        addRoundaboutArc(currentAngle, nextAngle)
    }
}

private fun roundabout3WayOuterBoundaryPath(roadMap: RoadMap, roundabout: RoadPiece): Path =
    roundaboutOuterBoundaryPath(roadMap, roundabout)

private fun Path.addRoundaboutArc(startAngle: Float, endAngle: Float) {
    val stepDegrees = if (endAngle < startAngle) -3f else 3f
    var angle = startAngle + stepDegrees
    while ((stepDegrees > 0f && angle < endAngle) || (stepDegrees < 0f && angle > endAngle)) {
        val point = roundaboutPointAtAngle(angle)
        lineTo(point.x, point.y)
        angle += stepDegrees
    }
    val endPoint = roundaboutPointAtAngle(endAngle)
    lineTo(endPoint.x, endPoint.y)
}

private fun roundaboutPointAtAngle(angleDegrees: Float): Offset {
    val angle = Math.toRadians(angleDegrees.toDouble())
    return Offset(
        x = RoadCenter + kotlin.math.cos(angle).toFloat() * RoundaboutOuterRadius,
        y = RoadCenter + kotlin.math.sin(angle).toFloat() * RoundaboutOuterRadius
    )
}

/**
 * Draws one route's center marking with a single accumulated distance. A
 * dash may cross a piece boundary, but its physical length never changes.
 */
private fun DrawScope.drawRouteMarkings(roadMap: RoadMap, route: RoadRoute) {
    var routeDistance = route.startDistance

    route.steps.forEach { step ->
        val piece = roadMap.pieceAt(step.cell) ?: return@forEach
        withPieceTransform(piece) {
            when (piece.definition.kind) {
                RoadPieceKind.STRAIGHT -> {
                    if (!piece.definition.trafficProfile.oneWay ||
                        piece.definition.trafficProfile.laneCount > 1
                    ) {
                        val localEntry = step.entry.toLocalPort(piece.clockwiseQuarterTurns)
                        val localExit = step.exit.toLocalPort(piece.clockwiseQuarterTurns)
                        val reversed = localEntry == RoadPort.SOUTH && localExit == RoadPort.NORTH
                        val markingColor = if (piece.definition.trafficProfile.isOneWayAt(localEntry)) {
                            RoadMarking
                        } else {
                            RoadYellow
                        }
                        drawRouteVerticalDashes(routeDistance, reversed, markingColor)
                    }
                }

                RoadPieceKind.CORNER_90 -> {
                    val localEntry = step.entry.toLocalPort(piece.clockwiseQuarterTurns)
                    val localExit = step.exit.toLocalPort(piece.clockwiseQuarterTurns)
                    val reversed = localEntry == RoadPort.EAST && localExit == RoadPort.NORTH
                    val markingColor = if (piece.definition.trafficProfile.isOneWayAt(localEntry)) {
                        RoadMarking
                    } else {
                        RoadYellow
                    }
                    drawRouteCornerDashes(routeDistance, reversed, ::corner90PointAtDistance, markingColor)
                }

                RoadPieceKind.CORNER_90_LEFT -> {
                    val localEntry = step.entry.toLocalPort(piece.clockwiseQuarterTurns)
                    val localExit = step.exit.toLocalPort(piece.clockwiseQuarterTurns)
                    val reversed = localEntry == RoadPort.WEST && localExit == RoadPort.NORTH
                    val markingColor = if (piece.definition.trafficProfile.isOneWayAt(localEntry)) {
                        RoadMarking
                    } else {
                        RoadYellow
                    }
                    drawRouteCornerDashes(routeDistance, reversed, ::corner90LeftPointAtDistance, markingColor)
                }

                // Junction markings intentionally remain governed by their
                // local conflict-area rules until route-specific junction
                // markings are introduced.
                RoadPieceKind.INTERSECTION_4_WAY,
                RoadPieceKind.INTERSECTION_T,
                RoadPieceKind.ROUNDABOUT_4_WAY,
                RoadPieceKind.ROUNDABOUT_3_WAY,
                RoadPieceKind.MERGE_3_WAY,
                RoadPieceKind.DIVERGE_3_WAY,
                RoadPieceKind.TRAFFIC_ISLAND,
                RoadPieceKind.PEDESTRIAN_CROSSING -> drawCenterMarkings(
                    roadMap = roadMap,
                    piece = piece,
                    clockwiseQuarterTurns = piece.clockwiseQuarterTurns,
                    globalOrigin = Offset(
                        x = piece.cell.column * RoadMapTileSize,
                        y = piece.cell.row * RoadMapTileSize
                    )
                )

                RoadPieceKind.LANE_DROP_2_TO_1,
                RoadPieceKind.LANE_GAIN_1_TO_2,
                RoadPieceKind.LANE_DROP_3_TO_2,
                RoadPieceKind.LANE_GAIN_2_TO_3,
                RoadPieceKind.LANE_GAIN_3_TO_4 -> {
                    val localEntry = step.entry.toLocalPort(piece.clockwiseQuarterTurns)
                    val localExit = step.exit.toLocalPort(piece.clockwiseQuarterTurns)
                    val reversed = localEntry == RoadPort.SOUTH && localExit == RoadPort.NORTH
                    val markingColor = if (piece.definition.trafficProfile.isOneWayAt(localEntry)) {
                        RoadMarking
                    } else {
                        RoadYellow
                    }
                    drawRouteVerticalDashes(routeDistance, reversed, markingColor)
                }

                // A terminal has no exit port, so it cannot be traversed by
                // a route. Its local markings are rendered by the normal pass.
                RoadPieceKind.DEAD_END -> Unit
            }
        }
        routeDistance += pieceCenterlineLength(piece.definition.kind)
    }
}

private fun RoadPort.toLocalPort(clockwiseQuarterTurns: Int): RoadPort {
    val rotation = clockwiseQuarterTurns.mod(4)
    return RoadPort.values().first { localPort -> localPort.rotate(rotation) == this }
}

private fun pieceCenterlineLength(kind: RoadPieceKind): Float = when (kind) {
    RoadPieceKind.STRAIGHT,
    RoadPieceKind.INTERSECTION_4_WAY,
    RoadPieceKind.INTERSECTION_T,
    RoadPieceKind.ROUNDABOUT_3_WAY,
    RoadPieceKind.ROUNDABOUT_4_WAY,
    RoadPieceKind.MERGE_3_WAY,
    RoadPieceKind.DIVERGE_3_WAY,
    RoadPieceKind.LANE_DROP_2_TO_1,
    RoadPieceKind.LANE_GAIN_1_TO_2,
    RoadPieceKind.LANE_DROP_3_TO_2,
    RoadPieceKind.LANE_GAIN_2_TO_3,
    RoadPieceKind.LANE_GAIN_3_TO_4,
    RoadPieceKind.TRAFFIC_ISLAND,
    RoadPieceKind.PEDESTRIAN_CROSSING -> RoadMapTileSize
    RoadPieceKind.DEAD_END -> DeadEndCapCenterY
    RoadPieceKind.CORNER_90,
    RoadPieceKind.CORNER_90_LEFT -> CornerPathLength
}

private fun DrawScope.drawRouteVerticalDashes(
    routeStart: Float,
    reversed: Boolean,
    color: Color
) {
    drawGlobalDashes(
        start = routeStart,
        end = routeStart + RoadMapTileSize,
        minimumVisibleDashLength = RoadDashLength,
        dashGap = StandardStreetDashGap
    ) { globalStart, globalEnd ->
        val traveledStart = globalStart - routeStart
        val traveledEnd = globalEnd - routeStart
        val localStart = if (reversed) RoadMapTileSize - traveledEnd else traveledStart
        val localEnd = if (reversed) RoadMapTileSize - traveledStart else traveledEnd
        drawLine(
            color = color,
            start = Offset(RoadCenter, localStart),
            end = Offset(RoadCenter, localEnd),
            strokeWidth = MarkingWidth
        )
    }
}

private fun DrawScope.drawRouteCornerDashes(
    routeStart: Float,
    reversed: Boolean,
    pointAtDistance: (Float) -> Offset,
    color: Color
) {
    drawGlobalDashes(
        start = routeStart,
        end = routeStart + CornerPathLength,
        minimumVisibleDashLength = RoadDashLength,
        dashGap = StandardStreetDashGap
    ) { globalStart, globalEnd ->
        val traveledStart = globalStart - routeStart
        val traveledEnd = globalEnd - routeStart
        val localStart = if (reversed) CornerPathLength - traveledEnd else traveledStart
        val localEnd = if (reversed) CornerPathLength - traveledStart else traveledEnd
        drawCornerDash(localStart, localEnd, pointAtDistance, color)
    }
}

private fun Path.addArcPolyline(
    centerX: Float,
    centerY: Float,
    radius: Float,
    startAngleDegrees: Float,
    endAngleDegrees: Float
) {
    val angularDistance = kotlin.math.abs(endAngleDegrees - startAngleDegrees)
    val sampleCount = maxOf(8, kotlin.math.ceil(angularDistance / 3f).toInt())
    for (index in 1..sampleCount) {
        val fraction = index.toFloat() / sampleCount
        val angle = Math.toRadians(
            (startAngleDegrees + (endAngleDegrees - startAngleDegrees) * fraction).toDouble()
        )
        lineTo(
            x = centerX + kotlin.math.cos(angle).toFloat() * radius,
            y = centerY + kotlin.math.sin(angle).toFloat() * radius
        )
    }
}

private fun corner90Path(): Path = Path().apply {
    moveTo(RoadCenter, 0f)
    lineTo(RoadCenter, RoadCenter - CornerRadius)
    addArcPolyline(
        centerX = RoadCenter + CornerRadius,
        centerY = RoadCenter - CornerRadius,
        radius = CornerRadius,
        startAngleDegrees = 180f,
        endAngleDegrees = 90f
    )
    lineTo(RoadMapTileSize, RoadCenter)
}

private fun curveLaneCount(piece: RoadPiece): Int = when (piece.definition.kind) {
    RoadPieceKind.CORNER_90 -> maxOf(
        piece.definition.trafficProfile.laneCountAt(RoadPort.NORTH),
        piece.definition.trafficProfile.laneCountAt(RoadPort.EAST)
    )
    RoadPieceKind.CORNER_90_LEFT -> maxOf(
        piece.definition.trafficProfile.laneCountAt(RoadPort.NORTH),
        piece.definition.trafficProfile.laneCountAt(RoadPort.WEST)
    )
    else -> piece.definition.trafficProfile.laneCount
}

private fun curveRoadHalfWidth(piece: RoadPiece): Float =
    curveLaneCount(piece) * RoadLaneWidth / 2f

private fun curveRadius(piece: RoadPiece): Float =
    cornerCenterlineRadiusForLaneCount(curveLaneCount(piece))

private fun cornerPathLength(radius: Float): Float {
    val straightLength = RoadCenter - radius
    return straightLength * 2f + (kotlin.math.PI.toFloat() / 2f) * radius
}

private fun corner90SurfacePath(piece: RoadPiece): Path = Path().apply {
    val radius = curveRadius(piece)
    val halfWidth = curveRoadHalfWidth(piece)
    val centerX = RoadCenter + radius
    val centerY = RoadCenter - radius
    val outerRadius = radius + halfWidth
    val innerRadius = radius - halfWidth

    moveTo(RoadCenter - halfWidth, 0f)
    lineTo(RoadCenter - halfWidth, centerY)
    addArcPolyline(centerX, centerY, outerRadius, 180f, 90f)
    lineTo(RoadMapTileSize, RoadCenter + halfWidth)
    lineTo(RoadMapTileSize, RoadCenter - halfWidth)
    lineTo(centerX, RoadCenter - halfWidth)
    addArcPolyline(centerX, centerY, innerRadius, 90f, 180f)
    lineTo(RoadCenter + halfWidth, 0f)
    close()
}

private fun corner90LeftSurfacePath(piece: RoadPiece): Path = Path().apply {
    val radius = curveRadius(piece)
    val halfWidth = curveRoadHalfWidth(piece)
    val centerX = RoadCenter - radius
    val centerY = RoadCenter - radius
    val outerRadius = radius + halfWidth
    val innerRadius = radius - halfWidth

    moveTo(RoadCenter + halfWidth, 0f)
    lineTo(RoadCenter + halfWidth, centerY)
    addArcPolyline(centerX, centerY, outerRadius, 0f, 90f)
    lineTo(0f, RoadCenter + halfWidth)
    lineTo(0f, RoadCenter - halfWidth)
    lineTo(centerX, RoadCenter - halfWidth)
    addArcPolyline(centerX, centerY, innerRadius, 90f, 0f)
    lineTo(RoadCenter - halfWidth, 0f)
    close()
}

private fun corner90OuterBoundaryPath(piece: RoadPiece): Path = Path().apply {
    val centerlineRadius = curveRadius(piece)
    val halfWidth = curveRoadHalfWidth(piece)
    val centerX = RoadCenter + centerlineRadius
    val centerY = RoadCenter - centerlineRadius
    val radius = centerlineRadius + halfWidth
    moveTo(RoadCenter - halfWidth, 0f)
    lineTo(RoadCenter - halfWidth, centerY)
    addArcPolyline(centerX, centerY, radius, 180f, 90f)
    lineTo(RoadMapTileSize, RoadCenter + halfWidth)
}

private fun corner90InnerBoundaryPath(piece: RoadPiece): Path = Path().apply {
    val centerlineRadius = curveRadius(piece)
    val halfWidth = curveRoadHalfWidth(piece)
    val centerX = RoadCenter + centerlineRadius
    val centerY = RoadCenter - centerlineRadius
    val radius = centerlineRadius - halfWidth
    moveTo(RoadCenter + halfWidth, 0f)
    lineTo(RoadCenter + halfWidth, centerY)
    addArcPolyline(centerX, centerY, radius, 180f, 90f)
    lineTo(RoadMapTileSize, RoadCenter - halfWidth)
}

private fun corner90LeftOuterBoundaryPath(piece: RoadPiece): Path = Path().apply {
    val centerlineRadius = curveRadius(piece)
    val halfWidth = curveRoadHalfWidth(piece)
    val centerX = RoadCenter - centerlineRadius
    val centerY = RoadCenter - centerlineRadius
    val radius = centerlineRadius + halfWidth
    moveTo(RoadCenter + halfWidth, 0f)
    lineTo(RoadCenter + halfWidth, centerY)
    addArcPolyline(centerX, centerY, radius, 0f, 90f)
    lineTo(0f, RoadCenter + halfWidth)
}

private fun corner90LeftInnerBoundaryPath(piece: RoadPiece): Path = Path().apply {
    val centerlineRadius = curveRadius(piece)
    val halfWidth = curveRoadHalfWidth(piece)
    val centerX = RoadCenter - centerlineRadius
    val centerY = RoadCenter - centerlineRadius
    val radius = centerlineRadius - halfWidth
    moveTo(RoadCenter - halfWidth, 0f)
    lineTo(RoadCenter - halfWidth, centerY)
    addArcPolyline(centerX, centerY, radius, 0f, 90f)
    lineTo(0f, RoadCenter - halfWidth)
}

private fun corner90LeftPath(): Path = Path().apply {
    moveTo(RoadCenter, 0f)
    lineTo(RoadCenter, RoadCenter - CornerRadius)
    addArcPolyline(
        centerX = RoadCenter - CornerRadius,
        centerY = RoadCenter - CornerRadius,
        radius = CornerRadius,
        startAngleDegrees = 0f,
        endAngleDegrees = 90f
    )
    lineTo(0f, RoadCenter)
}

private fun corner90PointAtDistance(distance: Float, radius: Float = CornerRadius): Offset {
    val straightLength = RoadCenter - radius
    val arcLength = (kotlin.math.PI.toFloat() / 2f) * radius
    val pathLength = cornerPathLength(radius)
    val clamped = distance.coerceIn(0f, pathLength)
    return when {
        clamped <= straightLength -> Offset(RoadCenter, clamped)
        clamped <= straightLength + arcLength -> {
            val arcDistance = clamped - straightLength
            val angle = kotlin.math.PI - (arcDistance / radius).toDouble()
            Offset(
                x = RoadCenter + radius + kotlin.math.cos(angle).toFloat() * radius,
                y = RoadCenter - radius + kotlin.math.sin(angle).toFloat() * radius
            )
        }
        else -> Offset(
            x = RoadCenter + radius + (clamped - straightLength - arcLength),
            y = RoadCenter
        )
    }
}

private fun corner90LeftPointAtDistance(distance: Float, radius: Float = CornerRadius): Offset {
    val straightLength = RoadCenter - radius
    val arcLength = (kotlin.math.PI.toFloat() / 2f) * radius
    val pathLength = cornerPathLength(radius)
    val clamped = distance.coerceIn(0f, pathLength)
    return when {
        clamped <= straightLength -> Offset(RoadCenter, clamped)
        clamped <= straightLength + arcLength -> {
            val arcDistance = clamped - straightLength
            val angle = (arcDistance / radius).toDouble()
            Offset(
                x = RoadCenter - radius + kotlin.math.cos(angle).toFloat() * radius,
                y = RoadCenter - radius + kotlin.math.sin(angle).toFloat() * radius
            )
        }
        else -> Offset(
            x = RoadCenter - radius - (clamped - straightLength - arcLength),
            y = RoadCenter
        )
    }
}

private fun offsetCornerPointAtDistance(
    pointAtDistance: (Float) -> Offset,
    distance: Float,
    offset: Float,
    pathLength: Float = CornerPathLength
): Offset {
    val point = pointAtDistance(distance)
    val previous = pointAtDistance((distance - 1f).coerceAtLeast(0f))
    val next = pointAtDistance((distance + 1f).coerceAtMost(pathLength))
    val tangentX = next.x - previous.x
    val tangentY = next.y - previous.y
    val tangentLength = kotlin.math.sqrt(
        (tangentX * tangentX + tangentY * tangentY).toDouble()
    ).toFloat().coerceAtLeast(0.001f)
    return Offset(
        x = point.x - tangentY / tangentLength * offset,
        y = point.y + tangentX / tangentLength * offset
    )
}

private fun DrawScope.drawCornerPathLine(
    pointAtDistance: (Float) -> Offset,
    color: Color,
    strokeWidth: Float = CenterDividerWidth,
    pathLength: Float = CornerPathLength
) {
    val sampleCount = maxOf(16, kotlin.math.ceil(pathLength / 18f).toInt())
    val path = Path().apply {
        val first = pointAtDistance(0f)
        moveTo(first.x, first.y)
        for (index in 1..sampleCount) {
            val point = pointAtDistance(pathLength * index / sampleCount)
            lineTo(point.x, point.y)
        }
    }
    drawPath(path, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Butt))
}

private fun DrawScope.drawCornerDash(
    start: Float,
    end: Float,
    pointAtDistance: (Float) -> Offset,
    color: Color = RoadMarking
) {
    val sampleCount = maxOf(2, kotlin.math.ceil((end - start) / 18f).toInt())
    val path = Path().apply {
        val first = pointAtDistance(start)
        moveTo(first.x, first.y)
        for (index in 1..sampleCount) {
            val distance = start + (end - start) * index / sampleCount
            val point = pointAtDistance(distance)
            lineTo(point.x, point.y)
        }
    }
    drawPath(path, color, style = Stroke(width = MarkingWidth, cap = StrokeCap.Butt))
}

private data class JustifiedDash(
    val start: Float,
    val end: Float
)

/**
 * Creates a finite dash layout with complete dashes at both ends. The dash
 * length stays standard and only the gaps are adjusted to fit the path.
 */
private fun justifiedDashes(pathLength: Float): List<JustifiedDash> {
    if (pathLength <= 0f) return emptyList()

    val maxDashCount = kotlin.math.floor(pathLength / RoadDashLength).toInt()
    if (maxDashCount == 0) return listOf(JustifiedDash(0f, pathLength))

    val preferredCount = kotlin.math.round(
        (pathLength + RoadDashGap) / RoadDashPeriod
    ).toInt()
    var dashCount = preferredCount.coerceIn(1, maxDashCount)
    while (dashCount > 1) {
        val gap = (pathLength - dashCount * RoadDashLength) / (dashCount - 1)
        if (gap >= MinimumRoadDashGap) break
        // A smaller gap makes the pattern look compressed. Remove one dash
        // and let the remaining complete dashes breathe instead.
        dashCount -= 1
    }
    if (dashCount == 1) return listOf(JustifiedDash(0f, pathLength))

    val gap = (pathLength - dashCount * RoadDashLength) / (dashCount - 1)
    return List(dashCount) { index ->
        val start = index * (RoadDashLength + gap)
        JustifiedDash(start, start + RoadDashLength)
    }
}

private fun DrawScope.drawJustifiedPathDashes(
    pathLength: Float,
    visibleStart: Float,
    visibleEnd: Float,
    pointAtDistance: (Float) -> Offset,
    dashGap: Float? = null,
    color: Color = RoadMarking
) {
    val clippedStart = visibleStart.coerceIn(0f, pathLength)
    val clippedEnd = visibleEnd.coerceIn(0f, pathLength)
    if (dashGap != null) {
        val period = RoadDashLength + dashGap
        var dashStart = 0f
        while (dashStart + RoadDashLength <= pathLength + 0.01f) {
            val dashEnd = dashStart + RoadDashLength
            if (dashStart >= clippedStart && dashEnd <= clippedEnd) {
                drawCornerDash(dashStart, dashEnd, pointAtDistance, color)
            }
            dashStart += period
        }
        return
    }
    justifiedDashes(pathLength).forEach { dash ->
        // Never render a clipped dash at a piece/geometry boundary. The
        // complete dash belongs to the adjacent visible run or is omitted.
        if (dash.start >= clippedStart && dash.end <= clippedEnd) {
            drawCornerDash(dash.start, dash.end, pointAtDistance, color)
        }
    }
}

/**
 * Draws the center marking on an approach to a roundabout.
 *
 * The roundabout ring is one-way by definition, but an approach is not. Its
 * marking is therefore resolved from the connected neighbour: opposing flows
 * keep a yellow centerline, while a multi-lane one-way approach gets a white
 * lane divider. This prevents the roundabout's internal one-way semantics from
 * leaking onto a normal two-way street that happens to meet it.
 */
private fun DrawScope.drawRoundaboutArmMarkings(
    roadMap: RoadMap,
    roundabout: RoadPiece,
    localArmPort: RoadPort,
    clockwiseQuarterTurns: Int,
    globalOrigin: Offset
) {
    val neighbor = roundaboutNeighborForArm(roadMap, roundabout, localArmPort)
    val neighborPort = localArmPort.rotate(roundabout.clockwiseQuarterTurns).opposite()
    val neighborProfile = neighbor?.definition?.trafficProfile
    val neighborLocalPort = neighbor?.let {
        neighborPort.toLocalPort(it.clockwiseQuarterTurns)
    }
    // An open edge is treated as a normal urban approach of double sense;
    // the roundabout's one-way profile describes its ring, not the road that
    // continues beyond the visible map.
    val approachIsOneWay = neighborProfile?.let {
        neighborLocalPort?.let(it::isOneWayAt)
    } ?: false
    val armHalfWidth = roundaboutArmHalfWidth(roadMap, roundabout, localArmPort)
    val armLength = roundaboutArmLength(armHalfWidth)
    val (localStart, localEnd) = roundaboutArmLocalRange(localArmPort, armLength)

    if (!approachIsOneWay) {
        val profile = neighborProfile ?: RoadTrafficProfile(
            laneCount = roundabout.definition.trafficProfile.laneCountAt(localArmPort),
            oneWay = false
        )
        when (localArmPort) {
            RoadPort.NORTH,
            RoadPort.SOUTH -> drawCenterlineVertical(
                pattern = profile.centerlinePattern,
                globalOrigin = globalOrigin,
                clockwiseQuarterTurns = clockwiseQuarterTurns,
                localStart = localStart,
                localEnd = localEnd
            )

            RoadPort.EAST,
            RoadPort.WEST -> drawCenterlineHorizontal(
                pattern = profile.centerlinePattern,
                globalOrigin = globalOrigin,
                clockwiseQuarterTurns = clockwiseQuarterTurns,
                localStart = localStart,
                localEnd = localEnd
            )
        }
        val lanesPerDirection = maxOf(1, profile.laneCountAt(neighborLocalPort ?: RoadPort.NORTH) / 2)
        for (boundaryIndex in 1 until lanesPerDirection) {
            val offset = boundaryIndex * RoadLaneWidth
            listOf(-offset, offset).forEach { laneOffset ->
                when (localArmPort) {
                    RoadPort.NORTH,
                    RoadPort.SOUTH -> drawLaneDividerVertical(
                        pattern = profile.laneDividerPattern,
                        globalOrigin = globalOrigin,
                        clockwiseQuarterTurns = clockwiseQuarterTurns,
                        localStart = localStart,
                        localEnd = localEnd,
                        lineX = RoadCenter + laneOffset
                    )
                    RoadPort.EAST,
                    RoadPort.WEST -> drawLaneDividerHorizontal(
                        pattern = profile.laneDividerPattern,
                        globalOrigin = globalOrigin,
                        clockwiseQuarterTurns = clockwiseQuarterTurns,
                        localStart = localStart,
                        localEnd = localEnd,
                        lineY = RoadCenter + laneOffset
                    )
                }
            }
        }
        return
    }

    // A one-lane one-way approach needs no lane divider at all. An open edge
    // uses the standard two-lane urban approach until another map piece
    // provides more specific semantics.
    val approachLaneCount = neighborProfile?.laneCountAt(neighborLocalPort!!) ?:
        2
    if (approachLaneCount > 1) {
        drawJustifiedPathDashes(
            pathLength = armLength,
            visibleStart = 0f,
            visibleEnd = armLength,
            pointAtDistance = { distance ->
                roundaboutArmPointAtDistance(localArmPort, distance)
            },
            dashGap = StandardStreetDashGap,
            color = RoadMarking
        )
    }
}

private fun roundaboutNeighborForArm(
    roadMap: RoadMap,
    roundabout: RoadPiece,
    localArmPort: RoadPort
): RoadPiece? {
    val worldArm = localArmPort.rotate(roundabout.clockwiseQuarterTurns)
    val neighbor = roadMap.pieceAt(roundabout.cell.neighborForRenderer(worldArm)) ?: return null
    return neighbor.takeIf { worldArm.opposite() in it.ports }
}

private fun roundaboutArmLocalRange(
    localArmPort: RoadPort,
    armLength: Float
): Pair<Float, Float> = when (localArmPort) {
    RoadPort.NORTH,
    RoadPort.WEST -> 0f to armLength
    RoadPort.EAST,
    RoadPort.SOUTH -> RoadMapTileSize - armLength to RoadMapTileSize
}

private fun roundaboutArmReach(halfWidth: Float): Float = kotlin.math.sqrt(
    (RoundaboutOuterRadius * RoundaboutOuterRadius -
        halfWidth.coerceAtMost(RoundaboutOuterRadius - 1f) *
        halfWidth.coerceAtMost(RoundaboutOuterRadius - 1f)).toDouble()
).toFloat()

private fun roundaboutArmLength(halfWidth: Float): Float =
    RoadCenter - roundaboutArmReach(halfWidth)

private fun roundaboutArmPointAtDistance(
    localArmPort: RoadPort,
    distance: Float
): Offset = when (localArmPort) {
    RoadPort.NORTH -> Offset(RoadCenter, distance)
    RoadPort.EAST -> Offset(RoadMapTileSize - distance, RoadCenter)
    RoadPort.SOUTH -> Offset(RoadCenter, RoadMapTileSize - distance)
    RoadPort.WEST -> Offset(distance, RoadCenter)
}

private fun MapCell.neighborForRenderer(port: RoadPort): MapCell = when (port) {
    RoadPort.NORTH -> copy(row = row - 1)
    RoadPort.EAST -> copy(column = column + 1)
    RoadPort.SOUTH -> copy(row = row + 1)
    RoadPort.WEST -> copy(column = column - 1)
}

/**
 * Draws a local vertical line while deriving its dash phase from the global
 * axis. This is what keeps a horizontal rotated straight piece aligned with
 * the neighboring horizontal piece instead of restarting its pattern.
 */
private fun DrawScope.drawLocalVerticalDashes(
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float,
    lineX: Float = RoadCenter,
    phaseOrigin: Float = 0f,
    minimumVisibleDashLength: Float = RoadDashLength,
    dashGap: Float = StandardStreetDashGap,
    color: Color = RoadMarking
) {
    val rotation = clockwiseQuarterTurns.mod(4)
    val usesGlobalX = rotation % 2 == 1
    val axisOrigin = if (usesGlobalX) globalOrigin.x else globalOrigin.y
    val reversed = rotation == 1 || rotation == 2
    drawMappedGlobalDashes(
        axisOrigin = axisOrigin,
        reversed = reversed,
        localStart = localStart,
        localEnd = localEnd,
        phaseOrigin = phaseOrigin,
        minimumVisibleDashLength = minimumVisibleDashLength,
        dashGap = dashGap,
        lineCoordinate = lineX,
        vertical = true,
        color = color,
        globalOrigin = globalOrigin,
        clockwiseQuarterTurns = clockwiseQuarterTurns
    )
}

private fun DrawScope.drawLocalHorizontalDashes(
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int,
    localStart: Float,
    localEnd: Float,
    lineY: Float = RoadCenter,
    phaseOrigin: Float = 0f,
    minimumVisibleDashLength: Float = RoadDashLength,
    dashGap: Float = StandardStreetDashGap,
    color: Color = RoadMarking
) {
    val rotation = clockwiseQuarterTurns.mod(4)
    val usesGlobalX = rotation % 2 == 0
    val axisOrigin = if (usesGlobalX) globalOrigin.x else globalOrigin.y
    val reversed = rotation == 2 || rotation == 3
    drawMappedGlobalDashes(
        axisOrigin = axisOrigin,
        reversed = reversed,
        localStart = localStart,
        localEnd = localEnd,
        phaseOrigin = phaseOrigin,
        minimumVisibleDashLength = minimumVisibleDashLength,
        dashGap = dashGap,
        lineCoordinate = lineY,
        vertical = false,
        color = color,
        globalOrigin = globalOrigin,
        clockwiseQuarterTurns = clockwiseQuarterTurns
    )
}

private fun DrawScope.drawMappedGlobalDashes(
    axisOrigin: Float,
    reversed: Boolean,
    localStart: Float,
    localEnd: Float,
    phaseOrigin: Float = 0f,
    minimumVisibleDashLength: Float = RoadDashLength,
    dashGap: Float? = StandardStreetDashGap,
    justifyToEnd: Boolean = false,
    lineCoordinate: Float,
    vertical: Boolean,
    color: Color,
    globalOrigin: Offset,
    clockwiseQuarterTurns: Int
) {
    val dashMode = activeRoadDashMode.get()
    val collector = activeRoadDashCollector.get()
    val path = if (dashMode == null) Path() else null
    val globalStart = if (reversed) axisOrigin + RoadMapTileSize - localEnd else axisOrigin + localStart
    val globalEnd = if (reversed) axisOrigin + RoadMapTileSize - localStart else axisOrigin + localEnd
    drawGlobalDashes(
        start = globalStart,
        end = globalEnd,
        phaseOrigin = phaseOrigin,
        minimumVisibleDashLength = minimumVisibleDashLength,
        dashGap = dashGap,
        justifyToEnd = justifyToEnd
    ) { globalSegmentStart, globalSegmentEnd ->
        val localSegmentStart: Float
        val localSegmentEnd: Float
        if (reversed) {
            localSegmentStart = axisOrigin + RoadMapTileSize - globalSegmentEnd
            localSegmentEnd = axisOrigin + RoadMapTileSize - globalSegmentStart
        } else {
            localSegmentStart = globalSegmentStart - axisOrigin
            localSegmentEnd = globalSegmentEnd - axisOrigin
        }
        val localStartPoint = if (vertical) {
            Offset(lineCoordinate, localSegmentStart)
        } else {
            Offset(localSegmentStart, lineCoordinate)
        }
        val localEndPoint = if (vertical) {
            Offset(lineCoordinate, localSegmentEnd)
        } else {
            Offset(localSegmentEnd, lineCoordinate)
        }
        when (dashMode) {
            RoadDashMode.COLLECT -> {
                val worldStartPoint = rotateLocalPoint(localStartPoint, clockwiseQuarterTurns) + globalOrigin
                val worldEndPoint = rotateLocalPoint(localEndPoint, clockwiseQuarterTurns) + globalOrigin
                requireNotNull(collector).add(color, worldStartPoint, worldEndPoint)
            }
            RoadDashMode.LEGACY -> drawLine(
                color = color,
                start = localStartPoint,
                end = localEndPoint,
                strokeWidth = MarkingWidth
            )
            null -> {
                path?.moveTo(localStartPoint.x, localStartPoint.y)
                path?.lineTo(localEndPoint.x, localEndPoint.y)
            }
        }
    }
    if (path != null && !path.isEmpty) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = MarkingWidth, cap = StrokeCap.Butt)
        )
    }
}

private fun DrawScope.drawGlobalDashes(
    start: Float,
    end: Float,
    phaseOrigin: Float = 0f,
    minimumVisibleDashLength: Float = 0f,
    dashGap: Float? = null,
    justifyToEnd: Boolean = false,
    drawSegment: DrawScope.(Float, Float) -> Unit
) {
    if (justifyToEnd) {
        val firstDashStart = phaseOrigin +
            kotlin.math.ceil((start - phaseOrigin) / RoadDashPeriod) * RoadDashPeriod
        val availableLength = end - firstDashStart
        val maxDashCount = kotlin.math.floor(availableLength / RoadDashLength).toInt()
        if (maxDashCount <= 0) return

        val preferredCount = kotlin.math.round(
            (availableLength + RoadDashGap) / RoadDashPeriod
        ).toInt()
        val dashCount = preferredCount.coerceIn(1, maxDashCount)
        if (dashCount == 1) {
            if (availableLength >= minimumVisibleDashLength) {
                drawSegment(firstDashStart, end)
            }
            return
        }

        val gap = (availableLength - dashCount * RoadDashLength) / (dashCount - 1)
        repeat(dashCount) { index ->
            val dashStart = firstDashStart + index * (RoadDashLength + gap)
            val dashEnd = if (index == dashCount - 1) {
                end
            } else {
                dashStart + RoadDashLength
            }
            if (dashEnd - dashStart >= minimumVisibleDashLength) {
                drawSegment(dashStart, dashEnd)
            }
        }
        return
    }

    if (dashGap != null) {
        val period = RoadDashLength + dashGap
        var dashStart = phaseOrigin +
            kotlin.math.ceil((start - phaseOrigin) / period) * period
        while (dashStart < end) {
            val visibleStart = maxOf(start, dashStart)
            val visibleEnd = minOf(end, dashStart + RoadDashLength)
            if (visibleEnd - visibleStart >= minimumVisibleDashLength) {
                drawSegment(visibleStart, visibleEnd)
            }
            dashStart += period
        }
        return
    }

    var dashStart = phaseOrigin +
        kotlin.math.floor((start - phaseOrigin) / RoadDashPeriod) * RoadDashPeriod
    while (dashStart < end) {
        val visibleStart = maxOf(start, dashStart)
        val visibleEnd = minOf(end, dashStart + RoadDashLength)
        if (visibleEnd - visibleStart >= minimumVisibleDashLength) {
            drawSegment(visibleStart, visibleEnd)
        }
        dashStart += RoadDashPeriod
    }
}
