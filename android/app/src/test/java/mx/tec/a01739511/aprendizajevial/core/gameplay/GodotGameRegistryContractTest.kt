package mx.tec.a01739511.aprendizajevial.core.gameplay

import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GodotGameRegistryContractTest {
    @Test
    fun everySelectableAndIndividualGameStartsThroughTheTemporaryTracerScene() {
        val registry = GodotGameRegistry.default()
        val gameIds = MiniGameCatalog.default().games.map { it.id } +
            IndividualPlaceManifest.default().places.map { it.gameId }

        gameIds.forEach { gameId ->
            val registration = registry.resolve(gameId)

            assertNotNull("Game $gameId must be registered", registration)
            assertEquals(
                "Game $gameId must use the current placeholder scene",
                GodotGameRegistry.TRACER_SCENE_PATH,
                registration?.scenePath
            )
        }
    }
}
