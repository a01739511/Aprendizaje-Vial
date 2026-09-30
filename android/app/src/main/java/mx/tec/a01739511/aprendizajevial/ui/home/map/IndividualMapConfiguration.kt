package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest

/** Single source of truth for the map and its deterministic regional layout. */
internal object IndividualMapConfiguration {
    private const val HORIZONTAL_CROP_NUMERATOR = 3
    private const val HORIZONTAL_CROP_DENOMINATOR = 5
    private const val CENTRAL_AVENUE_ROW = 5
    private const val SOURCE_MAP_COLUMNS = 32
    private const val SOURCE_MAP_ROWS = 20
    private const val MAP_COLUMNS =
        SOURCE_MAP_COLUMNS * HORIZONTAL_CROP_NUMERATOR / HORIZONTAL_CROP_DENOMINATOR
    private const val MAP_ROWS =
        SOURCE_MAP_ROWS * HORIZONTAL_CROP_NUMERATOR / HORIZONTAL_CROP_DENOMINATOR
    private val croppedMap: RoadMap by lazy(LazyThreadSafetyMode.NONE) {
        buildIndividualMap(cropMap(RoadMapScenes.union35TerraRectangularCity)).also { map ->
            check(map.columns == MAP_COLUMNS && map.rows == MAP_ROWS) {
                "The individual-map dimensions must match its viewport metadata."
            }
        }
    }
    private val mapColumns = MAP_COLUMNS
    private val mapRows = MAP_ROWS
    val mapDimensions: MapDimensions = MapDimensions(
        width = mapColumns,
        height = mapRows
    )

    /** Interactive places are data-only and do not create or move map geometry. */
    val placeManifest: IndividualPlaceManifest = IndividualPlaceManifest.default()

    val regionSize: RegionSize = RegionSize(width = 8, height = 8)
    val regionIds: List<MapRegionId> = buildList {
        val regionColumns = (mapColumns + regionSize.width - 1) / regionSize.width
        val regionRows = (mapRows + regionSize.height - 1) / regionSize.height
        for (row in 0 until regionRows) {
            for (column in 0 until regionColumns) {
                add(MapRegionId(column = column, row = row))
            }
        }
    }

    /** Canonical world grid shared by current and future static map layers. */
    val worldTileGrid: WorldTileGrid = WorldTileGrid(
        worldWidth = mapDimensions.width * RoadMapTileSize.toDouble(),
        worldHeight = mapDimensions.height * RoadMapTileSize.toDouble(),
        baseTileWorldSize = RoadMapTileSize.toDouble(),
        tilePixelSize = RasterMapTileSelection.TilePixelSize,
        paddingWorld = RoadMapTileSize.toDouble(),
        minimumLod = -4,
        maximumLod = 4
    )

    /** Grid emitted by the currently packaged offline raster bundles. */
    val offlineTileGrid: WorldTileGrid = worldTileGrid.copy(
        tilePixelSize = OfflineMapTileBundleRoots.TILE_PIXEL_SIZE,
        paddingWorld = OfflineMapTileBundleRoots.PADDING_WORLD,
        minimumLod = OfflineMapTileBundleRoots.MINIMUM_LOD,
        maximumLod = OfflineMapTileBundleRoots.MAXIMUM_LOD
    )

    /** Native-resolution tiles cut from the standalone illustrated map image. */
    val illustratedTileGrid: WorldTileGrid = worldTileGrid.copy(
        tilePixelSize = IllustratedMapTileBundle.TILE_PIXEL_SIZE,
        paddingWorld = IllustratedMapTileBundle.PADDING_WORLD,
        minimumLod = IllustratedMapTileBundle.MINIMUM_LOD,
        maximumLod = IllustratedMapTileBundle.MAXIMUM_LOD
    )

    /** Versioned layer/slot contract; object slots remain intentionally empty. */
    val mapManifest: WorldMapManifest = WorldMapManifest(
        mapVersion = "individual-terra-v1",
        grid = worldTileGrid,
        layers = listOf(
            MapLayerManifest(
                layer = MapTileLayer.FRAME,
                source = "svg:individual-map-frame",
                renderer = "vector",
                version = "frame-v1",
                cachePolicy = MapTileCachePolicy.MEMORY
            ),
            MapLayerManifest(
                layer = MapTileLayer.ROADS,
                source = "roads:individual-terra",
                renderer = "raster",
                version = "roads-v1",
                cachePolicy = MapTileCachePolicy.MEMORY
            ),
            MapLayerManifest(
                layer = MapTileLayer.STATIC_OBJECTS,
                source = "catalog:static-objects",
                renderer = "data-driven",
                version = "static-objects-v8-edge-to-edge",
                cachePolicy = MapTileCachePolicy.MEMORY
            )
        ),
        slots = emptyList()
    )

    /** Versioned, data-only catalog consumed by the future object tile provider. */
    val staticObjectsCatalog: StaticObjectsSlotCatalog = StaticObjectsSlotCatalog(
        mapVersion = mapManifest.mapVersion,
        slots = mapManifest.slots
    )

    /** Complete vector fallback shown while regional content is loading. */
    fun fallbackMap(): RoadMap = croppedMap

    fun source(): RoadMapRegionSource = LazyRoadMapRegionSource {
        PartitionedRoadMapRegionSource(
            roadMap = croppedMap,
            partitioner = RoadMapRegionPartitioner(
                coreColumns = regionSize.width,
                coreRows = regionSize.height
            )
        )
    }

    private fun cropMap(map: RoadMap): RoadMap {
        val columns = map.columns * HORIZONTAL_CROP_NUMERATOR / HORIZONTAL_CROP_DENOMINATOR
        val rows = map.rows * HORIZONTAL_CROP_NUMERATOR / HORIZONTAL_CROP_DENOMINATOR
        return map.copy(
            columns = columns,
            rows = rows,
            pieces = map.pieces.filter { piece ->
                piece.cell.column in 0 until columns && piece.cell.row in 0 until rows
            },
            routes = map.routes.filter { route ->
                route.steps.all { step ->
                    step.cell.column in 0 until columns && step.cell.row in 0 until rows
                }
            }
        )
    }

    private fun buildIndividualMap(map: RoadMap): RoadMap {
        require(CENTRAL_AVENUE_ROW in 0 until map.rows) {
            "The central avenue row must fit inside the cropped map."
        }

        val occupiedCells = buildSet {
            addAll(map.pieces.map(RoadPiece::cell))
            addAll(
                (0 until map.columns).flatMap { column ->
                    listOf(
                        MapCell(column, 0),
                        MapCell(column, map.rows - 1)
                    )
                }
            )
            addAll(
                (1 until map.rows - 1).flatMap { row ->
                    listOf(
                        MapCell(0, row),
                        MapCell(map.columns - 1, row)
                    )
                }
            )
            addAll((0 until map.columns).map { column ->
                MapCell(column, CENTRAL_AVENUE_ROW)
            })
        }

        val pieces = occupiedCells
            .sortedWith(compareBy<MapCell> { it.row }.thenBy { it.column })
            .map { cell ->
                generatedPiece(
                    cell = cell,
                    occupiedCells = occupiedCells
                )
            }

        return RoadMap(
            columns = map.columns,
            rows = map.rows,
            pieces = pieces
        )
    }

    private fun generatedPiece(
        cell: MapCell,
        occupiedCells: Set<MapCell>
    ): RoadPiece {
        val worldPorts = RoadPort.values()
            .filter { port -> neighbor(cell, port) in occupiedCells }
            .toSet()
        require(worldPorts.isNotEmpty()) { "Every individual-map cell must have a road port." }

        val kind = when {
            worldPorts.size == 1 -> RoadPieceKind.DEAD_END
            worldPorts.size == 2 &&
                (worldPorts == setOf(RoadPort.NORTH, RoadPort.SOUTH) ||
                    worldPorts == setOf(RoadPort.EAST, RoadPort.WEST)) -> RoadPieceKind.STRAIGHT
            worldPorts.size == 2 -> RoadPieceKind.CORNER_90
            worldPorts.size == 3 -> RoadPieceKind.INTERSECTION_T
            worldPorts.size == 4 -> RoadPieceKind.INTERSECTION_4_WAY
            else -> error("Unsupported individual-map port shape: $worldPorts")
        }
        val localPorts = when (kind) {
            RoadPieceKind.DEAD_END -> setOf(RoadPort.NORTH)
            RoadPieceKind.STRAIGHT -> setOf(RoadPort.NORTH, RoadPort.SOUTH)
            RoadPieceKind.CORNER_90 -> setOf(RoadPort.NORTH, RoadPort.EAST)
            RoadPieceKind.INTERSECTION_T -> setOf(
                RoadPort.NORTH,
                RoadPort.EAST,
                RoadPort.WEST
            )
            RoadPieceKind.INTERSECTION_4_WAY -> RoadPort.values().toSet()
            else -> error("Unsupported individual-map piece kind: $kind")
        }
        val turns = (0..3).first { quarterTurns ->
            localPorts.map { it.rotate(quarterTurns) }.toSet() == worldPorts
        }
        val worldLaneCounts = worldPorts.associateWith { port ->
            if (cell.row == CENTRAL_AVENUE_ROW &&
                (port == RoadPort.EAST || port == RoadPort.WEST)
            ) {
                4
            } else {
                2
            }
        }
        val localLaneCounts = localPorts.associateWith { localPort ->
            worldLaneCounts.getValue(localPort.rotate(turns))
        }
        val laneCount = localLaneCounts.values.maxOrNull() ?: 2
        val profile = RoadTrafficProfile(
            laneCount = laneCount,
            oneWay = false,
            laneCountByPort = localLaneCounts.filterValues { it != laneCount },
            lanesByTravelDirectionByPort = localLaneCounts.mapValues { (_, lanes) ->
                mapOf(
                    RoadTravelDirection.TO_NORTH to lanes / 2,
                    RoadTravelDirection.TO_SOUTH to lanes - lanes / 2
                )
            },
            centerlinePattern = RoadCenterlinePattern.YELLOW_SOLID
        )

        return RoadPiece(
            definition = RoadPieceDefinition(
                id = "individual-${kind.name.lowercase()}-${localLaneCounts.values.joinToString("")}",
                kind = kind,
                localPorts = localPorts,
                trafficProfile = profile
            ),
            cell = cell,
            clockwiseQuarterTurns = turns
        )
    }

    private fun neighbor(cell: MapCell, port: RoadPort): MapCell = when (port) {
        RoadPort.NORTH -> MapCell(cell.column, cell.row - 1)
        RoadPort.EAST -> MapCell(cell.column + 1, cell.row)
        RoadPort.SOUTH -> MapCell(cell.column, cell.row + 1)
        RoadPort.WEST -> MapCell(cell.column - 1, cell.row)
    }

    private class LazyRoadMapRegionSource(
        factory: () -> RoadMapRegionSource
    ) : RoadMapRegionSource {
        private val delegate: RoadMapRegionSource by lazy(factory)

        override fun load(id: MapRegionId): RoadMapRegion = delegate.load(id)
    }
}
