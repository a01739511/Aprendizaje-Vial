package mx.tec.a01739511.aprendizajevial.core.minigames

import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.cup.CupSession
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameContractsTest {
    @Test
    fun gameDefinitionAcceptsAValidIndividualConfiguration() {
        val definition = GameDefinition(
            gameId = "cruza-calle",
            supportedFlows = setOf(GameFlow.INDIVIDUAL, GameFlow.MULTIPLAYER),
            supportedModes = setOf(MultiplayerMode.NO_TEAMS, MultiplayerMode.TEAMS),
            difficulties = listOf(
                DifficultyConfiguration(level = 1, key = "calm")
            ),
            supportedPlayerCounts = setOf(1, 2, 3, 4),
            supportedRoundCounts = setOf(1, 3, 5)
        )

        assertTrue(definition.supports(GameFlow.INDIVIDUAL, difficultyLevel = 1))
    }

    @Test
    fun gameDefinitionAcceptsAContextOnlyWhenItsDifficultyAndLaunchChoicesMatch() {
        val definition = GameDefinition(
            gameId = "cruza-calle",
            supportedFlows = setOf(GameFlow.INDIVIDUAL),
            supportedModes = emptySet(),
            difficulties = listOf(
                DifficultyConfiguration(level = 1, key = "calm")
            ),
            supportedPlayerCounts = setOf(1),
            supportedRoundCounts = setOf(1)
        )
        val context = GameLaunchContext(
            contractVersion = 1,
            sessionId = "session-1",
            gameId = "cruza-calle",
            flow = GameFlow.INDIVIDUAL,
            mode = null,
            level = 1,
            difficulty = "calm",
            activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
            currentRound = 1,
            totalRounds = 1,
            seed = 1L
        )

        assertTrue(definition.supports(context))
    }

    @Test
    fun launchContextCarriesTheVersionedMultiplayerConfiguration() {
        val context = GameLaunchContext(
            contractVersion = 1,
            sessionId = "session-1",
            gameId = "cruza-calle",
            flow = GameFlow.MULTIPLAYER,
            mode = MultiplayerMode.TEAMS,
            level = 2,
            difficulty = "calm",
            activePlayers = listOf(
                ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT, "right"),
                ActivePlayer("P2", PlayerCorner.TOP_LEFT, "left")
            ),
            currentRound = 1,
            totalRounds = 3,
            seed = 42L
        )

        assertEquals(1, context.contractVersion)
        assertEquals(GameFlow.MULTIPLAYER, context.flow)
        assertEquals(MultiplayerMode.TEAMS, context.mode)
        assertEquals(listOf(PlayerCorner.BOTTOM_RIGHT, PlayerCorner.TOP_LEFT), context.corners)
        assertEquals(mapOf("P1" to "right", "P2" to "left"), context.teams)
        assertEquals(1, context.currentRound)
        assertEquals(3, context.totalRounds)
        assertEquals(42L, context.seed)
    }

    @Test
    fun resultDeliveryAcceptsOnlyOneResultAndRejectsResultsAfterCancellation() {
        val delivery = GameResultDelivery(sessionId = "session-1", gameId = "cruza-calle")
        val completed = GameResult(
            sessionId = "session-1",
            gameId = "cruza-calle",
            status = GameResultStatus.COMPLETED,
            points = mapOf("P1" to 100)
        )

        assertTrue(delivery.deliver(completed))
        assertFalse(delivery.deliver(completed))
        assertEquals(completed, delivery.result)

        val cancelledDelivery = GameResultDelivery(
            sessionId = "session-2",
            gameId = "cruza-calle"
        )
        assertTrue(cancelledDelivery.cancel())
        assertFalse(
            cancelledDelivery.deliver(
                GameResult(
                    sessionId = "session-2",
                    gameId = "cruza-calle",
                    status = GameResultStatus.COMPLETED
                )
            )
        )
        assertNull(cancelledDelivery.result)

        val resultCancelledDelivery = GameResultDelivery(
            sessionId = "session-3",
            gameId = "cruza-calle"
        )
        assertTrue(
            resultCancelledDelivery.deliver(
                GameResult.cancelled("session-3", "cruza-calle")
            )
        )
        assertTrue(resultCancelledDelivery.isCancelled)
    }

    @Test
    fun resultContractRepresentsCompletedCancelledAndErrorOutcomes() {
        assertEquals(
            GameResultStatus.COMPLETED,
            GameResult.completed("session-1", "cruza-calle").status
        )
        assertEquals(
            GameResultStatus.CANCELLED,
            GameResult.cancelled("session-1", "cruza-calle").status
        )
        assertEquals(
            GameResultStatus.ERROR,
            GameResult.error("session-1", "cruza-calle", "engine unavailable").status
        )
    }

    @Test
    fun individualProgressPersistsOnlyTheHighestCompletedLevelPerPlace() {
        val store = InMemoryIndividualProgressStore()
        val firstSession = IndividualProgress(store)

        assertEquals(0, firstSession.maxLevelCompleted("G2"))
        assertTrue(firstSession.completeLevel("G2", 3))
        assertFalse(firstSession.completeLevel("G2", 2))

        val recreatedSession = IndividualProgress(store)

        assertEquals(3, recreatedSession.maxLevelCompleted("G2"))
        assertEquals(mapOf("G2" to 3), recreatedSession.snapshot())
    }

    @Test
    fun cancellationAfterAllCupRoundsIsRejectedAsLate() {
        val session = CupSession(
            sessionId = "cup-complete",
            roundGameIds = listOf("cruza-calle"),
            activePlayerIds = setOf("P1")
        )

        assertTrue(
            session.recordResult(
                GameResult.completed("cup-complete", "cruza-calle", mapOf("P1" to 5))
            )
        )
        assertFalse(
            session.recordResult(
                GameResult.cancelled("cup-complete", "cruza-calle")
            )
        )
        assertFalse(session.isCancelled)
        assertEquals(1, session.completedRoundCount)
    }

    @Test
    fun cancellingCupSessionClearsRoundProgressAndRejectsLaterResults() {
        val session = CupSession(
            sessionId = "cup-1",
            roundGameIds = listOf("cruza-calle", "memorama"),
            activePlayerIds = setOf("P1", "P2")
        )

        assertFalse(
            session.recordResult(
                GameResult.completed(
                    sessionId = "cup-1",
                    gameId = "cruza-calle",
                    points = mapOf("UNKNOWN" to 10)
                )
            )
        )
        assertEquals(0, session.completedRoundCount)

        assertTrue(
            session.recordResult(
                GameResult.completed(
                    sessionId = "cup-1",
                    gameId = "cruza-calle",
                    points = mapOf("P1" to 10, "P2" to 8)
                )
            )
        )
        assertEquals(1, session.completedRoundCount)

        assertTrue(session.cancel())
        assertTrue(session.isCancelled)
        assertNull(session.activeSessionId)
        assertEquals(0, session.completedRoundCount)
        assertFalse(
            session.recordResult(
                GameResult.completed(
                    sessionId = "cup-1",
                    gameId = "memorama",
                    points = mapOf("P1" to 20, "P2" to 20)
                )
            )
        )

        val resultCancelledSession = CupSession(
            sessionId = "cup-2",
            roundGameIds = listOf("cruza-calle", "memorama"),
            activePlayerIds = setOf("P1")
        )
        assertTrue(
            resultCancelledSession.recordResult(
                GameResult.completed("cup-2", "cruza-calle", mapOf("P1" to 5))
            )
        )
        assertTrue(
            resultCancelledSession.recordResult(
                GameResult.cancelled("cup-2", "memorama")
            )
        )
        assertTrue(resultCancelledSession.isCancelled)
        assertEquals(0, resultCancelledSession.completedRoundCount)
    }
}
