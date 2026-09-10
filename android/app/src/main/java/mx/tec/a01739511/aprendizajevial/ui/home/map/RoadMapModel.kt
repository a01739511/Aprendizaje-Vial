package mx.tec.a01739511.aprendizajevial.ui.home.map

/** A connector on the boundary of a grid cell. Order is clockwise. */
enum class RoadPort {
    NORTH,
    EAST,
    SOUTH,
    WEST;

    fun opposite(): RoadPort = when (this) {
        NORTH -> SOUTH
        EAST -> WEST
        SOUTH -> NORTH
        WEST -> EAST
    }

    fun rotate(clockwiseQuarterTurns: Int): RoadPort {
        val normalized = clockwiseQuarterTurns.mod(values().size)
        return values()[(ordinal + normalized) % values().size]
    }
}

data class MapCell(val column: Int, val row: Int)

enum class RoadLaneSide {
    LEFT,
    RIGHT
}

data class RoadLaneSideAllocation(
    val leftLaneCount: Int,
    val rightLaneCount: Int
) {
    init {
        require(leftLaneCount >= 0) { "The left lane count cannot be negative." }
        require(rightLaneCount >= 0) { "The right lane count cannot be negative." }
        require(leftLaneCount + rightLaneCount > 0) {
            "A road cross-section must contain at least one lane."
        }
    }

    val totalLaneCount: Int
        get() = leftLaneCount + rightLaneCount
}

/** Traffic semantics for a piece, independent from its geometric shape. */
data class RoadTrafficProfile(
    /** Total number of lanes across the complete cross-section. */
    val laneCount: Int,
    val oneWay: Boolean,
    val laneCountByPort: Map<RoadPort, Int> = emptyMap(),
    val oneWayByPort: Map<RoadPort, Boolean> = emptyMap(),
    /** Explicit counts for each local travel direction at each port. */
    val lanesByTravelDirectionByPort: Map<RoadPort, Map<RoadTravelDirection, Int>> = emptyMap(),
    /** Explicit left/right lane allocation for one-way cross-sections. */
    val laneAllocationByPort: Map<RoadPort, RoadLaneSideAllocation> = emptyMap(),
    /** Marking used between opposing flows on a two-way cross-section. */
    val centerlinePattern: RoadCenterlinePattern = if (oneWay) {
        RoadCenterlinePattern.NONE
    } else {
        RoadCenterlinePattern.YELLOW_SOLID
    },
    /** Marking used between lanes that travel in the same direction. */
    val laneDividerPattern: RoadLaneDividerPattern = RoadLaneDividerPattern.WHITE_DASHED
) {
    init {
        require(laneCount > 0) { "A road piece must have at least one lane." }
        require(laneCountByPort.values.all { it > 0 }) {
            "A road port must have at least one lane."
        }
        require(laneCountByPort.values.all { it <= laneCount }) {
            "A road port cannot have more lanes than the piece profile."
        }
        require(oneWayByPort.keys.all { it in laneCountByPort.keys }) {
            "A direction override must refer to a declared road port."
        }
        require(lanesByTravelDirectionByPort.values.all { lanes -> lanes.values.all { it > 0 } }) {
            "A direction must have at least one lane."
        }
        require(laneAllocationByPort.all { (port, allocation) ->
            allocation.totalLaneCount == laneCountAt(port)
        }) {
            "A one-way lane allocation must match the total lane count at its port."
        }
    }

    fun laneCountAt(port: RoadPort): Int = laneCountByPort[port] ?: laneCount

    fun isOneWayAt(port: RoadPort): Boolean = oneWayByPort[port] ?: oneWay

    fun lanesForDirectionAt(port: RoadPort, direction: RoadTravelDirection): Int {
        val totalLanes = laneCountAt(port)
        if (isOneWayAt(port)) return totalLanes
        return lanesByTravelDirectionByPort[port]?.get(direction) ?: (totalLanes / 2)
    }

    fun laneAllocationAt(port: RoadPort): RoadLaneSideAllocation =
        laneAllocationByPort[port] ?: RoadLaneSideAllocation(
            leftLaneCount = laneCountAt(port) / 2,
            rightLaneCount = laneCountAt(port) - laneCountAt(port) / 2
        )
}

data class RoadRouteStep(
    val cell: MapCell,
    val entry: RoadPort,
    val exit: RoadPort
)

data class RoadRoute(
    val id: String,
    val steps: List<RoadRouteStep>,
    val startDistance: Float = 0f
)

enum class RoadArrowKind {
    STRAIGHT,
    CURVED
}

enum class RoadCenterlinePattern {
    NONE,
    YELLOW_DASHED,
    YELLOW_SOLID,
    YELLOW_SOLID_DASHED,
    YELLOW_DOUBLE_SOLID
}

enum class RoadLaneDividerPattern {
    NONE,
    WHITE_DASHED,
    WHITE_SOLID,
    WHITE_DOUBLE_SOLID
}

/** Travel direction in a piece's unrotated local coordinate system. */
enum class RoadTravelDirection {
    TO_NORTH,
    TO_SOUTH
}

/** A reusable directional arrow in a piece's local coordinate system. */
data class RoadArrowPlacement(
    val x: Float,
    val y: Float,
    val rotationDegrees: Float,
    val scale: Float = 1f,
    val kind: RoadArrowKind = RoadArrowKind.STRAIGHT,
    val curveRadius: Float = 0f,
    val curveStartAngleDegrees: Float = 0f,
    val curveEndAngleDegrees: Float = 0f,
    /** The road curve that owns this arrow; prevents a second curve definition. */
    val curveGeometry: RoadCurveGeometry? = null
) {
    init {
        require(scale > 0f) { "A road arrow must have a positive scale." }
        if (kind == RoadArrowKind.CURVED) {
            require(curveGeometry != null) {
                "A curved road arrow must reference its road curve geometry."
            }
            require(curveRadius > 0f) { "A curved road arrow must have a positive radius." }
            require(curveStartAngleDegrees != curveEndAngleDegrees) {
                "A curved road arrow must cover a non-zero arc."
            }
            require(curveGeometry.originX == x && curveGeometry.originY == y) {
                "A curved road arrow must share the road curve origin."
            }
            require(curveGeometry.radius == curveRadius) {
                "A curved road arrow must share the road curve radius."
            }
        }
    }
}

/** Canonical circular centerline geometry shared by road and arrow layers. */
data class RoadCurveGeometry(
    val originX: Float,
    val originY: Float,
    val radius: Float,
    val startAngleDegrees: Float,
    val endAngleDegrees: Float
) {
    init {
        require(radius > 0f) { "A road curve must have a positive radius." }
        require(startAngleDegrees != endAngleDegrees) { "A road curve must cover an arc." }
    }
}

object RoadGeometryCatalog {
    /** Centerline trajectory of the canonical right-hand 90° corner. */
    val corner90 = RoadCurveGeometry(
        originX = 768f,
        originY = 256f,
        radius = 256f,
        startAngleDegrees = 180f,
        endAngleDegrees = 90f
    )

    /** Centerline trajectory of the mirrored left-hand 90° corner. */
    val corner90Left = RoadCurveGeometry(
        originX = 256f,
        originY = 256f,
        radius = 256f,
        startAngleDegrees = 0f,
        endAngleDegrees = 90f
    )

    /** Lane trajectories used by directional arrows on the two-way corners. */
    val corner90InnerLane = corner90.copy(radius = 181f)
    val corner90OuterLane = corner90.copy(radius = 331f)
    val corner90LeftInnerLane = corner90Left.copy(radius = 181f)
    val corner90LeftOuterLane = corner90Left.copy(radius = 331f)

    /**
     * The two circulating lane trajectories of a two-lane roundabout.
     *
     * The ring surface runs from radius 180 to 480. Its divider is at 330,
     * so the lane centerlines are 255 and 405; keeping these values tied to
     * the rendered lanes prevents arrows from drifting toward the island or
     * outside the asphalt.
     */
    val roundaboutInnerLane = RoadCurveGeometry(
        originX = 512f,
        originY = 512f,
        radius = 255f,
        startAngleDegrees = 35f,
        endAngleDegrees = 0f
    )
    val roundaboutOuterLane = RoadCurveGeometry(
        originX = 512f,
        originY = 512f,
        radius = 405f,
        startAngleDegrees = 20f,
        endAngleDegrees = 0f
    )

    /** Canonical physical curve shared by both lateral-flow variants. */
    val lateralRamp = RoadCurveGeometry(
        originX = 1024f,
        originY = 1012f,
        radius = 500f,
        startAngleDegrees = -90f,
        endAngleDegrees = -160f
    )

    /** Backward-compatible semantic aliases for the same physical geometry. */
    val mergeRamp: RoadCurveGeometry
        get() = lateralRamp

    val divergeRamp: RoadCurveGeometry
        get() = lateralRamp
}

/**
 * Supplies the default M-11.1 pavement arrows for reusable pieces. A
 * definition can still provide [RoadPieceDefinition.localArrows] explicitly
 * when it represents a particular movement, such as a merge or a diverge.
 */
private fun defaultRoadArrows(
    kind: RoadPieceKind,
    localPorts: Set<RoadPort>,
    profile: RoadTrafficProfile
): List<RoadArrowPlacement> = when (kind) {
    RoadPieceKind.STRAIGHT,
    RoadPieceKind.PEDESTRIAN_CROSSING,
    RoadPieceKind.TRAFFIC_ISLAND,
    RoadPieceKind.LANE_DROP_2_TO_1,
    RoadPieceKind.LANE_GAIN_1_TO_2,
    RoadPieceKind.LANE_DROP_3_TO_2,
    RoadPieceKind.LANE_GAIN_2_TO_3,
    RoadPieceKind.LANE_GAIN_3_TO_4 -> straightRoadArrows(profile)

    RoadPieceKind.INTERSECTION_4_WAY,
    RoadPieceKind.INTERSECTION_T -> intersectionApproachArrows(localPorts, profile)

    RoadPieceKind.CORNER_90 -> if (profile.isOneWayAt(RoadPort.NORTH)) {
        emptyList()
    } else {
        cornerArrows(profile, mirrored = false)
    }

    RoadPieceKind.CORNER_90_LEFT -> if (profile.isOneWayAt(RoadPort.NORTH)) {
        emptyList()
    } else {
        cornerArrows(profile, mirrored = true)
    }

    RoadPieceKind.ROUNDABOUT_3_WAY,
    RoadPieceKind.ROUNDABOUT_4_WAY -> roundaboutRingArrows()

    RoadPieceKind.DEAD_END -> straightRoadArrows(profile)

    // These pieces already declare movement-specific arrows in the catalog.
    RoadPieceKind.MERGE_3_WAY,
    RoadPieceKind.DIVERGE_3_WAY -> emptyList()
}

private fun straightRoadArrows(profile: RoadTrafficProfile): List<RoadArrowPlacement> {
    val arrows = mutableListOf<RoadArrowPlacement>()
    val port = RoadPort.NORTH
    if (profile.isOneWayAt(port)) {
        val laneCount = profile.laneCountAt(port)
        val explicitAllocation = profile.laneAllocationByPort[port]
        if (explicitAllocation == null) {
            addStraightArrows(
                arrows = arrows,
                laneCenters = laneCenters(
                    start = RoadArrowGeometry.Center - laneCount * RoadArrowGeometry.LaneWidth / 2f,
                    count = laneCount
                ),
                y = RoadArrowGeometry.OneWayY,
                rotationDegrees = 180f
            )
        } else {
            addStraightArrows(
                arrows = arrows,
                laneCenters = laneCenters(
                    start = RoadArrowGeometry.Center -
                        explicitAllocation.leftLaneCount * RoadArrowGeometry.LaneWidth,
                    count = explicitAllocation.leftLaneCount
                ) + laneCenters(
                    start = RoadArrowGeometry.Center,
                    count = explicitAllocation.rightLaneCount
                ),
                y = RoadArrowGeometry.OneWayY,
                rotationDegrees = 180f
            )
        }
        return arrows
    }

    val southboundLanes = profile.lanesForDirectionAt(port, RoadTravelDirection.TO_SOUTH)
    val northboundLanes = profile.lanesForDirectionAt(port, RoadTravelDirection.TO_NORTH)
    addStraightArrows(
        arrows = arrows,
        laneCenters = laneCenters(
            start = RoadArrowGeometry.Center - southboundLanes * RoadArrowGeometry.LaneWidth,
            count = southboundLanes
        ),
        y = RoadArrowGeometry.ApproachY,
        rotationDegrees = 180f
    )
    addStraightArrows(
        arrows = arrows,
        laneCenters = laneCenters(
            start = RoadArrowGeometry.Center,
            count = northboundLanes
        ),
        y = RoadMapTileSize - RoadArrowGeometry.ApproachY,
        rotationDegrees = 0f
    )
    return arrows
}

private fun intersectionApproachArrows(
    localPorts: Set<RoadPort>,
    profile: RoadTrafficProfile
): List<RoadArrowPlacement> {
    val arrows = mutableListOf<RoadArrowPlacement>()
    localPorts.forEach { port ->
        when (port) {
            RoadPort.NORTH -> addStraightArrows(
                arrows,
                laneCenters(
                    RoadArrowGeometry.Center -
                        profile.lanesForDirectionAt(port, RoadTravelDirection.TO_SOUTH) *
                        RoadArrowGeometry.LaneWidth,
                    profile.lanesForDirectionAt(port, RoadTravelDirection.TO_SOUTH)
                ),
                RoadArrowGeometry.ApproachY,
                180f
            )

            RoadPort.SOUTH -> addStraightArrows(
                arrows,
                laneCenters(
                    RoadArrowGeometry.Center,
                    profile.lanesForDirectionAt(port, RoadTravelDirection.TO_NORTH)
                ),
                RoadMapTileSize - RoadArrowGeometry.ApproachY,
                0f
            )

            RoadPort.WEST -> addStraightArrows(
                arrows,
                laneCenters(
                    RoadArrowGeometry.Center,
                    horizontalApproachLaneCount(profile, port)
                ).map { center -> center },
                RoadArrowGeometry.ApproachY,
                90f,
                horizontal = true
            )

            RoadPort.EAST -> addStraightArrows(
                arrows,
                laneCenters(
                    RoadArrowGeometry.Center -
                        horizontalApproachLaneCount(profile, port) * RoadArrowGeometry.LaneWidth,
                    horizontalApproachLaneCount(profile, port)
                ),
                RoadMapTileSize - RoadArrowGeometry.ApproachY,
                270f,
                horizontal = true
            )
        }
    }
    return arrows
}

private fun horizontalApproachLaneCount(
    profile: RoadTrafficProfile,
    port: RoadPort
): Int = maxOf(1, profile.laneCountAt(port) / 2)

private fun addStraightArrows(
    arrows: MutableList<RoadArrowPlacement>,
    laneCenters: List<Float>,
    y: Float,
    rotationDegrees: Float,
    horizontal: Boolean = false
) {
    laneCenters.forEach { laneCenter ->
        arrows += RoadArrowPlacement(
            x = if (horizontal) y else laneCenter,
            y = if (horizontal) laneCenter else y,
            rotationDegrees = rotationDegrees,
            scale = RoadArrowGeometry.Scale
        )
    }
}

private fun laneCenters(start: Float, count: Int): List<Float> =
    (0 until count).map { index ->
        start + (index + 0.5f) * RoadArrowGeometry.LaneWidth
    }

private fun cornerArrows(
    profile: RoadTrafficProfile,
    mirrored: Boolean
): List<RoadArrowPlacement> {
    val centerAngle = if (mirrored) 55f else 125f
    val laneCount = maxOf(
        profile.laneCountAt(RoadPort.NORTH),
        profile.laneCountAt(if (mirrored) RoadPort.WEST else RoadPort.EAST)
    )
    val radius = cornerCenterlineRadiusForLaneCount(laneCount)
    val originX = if (mirrored) RoadArrowGeometry.Center - radius else RoadArrowGeometry.Center + radius
    val originY = RoadArrowGeometry.Center - radius
    val arrows = mutableListOf<RoadArrowPlacement>()

    // Every lane gets its own trajectory. The centerline is between the two
    // traffic directions; lane centres are half a lane away from each white
    // lane divider, so the arrows remain centred after a 2+2 or 3+3 bend.
    val lanesTowardInnerSide = maxOf(
        1,
        profile.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_NORTH)
    )
    val lanesTowardOuterSide = maxOf(
        1,
        profile.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH)
    )
    repeat(lanesTowardOuterSide) { index ->
        val laneRadius = radius + (index * 2f + 1f) * RoadArrowGeometry.LaneWidth / 2f
        arrows += centeredCurvedArrow(
            RoadCurveGeometry(
                originX = originX,
                originY = originY,
                radius = laneRadius,
                startAngleDegrees = if (mirrored) 0f else 180f,
                endAngleDegrees = 90f
            ),
            centerAngle,
            directionIsDecreasing = true
        )
    }
    repeat(lanesTowardInnerSide) { index ->
        val laneRadius = radius - (index * 2f + 1f) * RoadArrowGeometry.LaneWidth / 2f
        if (laneRadius > 0f) {
            arrows += centeredCurvedArrow(
                RoadCurveGeometry(
                    originX = originX,
                    originY = originY,
                    radius = laneRadius,
                    startAngleDegrees = if (mirrored) 0f else 180f,
                    endAngleDegrees = 90f
                ),
                centerAngle,
                directionIsDecreasing = false
            )
        }
    }
    return arrows
}

private fun roundaboutRingArrows(): List<RoadArrowPlacement> = listOf(
    curvedArrowEndingAt(
        RoadGeometryCatalog.roundaboutInnerLane,
        endAngleDegrees = 0f,
        directionIsDecreasing = true
    ),
    curvedArrowEndingAt(
        RoadGeometryCatalog.roundaboutOuterLane,
        endAngleDegrees = 0f,
        directionIsDecreasing = true
    )
)

private fun centeredCurvedArrow(
    geometry: RoadCurveGeometry,
    centerAngleDegrees: Float,
    directionIsDecreasing: Boolean
): RoadArrowPlacement {
    val halfSweep = curvedArrowSweepDegrees(geometry.radius) / 2f
    val startAngle = if (directionIsDecreasing) {
        centerAngleDegrees + halfSweep
    } else {
        centerAngleDegrees - halfSweep
    }
    val endAngle = if (directionIsDecreasing) {
        centerAngleDegrees - halfSweep
    } else {
        centerAngleDegrees + halfSweep
    }
    return curvedArrow(geometry, startAngle, endAngle)
}

private fun curvedArrowEndingAt(
    geometry: RoadCurveGeometry,
    endAngleDegrees: Float,
    directionIsDecreasing: Boolean
): RoadArrowPlacement {
    val sweep = curvedArrowSweepDegrees(geometry.radius)
    val startAngle = if (directionIsDecreasing) {
        endAngleDegrees + sweep
    } else {
        endAngleDegrees - sweep
    }
    return curvedArrow(geometry, startAngle, endAngleDegrees)
}

/** Same physical shaft length for every curve radius. */
private fun curvedArrowSweepDegrees(radius: Float): Float = Math.toDegrees(
    (RoadArrowGeometry.CurvedShaftLength / radius).toDouble()
).toFloat()

private fun curvedArrow(
    geometry: RoadCurveGeometry,
    startAngleDegrees: Float,
    endAngleDegrees: Float
): RoadArrowPlacement = RoadArrowPlacement(
    x = geometry.originX,
    y = geometry.originY,
    rotationDegrees = 0f,
    scale = RoadArrowGeometry.Scale,
    kind = RoadArrowKind.CURVED,
    curveRadius = geometry.radius,
    curveStartAngleDegrees = startAngleDegrees,
    curveEndAngleDegrees = endAngleDegrees,
    curveGeometry = geometry
)

enum class RoadPieceKind {
    STRAIGHT,
    INTERSECTION_4_WAY,
    INTERSECTION_T,
    CORNER_90,
    CORNER_90_LEFT,
    TRAFFIC_ISLAND,
    PEDESTRIAN_CROSSING,
    ROUNDABOUT_4_WAY,
    ROUNDABOUT_3_WAY,
    MERGE_3_WAY,
    DIVERGE_3_WAY,
    LANE_DROP_2_TO_1,
    LANE_GAIN_1_TO_2,
    LANE_DROP_3_TO_2,
    LANE_GAIN_2_TO_3,
    LANE_GAIN_3_TO_4,
    DEAD_END
}

/**
 * A piece definition is immutable and reusable. Its ports are expressed in
 * the unrotated orientation; an instance may rotate the definition by 90°
 * steps without changing the definition itself.
 */
data class RoadPieceDefinition(
    val id: String,
    val kind: RoadPieceKind,
    val localPorts: Set<RoadPort>,
    val trafficProfile: RoadTrafficProfile = RoadTrafficProfile(
        laneCount = 2,
        oneWay = false
    ),
    val localArrows: List<RoadArrowPlacement> =
        defaultRoadArrows(kind, localPorts, trafficProfile)
)

data class RoadPiece(
    val definition: RoadPieceDefinition,
    val cell: MapCell,
    val clockwiseQuarterTurns: Int = 0
) {
    val ports: Set<RoadPort>
        get() = definition.localPorts.map { it.rotate(clockwiseQuarterTurns) }.toSet()
}

data class RoadMap(
    val columns: Int,
    val rows: Int,
    val pieces: List<RoadPiece>,
    val routes: List<RoadRoute> = emptyList()
) {
    init {
        require(columns > 0) { "A road map must have at least one column." }
        require(rows > 0) { "A road map must have at least one row." }
    }

    fun pieceAt(cell: MapCell): RoadPiece? = pieces.firstOrNull { it.cell == cell }

    /** Returns whether every placed piece belongs to the same connected road network. */
    fun isConnected(): Boolean {
        if (pieces.isEmpty()) return true

        val piecesByCell = pieces.associateBy { it.cell }
        val visited = mutableSetOf<MapCell>()
        val pending = java.util.ArrayDeque<MapCell>()
        pending.add(pieces.first().cell)

        while (pending.isNotEmpty()) {
            val cell = pending.removeFirst()
            if (!visited.add(cell)) continue

            val piece = piecesByCell[cell] ?: continue
            piece.ports.forEach { port ->
                val neighbor = piecesByCell[cell.neighbor(port)]
                if (neighbor != null &&
                    port.opposite() in neighbor.ports &&
                    neighbor.cell !in visited
                ) {
                    pending.add(neighbor.cell)
                }
            }
        }

        return visited.size == pieces.size
    }

    fun validate(): List<RoadMapIssue> {
        val issues = mutableListOf<RoadMapIssue>()
        val occupied = mutableSetOf<MapCell>()

        pieces.forEach { piece ->
            if (piece.cell.column !in 0 until columns || piece.cell.row !in 0 until rows) {
                issues += RoadMapIssue(
                    code = RoadMapIssueCode.PIECE_OUT_OF_BOUNDS,
                    cell = piece.cell,
                    port = null,
                    message = "La pieza ${piece.definition.id} está fuera de la cuadrícula."
                )
            }
            if (!occupied.add(piece.cell)) {
                issues += RoadMapIssue(
                    code = RoadMapIssueCode.DUPLICATE_CELL,
                    cell = piece.cell,
                    port = null,
                    message = "Hay más de una pieza en la celda ${piece.cell}."
                )
            }
        }

        pieces.forEach { piece ->
            RoadPort.values().forEach { port ->
                val neighborCell = piece.cell.neighbor(port)
                if (neighborCell.column !in 0 until columns || neighborCell.row !in 0 until rows) {
                    return@forEach
                }

                val neighbor = pieceAt(neighborCell)
                val localConnected = port in piece.ports
                val neighborConnected = neighbor?.let { port.opposite() in it.ports } == true

                if (localConnected != neighborConnected) {
                    issues += RoadMapIssue(
                        code = RoadMapIssueCode.PORT_MISMATCH,
                        cell = piece.cell,
                        port = port,
                        message = "El puerto $port de ${piece.definition.id} no coincide con la pieza vecina."
                    )
                } else if (localConnected && neighbor != null) {
                    val localPort = port.rotate(-piece.clockwiseQuarterTurns)
                    val neighborPort = port.opposite().rotate(-neighbor.clockwiseQuarterTurns)
                    val localLanes = piece.definition.trafficProfile.laneCountAt(localPort)
                    val neighborLanes = neighbor.definition.trafficProfile.laneCountAt(neighborPort)
                    if (localLanes != neighborLanes) {
                        issues += RoadMapIssue(
                            code = RoadMapIssueCode.LANE_PROFILE_MISMATCH,
                            cell = piece.cell,
                            port = port,
                            message = "El puerto $port de ${piece.definition.id} no coincide en número de carriles con la pieza vecina."
                        )
                    }
                }
            }
        }

        routes.forEach { route ->
            route.steps.forEach { step ->
                val piece = pieceAt(step.cell)
                if (piece == null || step.entry !in piece.ports || step.exit !in piece.ports) {
                    issues += RoadMapIssue(
                        code = RoadMapIssueCode.ROUTE_STEP_INVALID,
                        cell = step.cell,
                        port = null,
                        message = "La ruta ${route.id} no puede atravesar la pieza en ${step.cell}."
                    )
                }
            }

            route.steps.zipWithNext().forEach { (current, next) ->
                val expectedNextCell = current.cell.neighbor(current.exit)
                val connectedToNext =
                    current.exit.opposite() == next.entry && expectedNextCell == next.cell
                if (!connectedToNext) {
                    issues += RoadMapIssue(
                        code = RoadMapIssueCode.ROUTE_STEP_INVALID,
                        cell = current.cell,
                        port = current.exit,
                        message = "La ruta ${route.id} no conecta correctamente sus pasos consecutivos."
                    )
                }
            }
        }

        return issues.distinct()
    }
}

private fun MapCell.neighbor(port: RoadPort): MapCell = when (port) {
    RoadPort.NORTH -> copy(row = row - 1)
    RoadPort.EAST -> copy(column = column + 1)
    RoadPort.SOUTH -> copy(row = row + 1)
    RoadPort.WEST -> copy(column = column - 1)
}

enum class RoadMapIssueCode {
    PIECE_OUT_OF_BOUNDS,
    DUPLICATE_CELL,
    PORT_MISMATCH,
    LANE_PROFILE_MISMATCH,
    ROUTE_STEP_INVALID
}

data class RoadMapIssue(
    val code: RoadMapIssueCode,
    val cell: MapCell,
    val port: RoadPort?,
    val message: String
)

object RoadPieceCatalog {
    private val oneLaneOneWayProfile = RoadTrafficProfile(laneCount = 1, oneWay = true)

    val straight = RoadPieceDefinition(
        id = "straight-2lane-2way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
    )

    val straightTwoWayYellowCenter = RoadPieceDefinition(
        id = "straight-2lane-2way-yellow-center",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = false,
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val straightOneWay1Lane = RoadPieceDefinition(
        id = "straight-1lane-1way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = oneLaneOneWayProfile,
        localArrows = listOf(
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center,
                y = RoadArrowGeometry.OneWayY,
                rotationDegrees = 180f,
                scale = RoadArrowGeometry.Scale
            )
        )
    )

    /** Same local piece, with its one-way flow reversed. */
    val straightOneWay1LaneReversed = RoadPieceDefinition(
        id = "straight-1lane-1way-reversed",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = oneLaneOneWayProfile,
        localArrows = listOf(
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center,
                y = RoadArrowGeometry.OneWayY,
                rotationDegrees = 0f,
                scale = RoadArrowGeometry.Scale
            )
        )
    )

    val straightTwoLaneOneWay = RoadPieceDefinition(
        id = "straight-2lane-1way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = true,
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 1),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 1)
            )
        )
    )

    val straightThreeLaneOneWay = RoadPieceDefinition(
        id = "straight-3lane-1way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 3,
            oneWay = true,
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 2),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 2)
            )
        )
    )

    val straightFourLaneOneWay = RoadPieceDefinition(
        id = "straight-4lane-1way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = true,
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 3),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 3)
            )
        )
    )

    val straightOneWay1LaneRight = RoadPieceDefinition(
        id = "straight-1lane-1way-right-aligned",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 1,
            oneWay = true,
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(0, 1),
                RoadPort.SOUTH to RoadLaneSideAllocation(0, 1)
            )
        )
    )

    val straightOneLaneEachDirection = RoadPieceDefinition(
        id = "straight-1lane-each-direction",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val straightTwoLanesEachDirection = RoadPieceDefinition(
        id = "straight-2lanes-each-direction",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Two-way straight with one lane to the south and two to the north. */
    val straightOnePlusTwoLanes = RoadPieceDefinition(
        id = "straight-1plus2-lanes-2way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 3,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Two-way straight with three lanes to the south and two to the north. */
    val straightThreePlusTwoLanes = RoadPieceDefinition(
        id = "straight-3plus2-lanes-2way",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 5,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 3
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 3
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val deadEnd2Lane2Way = RoadPieceDefinition(
        id = "dead-end-2lane-2way",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 2, oneWay = false)
    )

    val deadEnd4Lane2Way = RoadPieceDefinition(
        id = "dead-end-4lane-2way",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 4, oneWay = false)
    )

    val deadEnd6Lane2Way = RoadPieceDefinition(
        id = "dead-end-6lane-2way",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 6, oneWay = false)
    )

    val deadEnd1LaneOneWay = RoadPieceDefinition(
        id = "dead-end-1lane-1way",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 1, oneWay = true)
    )

    /** One-way terminal whose local arrow points toward its NORTH port. */
    val deadEnd1LaneOneWayReversed = RoadPieceDefinition(
        id = "dead-end-1lane-1way-reversed",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 1, oneWay = true),
        localArrows = listOf(
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center,
                y = RoadArrowGeometry.OneWayY,
                rotationDegrees = 0f,
                scale = RoadArrowGeometry.Scale
            )
        )
    )

    val deadEnd2LaneOneWay = RoadPieceDefinition(
        id = "dead-end-2lane-1way",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 2, oneWay = true)
    )

    val deadEnd4LaneOneWay = RoadPieceDefinition(
        id = "dead-end-4lane-1way",
        kind = RoadPieceKind.DEAD_END,
        localPorts = setOf(RoadPort.NORTH),
        trafficProfile = RoadTrafficProfile(laneCount = 4, oneWay = true)
    )

    val intersection4Way = RoadPieceDefinition(
        id = "intersection-4way",
        kind = RoadPieceKind.INTERSECTION_4_WAY,
        localPorts = RoadPort.values().toSet()
    )

    val intersection4Way2Lane2WayYellowCenter = RoadPieceDefinition(
        id = "intersection-4way-2lane-2way-yellow-center",
        kind = RoadPieceKind.INTERSECTION_4_WAY,
        localPorts = RoadPort.values().toSet(),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = false,
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Four-way junction with a one-lane incoming northern source. */
    val intersection4WayNorthSource = RoadPieceDefinition(
        id = "intersection-4way-north-one-way-source",
        kind = RoadPieceKind.INTERSECTION_4_WAY,
        localPorts = RoadPort.values().toSet(),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.NORTH to 1),
            oneWayByPort = mapOf(RoadPort.NORTH to true),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val intersection4Way4Lane2Way = RoadPieceDefinition(
        id = "intersection-4way-4lane-2way",
        kind = RoadPieceKind.INTERSECTION_4_WAY,
        localPorts = RoadPort.values().toSet(),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            lanesByTravelDirectionByPort = RoadPort.values().associateWith {
                mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            },
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val intersectionT4Lane2Way = RoadPieceDefinition(
        id = "intersection-t-4lane-2way",
        kind = RoadPieceKind.INTERSECTION_T,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            lanesByTravelDirectionByPort = RoadPort.values().associateWith {
                mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            },
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val intersectionT = RoadPieceDefinition(
        id = "intersection-t",
        kind = RoadPieceKind.INTERSECTION_T,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST)
    )

    /** T junction whose eastern arm is a one-lane one-way exit. */
    val intersectionTEastExit = RoadPieceDefinition(
        id = "intersection-t-east-one-way-exit",
        kind = RoadPieceKind.INTERSECTION_T,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.EAST to 1),
            oneWayByPort = mapOf(RoadPort.EAST to true),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val intersectionT3Lane2Way = RoadPieceDefinition(
        id = "intersection-t-3lane-2way",
        kind = RoadPieceKind.INTERSECTION_T,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = twoWayIntersectionProfile(laneCount = 3)
    )

    val intersectionT5Lane2Way = RoadPieceDefinition(
        id = "intersection-t-5lane-2way",
        kind = RoadPieceKind.INTERSECTION_T,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = twoWayIntersectionProfile(laneCount = 5)
    )

    val intersectionT6Lane2Way = RoadPieceDefinition(
        id = "intersection-t-6lane-2way",
        kind = RoadPieceKind.INTERSECTION_T,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = twoWayIntersectionProfile(laneCount = 6)
    )

    val corner90 = RoadPieceDefinition(
        id = "corner-90",
        kind = RoadPieceKind.CORNER_90,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST)
    )

    val corner90Left = RoadPieceDefinition(
        id = "corner-90-left",
        kind = RoadPieceKind.CORNER_90_LEFT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.WEST)
    )

    /** Three lanes per direction through a 90-degree right-hand curve. */
    val corner90ThreeLanesEachDirection = RoadPieceDefinition(
        id = "corner-90-3lanes-each-direction",
        kind = RoadPieceKind.CORNER_90,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 6,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 3,
                    RoadTravelDirection.TO_SOUTH to 3
                ),
                RoadPort.EAST to mapOf(
                    RoadTravelDirection.TO_NORTH to 3,
                    RoadTravelDirection.TO_SOUTH to 3
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Two lanes per direction through a 90-degree right-hand curve. */
    val corner90TwoLanesEachDirection = RoadPieceDefinition(
        id = "corner-90-2lanes-each-direction",
        kind = RoadPieceKind.CORNER_90,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.EAST to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Two lanes per direction through a 90-degree left-hand curve. */
    val corner90LeftTwoLanesEachDirection = RoadPieceDefinition(
        id = "corner-90-left-2lanes-each-direction",
        kind = RoadPieceKind.CORNER_90_LEFT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.WEST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.WEST to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val trafficIsland2Way = RoadPieceDefinition(
        id = "traffic-island-2way",
        kind = RoadPieceKind.TRAFFIC_ISLAND,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH)
    )

    val pedestrianCrossing2Way = RoadPieceDefinition(
        id = "pedestrian-crossing-2way",
        kind = RoadPieceKind.PEDESTRIAN_CROSSING,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val pedestrianCrossing4Lane2Way = RoadPieceDefinition(
        id = "pedestrian-crossing-4lane-2way",
        kind = RoadPieceKind.PEDESTRIAN_CROSSING,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val straightThreeLanesEachDirection = RoadPieceDefinition(
        id = "straight-3lanes-each-direction",
        kind = RoadPieceKind.STRAIGHT,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 6,
            oneWay = false,
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 3,
                    RoadTravelDirection.TO_SOUTH to 3
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 3,
                    RoadTravelDirection.TO_SOUTH to 3
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val roundabout4Way = RoadPieceDefinition(
        id = "roundabout-4way",
        kind = RoadPieceKind.ROUNDABOUT_4_WAY,
        localPorts = RoadPort.values().toSet(),
        trafficProfile = RoadTrafficProfile(laneCount = 2, oneWay = true)
    )

    val roundabout3Way = RoadPieceDefinition(
        id = "roundabout-3way",
        kind = RoadPieceKind.ROUNDABOUT_3_WAY,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = RoadTrafficProfile(laneCount = 2, oneWay = true)
    )

    /** Two lanes per direction on the through arms and one-lane west exit. */
    val roundabout3WayTwoLanesEachDirection = RoadPieceDefinition(
        id = "roundabout-3way-2lanes-each-direction",
        kind = RoadPieceKind.ROUNDABOUT_3_WAY,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = true,
            laneCountByPort = mapOf(RoadPort.WEST to 1)
        )
    )

    /** Four-arm roundabout with two lanes per direction on every arm. */
    val roundabout4WayTwoLanesEachDirection = RoadPieceDefinition(
        id = "roundabout-4way-2lanes-each-direction",
        kind = RoadPieceKind.ROUNDABOUT_4_WAY,
        localPorts = RoadPort.values().toSet(),
        trafficProfile = RoadTrafficProfile(laneCount = 4, oneWay = true)
    )

    val merge3Way = RoadPieceDefinition(
        id = "merge-3way-2plus1",
        kind = RoadPieceKind.MERGE_3_WAY,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH, RoadPort.EAST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 3,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.NORTH to 2,
                RoadPort.SOUTH to 2,
                RoadPort.EAST to 1
            ),
            oneWayByPort = mapOf(RoadPort.EAST to true)
        ),
        localArrows = listOf(
            RoadArrowPlacement(
                x = 587f,
                y = 280f,
                rotationDegrees = 0f,
                scale = RoadArrowGeometry.Scale
            ),
            RoadArrowPlacement(
                x = 437f,
                y = 760f,
                rotationDegrees = 180f,
                scale = RoadArrowGeometry.Scale
            ),
            curvedArrowEndingAt(
                RoadGeometryCatalog.mergeRamp,
                endAngleDegrees = -120f,
                directionIsDecreasing = true
            )
        )
    )

    val diverge3Way = RoadPieceDefinition(
        id = "diverge-3way-2plus1",
        kind = RoadPieceKind.DIVERGE_3_WAY,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH, RoadPort.EAST),
        trafficProfile = RoadTrafficProfile(
            laneCount = 3,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.NORTH to 2,
                RoadPort.SOUTH to 2,
                RoadPort.EAST to 1
            ),
            oneWayByPort = mapOf(RoadPort.EAST to true)
        ),
        localArrows = listOf(
            RoadArrowPlacement(
                x = 587f,
                y = 280f,
                rotationDegrees = 0f,
                scale = RoadArrowGeometry.Scale
            ),
            RoadArrowPlacement(
                x = 437f,
                y = 760f,
                rotationDegrees = 180f,
                scale = RoadArrowGeometry.Scale
            ),
            curvedArrowEndingAt(
                RoadGeometryCatalog.divergeRamp,
                endAngleDegrees = -108f,
                directionIsDecreasing = false
            )
        )
    )

    val laneDrop2To1 = RoadPieceDefinition(
        id = "lane-drop-2plus2-to-1plus2",
        kind = RoadPieceKind.LANE_DROP_2_TO_1,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.SOUTH to 3),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Both directions reduce from two lanes to one on the same branch. */
    val laneDropTwoEachDirectionToOne = RoadPieceDefinition(
        id = "lane-drop-2plus2-to-1plus1",
        kind = RoadPieceKind.LANE_DROP_2_TO_1,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.SOUTH to 2),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** A two-lane-per-direction approach tapering to L1 on a T branch. */
    val laneDropTwoEachDirectionToOneWithEastBranch = RoadPieceDefinition(
        id = "lane-drop-2plus2-to-1plus1-with-east-branch",
        kind = RoadPieceKind.LANE_DROP_2_TO_1,
        localPorts = setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.EAST to 2,
                RoadPort.SOUTH to 2
            ),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.EAST to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID,
            laneDividerPattern = RoadLaneDividerPattern.WHITE_DASHED
        ),
        localArrows = listOf(
            // The outer northbound lane is absorbed by the taper.  It has no
            // valid movement after the merge, so it must not receive an arrow.
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center - 0.5f * RoadArrowGeometry.LaneWidth,
                y = RoadArrowGeometry.ApproachY,
                rotationDegrees = 180f,
                scale = RoadArrowGeometry.Scale
            ),
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center + 0.5f * RoadArrowGeometry.LaneWidth,
                // The continuation arrow belongs after the taper, in the
                // surviving northbound lane; the upstream junction has no
                // arrow for this movement.
                y = RoadArrowGeometry.LaneDropSourceArrowY,
                rotationDegrees = 0f,
                scale = RoadArrowGeometry.Scale
            ),
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center * 2f - RoadArrowGeometry.ApproachY,
                y = RoadArrowGeometry.Center - 0.5f * RoadArrowGeometry.LaneWidth,
                rotationDegrees = 270f,
                scale = RoadArrowGeometry.Scale
            )
        )
    )

    /** Mirrored branch companion for the same approved lane-drop geometry. */
    val laneDropTwoEachDirectionToOneWithWestBranch = RoadPieceDefinition(
        id = "lane-drop-2plus2-to-1plus1-with-west-branch",
        kind = RoadPieceKind.LANE_DROP_2_TO_1,
        localPorts = setOf(RoadPort.NORTH, RoadPort.WEST, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.WEST to 2,
                RoadPort.SOUTH to 2
            ),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.WEST to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID,
            laneDividerPattern = RoadLaneDividerPattern.WHITE_DASHED
        ),
        localArrows = listOf(
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center - 0.5f * RoadArrowGeometry.LaneWidth,
                y = RoadArrowGeometry.ApproachY,
                rotationDegrees = 180f,
                scale = RoadArrowGeometry.Scale
            ),
            RoadArrowPlacement(
                x = RoadArrowGeometry.Center + 0.5f * RoadArrowGeometry.LaneWidth,
                y = RoadArrowGeometry.LaneDropSourceArrowY,
                rotationDegrees = 0f,
                scale = RoadArrowGeometry.Scale
            ),
            RoadArrowPlacement(
                x = RoadArrowGeometry.ApproachY,
                y = RoadArrowGeometry.Center + 0.5f * RoadArrowGeometry.LaneWidth,
                rotationDegrees = 90f,
                scale = RoadArrowGeometry.Scale
            )
        )
    )

    val laneGain1To2 = RoadPieceDefinition(
        id = "lane-gain-1plus2-to-2plus2",
        kind = RoadPieceKind.LANE_GAIN_1_TO_2,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.NORTH to 3),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Both directions gain a lane: one lane each becomes two lanes each. */
    val laneGainOneEachDirectionToTwo = RoadPieceDefinition(
        id = "lane-gain-1plus1-to-2plus2",
        kind = RoadPieceKind.LANE_GAIN_1_TO_2,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.NORTH to 2),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 1,
                    RoadTravelDirection.TO_SOUTH to 1
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val laneDrop3To2 = RoadPieceDefinition(
        id = "lane-drop-3plus2-to-2plus2",
        kind = RoadPieceKind.LANE_DROP_3_TO_2,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 5,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.SOUTH to 4
            ),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 3
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val laneDrop3EachDirectionTo2 = RoadPieceDefinition(
        id = "lane-drop-3plus3-to-2plus2",
        kind = RoadPieceKind.LANE_DROP_3_TO_2,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 6,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.SOUTH to 4
            ),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 3,
                    RoadTravelDirection.TO_SOUTH to 3
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val laneGain2To3 = RoadPieceDefinition(
        id = "lane-gain-2plus2-to-3plus2",
        kind = RoadPieceKind.LANE_GAIN_2_TO_3,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 5,
            oneWay = false,
            laneCountByPort = mapOf(
                RoadPort.NORTH to 4
            ),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 3
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    /** Both directions gain a lane: two lanes each become three lanes each. */
    val laneGainTwoEachDirectionToThree = RoadPieceDefinition(
        id = "lane-gain-2plus2-to-3plus3",
        kind = RoadPieceKind.LANE_GAIN_2_TO_3,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 6,
            oneWay = false,
            laneCountByPort = mapOf(RoadPort.NORTH to 4),
            lanesByTravelDirectionByPort = mapOf(
                RoadPort.NORTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 2,
                    RoadTravelDirection.TO_SOUTH to 2
                ),
                RoadPort.SOUTH to mapOf(
                    RoadTravelDirection.TO_NORTH to 3,
                    RoadTravelDirection.TO_SOUTH to 3
                )
            ),
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    )

    val oneWayLaneDrop2To1 = RoadPieceDefinition(
        id = "one-way-lane-drop-2-to-1",
        kind = RoadPieceKind.LANE_DROP_2_TO_1,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = true,
            laneCountByPort = mapOf(RoadPort.SOUTH to 1),
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 1),
                RoadPort.SOUTH to RoadLaneSideAllocation(0, 1)
            )
        )
    )

    val oneWayLaneGain1To2 = RoadPieceDefinition(
        id = "one-way-lane-gain-1-to-2",
        kind = RoadPieceKind.LANE_GAIN_1_TO_2,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 2,
            oneWay = true,
            laneCountByPort = mapOf(RoadPort.NORTH to 1),
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(0, 1),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 1)
            )
        )
    )

    val oneWayLaneDrop3To2 = RoadPieceDefinition(
        id = "one-way-lane-drop-3-to-2",
        kind = RoadPieceKind.LANE_DROP_3_TO_2,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 3,
            oneWay = true,
            laneCountByPort = mapOf(RoadPort.SOUTH to 2),
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 2),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 1)
            )
        )
    )

    val oneWayLaneGain2To3 = RoadPieceDefinition(
        id = "one-way-lane-gain-2-to-3",
        kind = RoadPieceKind.LANE_GAIN_2_TO_3,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 3,
            oneWay = true,
            laneCountByPort = mapOf(RoadPort.NORTH to 2),
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 1),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 2)
            )
        )
    )

    val oneWayLaneGain3To4 = RoadPieceDefinition(
        id = "one-way-lane-gain-3-to-4",
        kind = RoadPieceKind.LANE_GAIN_3_TO_4,
        localPorts = setOf(RoadPort.NORTH, RoadPort.SOUTH),
        trafficProfile = RoadTrafficProfile(
            laneCount = 4,
            oneWay = true,
            laneCountByPort = mapOf(RoadPort.NORTH to 3),
            laneAllocationByPort = mapOf(
                RoadPort.NORTH to RoadLaneSideAllocation(1, 2),
                RoadPort.SOUTH to RoadLaneSideAllocation(1, 3)
            )
        )
    )

    private fun twoWayIntersectionProfile(laneCount: Int): RoadTrafficProfile {
        val lanesToNorth = laneCount / 2
        val lanesToSouth = laneCount - lanesToNorth
        return RoadTrafficProfile(
            laneCount = laneCount,
            oneWay = false,
            lanesByTravelDirectionByPort = RoadPort.values().associateWith {
                mapOf(
                    RoadTravelDirection.TO_NORTH to lanesToNorth,
                    RoadTravelDirection.TO_SOUTH to lanesToSouth
                )
            },
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )
    }
}

/** Shared model constant for arrow placement without depending on Compose UI. */
internal object RoadArrowGeometry {
    const val Center = 512f
    const val LaneWidth = 150f
    const val ApproachY = 230f
    const val OneWayY = 720f
    const val LaneDropSourceArrowY = 932f
    const val Scale = .72f
    const val CurvedShaftLength = 108f
}

/**
 * Radius used by every rendered 90-degree bend. Wider carriageways need a
 * larger centreline radius; otherwise their inner boundary becomes negative
 * and the bend silently collapses into a narrower road.
 */
internal fun cornerCenterlineRadiusForLaneCount(laneCount: Int): Float =
    maxOf(256f, laneCount * RoadArrowGeometry.LaneWidth / 2f + 40f)
