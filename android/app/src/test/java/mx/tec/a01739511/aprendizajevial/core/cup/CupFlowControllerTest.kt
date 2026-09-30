package mx.tec.a01739511.aprendizajevial.core.cup

import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CupFlowControllerTest {
    @Test
    fun startingACupPublishesTheFirstRoundInTheDeclaredOrder() {
        val configuration = configureMultiplayerGame(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS,
            totalRounds = 3
        )

        val cup = CupFlowController.start(
            sessionId = "cup-1",
            configuration = configuration,
            roundGameIds = listOf("game-a", "game-b", "game-c")
        )

        val snapshot = cup.snapshot()
        assertEquals(CupPhase.GAMEPLAY, snapshot.phase)
        assertEquals(1, snapshot.currentRound)
        assertEquals("game-a", snapshot.currentGameId)
        assertEquals(listOf("game-a", "game-b", "game-c"), snapshot.roundGameIds)
    }

    @Test
    fun aCompletedRoundRequiresRecapBeforeTheNextRoundAndIgnoresDuplicateResults() {
        val configuration = configureMultiplayerGame(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS,
            totalRounds = 3
        )
        val cup = CupFlowController.start(
            sessionId = "cup-2",
            configuration = configuration,
            roundGameIds = listOf("game-a", "game-b", "game-c")
        )
        val result = mx.tec.a01739511.aprendizajevial.core.minigames.GameResult.completed(
            sessionId = "cup-2",
            gameId = "game-a",
            points = mapOf("P1" to 10, "P2" to 8)
        )

        assertTrue(cup.acceptResult(result))
        assertEquals(CupPhase.RECAP, cup.snapshot().phase)
        assertFalse(cup.acceptResult(result))
        assertTrue(cup.continueAfterRecap())
        assertEquals(CupPhase.GAMEPLAY, cup.snapshot().phase)
        assertEquals(2, cup.snapshot().currentRound)
        assertEquals("game-b", cup.snapshot().currentGameId)
    }

    @Test
    fun teamsAccumulateByTeamAndTheFinalRecapLeadsToThePodium() {
        val configuration = configureMultiplayerGame(
            playerCount = 4,
            mode = MultiplayerMode.TEAMS,
            totalRounds = 1
        )
        val cup = CupFlowController.start(
            sessionId = "cup-teams",
            configuration = configuration,
            roundGameIds = listOf("game-a")
        )

        assertEquals(setOf("left", "right"), cup.snapshot().scoringTargetIds)
        assertTrue(
            cup.acceptResult(
                mx.tec.a01739511.aprendizajevial.core.minigames.GameResult.completed(
                    sessionId = "cup-teams",
                    gameId = "game-a",
                    points = mapOf("left" to 12, "right" to 9)
                )
            )
        )
        assertEquals(mapOf("left" to 12, "right" to 9), cup.snapshot().points)
        assertTrue(cup.continueAfterRecap())
        assertEquals(CupPhase.PODIUM, cup.snapshot().phase)
    }

    @Test
    fun cancellingTheCupClearsPointsAndRejectsLateOrDuplicateAdvances() {
        val configuration = configureMultiplayerGame(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS,
            totalRounds = 3
        )
        val cup = CupFlowController.start(
            sessionId = "cup-cancel",
            configuration = configuration,
            roundGameIds = listOf("game-a", "game-b", "game-c")
        )
        val result = mx.tec.a01739511.aprendizajevial.core.minigames.GameResult.completed(
            sessionId = "cup-cancel",
            gameId = "game-a",
            points = mapOf("P1" to 4)
        )

        assertTrue(cup.acceptResult(result))
        assertTrue(cup.cancel())
        assertEquals(CupPhase.CANCELLED, cup.snapshot().phase)
        assertTrue(cup.snapshot().points.isEmpty())
        assertFalse(cup.acceptResult(result))
        assertFalse(cup.continueAfterRecap())
    }

    @Test
    fun playerPointsAccumulateAcrossRoundsWithoutChangingTheRoundOrder() {
        val configuration = configureMultiplayerGame(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS,
            totalRounds = 3
        )
        val cup = CupFlowController.start(
            sessionId = "cup-points",
            configuration = configuration,
            roundGameIds = listOf("game-a", "game-b", "game-c")
        )

        assertTrue(
            cup.acceptResult(
                mx.tec.a01739511.aprendizajevial.core.minigames.GameResult.completed(
                    sessionId = "cup-points",
                    gameId = "game-a",
                    points = mapOf("P1" to 10, "P2" to 8)
                )
            )
        )
        assertTrue(cup.continueAfterRecap())
        assertTrue(
            cup.acceptResult(
                mx.tec.a01739511.aprendizajevial.core.minigames.GameResult.completed(
                    sessionId = "cup-points",
                    gameId = "game-b",
                    points = mapOf("P1" to 3, "P2" to 4)
                )
            )
        )

        assertEquals(mapOf("P1" to 13, "P2" to 12), cup.snapshot().points)
        assertTrue(cup.continueAfterRecap())
        assertEquals(CupPhase.GAMEPLAY, cup.snapshot().phase)
        assertTrue(
            cup.acceptResult(
                mx.tec.a01739511.aprendizajevial.core.minigames.GameResult.completed(
                    sessionId = "cup-points",
                    gameId = "game-c",
                    points = emptyMap()
                )
            )
        )
        assertTrue(cup.continueAfterRecap())
        assertEquals(CupPhase.PODIUM, cup.snapshot().phase)
    }
}
