package mx.tec.a01739511.aprendizajevial.core.places

import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualPlaceProgressionTest {
    @Test
    fun manifestAndProgressionExposeThePublicIndividualFlow() {
        val manifest = IndividualPlaceManifest.default()
        val store = InMemoryIndividualProgressStore()
        val progression = IndividualPlaceProgression(
            manifest = manifest,
            progress = IndividualProgress(store)
        )

        assertEquals(listOf("G2", "G9"), manifest.places.map { it.placeId })
        assertEquals(PlaceBounds(2_413, 8_285, 512, 512), manifest.requirePlace("G2").bounds)
        assertEquals(PlaceBounds(9_388, 2_412, 512, 512), manifest.requirePlace("G9").bounds)
        assertEquals(
            listOf("cruza-calle", "puntos-calma"),
            manifest.places.map { it.gameId }
        )
        assertEquals("Escuela de manejo", manifest.requirePlace("G9").name)
        assertTrue(manifest.places.all { it.levels.size == 5 })
        assertTrue(
            manifest.places.all { place ->
                place.levels.zipWithNext().all { (current, next) ->
                    current.difficulty.level < next.difficulty.level
                }
            }
        )

        assertTrue(progression.isPlaceUnlocked("G2"))
        assertTrue(progression.isPlaceUnlocked("G9"))
        assertFalse(progression.isPlaceUnlocked("G11"))
        assertEquals(listOf(1), progression.selectableLevels("G2"))
        assertEquals(listOf(1), progression.selectableLevels("G9"))
        assertNull(progression.selectLevel("G9", 2))
        assertNull(progression.selectLevel("G2", 2))

        val firstLaunch = progression.selectLevel(
            placeId = "G2",
            level = 1,
            sessionId = "individual-g2-1",
            seed = 7L
        )
        assertNotNull(firstLaunch)
        assertTrue(firstLaunch is AppRoute.Gameplay)
        assertEquals(GameFlow.INDIVIDUAL, (firstLaunch as AppRoute.Gameplay).context.flow)
        assertEquals("cruza-calle", firstLaunch.context.gameId)
        assertTrue(manifest.requirePlace("G2").gameDefinition.supports(firstLaunch.context))

        val secondLaunch = progression.selectLevel(
            placeId = "G9",
            level = 1,
            sessionId = "individual-g9-1",
            seed = 9L
        )
        assertTrue(secondLaunch is AppRoute.Gameplay)
        assertEquals("puntos-calma", (secondLaunch as AppRoute.Gameplay).context.gameId)
        assertTrue(progression.completeLevel("G9", 1))
        assertEquals(1, progression.maxLevelCompleted("G9"))
        assertEquals(0, progression.maxLevelCompleted("G2"))

        assertTrue(progression.completeLevel("G2", 1))
        assertFalse(progression.completeLevel("G2", 1))
        assertEquals(1, progression.maxLevelCompleted("G2"))
        assertEquals(listOf(1, 2), progression.selectableLevels("G2"))

        (2..5).forEach { level ->
            assertTrue(progression.completeLevel("G2", level))
        }
        assertEquals(5, progression.maxLevelCompleted("G2"))
        assertTrue(progression.isPlaceUnlocked("G9"))
        assertEquals(listOf(1, 2), progression.selectableLevels("G9"))

        (2..5).forEach { level ->
            assertTrue(progression.completeLevel("G9", level))
        }
        assertNull(progression.selectLevel("L01", 1))
        assertNull(progression.selectLevel("G11", 1))

        val recreated = IndividualPlaceProgression(
            manifest = manifest,
            progress = IndividualProgress(store)
        )
        assertEquals(5, recreated.maxLevelCompleted("G2"))
        assertEquals(5, recreated.maxLevelCompleted("G9"))
        assertTrue(recreated.isPlaceUnlocked("G9"))
    }

    @Test
    fun popupStateIsResolvedByPlaceIdAndExposesProgressAndLevels() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        (1..5).forEach { level ->
            assertTrue(progression.completeLevel("G2", level))
        }

        val popup = progression.popupState("G9")

        assertNotNull(popup)
        assertEquals("G9", popup?.placeId)
        assertEquals("Escuela de manejo", popup?.name)
        assertEquals(0, popup?.maxLevelCompleted)
        assertEquals(5, popup?.totalLevels)
        assertEquals(listOf(1), popup?.levels?.filter { it.isSelectable }?.map { it.level })
        assertNull(progression.popupState("L01"))
    }
}
