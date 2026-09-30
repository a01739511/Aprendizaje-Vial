package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapConfigurationTest {
    @Test
    fun individualMapConfigurationCoversEveryRegionExactlyOnce() {
        val configuration = IndividualMapConfiguration

        assertEquals(3, configuration.regionIds.maxOf { it.column } + 1)
        assertEquals(2, configuration.regionIds.maxOf { it.row } + 1)
        assertEquals(6, configuration.regionIds.size)
        assertEquals(configuration.regionIds.size, configuration.regionIds.toSet().size)
        assertTrue(configuration.regionIds.all { it.column >= 0 && it.row >= 0 })
        assertEquals(19, configuration.fallbackMap().columns)
        assertEquals(12, configuration.fallbackMap().rows)
    }

    @Test
    fun individualMapHasClosedPerimeterAndCenteredFourLaneAvenue() {
        val configuration = IndividualMapConfiguration
        val source = configuration.source()
        val map = RoadMap(
            columns = configuration.fallbackMap().columns,
            rows = configuration.fallbackMap().rows,
            pieces = configuration.regionIds
                .flatMap { source.load(it).pieces }
                .distinctBy(RoadPiece::cell)
        )

        assertTrue(map.validate().isEmpty())
        assertTrue(map.isConnected())

        map.pieces.forEach { piece ->
            if (piece.cell.column == 0) {
                assertFalse(RoadPort.WEST in piece.ports)
            }
            if (piece.cell.column == map.columns - 1) {
                assertFalse(RoadPort.EAST in piece.ports)
            }
            if (piece.cell.row == 0) {
                assertFalse(RoadPort.NORTH in piece.ports)
            }
            if (piece.cell.row == map.rows - 1) {
                assertFalse(RoadPort.SOUTH in piece.ports)
            }
        }

        val avenueRow = 5
        (0 until map.columns).forEach { column ->
            val piece = requireNotNull(map.pieceAt(MapCell(column, avenueRow)))
            assertTrue(RoadPort.EAST in piece.ports || column == map.columns - 1)
            assertTrue(RoadPort.WEST in piece.ports || column == 0)
            val horizontalPort = when {
                RoadPort.EAST in piece.ports -> RoadPort.EAST
                else -> RoadPort.WEST
            }
            val localPort = horizontalPort.rotate(-piece.clockwiseQuarterTurns)
            assertEquals(4, piece.definition.trafficProfile.laneCountAt(localPort))
        }
    }

    @Test
    fun currentIndividualMapPublishesItsDimensionsThroughTheVersionedWorldManifest() {
        val configuration = IndividualMapConfiguration
        val manifest = configuration.mapManifest

        assertEquals("individual-terra-v1", manifest.mapVersion)
        assertEquals(configuration.worldTileGrid, manifest.grid)
        assertEquals(19 * RoadMapTileSize.toDouble(), manifest.grid.worldWidth, 0.0)
        assertEquals(12 * RoadMapTileSize.toDouble(), manifest.grid.worldHeight, 0.0)
        assertEquals(RoadMapTileSize.toDouble(), manifest.grid.baseTileWorldSize, 0.0)
        assertEquals(RasterMapTileSelection.TilePixelSize, manifest.grid.tilePixelSize)
        assertEquals(
            setOf(MapTileLayer.FRAME, MapTileLayer.ROADS, MapTileLayer.STATIC_OBJECTS),
            manifest.layers.map { it.layer }.toSet()
        )
        assertTrue(manifest.slots.isEmpty())
    }

    @Test
    fun packagedOfflineGridMatchesTheStaticObjectsRasterBundle() {
        val grid = IndividualMapConfiguration.offlineTileGrid

        assertEquals(OfflineMapTileBundleRoots.TILE_PIXEL_SIZE, grid.tilePixelSize)
        assertEquals(OfflineMapTileBundleRoots.PADDING_WORLD, grid.paddingWorld, 0.0)
        assertEquals(OfflineMapTileBundleRoots.MINIMUM_LOD, grid.minimumLod)
        assertEquals(OfflineMapTileBundleRoots.MAXIMUM_LOD, grid.maximumLod)
        assertEquals(19 * RoadMapTileSize.toDouble(), grid.worldWidth, 0.0)
        assertEquals(12 * RoadMapTileSize.toDouble(), grid.worldHeight, 0.0)
    }
}
