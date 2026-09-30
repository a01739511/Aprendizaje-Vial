package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualMapLayerRevealPolicyTest {
    @Test
    fun pan_or_zoom_keeps_existing_resource_alpha_and_reveals_only_new_resources() {
        val ledger = IndividualMapLayerRevealLedger(IndividualMapLayer.ROADS)
        val firstTile = IndividualMapRevealResourceKey.raster(
            RasterMapTileKey(level = 1, column = 0, row = 0)
        )
        val sharedTile = IndividualMapRevealResourceKey.raster(
            RasterMapTileKey(level = 1, column = 1, row = 0)
        )
        val addedTile = IndividualMapRevealResourceKey.raster(
            RasterMapTileKey(level = 1, column = 2, row = 0)
        )
        val initial = ledger.reconcile(
            profile = AnimationProfile.FULL,
            resourceKeys = listOf(firstTile, sharedTile),
            currentAlphas = emptyMap()
        )

        assertEquals(0f, initial.getValue(firstTile).startAlpha, 0f)
        assertEquals(0f, initial.getValue(sharedTile).startAlpha, 0f)

        val afterPan = ledger.reconcile(
            profile = AnimationProfile.FULL,
            resourceKeys = listOf(sharedTile, addedTile),
            currentAlphas = mapOf(sharedTile to 1f)
        )

        val retained = afterPan.getValue(sharedTile)
        val added = afterPan.getValue(addedTile)
        assertEquals(1f, retained.startAlpha, 0f)
        assertEquals(0, retained.durationMillis)
        assertFalse(retained.shouldRestart)
        assertEquals(0f, added.startAlpha, 0f)
        assertEquals(AnimationTokens.ContentFadeIn.fullDurationMillis, added.durationMillis)
        assertTrue(added.shouldRestart)
        assertFalse(added.fadeOut)
    }

    @Test
    fun returning_to_a_seen_resource_does_not_reveal_it_again_but_new_tile_version_does() {
        val ledger = IndividualMapLayerRevealLedger(IndividualMapLayer.CONSTRUCTIONS)
        val existingTile = IndividualMapRevealResourceKey.staticObjects(
            MapTileKey(
                mapVersion = "map-v1",
                layer = MapTileLayer.STATIC_OBJECTS,
                lod = 2,
                column = 4,
                row = 8,
                tilePixelSize = 256,
                paddingWorld = 16.0
            )
        )
        val replacedTile = IndividualMapRevealResourceKey.staticObjects(
            MapTileKey(
                mapVersion = "map-v1",
                layer = MapTileLayer.STATIC_OBJECTS,
                lod = 2,
                column = 4,
                row = 8,
                tilePixelSize = 256,
                paddingWorld = 16.0,
                resourceHash = "a".repeat(64)
            )
        )
        ledger.reconcile(
            profile = AnimationProfile.FULL,
            resourceKeys = listOf(existingTile),
            currentAlphas = emptyMap()
        )

        val returned = ledger.reconcile(
            profile = AnimationProfile.FULL,
            resourceKeys = listOf(existingTile),
            currentAlphas = mapOf(existingTile to 1f)
        ).getValue(existingTile)
        val replaced = ledger.reconcile(
            profile = AnimationProfile.FULL,
            resourceKeys = listOf(replacedTile),
            currentAlphas = mapOf(existingTile to 1f)
        ).getValue(replacedTile)

        assertEquals(1f, returned.startAlpha, 0f)
        assertFalse(returned.shouldRestart)
        assertEquals(0f, replaced.startAlpha, 0f)
        assertTrue(replaced.shouldRestart)
    }

    @Test
    fun regional_resource_identity_tracks_region_and_map_version_not_viewport_generation() {
        val original = IndividualMapRevealResourceKey.regionalRoad(
            mapVersion = "roads-v1",
            region = MapRegionId(column = 1, row = 2)
        )
        val sameRegionAfterPan = IndividualMapRevealResourceKey.regionalRoad(
            mapVersion = "roads-v1",
            region = MapRegionId(column = 1, row = 2)
        )
        val adjacentRegion = IndividualMapRevealResourceKey.regionalRoad(
            mapVersion = "roads-v1",
            region = MapRegionId(column = 2, row = 2)
        )
        val replacedGeneration = IndividualMapRevealResourceKey.regionalRoad(
            mapVersion = "roads-v2",
            region = MapRegionId(column = 1, row = 2)
        )

        assertEquals(original, sameRegionAfterPan)
        assertTrue(original != adjacentRegion)
        assertTrue(original != replacedGeneration)
    }

    @Test
    fun a_new_generation_starts_a_layer_reveal_without_fading_out_the_previous_one() {
        val previous = IndividualMapRevealIdentity(
            layer = IndividualMapLayer.ROADS,
            generation = 3L,
            resourceKey = "regions-3"
        )
        val next = previous.copy(
            generation = 4L,
            resourceKey = "regions-4"
        )

        val plan = IndividualMapRevealPolicy.plan(
            profile = AnimationProfile.FULL,
            identity = next,
            visibleIdentity = previous
        )

        assertEquals(0f, plan.startAlpha, 0f)
        assertEquals(1f, plan.targetAlpha, 0f)
        assertEquals(AnimationTokens.ContentFadeIn.fullDurationMillis, plan.durationMillis)
        assertTrue(plan.shouldRestart)
        assertTrue(plan.keepPreviousVisible)
        assertFalse(plan.fadeOut)
    }

    @Test
    fun recomposition_of_the_visible_identity_does_not_restart_its_reveal() {
        val identity = IndividualMapRevealIdentity(
            layer = IndividualMapLayer.CONSTRUCTIONS,
            generation = 7L,
            resourceKey = "static-objects-7"
        )

        val plan = IndividualMapRevealPolicy.plan(
            profile = AnimationProfile.FULL,
            identity = identity,
            visibleIdentity = identity
        )

        assertEquals(1f, plan.startAlpha, 0f)
        assertEquals(1f, plan.targetAlpha, 0f)
        assertEquals(0, plan.durationMillis)
        assertFalse(plan.shouldRestart)
        assertTrue(plan.keepPreviousVisible)
        assertFalse(plan.fadeOut)
    }

    @Test
    fun all_async_layers_use_the_profile_token_and_off_is_immediate() {
        IndividualMapLayer.entries.forEach { layer ->
            val identity = IndividualMapRevealIdentity(
                layer = layer,
                generation = 1L,
                resourceKey = layer.name
            )

            val reduced = IndividualMapRevealPolicy.plan(
                profile = AnimationProfile.REDUCED,
                identity = identity
            )
            val off = IndividualMapRevealPolicy.plan(
                profile = AnimationProfile.OFF,
                identity = identity
            )

            assertEquals(
                AnimationTokens.ContentFadeIn.fullDurationMillis / 2,
                reduced.durationMillis
            )
            assertEquals(0f, reduced.startAlpha, 0f)
            assertEquals(1f, off.startAlpha, 0f)
            assertEquals(0, off.durationMillis)
            assertTrue(off.isImmediate)
        }
    }

    @Test
    fun a_profile_change_retargets_from_the_current_alpha_without_restarting() {
        val identity = IndividualMapRevealIdentity(
            layer = IndividualMapLayer.ROADS,
            generation = 9L,
            resourceKey = "regions-9"
        )

        val reduced = IndividualMapRevealPolicy.retarget(
            profile = AnimationProfile.REDUCED,
            identity = identity,
            currentAlpha = .35f
        )
        val off = IndividualMapRevealPolicy.retarget(
            profile = AnimationProfile.OFF,
            identity = identity,
            currentAlpha = .35f
        )

        assertEquals(.35f, reduced.startAlpha, 0f)
        assertEquals(AnimationTokens.ContentFadeIn.fullDurationMillis / 2, reduced.durationMillis)
        assertFalse(reduced.shouldRestart)
        assertEquals(.35f, off.startAlpha, 0f)
        assertTrue(off.isImmediate)
        assertFalse(off.fadeOut)
    }
}
