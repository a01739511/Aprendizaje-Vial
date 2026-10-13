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
    fun productionBridgeUsesTheVersionedMainPackAndDisablesGodotSplash() {
        assertEquals(
            listOf(
                "--main-pack",
                "res://godot/la-ciudad-paciente.pck",
                "--disable_godot_splash"
            ),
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
                        scenePath = "res://scenes/Tracer.tscn",
                        individualEnabled = true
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

        val startPayload = checkNotNull(bridge.loadedStart).toPayload()
        assertEquals(
            mapOf(
                "protocol_version" to GODOT_CONTRACT_VERSION,
                "type" to "START",
                "session_id" to "session-1",
                "game_id" to "tracer",
                "flow" to "INDIVIDUAL",
                "mode" to null,
                "place_id" to null,
                "level" to 1,
                "difficulty" to "tracer",
                "current_round" to 1,
                "total_rounds" to 1,
                "seed" to 7L,
                "active_players" to listOf(
                    mapOf(
                        "player_id" to "P1",
                        "corner" to "BOTTOM_RIGHT",
                        "team_id" to null
                    )
                )
            ),
            startPayload
        )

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
    fun preparingTheEngineDoesNotStartAGameSession() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(
                    GodotSceneRegistration(
                        gameId = "tracer",
                        scenePath = "res://scenes/Tracer.tscn",
                        individualEnabled = true
                    )
                )
            ),
            engine = bridge
        )

        assertTrue(host.prepareEngine())
        assertEquals(1, bridge.prepareCount)
        assertEquals(0, bridge.loadCount)
        assertEquals(null, host.activeSessionId)
    }

    @Test
    fun invalidContractAndUnknownGameNeverInitializeTheEngine() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
            ),
            engine = bridge
        )

        assertEquals(
            GodotLaunchStatus.CONTRACT_MISMATCH,
            host.start(tracerContext("version-mismatch", contractVersion = 2)).status
        )
        assertEquals(
            GodotLaunchStatus.UNKNOWN_GAME,
            host.start(tracerContext("unknown-game", gameId = "unknown-game")).status
        )
        assertEquals(0, bridge.loadCount)
    }

    @Test
    fun foreignSessionOrGameResultDoesNotConsumeTheActiveSession() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
            ),
            engine = bridge
        )

        assertTrue(host.start(tracerContext("identity-check")).started)
        assertFalse(
            host.receive(
                GodotResultMessage(
                    contractVersion = GODOT_CONTRACT_VERSION,
                    sessionId = "other-session",
                    gameId = "tracer",
                    status = GameResultStatus.COMPLETED
                )
            )
        )
        assertFalse(
            host.receive(
                GodotResultMessage(
                    contractVersion = GODOT_CONTRACT_VERSION,
                    sessionId = "identity-check",
                    gameId = "other-game",
                    status = GameResultStatus.COMPLETED
                )
            )
        )
        assertEquals("identity-check", host.activeSessionId)
        assertTrue(
            host.receive(
                GodotResultMessage(
                    contractVersion = GODOT_CONTRACT_VERSION,
                    sessionId = "identity-check",
                    gameId = "tracer",
                    status = GameResultStatus.COMPLETED
                )
            )
        )
    }

    @Test
    fun cancellationPublishesOneCancelledResultAndRejectsLateGodotMessages() {
        val bridge = RecordingGodotEngineBridge()
        val results = mutableListOf<GameResult>()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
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
    fun incomingCancelledAndErrorResultsAreDeliveredOnce() {
        val bridge = RecordingGodotEngineBridge()
        val results = mutableListOf<GameResult>()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
            ),
            engine = bridge,
            onResult = results::add
        )
        val cancelled = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = "incoming-cancel",
            gameId = "tracer",
            status = GameResultStatus.CANCELLED
        )
        val error = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = "incoming-error",
            gameId = "tracer",
            status = GameResultStatus.ERROR,
            errorMessage = "engine failed"
        )

        assertTrue(host.start(tracerContext("incoming-cancel")).started)
        assertTrue(host.receive(cancelled))
        assertFalse(host.receive(cancelled))
        assertTrue(host.start(tracerContext("incoming-error")).started)
        assertTrue(host.receive(error))
        assertFalse(host.receive(error))
        assertEquals(
            listOf(GameResultStatus.CANCELLED, GameResultStatus.ERROR),
            results.map(GameResult::status)
        )
    }

    @Test
    fun startingAnotherRoundReleasesThePreviousSceneOnTheSameHost() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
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
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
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
    fun activityRecreationPreservesSessionAndDeliversQueuedResultToReboundListener() {
        val bridge = RecordingGodotEngineBridge()
        val previousResults = mutableListOf<GameResult>()
        val reboundResults = mutableListOf<GameResult>()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
            ),
            engine = bridge,
            onResult = previousResults::add
        )
        val context = tracerContext("survives-recreation")

        assertTrue(host.start(context).started)
        host.onActivityPause()
        host.onActivityDestroyed(isChangingConfigurations = true)
        assertEquals(0, bridge.cancelCount)
        assertEquals(0, bridge.closeCount)

        host.onActivityCreated()
        assertEquals(GodotLaunchStatus.ACTIVE_SESSION, host.start(context).status)
        assertEquals(1, bridge.loadCount)

        val result = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = context.sessionId,
            gameId = context.gameId,
            status = GameResultStatus.COMPLETED
        )
        assertTrue(bridge.emit(result))
        assertTrue(previousResults.isEmpty())

        host.setResultListener(reboundResults::add)
        assertTrue(reboundResults.isEmpty())
        host.onActivityResume()

        assertEquals(listOf(result.toGameResult()), reboundResults)
        assertTrue(previousResults.isEmpty())
        assertEquals(1, bridge.loadCount)
        assertEquals(0, bridge.cancelCount)
    }

    @Test
    fun finishingActivityCancelsSessionAndAllowsFreshLaunchOnSameProcessHost() {
        val bridge = RecordingGodotEngineBridge()
        val previousResults = mutableListOf<GameResult>()
        val nextResults = mutableListOf<GameResult>()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
            ),
            engine = bridge,
            onResult = previousResults::add
        )
        val endingContext = tracerContext("ending-execution")

        assertTrue(host.start(endingContext).started)
        host.onActivityPause()
        host.onActivityDestroyed(isChangingConfigurations = false)

        assertEquals(null, host.activeSessionId)
        assertEquals(1, bridge.cancelCount)
        assertEquals(1, bridge.releaseCount)
        assertEquals(0, bridge.closeCount)
        assertTrue(previousResults.isEmpty())
        assertFalse(
            host.receive(
                GodotResultMessage(
                    contractVersion = GODOT_CONTRACT_VERSION,
                    sessionId = endingContext.sessionId,
                    gameId = endingContext.gameId,
                    status = GameResultStatus.COMPLETED
                )
            )
        )

        host.onActivityCreated()
        host.onActivityResume()
        host.setResultListener(nextResults::add)
        val nextContext = tracerContext("new-execution")
        assertTrue(host.start(nextContext).started)
        assertEquals(2, bridge.loadCount)
        assertEquals("new-execution", host.activeSessionId)

        assertTrue(
            bridge.emit(
                GodotResultMessage(
                    contractVersion = GODOT_CONTRACT_VERSION,
                    sessionId = nextContext.sessionId,
                    gameId = nextContext.gameId,
                    status = GameResultStatus.COMPLETED
                )
            )
        )
        assertEquals(1, nextResults.size)
        assertTrue(previousResults.isEmpty())
    }

    @Test
    fun releasingTheActiveSessionIsIdempotentAcrossTemporaryExitAndDispose() {
        val bridge = RecordingGodotEngineBridge()
        val host = GodotGameHost(
            registry = GodotGameRegistry(
                listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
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
            listOf(GodotSceneRegistration("tracer", "res://scenes/Tracer.tscn", individualEnabled = true))
        )

        val first = GodotGameHostProcess.obtain(registry, bridge)
        val second = GodotGameHostProcess.obtain(registry, bridge)

        assertSame(first, second)
        GodotGameHostProcess.close()
    }

    private fun tracerContext(
        sessionId: String,
        gameId: String = "tracer",
        contractVersion: Int = GODOT_CONTRACT_VERSION
    ): GameLaunchContext = GameLaunchContext(
        contractVersion = contractVersion,
        sessionId = sessionId,
        gameId = gameId,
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
        var prepareCount: Int = 0
            private set
        var loadCount: Int = 0
            private set
        var loadedScenePath: String? = null
            private set
        var loadedStart: GodotStartMessage? = null
            private set
        var releaseCount: Int = 0
            private set
        private var onMessage: ((GodotMessage) -> Boolean)? = null
        var cancelCount: Int = 0
            private set
        var closeCount: Int = 0
            private set
        var activityCreatedCount: Int = 0
            private set
        var activityDestroyedCount: Int = 0
            private set
        var lastActivityDestroyWasConfigurationChange: Boolean? = null
            private set

        override fun prepareEngine(): Boolean {
            prepareCount += 1
            return true
        }

        override fun loadScene(
            scene: GodotSceneRegistration,
            start: GodotStartMessage,
            onMessage: (GodotMessage) -> Boolean
        ): Boolean {
            loadCount += 1
            loadedScenePath = scene.scenePath
            loadedStart = start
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

        override fun onHostActivityCreated() {
            activityCreatedCount += 1
        }

        override fun onHostActivityDestroyed(isChangingConfigurations: Boolean) {
            activityDestroyedCount += 1
            lastActivityDestroyWasConfigurationChange = isChangingConfigurations
        }

        fun emit(message: GodotMessage): Boolean = onMessage?.invoke(message) ?: false
    }
}
