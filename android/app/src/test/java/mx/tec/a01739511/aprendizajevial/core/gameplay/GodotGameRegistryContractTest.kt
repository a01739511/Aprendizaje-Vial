package mx.tec.a01739511.aprendizajevial.core.gameplay

import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GodotGameRegistryContractTest {
    @Test
    fun everySelectableMiniGameStartsThroughTheTemporaryTracerScene() {
        val registry = GodotGameRegistry.default()
        val selectableGames = MiniGameCatalog.default().games

        selectableGames.forEach { game ->
            val registration = registry.resolve(game.id)

            assertNotNull("Selectable game ${game.id} must be registered", registration)
            assertEquals(
                "Selectable game ${game.id} must use the current placeholder scene",
                GodotGameRegistry.TRACER_SCENE_PATH,
                registration?.scenePath
            )
        }
    }
}
