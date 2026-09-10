package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadMapModelTest {
    @Test
    fun trafficProfilesKeepOpposingAndSameDirectionMarkingsIndependent() {
        val twoWay = RoadPieceCatalog.straight.trafficProfile
        val oneWay = RoadPieceCatalog.straightTwoLaneOneWay.trafficProfile
        val roundabout = RoadPieceCatalog.roundabout3Way.trafficProfile

        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, twoWay.centerlinePattern)
        assertEquals(RoadLaneDividerPattern.WHITE_DASHED, twoWay.laneDividerPattern)
        assertEquals(RoadCenterlinePattern.NONE, oneWay.centerlinePattern)
        assertEquals(RoadLaneDividerPattern.WHITE_DASHED, oneWay.laneDividerPattern)
        assertEquals(RoadCenterlinePattern.NONE, roundabout.centerlinePattern)
        assertEquals(RoadLaneDividerPattern.WHITE_DASHED, roundabout.laneDividerPattern)
    }

    @Test
    fun defaultPiecesDeclareDirectionalArrowsForTheirGeometry() {
        val straightArrows = RoadPieceCatalog.straight.localArrows
        val intersectionArrows = RoadPieceCatalog.intersection4Way.localArrows
        val cornerArrows = RoadPieceCatalog.corner90.localArrows
        val roundaboutArrows = RoadPieceCatalog.roundabout3Way.localArrows

        assertEquals(2, straightArrows.size)
        assertEquals(4, intersectionArrows.size)
        assertEquals(2, cornerArrows.size)
        assertTrue(cornerArrows.all { it.kind == RoadArrowKind.CURVED })
        assertEquals(2, roundaboutArrows.size)
        assertTrue(roundaboutArrows.all { it.kind == RoadArrowKind.CURVED })
        assertTrue(roundaboutArrows.all {
            it.curveGeometry?.originX == 512f && it.curveGeometry.originY == 512f
        })
    }

    @Test
    fun arrowsUseOneScaleAndFollowTheCorrectLaneTrajectories() {
        val straightArrows = RoadPieceCatalog.straight.localArrows
        val cornerArrows = RoadPieceCatalog.corner90.localArrows
        val roundaboutArrows = RoadPieceCatalog.roundabout4Way.localArrows
        val specialArrows = RoadPieceCatalog.merge3Way.localArrows +
            RoadPieceCatalog.diverge3Way.localArrows

        assertTrue(
            (straightArrows + cornerArrows + roundaboutArrows + specialArrows).all {
                it.scale == RoadArrowGeometry.Scale
            }
        )
        assertEquals(RoadGeometryCatalog.corner90OuterLane, cornerArrows[0].curveGeometry)
        assertEquals(RoadGeometryCatalog.corner90InnerLane, cornerArrows[1].curveGeometry)
        assertTrue(cornerArrows[0].curveStartAngleDegrees > cornerArrows[0].curveEndAngleDegrees)
        assertTrue(cornerArrows[1].curveStartAngleDegrees < cornerArrows[1].curveEndAngleDegrees)

        assertEquals(4, RoadPieceCatalog.corner90TwoLanesEachDirection.localArrows.size)
        assertEquals(6, RoadPieceCatalog.corner90ThreeLanesEachDirection.localArrows.size)
        assertTrue(
            RoadPieceCatalog.corner90ThreeLanesEachDirection.localArrows.all {
                it.curveGeometry?.originX == 1002f && it.curveGeometry.originY == 22f
            }
        )

        assertEquals(255f, roundaboutArrows[0].curveRadius)
        assertEquals(405f, roundaboutArrows[1].curveRadius)
        roundaboutArrows.forEach { arrow ->
            val arcLength = Math.toRadians(
                kotlin.math.abs(
                    arrow.curveEndAngleDegrees - arrow.curveStartAngleDegrees
                ).toDouble()
            ) * arrow.curveRadius
            assertEquals(RoadArrowGeometry.CurvedShaftLength, arcLength.toFloat(), .01f)
        }
    }

    @Test
    fun union32_organicConnectedCityIsCompleteValidAndConnected() {
        val organicCity = RoadMapScenes.union32OrganicConnectedCity
        val issues = organicCity.validate()

        assertTrue(
            issues.joinToString { "${it.cell} ${it.port}: ${it.message}" },
            issues.isEmpty()
        )
        assertTrue(organicCity.isConnected())
        assertTrue(
            "La composición no debe formar corredores rectos de más de dos piezas.",
            maxConsecutiveStraightPieces(organicCity) <= 2
        )
        val missingKinds = RoadPieceKind.values().toSet() -
            organicCity.pieces.map { it.definition.kind }.toSet()
        assertTrue(missingKinds.joinToString(), missingKinds.isEmpty())
    }

    @Test
    fun union33_terraCompactNetworkIsValidAndConnected() {
        val terraNetwork = RoadMapScenes.union33TerraCompactNetwork
        val issues = terraNetwork.validate()

        assertTrue(
            issues.joinToString { "${it.cell} ${it.port}: ${it.message}" },
            issues.isEmpty()
        )
        assertTrue(terraNetwork.isConnected())
        assertTrue(maxConsecutiveStraightPieces(terraNetwork) <= 2)
    }

    @Test
    fun union34_terraDenseCityIsCompleteValidConnectedAndUsesWideRoutes() {
        val terraCity = RoadMapScenes.union34TerraDenseCity
        val issues = terraCity.validate()

        assertEquals(24, terraCity.columns)
        assertEquals(20, terraCity.rows)
        assertEquals(360, terraCity.pieces.size)
        assertTrue(
            issues.joinToString { "${it.cell} ${it.port}: ${it.message}" },
            issues.isEmpty()
        )
        assertTrue(terraCity.isConnected())
        assertEquals(
            1,
            terraCity.pieces.count {
                it.definition.kind == RoadPieceKind.ROUNDABOUT_4_WAY
            }
        )
        assertTrue(
            terraCity.pieces.any {
                it.definition.trafficProfile.laneCountAt(RoadPort.NORTH) == 4
            }
        )
        assertTrue(
            terraCity.pieceAt(MapCell(10, 9))?.definition?.kind ==
                RoadPieceKind.ROUNDABOUT_4_WAY
        )
    }

    @Test
    fun union35_terraRectangularCityHasContinuousMainAvenue() {
        val terraCity = RoadMapScenes.union35TerraRectangularCity
        val issues = terraCity.validate()

        assertEquals(32, terraCity.columns)
        assertEquals(20, terraCity.rows)
        assertEquals(520, terraCity.pieces.size)
        assertTrue(
            issues.joinToString { "${it.cell} ${it.port}: ${it.message}" },
            issues.isEmpty()
        )
        assertTrue(terraCity.isConnected())
        assertTrue(
            "La avenida principal debe conservar varios tramos de cuatro carriles totales.",
            terraCity.pieces.count {
                it.definition.trafficProfile.laneCountByPort.values.any { lanes -> lanes == 4 }
            } >= 40
        )
        assertTrue(
            terraCity.pieces.none {
                it.definition.kind == RoadPieceKind.ROUNDABOUT_3_WAY ||
                    it.definition.kind == RoadPieceKind.ROUNDABOUT_4_WAY
            }
        )
    }

    @Test
    fun union35_hasCornerBranchLaneReductions() {
        val terraCity = RoadMapScenes.union35TerraRectangularCity
        val transitions = terraCity.pieces.filter {
            it.definition.kind == RoadPieceKind.LANE_DROP_2_TO_1 &&
                it.definition.localPorts.size == 3
        }
        assertEquals(6, transitions.size)
        assertEquals(
            setOf(
                MapCell(18, 11),
                MapCell(18, 8),
                MapCell(20, 8),
                MapCell(26, 8),
                MapCell(28, 8),
                MapCell(6, 8)
            ),
            transitions.map { it.cell }.toSet()
        )
        val leftJunction = requireNotNull(terraCity.pieceAt(MapCell(0, 10)))
        val leftVerticalStreet = requireNotNull(terraCity.pieceAt(MapCell(0, 11)))
        assertEquals(RoadPieceKind.INTERSECTION_T, leftJunction.definition.kind)
        assertEquals(4, leftJunction.definition.trafficProfile.laneCountAt(RoadPort.NORTH))
        assertEquals(2, leftJunction.definition.trafficProfile.laneCountAt(RoadPort.EAST))
        assertEquals(2, leftJunction.definition.trafficProfile.laneCountAt(RoadPort.WEST))
        assertEquals(RoadPieceKind.INTERSECTION_T, leftVerticalStreet.definition.kind)
        assertEquals(2, leftVerticalStreet.definition.trafficProfile.laneCountAt(RoadPort.NORTH))
        assertEquals(2, leftVerticalStreet.definition.trafficProfile.laneCountAt(RoadPort.EAST))
        assertEquals(2, leftVerticalStreet.definition.trafficProfile.laneCountAt(RoadPort.SOUTH))
        assertTrue(
            transitions.all {
                it.definition.trafficProfile.laneCountAt(RoadPort.NORTH) == 4 &&
                    it.definition.trafficProfile.laneCountAt(RoadPort.SOUTH) == 2
            }
        )
        val transition = requireNotNull(terraCity.pieceAt(MapCell(18, 11)))
        val junction = requireNotNull(terraCity.pieceAt(MapCell(18, 10)))
        val localContinuation = requireNotNull(terraCity.pieceAt(MapCell(18, 12)))

        assertEquals(RoadPieceKind.LANE_DROP_2_TO_1, transition.definition.kind)
        assertEquals(setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.SOUTH), transition.ports)
        assertEquals(0, transition.clockwiseQuarterTurns)
        assertEquals(4, transition.definition.trafficProfile.laneCountAt(RoadPort.NORTH))
        assertEquals(2, transition.definition.trafficProfile.laneCountAt(RoadPort.EAST))
        assertEquals(2, transition.definition.trafficProfile.laneCountAt(RoadPort.SOUTH))
        assertEquals(3, transition.definition.localArrows.size)
        assertEquals(4, junction.definition.trafficProfile.laneCountAt(RoadPort.SOUTH))
        assertEquals(2, localContinuation.definition.trafficProfile.laneCountAt(RoadPort.NORTH))
        assertTrue(terraCity.validate().isEmpty())
    }

    @Test
    fun union35_hasSeventeenConnectedAvenueCorners() {
        val map = RoadMapScenes.union35TerraRectangularCity
        val corners = map.pieces.filter { piece ->
            val widePorts = piece.ports.filter { worldPort ->
                val localPort = worldPort.rotate(-piece.clockwiseQuarterTurns)
                piece.definition.trafficProfile.laneCountAt(localPort) == 4
            }
            widePorts.size >= 2 && widePorts.any { first ->
                widePorts.any { second ->
                    first != second && first.opposite() != second
                }
            }
        }.filter { it.definition.kind != RoadPieceKind.CORNER_90 }
        assertEquals(17, corners.size)
    }

    @Test
    fun union01_hasFourConnectedInternalJoins() {
        assertTrue(RoadMapScenes.union01FourWay.validate().isEmpty())
    }

    @Test
    fun union02_hasThreeConnectedInternalJoins() {
        assertTrue(RoadMapScenes.union02TIntersection.validate().isEmpty())
    }

    @Test
    fun union03_hasTwoConnectedInternalJoins() {
        assertTrue(RoadMapScenes.union03Corner90.validate().isEmpty())
    }

    @Test
    fun union03_route_hasContinuousSteps() {
        val route = RoadMapScenes.union03Corner90.routes.single()

        assertEquals(3, route.steps.size)
        assertEquals(RoadPort.SOUTH, route.steps[0].exit)
        assertEquals(RoadPort.NORTH, route.steps[1].entry)
        assertEquals(RoadPort.EAST, route.steps[1].exit)
        assertEquals(RoadPort.WEST, route.steps[2].entry)
    }

    @Test
    fun brokenRoute_isRejected() {
        val broken = RoadMap(
            columns = 2,
            rows = 1,
            pieces = listOf(
                RoadPiece(RoadPieceCatalog.straight, MapCell(0, 0), clockwiseQuarterTurns = 1),
                RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0), clockwiseQuarterTurns = 1)
            ),
            routes = listOf(
                RoadRoute(
                    id = "broken-route",
                    steps = listOf(
                        RoadRouteStep(MapCell(0, 0), RoadPort.WEST, RoadPort.EAST),
                        RoadRouteStep(MapCell(1, 0), RoadPort.EAST, RoadPort.WEST)
                    )
                )
            )
        )

        assertTrue(broken.validate().any { it.code == RoadMapIssueCode.ROUTE_STEP_INVALID })
    }

    @Test
    fun union04_rotatedRoute_isValid() {
        assertTrue(RoadMapScenes.union04RotatedCorner90.validate().isEmpty())
    }

    @Test
    fun union05_roundaboutConnectsFourArms() {
        val roundabout = RoadMapScenes.union05Roundabout4Way

        assertTrue(roundabout.validate().isEmpty())
        assertEquals(
            setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.SOUTH, RoadPort.WEST),
            roundabout.pieceAt(MapCell(1, 1))?.ports
        )
        assertEquals(2, roundabout.pieceAt(MapCell(1, 1))?.definition?.trafficProfile?.laneCount)
        assertTrue(roundabout.pieceAt(MapCell(1, 1))?.definition?.trafficProfile?.oneWay == true)
    }

    @Test
    fun union06_mergeConnectsTwoLaneMainRoadToOneLaneRamp() {
        val merge = RoadMapScenes.union06LateralMerge
        val center = merge.pieceAt(MapCell(1, 1))

        assertTrue(merge.validate().isEmpty())
        assertEquals(
            setOf(RoadPort.NORTH, RoadPort.SOUTH, RoadPort.EAST),
            center?.ports
        )
        assertEquals(2, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(1, center?.definition?.trafficProfile?.laneCountAt(RoadPort.EAST))
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.EAST) == true)
        assertEquals(3, center?.definition?.localArrows?.size)
        val curvedArrow = requireNotNull(
            center?.definition?.localArrows?.first { it.kind == RoadArrowKind.CURVED }
        )
        assertEquals(RoadGeometryCatalog.mergeRamp.originX, curvedArrow?.x)
        assertEquals(RoadGeometryCatalog.mergeRamp.originY, curvedArrow?.y)
        assertEquals(RoadGeometryCatalog.mergeRamp.radius, curvedArrow.curveRadius)
        assertEquals(RoadGeometryCatalog.mergeRamp, curvedArrow.curveGeometry)
        assertEquals(RoadArrowGeometry.Scale, curvedArrow.scale)
        assertTrue(curvedArrow.curveStartAngleDegrees > curvedArrow.curveEndAngleDegrees)
        assertEquals(
            RoadArrowGeometry.CurvedShaftLength,
            curvedArrow.curveRadius * Math.toRadians(
                kotlin.math.abs(
                    curvedArrow.curveStartAngleDegrees - curvedArrow.curveEndAngleDegrees
                ).toDouble()
            ).toFloat(),
            .01f
        )
        assertEquals(-120f, curvedArrow.curveEndAngleDegrees)
        assertTrue(
            merge.pieceAt(MapCell(2, 1))?.definition?.trafficProfile?.oneWay == true
        )
    }

    @Test
    fun incompatibleLaneJoin_isRejected() {
        val broken = RoadMap(
            columns = 2,
            rows = 1,
            pieces = listOf(
                RoadPiece(RoadPieceCatalog.merge3Way, MapCell(0, 0)),
                RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0), clockwiseQuarterTurns = 1)
            )
        )

        assertTrue(broken.validate().any { it.code == RoadMapIssueCode.LANE_PROFILE_MISMATCH })
    }

    @Test
    fun union07_divergeConnectsMainRoadToOneWayExit() {
        val diverge = RoadMapScenes.union07LateralDiverge
        val center = diverge.pieceAt(MapCell(1, 1))
        val curvedArrow = requireNotNull(
            center?.definition?.localArrows?.first { it.kind == RoadArrowKind.CURVED }
        )

        assertTrue(diverge.validate().isEmpty())
        assertEquals(RoadPieceKind.DIVERGE_3_WAY, center?.definition?.kind)
        assertEquals(2, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(1, center?.definition?.trafficProfile?.laneCountAt(RoadPort.EAST))
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.EAST) == true)
        assertEquals(RoadGeometryCatalog.divergeRamp, curvedArrow.curveGeometry)
        assertTrue(curvedArrow.curveStartAngleDegrees < curvedArrow.curveEndAngleDegrees)
        assertEquals(
            RoadArrowGeometry.CurvedShaftLength,
            curvedArrow.curveRadius * Math.toRadians(
                kotlin.math.abs(
                    curvedArrow.curveStartAngleDegrees - curvedArrow.curveEndAngleDegrees
                ).toDouble()
            ).toFloat(),
            .01f
        )
        assertEquals(-108f, curvedArrow.curveEndAngleDegrees)
        assertTrue(
            diverge.pieceAt(MapCell(2, 1))?.definition?.localArrows?.single()?.rotationDegrees == 0f
        )
    }

    @Test
    fun union08_deadEndHasOneConnectedPortAndTwoLanes() {
        val deadEnd = RoadMapScenes.union08DeadEnd
        val terminal = deadEnd.pieceAt(MapCell(1, 1))

        assertTrue(deadEnd.validate().isEmpty())
        assertEquals(RoadPieceKind.DEAD_END, terminal?.definition?.kind)
        assertEquals(setOf(RoadPort.NORTH), terminal?.ports)
        assertEquals(2, terminal?.definition?.trafficProfile?.laneCount)
        assertTrue(terminal?.definition?.trafficProfile?.oneWay == false)
    }

    @Test
    fun union09_threeWayRoundaboutHasOnlyThreePorts() {
        val roundabout = RoadMapScenes.union09Roundabout3Way
        val center = roundabout.pieceAt(MapCell(1, 1))

        assertTrue(roundabout.validate().isEmpty())
        assertEquals(RoadPieceKind.ROUNDABOUT_3_WAY, center?.definition?.kind)
        assertEquals(
            setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
            center?.ports
        )
        assertEquals(2, center?.definition?.trafficProfile?.laneCount)
        assertTrue(center?.definition?.trafficProfile?.oneWay == true)
    }

    @Test
    fun union10_laneDropConnectsTwoLanesToOne() {
        val laneDrop = RoadMapScenes.union10LaneDrop2To1
        val center = laneDrop.pieceAt(MapCell(1, 1))
        val narrowRoad = laneDrop.pieceAt(MapCell(1, 2))

        assertTrue(laneDrop.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_DROP_2_TO_1, center?.definition?.kind)
        assertEquals(4, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(3, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(
            1,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertTrue(center?.definition?.trafficProfile?.oneWay == false)
        assertEquals(3, narrowRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(
            1,
            narrowRoad?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            narrowRoad?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(
            RoadCenterlinePattern.YELLOW_SOLID,
            center?.definition?.trafficProfile?.centerlinePattern
        )
    }

    @Test
    fun union11_laneGainConnectsOneLaneToTwoWithoutChangingOpposingSide() {
        val laneGain = RoadMapScenes.union11LaneGain1To2
        val center = laneGain.pieceAt(MapCell(1, 1))
        val wideRoad = laneGain.pieceAt(MapCell(1, 2))

        assertTrue(laneGain.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_GAIN_1_TO_2, center?.definition?.kind)
        assertEquals(3, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(4, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            1,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(4, wideRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union12_laneDropSupportsThreeLanesOnOneDirection() {
        val laneDrop = RoadMapScenes.union12LaneDrop3To2
        val center = laneDrop.pieceAt(MapCell(1, 1))
        val wideRoad = laneDrop.pieceAt(MapCell(1, 0))
        val narrowRoad = laneDrop.pieceAt(MapCell(1, 2))

        assertTrue(laneDrop.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_DROP_3_TO_2, center?.definition?.kind)
        assertEquals(5, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(4, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            3,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(5, wideRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(4, narrowRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union13_laneGainSupportsThreeLanesOnOneDirection() {
        val laneGain = RoadMapScenes.union13LaneGain2To3
        val center = laneGain.pieceAt(MapCell(1, 1))
        val narrowRoad = laneGain.pieceAt(MapCell(1, 0))
        val wideRoad = laneGain.pieceAt(MapCell(1, 2))

        assertTrue(laneGain.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_GAIN_2_TO_3, center?.definition?.kind)
        assertEquals(4, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(5, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            3,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(
            2,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.SOUTH,
                RoadTravelDirection.TO_NORTH
            )
        )
        assertEquals(4, narrowRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(5, wideRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union14_oneWayLaneDropHasNoOpposingDirectionDivider() {
        val laneDrop = RoadMapScenes.union14OneWayLaneDrop2To1
        val center = laneDrop.pieceAt(MapCell(1, 1))
        val wideRoad = laneDrop.pieceAt(MapCell(1, 0))
        val narrowRoad = laneDrop.pieceAt(MapCell(1, 2))

        assertTrue(laneDrop.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_DROP_2_TO_1, center?.definition?.kind)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.NORTH) == true)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.SOUTH) == true)
        assertEquals(2, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(1, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            RoadLaneSideAllocation(1, 1),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.NORTH)
        )
        assertEquals(
            RoadLaneSideAllocation(0, 1),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.SOUTH)
        )
        assertEquals(2, wideRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(1, narrowRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union15_oneWayLaneGainKeepsExistingRightLane() {
        val laneGain = RoadMapScenes.union15OneWayLaneGain1To2
        val center = laneGain.pieceAt(MapCell(1, 1))
        val narrowRoad = laneGain.pieceAt(MapCell(1, 0))
        val wideRoad = laneGain.pieceAt(MapCell(1, 2))

        assertTrue(laneGain.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_GAIN_1_TO_2, center?.definition?.kind)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.NORTH) == true)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.SOUTH) == true)
        assertEquals(1, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(2, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            RoadLaneSideAllocation(0, 1),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.NORTH)
        )
        assertEquals(
            RoadLaneSideAllocation(1, 1),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.SOUTH)
        )
        assertEquals(1, narrowRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(2, wideRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union16_oneWayThreeLaneDropKeepsStableDivider() {
        val laneDrop = RoadMapScenes.union16OneWayLaneDrop3To2
        val center = laneDrop.pieceAt(MapCell(1, 1))
        val wideRoad = laneDrop.pieceAt(MapCell(1, 0))
        val narrowRoad = laneDrop.pieceAt(MapCell(1, 2))

        assertTrue(laneDrop.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_DROP_3_TO_2, center?.definition?.kind)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.NORTH) == true)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.SOUTH) == true)
        assertEquals(3, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(2, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            RoadLaneSideAllocation(1, 2),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.NORTH)
        )
        assertEquals(
            RoadLaneSideAllocation(1, 1),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.SOUTH)
        )
        assertEquals(3, wideRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(2, narrowRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union17_oneWayThreeLaneGainKeepsStableDivider() {
        val laneGain = RoadMapScenes.union17OneWayLaneGain2To3
        val center = laneGain.pieceAt(MapCell(1, 1))
        val narrowRoad = laneGain.pieceAt(MapCell(1, 0))
        val wideRoad = laneGain.pieceAt(MapCell(1, 2))

        assertTrue(laneGain.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_GAIN_2_TO_3, center?.definition?.kind)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.NORTH) == true)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.SOUTH) == true)
        assertEquals(2, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(3, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            RoadLaneSideAllocation(1, 1),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.NORTH)
        )
        assertEquals(
            RoadLaneSideAllocation(1, 2),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.SOUTH)
        )
        assertEquals(2, narrowRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(3, wideRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union18_oneWayFourLaneGainScalesLaneAllocation() {
        val laneGain = RoadMapScenes.union18OneWayLaneGain3To4
        val center = laneGain.pieceAt(MapCell(1, 1))
        val narrowRoad = laneGain.pieceAt(MapCell(1, 0))
        val wideRoad = laneGain.pieceAt(MapCell(1, 2))

        assertTrue(laneGain.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_GAIN_3_TO_4, center?.definition?.kind)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.NORTH) == true)
        assertTrue(center?.definition?.trafficProfile?.isOneWayAt(RoadPort.SOUTH) == true)
        assertEquals(3, center?.definition?.trafficProfile?.laneCountAt(RoadPort.NORTH))
        assertEquals(4, center?.definition?.trafficProfile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(
            RoadLaneSideAllocation(1, 2),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.NORTH)
        )
        assertEquals(
            RoadLaneSideAllocation(1, 3),
            center?.definition?.trafficProfile?.laneAllocationAt(RoadPort.SOUTH)
        )
        assertEquals(3, narrowRoad?.definition?.trafficProfile?.laneCount)
        assertEquals(4, wideRoad?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union19_trafficIslandKeepsTwoWaySingleLaneProfile() {
        val island = RoadMapScenes.union19TrafficIsland
        val center = island.pieceAt(MapCell(1, 1))
        val north = island.pieceAt(MapCell(1, 0))
        val south = island.pieceAt(MapCell(1, 2))

        assertTrue(island.validate().isEmpty())
        assertEquals(RoadPieceKind.TRAFFIC_ISLAND, center?.definition?.kind)
        assertEquals(false, center?.definition?.trafficProfile?.oneWay)
        assertEquals(2, center?.definition?.trafficProfile?.laneCount)
        assertEquals(2, north?.definition?.trafficProfile?.laneCount)
        assertEquals(2, south?.definition?.trafficProfile?.laneCount)
        assertEquals(
            1,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_SOUTH
            )
        )
        assertEquals(
            1,
            center?.definition?.trafficProfile?.lanesForDirectionAt(
                RoadPort.NORTH,
                RoadTravelDirection.TO_NORTH
            )
        )
    }

    @Test
    fun union20_pedestrianCrossingKeepsRoadConnections() {
        val crossing = RoadMapScenes.union20PedestrianCrossing
        val center = crossing.pieceAt(MapCell(1, 1))

        assertTrue(crossing.validate().isEmpty())
        assertEquals(RoadPieceKind.PEDESTRIAN_CROSSING, center?.definition?.kind)
        assertEquals(setOf(RoadPort.NORTH, RoadPort.SOUTH), center?.ports)
        assertEquals(2, center?.definition?.trafficProfile?.laneCount)
        assertEquals(false, center?.definition?.trafficProfile?.oneWay)
        assertEquals(
            RoadCenterlinePattern.YELLOW_SOLID,
            center?.definition?.trafficProfile?.centerlinePattern
        )
    }

    @Test
    fun union21_leftCornerConnectsNorthToWest() {
        val corner = RoadMapScenes.union21LeftCorner90
        val center = corner.pieceAt(MapCell(1, 1))

        assertTrue(corner.validate().isEmpty())
        assertEquals(RoadPieceKind.CORNER_90_LEFT, center?.definition?.kind)
        assertEquals(setOf(RoadPort.NORTH, RoadPort.WEST), center?.ports)
        assertEquals(2, center?.definition?.trafficProfile?.laneCount)
    }

    @Test
    fun union22_fourLaneTwoWayKeepsTwoLanesPerDirection() {
        val road = RoadMapScenes.union22FourLaneTwoWayStraight
        val center = road.pieceAt(MapCell(1, 1))
        val profile = center?.definition?.trafficProfile

        assertTrue(road.validate().isEmpty())
        assertEquals(RoadPieceKind.STRAIGHT, center?.definition?.kind)
        assertEquals(4, profile?.laneCount)
        assertEquals(2, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_NORTH))
        assertEquals(2, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH))
        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, profile?.centerlinePattern)
    }

    @Test
    fun union23_fourLanePedestrianCrossingMatchesAdjacentRoadProfile() {
        val crossing = RoadMapScenes.union23FourLanePedestrianCrossing
        val center = crossing.pieceAt(MapCell(1, 1))
        val profile = center?.definition?.trafficProfile

        assertTrue(crossing.validate().isEmpty())
        assertEquals(RoadPieceKind.PEDESTRIAN_CROSSING, center?.definition?.kind)
        assertEquals(4, profile?.laneCount)
        assertEquals(2, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_NORTH))
        assertEquals(2, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH))
        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, profile?.centerlinePattern)
    }

    @Test
    fun union24_fourWayIntersectionMatchesFourLaneApproaches() {
        val intersection = RoadMapScenes.union24FourWayFourLane
        val center = intersection.pieceAt(MapCell(1, 1))
        val profile = center?.definition?.trafficProfile

        assertTrue(intersection.validate().isEmpty())
        assertEquals(RoadPieceKind.INTERSECTION_4_WAY, center?.definition?.kind)
        assertEquals(setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.SOUTH, RoadPort.WEST), center?.ports)
        assertEquals(4, profile?.laneCount)
        assertEquals(4, profile?.laneCountAt(RoadPort.NORTH))
        assertEquals(2, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH))
        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, profile?.centerlinePattern)
    }

    @Test
    fun union25_fourLaneTIntersectionLeavesSouthernPortClosed() {
        val intersection = RoadMapScenes.union25FourLaneTIntersection
        val center = intersection.pieceAt(MapCell(1, 1))
        val profile = center?.definition?.trafficProfile

        assertTrue(intersection.validate().isEmpty())
        assertEquals(RoadPieceKind.INTERSECTION_T, center?.definition?.kind)
        assertEquals(setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST), center?.ports)
        assertEquals(4, profile?.laneCount)
        assertEquals(4, profile?.laneCountAt(RoadPort.NORTH))
        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, profile?.centerlinePattern)
    }

    @Test
    fun union26_sixLaneTwoWayKeepsThreeLanesPerDirection() {
        val road = RoadMapScenes.union26SixLaneTwoWayStraight
        val center = road.pieceAt(MapCell(1, 1))
        val profile = center?.definition?.trafficProfile

        assertTrue(road.validate().isEmpty())
        assertEquals(RoadPieceKind.STRAIGHT, center?.definition?.kind)
        assertEquals(6, profile?.laneCount)
        assertEquals(3, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_NORTH))
        assertEquals(3, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH))
        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, profile?.centerlinePattern)
    }

    @Test
    fun union27_sixToFourLaneDropKeepsThreeToTwoPerDirection() {
        val transition = RoadMapScenes.union27SixToFourLaneDrop
        val center = transition.pieceAt(MapCell(1, 1))
        val profile = center?.definition?.trafficProfile

        assertTrue(transition.validate().isEmpty())
        assertEquals(RoadPieceKind.LANE_DROP_3_TO_2, center?.definition?.kind)
        assertEquals(6, profile?.laneCount)
        assertEquals(6, profile?.laneCountAt(RoadPort.NORTH))
        assertEquals(4, profile?.laneCountAt(RoadPort.SOUTH))
        assertEquals(3, profile?.lanesForDirectionAt(RoadPort.NORTH, RoadTravelDirection.TO_SOUTH))
        assertEquals(2, profile?.lanesForDirectionAt(RoadPort.SOUTH, RoadTravelDirection.TO_SOUTH))
        assertEquals(RoadCenterlinePattern.YELLOW_SOLID, profile?.centerlinePattern)
    }

    @Test
    fun union28_urbanGridConnectsFourJunctionsAcrossSixteenPieces() {
        val grid = RoadMapScenes.union28UrbanGrid2x2

        assertTrue(grid.validate().isEmpty())
        assertEquals(4, grid.pieces.count {
            it.definition.kind == RoadPieceKind.INTERSECTION_4_WAY
        })
        assertEquals(12, grid.pieces.count {
            it.definition.kind == RoadPieceKind.STRAIGHT
        })
        assertEquals(16, grid.pieces.size)
        assertTrue(grid.pieceAt(MapCell(1, 1))?.ports?.containsAll(RoadPort.values().toSet()) == true)
        assertTrue(grid.pieceAt(MapCell(3, 3))?.ports?.containsAll(RoadPort.values().toSet()) == true)
        assertTrue(grid.pieces.all {
            it.definition.trafficProfile.centerlinePattern == RoadCenterlinePattern.YELLOW_SOLID
        })
    }

    @Test
    fun union29_compactMixedNeighborhoodValidatesMixedTopologies() {
        val neighborhood = RoadMapScenes.union29CompactMixedNeighborhood

        assertTrue(neighborhood.validate().isEmpty())
        assertEquals(2, neighborhood.columns)
        assertEquals(2, neighborhood.rows)
        assertEquals(4, neighborhood.pieces.size)
        assertEquals(1, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.CORNER_90
        })
        assertEquals(1, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.ROUNDABOUT_3_WAY
        })
        assertEquals(1, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.INTERSECTION_T
        })
        assertEquals(1, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.INTERSECTION_4_WAY
        })
        assertEquals(
            setOf(RoadPort.EAST, RoadPort.SOUTH),
            neighborhood.pieceAt(MapCell(0, 0))?.ports
        )
        assertEquals(
            setOf(RoadPort.NORTH, RoadPort.EAST, RoadPort.WEST),
            neighborhood.pieceAt(MapCell(1, 1))?.ports
        )
    }

    @Test
    fun union30_denseMixedNeighborhoodValidatesRepeatedShortJoins() {
        val neighborhood = RoadMapScenes.union30DenseMixedNeighborhood

        assertTrue(neighborhood.validate().isEmpty())
        assertEquals(3, neighborhood.columns)
        assertEquals(2, neighborhood.rows)
        assertEquals(6, neighborhood.pieces.size)
        assertEquals(2, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.CORNER_90
        })
        assertEquals(2, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.ROUNDABOUT_3_WAY
        })
        assertEquals(1, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.INTERSECTION_4_WAY
        })
        assertEquals(1, neighborhood.pieces.count {
            it.definition.kind == RoadPieceKind.INTERSECTION_T
        })
    }

    @Test
    fun straight_rotatesPortsClockwise() {
        val horizontal = RoadPiece(
            definition = RoadPieceCatalog.straight,
            cell = MapCell(0, 0),
            clockwiseQuarterTurns = 1
        )

        assertEquals(setOf(RoadPort.EAST, RoadPort.WEST), horizontal.ports)
    }

    @Test
    fun brokenInternalJoin_isRejected() {
        val broken = RoadMap(
            columns = 2,
            rows = 1,
            pieces = listOf(
                RoadPiece(RoadPieceCatalog.straight, MapCell(0, 0), clockwiseQuarterTurns = 1),
                RoadPiece(RoadPieceCatalog.straight, MapCell(1, 0))
            )
        )

        assertTrue(broken.validate().any { it.code == RoadMapIssueCode.PORT_MISMATCH })
    }

    private fun maxConsecutiveStraightPieces(map: RoadMap): Int {
        var maximum = 0

        map.pieces
            .filter { it.definition.kind == RoadPieceKind.STRAIGHT }
            .forEach { start ->
                val horizontal = RoadPort.EAST in start.ports
                val direction = if (horizontal) RoadPort.EAST else RoadPort.SOUTH
                val entry = direction.opposite()
                var current = start
                var length = 1

                while (true) {
                    val nextCell = when (direction) {
                        RoadPort.EAST -> current.cell.copy(column = current.cell.column + 1)
                        RoadPort.SOUTH -> current.cell.copy(row = current.cell.row + 1)
                        else -> current.cell
                    }
                    val next = map.pieceAt(nextCell)
                    if (next == null ||
                        next.definition.kind != RoadPieceKind.STRAIGHT ||
                        direction !in current.ports ||
                        entry !in next.ports
                    ) break

                    current = next
                    length += 1
                }
                maximum = maxOf(maximum, length)
            }

        return maximum
    }

}
