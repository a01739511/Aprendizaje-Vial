package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WorldMapManifestReaderTest {
    @Test
    fun unsupportedSchemaVersionIsRejectedBeforeAProductionManifestIsAccepted() {
        val error = runCatching {
            WorldMapManifestReader.read(
                """
                {
                  "schemaVersion": 2,
                  "mapVersion": "individual-terra-v2",
                  "grid": {},
                  "layers": [],
                  "slots": []
                }
                """.trimIndent()
            )
        }.exceptionOrNull()

        assertTrue(
            "An unsupported schema must be rejected diagnostically: " +
                "${error?.javaClass?.name}: ${error?.message}",
            error is IllegalArgumentException &&
                error.message.orEmpty().contains("schemaVersion")
        )
    }

    @Test
    fun validFixtureReadsVersionedLayersAndResolvesTheSameTileKeysRepeatedly() {
        val fixture = requireNotNull(javaClass.getResource("/map-manifest-v1.json"))
            .readText()

        val manifest = WorldMapManifestReader.read(fixture)
        val viewport = MapWorldBounds(900.0, 900.0, 1_000.0, 1_000.0)
        val firstSelection = WorldMapTileSelection.select(
            viewport = viewport,
            grid = manifest.grid,
            mapVersion = manifest.mapVersion,
            layer = MapTileLayer.ROADS,
            lod = 1
        )
        val repeatedSelection = WorldMapTileSelection.select(
            viewport = viewport,
            grid = manifest.grid,
            mapVersion = manifest.mapVersion,
            layer = MapTileLayer.ROADS,
            lod = 1
        )

        assertEquals("individual-terra-fixture-v1", manifest.mapVersion)
        assertEquals(setOf(MapTileLayer.FRAME, MapTileLayer.ROADS, MapTileLayer.STATIC_OBJECTS),
            manifest.layers.map { it.layer }.toSet())
        assertEquals(4, manifest.layer(MapTileLayer.ROADS).lods.single { it.lod == 1 }.columns)
        assertEquals(firstSelection, repeatedSelection)
        assertEquals(4, firstSelection.size)
        assertTrue(firstSelection.all { it.mapVersion == manifest.mapVersion })
        assertTrue(firstSelection.all { it.lod == 1 && it.layer == MapTileLayer.ROADS })
        assertEquals(setOf("P1", "G1"), manifest.slots.map { it.id }.toSet())
    }

    @Test
    fun optionalArtworkKeyIsLoadedFromTheVersionedSlotCatalog() {
        val fixture = requireNotNull(javaClass.getResource("/map-manifest-v1.json"))
            .readText()
            .replace(
                "\"artworkKey\": null",
                "\"artworkKey\": \"fixture:p1\""
            )

        val manifest = WorldMapManifestReader.read(fixture)

        assertEquals("fixture:p1", manifest.slot("P1").artworkKey)
        assertTrue(manifest.slot("P1").hasArtwork)
    }

    @Test
    fun staticObjectFixturePublishesPieceAndGroupSlotsWithoutOpaqueTileBytes() {
        val fixture = requireNotNull(javaClass.getResource("/map-manifest-v1.json"))
            .readText()

        val manifest = WorldMapManifestReader.read(fixture)
        val staticObjects = manifest.layer(MapTileLayer.STATIC_OBJECTS)

        assertEquals(setOf("P1", "G1"), manifest.slots.map { it.id }.toSet())
        assertEquals(setOf("piece", "group"), manifest.slots.map { it.family }.toSet())
        assertTrue(manifest.slots.all { !it.hasArtwork })
        assertTrue(staticObjects.lods.all { it.totalBytes == 0L })
    }

    @Test
    fun lodGridMismatchIsRejectedWithAFieldDiagnostic() {
        val invalidFixture = requireNotNull(javaClass.getResource("/map-manifest-v1.json"))
            .readText()
            .replaceFirst("\"columns\": 4", "\"columns\": 5")

        val error = runCatching { WorldMapManifestReader.read(invalidFixture) }.exceptionOrNull()

        assertTrue(
            "A LOD/grid mismatch must be rejected diagnostically: " +
                "${error?.javaClass?.name}: ${error?.message}",
            error is IllegalArgumentException && error.message.orEmpty().contains("columns")
        )
    }

    @Test
    fun publicValidatorRejectsAnInMemoryManifestWithoutProductionLods() {
        val manifest = WorldMapManifest(
            mapVersion = "in-memory-v1",
            grid = WorldTileGrid(
                worldWidth = 2_048.0,
                worldHeight = 2_048.0,
                baseTileWorldSize = 1_024.0,
                tilePixelSize = 256,
                paddingWorld = 64.0,
                minimumLod = 0,
                maximumLod = 1
            ),
            layers = MapTileLayer.entries.map { layer ->
                MapLayerManifest(
                    layer = layer,
                    source = "fixture:$layer",
                    renderer = "raster-tiles",
                    version = "${layer.manifestId}-v1",
                    cachePolicy = MapTileCachePolicy.MEMORY
                )
            },
            slots = emptyList()
        )

        val validation = WorldMapManifestValidator.validate(manifest)

        assertFalse(validation.isValid)
        assertTrue(validation.errors.any { it.contains("frame") && it.contains("LOD") })
        assertTrue(validation.errors.any { it.contains("roads") && it.contains("LOD") })
    }

    @Test
    fun malformedJsonIsRejectedWithoutUsingAndroidJsonStubs() {
        val error = runCatching {
            WorldMapManifestReader.read("{\"schemaVersion\": 1, \"mapVersion\":")
        }.exceptionOrNull()

        assertTrue(
            "Malformed JSON must be rejected diagnostically: " +
                "${error?.javaClass?.name}: ${error?.message}",
            error is IllegalArgumentException && error.message.orEmpty().contains("malformed")
        )
    }

    @Test
    fun lodByteBudgetOverflowIsRejected() {
        val invalidFixture = requireNotNull(javaClass.getResource("/map-manifest-v1.json"))
            .readText()
            .replaceFirst("\"byteBudget\": 131072", "\"byteBudget\": 1")

        val error = runCatching { WorldMapManifestReader.read(invalidFixture) }.exceptionOrNull()

        assertTrue(
            "A byte-budget overflow must be rejected: " +
                "${error?.javaClass?.name}: ${error?.message}",
            error is IllegalArgumentException && error.message.orEmpty().contains("byte budget")
        )
    }
}
