package mx.tec.a01739511.aprendizajevial.core.gameplay

import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GodotGameHostTest {
    @Test
    fun productionBridgeUsesTheVersionedMainPackWithoutEagerEngineCreation() {
        assertEquals(
            listOf("--main-pack", "res://godot/la-ciudad-paciente.pck"),
            GodotAndroidEngineBridge.mainPackCommandLine()
        )
        assertEquals(GODOT_CONTRACT_VERSION, GodotAndroidEngineBridge.CONTRACT_VERSION)
    }

    @Test
    fun validGameLoadsLazilyAndAcceptsExactlyOneFinalResult() {
        val bridge = RecordingGodotEngineBridge()
        val results = mutableListOf<GameResult>()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(
                    GodotSceneRegistration(
                        gameId = "tracer",
                        scenePath = "res://scenes/Tracer.tscn"
                    )
                )
            ),
            engine = bridge,
            onResult = results::add
        )
        val context = GameLaunchContext(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = "session-1",
            gameId = "tracer",
            flow = GameFlow.INDIVIDUAL,
            mode = null,
            level = 1,
            difficulty = "tracer",
            activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
            currentRound = 1,
            totalRounds = 1,
            seed = 7L
        )

        assertEquals(0, bridge.loadCount)
        assertEquals(GodotLaunchStatus.STARTED, host.start(context).status)
        assertEquals(1, bridge.loadCount)
        assertEquals("res://scenes/Tracer.tscn", bridge.loadedScenePath)

        val completed = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = "session-1",
            gameId = "tracer",
            status = GameResultStatus.COMPLETED,
            points = mapOf("P1" to 10)
        )
        assertTrue(bridge.emit(completed))
        assertFalse(bridge.emit(completed))
        assertEquals(1, results.size)
        assertEquals(GameResultStatus.COMPLETED, results.single().status)
        assertEquals(mapOf("P1" to 10), results.single().points)
    }

    @Test
    fun cancellationPublishesOneCancelledResultAndRejectsLateGodotMessages() {
        val bridge = RecordingGodotEngineBridge()
        val results = mutableListOf<GameResult>()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn"))
            ),
            engine = bridge,
            onResult = results::add
        )
        val context = GameLaunchContext(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = "session-cancelled",
            gameId = "tracer",
            flow = GameFlow.INDIVIDUAL,
            mode = null,
            level = 1,
            difficulty = "tracer",
            activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
            currentRound = 1,
            totalRounds = 1,
            seed = 9L
        )
        val lateCompleted = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = "session-cancelled",
            gameId = "tracer",
            status = GameResultStatus.COMPLETED
        )

        assertTrue(host.start(context).started)
        assertTrue(host.cancel("session-cancelled"))
        assertFalse(host.cancel("session-cancelled"))
        assertFalse(bridge.emit(lateCompleted))
        assertEquals(listOf(GameResultStatus.CANCELLED), results.map(GameResult::status))
        assertEquals(1, bridge.cancelCount)
    }

    @Test
    fun startingAnotherRoundReleasesThePreviousSceneOnTheSameHost() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn"))
            ),
            engine = bridge
        )

        assertTrue(host.start(tracerContext("round-1")).started)
        assertTrue(host.start(tracerContext("round-2")).started)
        assertEquals(2, bridge.loadCount)
        assertEquals(1, bridge.releaseCount)
        assertEquals("round-2", host.activeSessionId)
        assertFalse(
            host.receive(
                GodotResultMessage(
                    contractVersion = GODOT_CONTRACT_VERSION,
                    sessionId = "round-1",
                    gameId = "tracer",
                    status = GameResultStatus.COMPLETED
                )
            )
        )
    }

    @Test
    fun leavingGameplayReleasesTheSceneButKeepsTheProcessEngineReusable() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn"))
            ),
            engine = bridge
        )

        assertTrue(host.start(tracerContext("round-1")).started)
        host.releaseActiveSession()

        assertEquals(0, bridge.closeCount)
        assertTrue(host.start(tracerContext("round-2")).started)
        assertEquals(2, bridge.loadCount)
    }

    @Test
    fun releasingTheActiveSessionIsIdempotentAcrossTemporaryExitAndDispose() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn"))
            ),
            engine = bridge
        )

        assertTrue(host.start(tracerContext("temporary-exit")).started)
        host.releaseActiveSession()
        host.releaseActiveSession()

        assertEquals(1, bridge.cancelCount)
        assertEquals(1, bridge.releaseCount)
    }

    @Test
    fun processProviderReturnsOneLogicalHost() {
        val bridge = RecordingGodotEngineBridge()
        val registry = GodotGameRegistry(
            listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn"))
        )

        val first = GodotGameHostProcess.obtain(registry, bridge)
        val second = GodotGameHostProcess.obtain(registry, bridge)

        assertSame(first, second)
        GodotGameHostProcess.close()
    }

    private fun tracerContext(sessionId: String): GameLaunchContext = GameLaunchContext(
        contractVersion = GODOT_CONTRACT_VERSION,
        sessionId = sessionId,
        gameId = "tracer",
        flow = GameFlow.INDIVIDUAL,
        mode = null,
        level = 1,
        difficulty = "tracer",
        activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
        currentRound = 1,
        totalRounds = 1,
        seed = 11L
    )

    private class RecordingGodotEngineBridge : GodotEngineBridge {
        var loadCount: Int = 0
            private set
        var loadedScenePath: String? = null
            private set
        var releaseCount: Int = 0
            private set
        private var onMessage: ((GodotMessage) -> Boolean)? = null
        var cancelCount: Int = 0
            private set
        var closeCount: Int = 0
            private set

        override fun loadScene(
            scene: GodotSceneRegistration,
            start: GodotStartMessage,
            onMessage: (GodotMessage) -> Boolean
        ): Boolean {
            loadCount += 1
            loadedScenePath = scene.scenePath
            this.onMessage = onMessage
            return true
        }

        override fun cancelScene(sessionId: String): Boolean {
            cancelCount += 1
            return true
        }

        override fun releaseScene() {
            releaseCount += 1
            loadedScenePath = null
        }

        override fun close() {
            closeCount += 1
        }

        fun emit(message: GodotMessage): Boolean = onMessage?.invoke(message) ?: false
    }
}
