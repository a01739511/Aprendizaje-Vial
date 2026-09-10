package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Small, deterministic scenes used for visual review and renderer tests. */
object RoadMapScenes {
    /**
     * Union 01: one four-way junction plus one straight continuation per
     * side. The scene is intentionally independent from the final city map.
     */
    val union01FourWay = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(0, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(1, 1))
        )
    )

    /** Union 02: a horizontal main road with a northern T approach. */
    val union02TIntersection = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(0, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(1, 1))
        )
    )

    /** Union 03: a 90-degree bend from the northern arm to the eastern arm. */
    val union03Corner90 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.corner90, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1), clockwiseQuarterTurns = 1)
        ),
        routes = listOf(
            RoadRoute(
                id = "union-03-main-route",
                steps = listOf(
                    RoadRouteStep(MapCell(1, 0), RoadPort.NORTH, RoadPort.SOUTH),
                    RoadRouteStep(MapCell(1, 1), RoadPort.NORTH, RoadPort.EAST),
                    RoadRouteStep(MapCell(2, 1), RoadPort.WEST, RoadPort.EAST)
                )
            )
        )
    )

    /** Union 04: the same bend rotated 90 degrees, from east to south. */
    val union04RotatedCorner90 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.corner90, MapCell(1, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2))
        ),
        routes = listOf(
            RoadRoute(
                id = "union-04-rotated-route",
                steps = listOf(
                    RoadRouteStep(MapCell(2, 1), RoadPort.EAST, RoadPort.WEST),
                    RoadRouteStep(MapCell(1, 1), RoadPort.EAST, RoadPort.SOUTH),
                    RoadRouteStep(MapCell(1, 2), RoadPort.NORTH, RoadPort.SOUTH)
                )
            )
        )
    )

    /** Union 05: a four-arm, two-lane circulating roadway with a central island. */
    val union05Roundabout4Way = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(0, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.roundabout4Way, MapCell(1, 1))
        )
    )

    /** Union 06: a one-lane, one-way lateral ramp joining a two-way main road. */
    val union06LateralMerge = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2)),
            RoadPiece(RoadPieceCatalog.straightOneWay1Lane, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.merge3Way, MapCell(1, 1))
        )
    )

    /** Union 07: a one-lane, one-way lateral exit from the two-way main road. */
    val union07LateralDiverge = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2)),
            RoadPiece(
                RoadPieceCatalog.straightOneWay1LaneReversed,
                MapCell(2, 1),
                clockwiseQuarterTurns = 1
            ),
            RoadPiece(RoadPieceCatalog.diverge3Way, MapCell(1, 1))
        ),
        routes = listOf(
            RoadRoute(
                id = "union-07-exit-route",
                steps = listOf(
                    RoadRouteStep(MapCell(1, 0), RoadPort.NORTH, RoadPort.SOUTH),
                    RoadRouteStep(MapCell(1, 1), RoadPort.NORTH, RoadPort.EAST),
                    RoadRouteStep(MapCell(2, 1), RoadPort.WEST, RoadPort.EAST)
                )
            )
        )
    )

    /** Union 08: a two-lane road ending with a terminal cap. */
    val union08DeadEnd = RoadMap(
        columns = 3,
        rows = 2,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(1, 1))
        )
    )

    /** Union 09: a two-lane circulating roadway with three cardinal arms. */
    val union09Roundabout3Way = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(0, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.roundabout3Way, MapCell(1, 1))
        )
    )

    /** Union 10: one direction drops from two lanes to one; the other stays at two. */
    val union10LaneDrop2To1 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.laneDrop2To1, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightOnePlusTwoLanes, MapCell(1, 2))
        )
    )

    /** Union 11: one direction gains a lane; the other stays at two. */
    val union11LaneGain1To2 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightOnePlusTwoLanes, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.laneGain1To2, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2))
        )
    )

    /** Union 12: a three-lane direction drops to two; the opposite stays at two. */
    val union12LaneDrop3To2 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.laneDrop3To2, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightThreePlusTwoLanes, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2))
        )
    )

    /** Union 13: a two-lane direction gains a third; the opposite stays at two. */
    val union13LaneGain2To3 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.laneGain2To3, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightThreePlusTwoLanes, MapCell(1, 2))
        )
    )

    /** Union 14: a one-way two-lane road narrows to one continuing lane. */
    val union14OneWayLaneDrop2To1 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLaneOneWay, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.oneWayLaneDrop2To1, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightOneWay1LaneRight, MapCell(1, 2))
        )
    )

    /** Union 15: a one-way one-lane road expands to two continuing lanes. */
    val union15OneWayLaneGain1To2 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightOneWay1LaneRight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.oneWayLaneGain1To2, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoLaneOneWay, MapCell(1, 2))
        )
    )

    /** Union 16: a one-way three-lane road narrows to two lanes. */
    val union16OneWayLaneDrop3To2 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightThreeLaneOneWay, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.oneWayLaneDrop3To2, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoLaneOneWay, MapCell(1, 2))
        )
    )

    /** Union 17: a one-way two-lane road expands to three lanes. */
    val union17OneWayLaneGain2To3 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLaneOneWay, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.oneWayLaneGain2To3, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightThreeLaneOneWay, MapCell(1, 2))
        )
    )

    /** Union 18: a one-way three-lane road expands to four lanes. */
    val union18OneWayLaneGain3To4 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightThreeLaneOneWay, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.oneWayLaneGain3To4, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightFourLaneOneWay, MapCell(1, 2))
        )
    )

    /** Union 19: a central traffic island on a two-way road. */
    val union19TrafficIsland = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.trafficIsland2Way, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2))
        )
    )

    /** Union 20: a zebra crossing across a two-way road. */
    val union20PedestrianCrossing = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing2Way, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 2))
        )
    )

    /** Union 21: a 90-degree bend from the northern arm to the western arm. */
    val union21LeftCorner90 = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.corner90Left, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(0, 1), clockwiseQuarterTurns = 1)
        ),
        routes = listOf(
            RoadRoute(
                id = "union-21-left-corner-route",
                steps = listOf(
                    RoadRouteStep(MapCell(1, 0), RoadPort.NORTH, RoadPort.SOUTH),
                    RoadRouteStep(MapCell(1, 1), RoadPort.NORTH, RoadPort.WEST),
                    RoadRouteStep(MapCell(0, 1), RoadPort.EAST, RoadPort.WEST)
                )
            )
        )
    )

    /** Union 22: a four-lane two-way road, two lanes in each direction. */
    val union22FourLaneTwoWayStraight = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2))
        )
    )

    /** Union 23: a pedestrian crossing across a four-lane two-way road. */
    val union23FourLanePedestrianCrossing = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing4Lane2Way, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2))
        )
    )

    /** Union 24: a four-arm intersection with two lanes per direction. */
    val union24FourWayFourLane = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2)),
            RoadPiece(
                RoadPieceCatalog.straightTwoLanesEachDirection,
                MapCell(0, 1),
                clockwiseQuarterTurns = 1
            ),
            RoadPiece(
                RoadPieceCatalog.straightTwoLanesEachDirection,
                MapCell(2, 1),
                clockwiseQuarterTurns = 1
            ),
            RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(1, 1))
        )
    )

    /** Union 25: a four-lane T intersection without a southern arm. */
    val union25FourLaneTIntersection = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 0)),
            RoadPiece(
                RoadPieceCatalog.straightTwoLanesEachDirection,
                MapCell(0, 1),
                clockwiseQuarterTurns = 1
            ),
            RoadPiece(
                RoadPieceCatalog.straightTwoLanesEachDirection,
                MapCell(2, 1),
                clockwiseQuarterTurns = 1
            ),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(1, 1))
        )
    )

    /** Union 26: a six-lane two-way road, three lanes in each direction. */
    val union26SixLaneTwoWayStraight = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightThreeLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.straightThreeLanesEachDirection, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightThreeLanesEachDirection, MapCell(1, 2))
        )
    )

    /** Union 27: a six-to-four lane two-way transition. */
    val union27SixToFourLaneDrop = RoadMap(
        columns = 3,
        rows = 3,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightThreeLanesEachDirection, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.laneDrop3EachDirectionTo2, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2))
        )
    )

    /** Union 28: a two-by-two urban grid of connected four-way junctions. */
    val union28UrbanGrid2x2 = RoadMap(
        columns = 5,
        rows = 5,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.intersection4Way2Lane2WayYellowCenter, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(1, 2)),
            RoadPiece(RoadPieceCatalog.intersection4Way2Lane2WayYellowCenter, MapCell(1, 3)),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(1, 4)),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(3, 0)),
            RoadPiece(RoadPieceCatalog.intersection4Way2Lane2WayYellowCenter, MapCell(3, 1)),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(3, 2)),
            RoadPiece(RoadPieceCatalog.intersection4Way2Lane2WayYellowCenter, MapCell(3, 3)),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(3, 4)),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(0, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(2, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(4, 1), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(0, 3), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(2, 3), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.straightTwoWayYellowCenter, MapCell(4, 3), clockwiseQuarterTurns = 1)
        )
    )

    /** Union 29: a dense 2x2 neighborhood with mixed road topologies. */
    val union29CompactMixedNeighborhood = RoadMap(
        columns = 2,
        rows = 2,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.corner90, MapCell(0, 0), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.roundabout3Way, MapCell(0, 1)),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(1, 1))
        )
    )

    /** Union 30: a dense three-node neighborhood with repeated short joins. */
    val union30DenseMixedNeighborhood = RoadMap(
        columns = 3,
        rows = 2,
        pieces = listOf(
            RoadPiece(RoadPieceCatalog.corner90, MapCell(0, 0), clockwiseQuarterTurns = 1),
            RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(1, 0)),
            RoadPiece(RoadPieceCatalog.corner90, MapCell(2, 0), clockwiseQuarterTurns = 2),
            RoadPiece(RoadPieceCatalog.roundabout3Way, MapCell(0, 1)),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.roundabout3Way, MapCell(2, 1))
        )
    )

    /**
     * Union 31: a connected city-scale showcase containing every reusable
     * road family. The lower arterial is the spine that joins the central
     * neighborhood, the lane-transition corridors and the four-lane district.
     */
    val union31GiantCityShowcase = RoadMap(
        columns = 26,
        rows = 11,
        pieces = listOf(
            // Compact central boulevard and its continuous eastern feeder.
            horizontalPiece(RoadPieceCatalog.straightTwoWayYellowCenter, 0, 5),
            RoadPiece(RoadPieceCatalog.roundabout4Way, MapCell(1, 5)),
            RoadPiece(
                RoadPieceCatalog.intersection4Way2Lane2WayYellowCenter,
                MapCell(2, 5)
            ),
            horizontalPiece(RoadPieceCatalog.pedestrianCrossing2Way, 3, 5),
            RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(4, 5)),
            horizontalPiece(RoadPieceCatalog.trafficIsland2Way, 5, 5),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(6, 5)),
            RoadPiece(RoadPieceCatalog.roundabout3Way, MapCell(7, 5)),
            horizontalPiece(RoadPieceCatalog.straight, 8, 5),
            horizontalPiece(RoadPieceCatalog.straight, 9, 5),
            RoadPiece(RoadPieceCatalog.corner90, MapCell(10, 5), 2),
            RoadPiece(RoadPieceCatalog.straight, MapCell(10, 6)),
            RoadPiece(
                RoadPieceCatalog.laneGainOneEachDirectionToTwo,
                MapCell(10, 7)
            ),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(10, 8)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(10, 9)),

            // The central neighborhood: short service roads, crossings,
            // islands and a connected merge/diverge pair.
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(1, 0), 2),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 1)),
            RoadPiece(RoadPieceCatalog.trafficIsland2Way, MapCell(1, 2)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing2Way, MapCell(1, 3)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 4)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 6)),
            RoadPiece(RoadPieceCatalog.merge3Way, MapCell(1, 7)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(1, 8)),

            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(2, 0), 2),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 1)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing2Way, MapCell(2, 2)),
            RoadPiece(RoadPieceCatalog.trafficIsland2Way, MapCell(2, 3)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 4)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(2, 6)),
            RoadPiece(RoadPieceCatalog.diverge3Way, MapCell(2, 7), 2),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(2, 8)),

            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(4, 0), 2),
            RoadPiece(RoadPieceCatalog.straight, MapCell(4, 1)),
            RoadPiece(RoadPieceCatalog.trafficIsland2Way, MapCell(4, 2)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing2Way, MapCell(4, 3)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(4, 4)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(4, 6)),
            RoadPiece(RoadPieceCatalog.trafficIsland2Way, MapCell(4, 7)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(4, 8)),

            // A compact local street with both 90-degree curve orientations.
            RoadPiece(RoadPieceCatalog.corner90, MapCell(6, 3), 1),
            RoadPiece(RoadPieceCatalog.straightOneLaneEachDirection, MapCell(6, 4)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(7, 4)),
            RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(7, 3)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(7, 2)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing2Way, MapCell(7, 1)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(7, 0), 2),
            RoadPiece(RoadPieceCatalog.corner90Left, MapCell(8, 3)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(8, 2)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(8, 1)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(8, 0), 2),

            // The connected lower arterial. Intersections and T pieces at
            // both ends keep the spine open only where another road exists.
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(10, 10), 1),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 15, 10),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 16, 10),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 19, 10),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 21, 10),

            // Four-lane district connected to the spine through column 22.
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(21, 4), 1),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 23, 4),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 25, 4),
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(24, 0), 2),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(24, 1)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing4Lane2Way, MapCell(24, 2)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(24, 3)),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(24, 4))
        ) +
            // Two-way transitions joined by matching three-, five- and
            // four-lane junctions, all ultimately feeding the lower arterial.
            verticalColumn(
                11,
                listOf(
                    RoadPieceCatalog.straightTwoLanesEachDirection,
                    RoadPieceCatalog.laneDrop2To1,
                    RoadPieceCatalog.intersectionT3Lane2Way,
                    RoadPieceCatalog.straightOnePlusTwoLanes,
                    RoadPieceCatalog.laneGain1To2
                ) + repeated(RoadPieceCatalog.straightTwoLanesEachDirection, 5),
                rotations = mapOf(2 to 1)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(11, 10))) +
            verticalColumn(
                12,
                listOf(
                    RoadPieceCatalog.straightOnePlusTwoLanes,
                    RoadPieceCatalog.straightOnePlusTwoLanes,
                    RoadPieceCatalog.intersectionT3Lane2Way,
                    RoadPieceCatalog.laneGain1To2
                ) + repeated(RoadPieceCatalog.straightTwoLanesEachDirection, 6),
                rotations = mapOf(2 to 3)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(12, 10))) +
            verticalColumn(
                13,
                listOf(
                    RoadPieceCatalog.straightThreePlusTwoLanes,
                    RoadPieceCatalog.straightThreePlusTwoLanes,
                    RoadPieceCatalog.intersectionT5Lane2Way,
                    RoadPieceCatalog.laneDrop3To2
                ) + repeated(RoadPieceCatalog.straightTwoLanesEachDirection, 6),
                rotations = mapOf(2 to 1)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(13, 10))) +
            verticalColumn(
                14,
                listOf(
                    RoadPieceCatalog.straightTwoLanesEachDirection,
                    RoadPieceCatalog.laneGain2To3,
                    RoadPieceCatalog.intersectionT5Lane2Way,
                    RoadPieceCatalog.straightThreePlusTwoLanes
                ) + repeated(RoadPieceCatalog.straightThreePlusTwoLanes, 5) +
                    listOf(RoadPieceCatalog.laneDrop3To2),
                rotations = mapOf(2 to 3)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(14, 10))) +
            // One-way lane changes form a connected inbound/outbound district.
            verticalColumn(
                17,
                listOf(
                    RoadPieceCatalog.straightTwoLaneOneWay,
                    RoadPieceCatalog.oneWayLaneDrop2To1,
                    RoadPieceCatalog.straightOneWay1Lane,
                    RoadPieceCatalog.oneWayLaneGain1To2,
                    RoadPieceCatalog.straightTwoLaneOneWay,
                    RoadPieceCatalog.oneWayLaneGain2To3,
                    RoadPieceCatalog.straightThreeLaneOneWay,
                    RoadPieceCatalog.oneWayLaneGain3To4
                ) + repeated(RoadPieceCatalog.straightFourLaneOneWay, 2)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(17, 10))) +
            verticalColumn(
                18,
                listOf(
                    RoadPieceCatalog.straightThreeLaneOneWay,
                    RoadPieceCatalog.oneWayLaneDrop3To2,
                    RoadPieceCatalog.straightTwoLaneOneWay,
                    RoadPieceCatalog.oneWayLaneGain2To3,
                    RoadPieceCatalog.straightThreeLaneOneWay,
                    RoadPieceCatalog.oneWayLaneGain3To4
                ) + repeated(RoadPieceCatalog.straightFourLaneOneWay, 4)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(18, 10))) +
            // The six-lane branch includes a symmetric expansion and reduction.
            verticalColumn(
                20,
                listOf(
                    RoadPieceCatalog.straightTwoLanesEachDirection,
                    RoadPieceCatalog.laneGainTwoEachDirectionToThree,
                    RoadPieceCatalog.intersectionT6Lane2Way,
                    RoadPieceCatalog.laneDrop3EachDirectionTo2
                ) + repeated(RoadPieceCatalog.straightTwoLanesEachDirection, 6),
                rotations = mapOf(2 to 3)
            ) +
            listOf(RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(20, 10))) +
            listOf(
                RoadPiece(RoadPieceCatalog.deadEnd6Lane2Way, MapCell(19, 2), 1)
            ) +
            // Four-lane spine continuation through the existing district.
            verticalColumn(
                22,
                listOf(
                    RoadPieceCatalog.straightTwoLanesEachDirection,
                    RoadPieceCatalog.straightTwoLanesEachDirection,
                    RoadPieceCatalog.pedestrianCrossing4Lane2Way,
                    RoadPieceCatalog.straightTwoLanesEachDirection,
                    RoadPieceCatalog.intersection4Way4Lane2Way
                ) + repeated(RoadPieceCatalog.straightTwoLanesEachDirection, 5) +
                    listOf(RoadPieceCatalog.intersectionT4Lane2Way)
            )
    )

    /**
     * Union 32: organic connected city layout.
     *
     * The previous giant showcase was useful as a catalog but visually read
     * as parallel test strips. This scene is the production review layout:
     * one connected network, short blocks, irregular branches and transitions
     * embedded between actual junctions.
     */
    val union32OrganicConnectedCity = RoadMap(
        columns = 20,
        rows = 15,
        pieces = listOf(
            // Central neighborhood: compact boulevard with varied nodes.
            horizontalPiece(RoadPieceCatalog.straightTwoWayYellowCenter, 0, 7),
            RoadPiece(RoadPieceCatalog.roundabout4Way, MapCell(1, 7)),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(2, 7)),
            RoadPiece(RoadPieceCatalog.intersection4Way, MapCell(3, 7)),
            horizontalPiece(RoadPieceCatalog.pedestrianCrossing2Way, 4, 7),
            horizontalPiece(RoadPieceCatalog.trafficIsland2Way, 5, 7),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(6, 7), 2),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(6, 8)),
            horizontalPiece(RoadPieceCatalog.straight, 7, 7),
            RoadPiece(RoadPieceCatalog.roundabout3Way, MapCell(8, 7)),
            horizontalPiece(RoadPieceCatalog.straight, 9, 7),
            RoadPiece(
                RoadPieceCatalog.laneGainOneEachDirectionToTwo,
                MapCell(10, 7),
                clockwiseQuarterTurns = 3
            ),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(11, 7), 2),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 12, 7),
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(13, 7), 3),

            // Short neighborhood branches around the boulevard.
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(1, 2), 2),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 3)),
            RoadPiece(RoadPieceCatalog.pedestrianCrossing2Way, MapCell(1, 4)),
            RoadPiece(RoadPieceCatalog.trafficIsland2Way, MapCell(1, 5)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(1, 6)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(1, 8)),

            RoadPiece(RoadPieceCatalog.corner90Left, MapCell(2, 6), 2),
            RoadPiece(RoadPieceCatalog.intersectionT, MapCell(3, 6), 3),
            RoadPiece(RoadPieceCatalog.corner90, MapCell(3, 5), 1),
            RoadPiece(RoadPieceCatalog.merge3Way, MapCell(4, 5), 3),
            RoadPiece(RoadPieceCatalog.diverge3Way, MapCell(5, 5), 1),
            RoadPiece(RoadPieceCatalog.deadEnd1LaneOneWay, MapCell(4, 4), 2),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(6, 5), 3),
            RoadPiece(RoadPieceCatalog.deadEnd1LaneOneWay, MapCell(5, 6)),
            RoadPiece(RoadPieceCatalog.straight, MapCell(3, 8)),
            RoadPiece(RoadPieceCatalog.deadEnd2Lane2Way, MapCell(3, 9)),

            RoadPiece(RoadPieceCatalog.straightTwoLaneOneWay, MapCell(8, 6)),
            RoadPiece(RoadPieceCatalog.oneWayLaneGain2To3, MapCell(8, 5), 2),
            RoadPiece(RoadPieceCatalog.straightThreeLaneOneWay, MapCell(8, 4)),
            RoadPiece(RoadPieceCatalog.oneWayLaneGain3To4, MapCell(8, 3), 2),
            RoadPiece(RoadPieceCatalog.straightFourLaneOneWay, MapCell(8, 2)),
            RoadPiece(RoadPieceCatalog.deadEnd4LaneOneWay, MapCell(8, 1), 2),

            // Three-way merge into the main arterial and a short one-way exit.
            RoadPiece(RoadPieceCatalog.laneDrop2To1, MapCell(11, 8)),
            RoadPiece(RoadPieceCatalog.intersectionT3Lane2Way, MapCell(11, 9), 3),
            RoadPiece(RoadPieceCatalog.laneGain1To2, MapCell(11, 10)),
            RoadPiece(RoadPieceCatalog.straightThreeLaneOneWay, MapCell(10, 9), 1),
            RoadPiece(RoadPieceCatalog.oneWayLaneDrop3To2, MapCell(9, 9), 1),
            RoadPiece(RoadPieceCatalog.deadEnd2LaneOneWay, MapCell(8, 9), 1),

            // Lower four-lane arterial. Nodes break the street into short
            // blocks and create a useful connection between neighborhoods.
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(10, 11), 1),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(11, 11)),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 12, 11),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 13, 11),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(14, 11)),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 15, 11),
            RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(16, 11)),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(17, 11)),
            horizontalPiece(RoadPieceCatalog.pedestrianCrossing4Lane2Way, 18, 11),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 19, 11),
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(16, 10), 2),
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(16, 12)),

            // Compact 2+2→3+2→2+2 widening branch.
            RoadPiece(RoadPieceCatalog.laneGain2To3, MapCell(14, 8)),
            RoadPiece(RoadPieceCatalog.straightThreePlusTwoLanes, MapCell(14, 9)),
            RoadPiece(RoadPieceCatalog.laneDrop3To2, MapCell(14, 10)),
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(14, 7), 2),

            // Compact 2+2→3+3→2+2 high-capacity branch.
            RoadPiece(RoadPieceCatalog.laneGainTwoEachDirectionToThree, MapCell(17, 8)),
            RoadPiece(RoadPieceCatalog.straightThreeLanesEachDirection, MapCell(17, 9)),
            RoadPiece(RoadPieceCatalog.laneDrop3EachDirectionTo2, MapCell(17, 10)),
            RoadPiece(RoadPieceCatalog.deadEnd4Lane2Way, MapCell(17, 7), 2)
        )
    )

    /**
     * Union 33: compact network designed from the Terra textual blueprint.
     *
     * This is intentionally a separate scene: Union 32 remains available as
     * the broader catalog showcase while this 6x6 layout is the new urban
     * composition under visual review.
     */
    val union33TerraCompactNetwork = RoadMap(
        columns = 6,
        rows = 6,
        pieces = listOf(
            // North approach and the three-lane eastern branch.
            RoadPiece(RoadPieceCatalog.deadEnd1LaneOneWay, MapCell(3, 0), 2),
            RoadPiece(RoadPieceCatalog.corner90TwoLanesEachDirection, MapCell(1, 1), 1),
            horizontalPiece(RoadPieceCatalog.pedestrianCrossing4Lane2Way, 2, 1),
            RoadPiece(RoadPieceCatalog.intersection4WayNorthSource, MapCell(3, 1)),
            RoadPiece(RoadPieceCatalog.laneGainTwoEachDirectionToThree, MapCell(4, 1), 3),
            RoadPiece(
                RoadPieceCatalog.corner90ThreeLanesEachDirection,
                MapCell(5, 1),
                2
            ),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(1, 2)),
            RoadPiece(RoadPieceCatalog.straightTwoLanesEachDirection, MapCell(3, 2)),
            RoadPiece(RoadPieceCatalog.laneDrop3EachDirectionTo2, MapCell(5, 2)),

            // Upper and lower roundabout loops.
            RoadPiece(RoadPieceCatalog.deadEnd1LaneOneWayReversed, MapCell(0, 3), 1),
            RoadPiece(RoadPieceCatalog.roundabout3WayTwoLanesEachDirection, MapCell(1, 3)),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 2, 3),
            RoadPiece(RoadPieceCatalog.roundabout4WayTwoLanesEachDirection, MapCell(3, 3)),
            RoadPiece(RoadPieceCatalog.intersectionT4Lane2Way, MapCell(4, 3), 2),
            RoadPiece(RoadPieceCatalog.corner90LeftTwoLanesEachDirection, MapCell(5, 3)),
            RoadPiece(RoadPieceCatalog.corner90TwoLanesEachDirection, MapCell(1, 4), 1),
            horizontalPiece(RoadPieceCatalog.pedestrianCrossing4Lane2Way, 2, 4),
            RoadPiece(RoadPieceCatalog.intersection4Way4Lane2Way, MapCell(3, 4)),
            RoadPiece(RoadPieceCatalog.corner90LeftTwoLanesEachDirection, MapCell(4, 4)),

            // Lower return loop and explicit one-way district exit.
            RoadPiece(RoadPieceCatalog.deadEnd1LaneOneWay, MapCell(0, 5), 1),
            RoadPiece(RoadPieceCatalog.roundabout3WayTwoLanesEachDirection, MapCell(1, 5)),
            horizontalPiece(RoadPieceCatalog.straightTwoLanesEachDirection, 2, 5),
            RoadPiece(RoadPieceCatalog.intersectionTEastExit, MapCell(3, 5)),
            RoadPiece(RoadPieceCatalog.deadEnd1LaneOneWay, MapCell(4, 5), 3)
        )
    )

    /**
     * Union 34: Terra's dense city plan.
     *
     * The occupancy and the civic/colector routes are encoded from
     * PLANO_CIUDAD_TERRA.md.  The builder derives every piece from its actual
     * orthogonal neighbours, so a future edit cannot silently leave a gap or
     * an open port in the city.
     */
    val union34TerraDenseCity: RoadMap = buildTerraDenseCity()

    /** Union 35: wider V2 city with a continuous two-lane-per-direction avenue. */
    val union35TerraRectangularCity: RoadMap = buildTerraRectangularCity()

    private data class TerraDefinitionKey(
        val kind: RoadPieceKind,
        val localPorts: Set<RoadPort>,
        val laneCounts: Map<RoadPort, Int>,
        val oneWayPorts: Set<RoadPort>
    )

    private fun buildTerraDenseCity(): RoadMap {
        val blockedByRow = listOf(
            setOf(3, 4, 8, 13, 14, 19, 20, 23),
            setOf(3, 4, 8, 13, 14, 19, 20, 23),
            setOf(5, 6, 11, 16, 17),
            setOf(5, 6, 11, 16, 17),
            setOf(2, 7, 8, 12, 18, 19, 23),
            setOf(2, 7, 8, 12, 18, 19, 23),
            setOf(4, 5, 10, 15, 16),
            setOf(4, 5, 10, 15, 16),
            setOf(2, 3, 8, 13, 14, 19, 22),
            setOf(2, 3, 8, 13, 14, 19, 22),
            setOf(5, 9, 10, 16, 21),
            setOf(5, 9, 10, 16, 21),
            setOf(3, 4, 8, 12, 13, 18, 22),
            setOf(3, 4, 8, 12, 13, 18, 22),
            setOf(2, 7, 8, 14, 20),
            setOf(2, 7, 8, 14, 20),
            setOf(4, 9, 10, 15, 19, 20, 23),
            setOf(4, 9, 10, 15, 19, 20, 23),
            setOf(3, 4, 12, 17),
            setOf(3, 4, 12, 17)
        )
        val occupied = buildSet {
            for (row in 0 until 20) {
                for (column in 0 until 24) {
                    if (column + 1 !in blockedByRow[row]) {
                        add(MapCell(column, row))
                    }
                }
            }
        }

        val civicRoute = listOf(
            terraCell(1, 10), terraCell(1, 9), terraCell(1, 8), terraCell(1, 7),
            terraCell(2, 7), terraCell(3, 7), terraCell(3, 6), terraCell(4, 6),
            terraCell(5, 6), terraCell(6, 6), terraCell(6, 7), terraCell(7, 7),
            terraCell(8, 7), terraCell(9, 7), terraCell(9, 6), terraCell(10, 6),
            terraCell(11, 6), terraCell(11, 7), terraCell(12, 7), terraCell(13, 7),
            terraCell(13, 6), terraCell(14, 6), terraCell(15, 6), terraCell(16, 6),
            terraCell(17, 6), terraCell(17, 7), terraCell(18, 7), terraCell(19, 7),
            terraCell(20, 7), terraCell(21, 7), terraCell(22, 7), terraCell(23, 7),
            terraCell(24, 7), terraCell(24, 8), terraCell(24, 9), terraCell(24, 10)
        )
        val plazaCollector = listOf(
            terraCell(11, 8), terraCell(11, 9), terraCell(11, 10),
            terraCell(11, 11), terraCell(11, 12)
        )
        val plazaCollectorEastWest = listOf(
            terraCell(9, 10), terraCell(10, 10), terraCell(11, 10), terraCell(12, 10)
        )
        val wideEdges = mutableSetOf<Set<MapCell>>()
        fun addWideEdges(route: List<MapCell>) {
            route.zipWithNext().forEach { (from, to) ->
                wideEdges += setOf(from, to)
            }
        }
        addWideEdges(civicRoute)
        addWideEdges(plazaCollector)
        addWideEdges(plazaCollectorEastWest)

        val roundaboutCell = terraCell(11, 10)
        val oneWayAccess = setOf(terraCell(1, 10), terraCell(1, 9))
        val definitionCache = mutableMapOf<TerraDefinitionKey, RoadPieceDefinition>()

        val pieces = occupied
            .sortedWith(compareBy<MapCell> { it.row }.thenBy { it.column })
            .map { cell ->
                val worldPorts = RoadPort.values()
                    .filter { terraNeighbor(cell, it) in occupied }
                    .toSet()
                if (cell == roundaboutCell) {
                    return@map RoadPiece(
                        definition = RoadPieceCatalog.roundabout4WayTwoLanesEachDirection,
                        cell = cell
                    )
                }

                val kind = terraKindFor(worldPorts)
                val localPorts = terraLocalPortsFor(kind)
                val turns = (0..3).first { quarterTurns ->
                    localPorts.map { it.rotate(quarterTurns) }.toSet() == worldPorts
                }
                val laneCounts = localPorts.associateWith { localPort ->
                    val worldPort = localPort.rotate(turns)
                    if (setOf(cell, terraNeighbor(cell, worldPort)) in wideEdges) 4 else 2
                }
                val oneWayPorts = localPorts.filter { localPort ->
                    val worldPort = localPort.rotate(turns)
                    setOf(cell, terraNeighbor(cell, worldPort)) == oneWayAccess
                }.toSet()
                val key = TerraDefinitionKey(kind, localPorts, laneCounts, oneWayPorts)
                val definition = definitionCache.getOrPut(key) {
                    RoadPieceDefinition(
                        id = "terra-${kind.name.lowercase()}-${laneCounts.values.joinToString("")}",
                        kind = kind,
                        localPorts = localPorts,
                        trafficProfile = terraProfile(laneCounts, oneWayPorts)
                    )
                }
                RoadPiece(
                    definition = definition,
                    cell = cell,
                    clockwiseQuarterTurns = turns
                )
            }

        return RoadMap(columns = 24, rows = 20, pieces = pieces)
    }

    private fun buildTerraRectangularCity(): RoadMap {
        val blockedByRow = listOf(
            setOf(5, 6, 11, 17, 18, 25, 26, 30),
            setOf(5, 6, 11, 17, 18, 25, 26, 30),
            setOf(3, 9, 10, 15, 21, 22),
            setOf(3, 9, 10, 15, 21, 22),
            setOf(6, 7, 13, 18, 19, 27),
            setOf(6, 7, 13, 18, 19, 27),
            setOf(4, 10, 11, 16, 23),
            setOf(4, 10, 11, 16, 23),
            setOf(2, 3, 8, 14, 15, 20, 28),
            setOf(2, 3, 8, 14, 15, 20, 28),
            setOf(5, 12, 13, 18, 24),
            setOf(5, 12, 13, 18, 24),
            setOf(3, 4, 9, 16, 17, 22),
            setOf(3, 4, 9, 16, 17, 22),
            setOf(6, 11, 12, 19, 26),
            setOf(6, 11, 12, 19, 26),
            setOf(4, 10, 15, 16, 21, 22, 29),
            setOf(4, 10, 15, 16, 21, 22, 29),
            setOf(3, 4, 13, 24, 30),
            setOf(3, 4, 13, 24, 30)
        )
        val occupied = buildSet {
            for (row in 0 until 20) {
                for (column in 0 until 32) {
                    if (column + 1 !in blockedByRow[row]) add(MapCell(column, row))
                }
            }
        }

        val mainAvenue = listOf(
            terraCell(1, 10), terraCell(1, 11), terraCell(2, 11), terraCell(3, 11),
            terraCell(4, 11), terraCell(4, 10), terraCell(5, 10), terraCell(6, 10),
            terraCell(7, 10), terraCell(7, 11), terraCell(8, 11), terraCell(9, 11),
            terraCell(10, 11), terraCell(11, 11), terraCell(11, 12), terraCell(11, 13),
            terraCell(12, 13), terraCell(13, 13), terraCell(14, 13), terraCell(14, 12),
            terraCell(14, 11), terraCell(15, 11), terraCell(16, 11), terraCell(16, 10),
            terraCell(17, 10), terraCell(18, 10), terraCell(19, 10), terraCell(19, 11),
            terraCell(20, 11), terraCell(21, 11), terraCell(21, 10), terraCell(22, 10),
            terraCell(23, 10), terraCell(24, 10), terraCell(25, 10), terraCell(26, 10),
            terraCell(27, 10), terraCell(27, 11), terraCell(28, 11), terraCell(29, 11),
            terraCell(29, 10), terraCell(30, 10), terraCell(31, 10), terraCell(32, 10)
        )
        // The avenue starts at the first turn. The preceding vertical approach
        // is the two-lane street that meets it, matching the opposite end.
        val wideEdges = mainAvenue.drop(1)
            .zipWithNext()
            .map { (from, to) -> setOf(from, to) }
            .toSet()
        // Apply the approved taper only where a side connection occupies the
        // missing arm of a 90-degree turn in the main avenue. Ordinary side
        // connections on straight avenue cells remain ordinary intersections.
        val mainAvenueSet = mainAvenue.toSet()
        val branchLaneDropSources = buildMap<MapCell, RoadPort> {
            mainAvenue.windowed(3).forEach turnWindow@ { (previous, corner, next) ->
                val incoming = Pair(
                    corner.column - previous.column,
                    corner.row - previous.row
                )
                val outgoing = Pair(
                    next.column - corner.column,
                    next.row - corner.row
                )
                if (incoming == outgoing) return@turnWindow

                RoadPort.values().forEach branchPort@ { branchDirection ->
                    val branchCell = terraNeighbor(corner, branchDirection)
                    if (branchCell in mainAvenueSet || branchCell !in occupied) {
                        return@branchPort
                    }
                    // A boundary branch remains an ordinary two-lane street.
                    // Only interior branches are eligible for the special
                    // avenue lane-drop piece.
                    if (branchCell.column !in 1 until 31 ||
                        branchCell.row !in 1 until 19
                    ) {
                        return@branchPort
                    }

                    val sourcePort = branchDirection.opposite()
                    val branchPorts = RoadPort.values()
                        .filter { terraNeighbor(branchCell, it) in occupied }
                        .toSet()
                    if (branchPorts.size != 3 ||
                        sourcePort !in branchPorts ||
                        sourcePort.opposite() !in branchPorts
                    ) {
                        return@branchPort
                    }
                    put(branchCell, sourcePort)
                }
            }
        }
        fun localPort(globalPort: RoadPort, clockwiseQuarterTurns: Int): RoadPort =
            RoadPort.values()[(globalPort.ordinal - clockwiseQuarterTurns + 4) % 4]

        val branchLaneDropPieces = branchLaneDropSources.mapValues { (cell, sourcePort) ->
            val branchPorts = RoadPort.values()
                .filter { terraNeighbor(cell, it) in occupied }
                .toSet()
            val turns = (0..3).first { RoadPort.NORTH.rotate(it) == sourcePort }
            val branchPort = branchPorts.single {
                it != sourcePort && it != sourcePort.opposite()
            }
            val localBranchPort = localPort(branchPort, turns)
            val definition = when (localBranchPort) {
                RoadPort.EAST -> RoadPieceCatalog.laneDropTwoEachDirectionToOneWithEastBranch
                RoadPort.WEST -> RoadPieceCatalog.laneDropTwoEachDirectionToOneWithWestBranch
                else -> error("El taper de esquina requiere una rama lateral: $cell")
            }
            require(definition.localPorts.map { it.rotate(turns) }.toSet() == branchPorts) {
                "La definición del taper no coincide con los puertos de $cell"
            }
            RoadPiece(definition, cell, turns)
        }
        val transitionEdges = branchLaneDropSources.map { (cell, sourcePort) ->
            setOf(cell, terraNeighbor(cell, sourcePort))
        }.toSet()
        val definitionCache = mutableMapOf<TerraDefinitionKey, RoadPieceDefinition>()

        val pieces = occupied
            .sortedWith(compareBy<MapCell> { it.row }.thenBy { it.column })
            .map { cell ->
                val worldPorts = RoadPort.values()
                    .filter { terraNeighbor(cell, it) in occupied }
                    .toSet()
                branchLaneDropPieces[cell]?.let { transition ->
                    return@map transition
                }
                val kind = terraKindFor(worldPorts)
                val localPorts = terraLocalPortsFor(kind)
                val turns = (0..3).first { quarterTurns ->
                    localPorts.map { it.rotate(quarterTurns) }.toSet() == worldPorts
                }
                val laneCounts = localPorts.associateWith { localPort ->
                    val worldPort = localPort.rotate(turns)
                    val edge = setOf(cell, terraNeighbor(cell, worldPort))
                    if (edge in wideEdges || edge in transitionEdges) 4 else 2
                }
                val key = TerraDefinitionKey(kind, localPorts, laneCounts, emptySet())
                val definition = definitionCache.getOrPut(key) {
                    RoadPieceDefinition(
                        id = "terra-v2-${kind.name.lowercase()}-${laneCounts.values.joinToString("")}",
                        kind = kind,
                        localPorts = localPorts,
                        trafficProfile = terraProfile(laneCounts, emptySet())
                    )
                }
                RoadPiece(definition, cell, turns)
            }

        return RoadMap(columns = 32, rows = 20, pieces = pieces)
    }

    private fun terraCell(column: Int, row: Int): MapCell = MapCell(column - 1, row - 1)

    private fun terraNeighbor(cell: MapCell, port: RoadPort): MapCell = when (port) {
        RoadPort.NORTH -> MapCell(cell.column, cell.row - 1)
        RoadPort.EAST -> MapCell(cell.column + 1, cell.row)
        RoadPort.SOUTH -> MapCell(cell.column, cell.row + 1)
        RoadPort.WEST -> MapCell(cell.column - 1, cell.row)
    }

    private fun terraKindFor(worldPorts: Set<RoadPort>): RoadPieceKind = when {
        worldPorts.size == 1 -> RoadPieceKind.DEAD_END
        worldPorts.size == 2 &&
            (worldPorts == setOf(RoadPort.NORTH, RoadPort.SOUTH) ||
                worldPorts == setOf(RoadPort.EAST, RoadPort.WEST)) -> RoadPieceKind.STRAIGHT
        worldPorts.size == 2 -> RoadPieceKind.CORNER_90
        worldPorts.size == 3 -> RoadPieceKind.INTERSECTION_T
        worldPorts.size == 4 -> RoadPieceKind.INTERSECTION_4_WAY
        else -> error("La pieza Terra no tiene una combinación válida de puertos: $worldPorts")
    }

    private fun terraLocalPortsFor(kind: RoadPieceKind): Set<RoadPort> = when (kind) {
        RoadPieceKind.DEAD_END -> setOf(RoadPort.NORTH)
        RoadPieceKind.STRAIGHT -> setOf(RoadPort.NORTH, RoadPort.SOUTH)
        RoadPieceKind.CORNER_90 -> setOf(RoadPort.NORTH, RoadPort.EAST)
        RoadPieceKind.INTERSECTION_T -> setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST)
        RoadPieceKind.INTERSECTION_4_WAY -> RoadPort.values().toSet()
        else -> error("Tipo no soportado por el constructor Terra: $kind")
    }

    private fun terraProfile(
        laneCounts: Map<RoadPort, Int>,
        oneWayPorts: Set<RoadPort>
    ): RoadTrafficProfile {
        val maxLaneCount = laneCounts.values.maxOrNull() ?: 2
        return RoadTrafficProfile(
            laneCount = maxLaneCount,
            oneWay = false,
            laneCountByPort = laneCounts,
            oneWayByPort = oneWayPorts.associateWith { true },
            lanesByTravelDirectionByPort = laneCounts.mapValues { (_, count) ->
                mapOf(
                    RoadTravelDirection.TO_NORTH to count / 2,
                    RoadTravelDirection.TO_SOUTH to count / 2
                )
            },
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID,
            laneDividerPattern = RoadLaneDividerPattern.WHITE_DASHED
        )
    }

    private fun horizontalPiece(
        definition: RoadPieceDefinition,
        column: Int,
        row: Int
    ): RoadPiece = RoadPiece(
        definition = definition,
        cell = MapCell(column, row),
        clockwiseQuarterTurns = 1
    )

    private fun verticalColumn(
        column: Int,
        definitions: List<RoadPieceDefinition>,
        rotations: Map<Int, Int> = emptyMap()
    ): List<RoadPiece> = definitions.mapIndexed { row, definition ->
        RoadPiece(
            definition = definition,
            cell = MapCell(column, row),
            clockwiseQuarterTurns = rotations[row] ?: 0
        )
    }

    private fun repeated(
        definition: RoadPieceDefinition,
        count: Int
    ): List<RoadPieceDefinition> = List(count) { definition }
}
