package mx.tec.a01739511.aprendizajevial.core.cup

import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CupFlowControllerTest {
    @Test
    fun startingACupPublishesTheFirstRoundInTheDeclaredOrder() {
        val cup = startCup("cup-1", listOf("game-a", "game-b", "game-c"))

        val snapshot = cup.snapshot()
        assertEquals(CupPhase.GAMEPLAY, snapshot.phase)
        assertEquals(1, snapshot.currentRound)
        assertEquals(0, snapshot.completedRounds)
        assertEquals("game-a", snapshot.currentGameId)
        assertEquals(listOf("game-a", "game-b", "game-c"), snapshot.roundGameIds)
    }

    @Test
    fun aCompletedRoundImmediatelyAdvancesToTheNextSelectedGame() {
        val cup = startCup("cup-2", listOf("game-a", "game-b", "game-c"))
        val result = GameResult.completed(
            sessionId = "cup-2",
            gameId = "game-a",
            points = mapOf("P1" to 10, "P2" to 8)
        )

        assertTrue(cup.acceptResult(result))
        assertFalse(cup.acceptResult(result))
        assertEquals(CupPhase.GAMEPLAY, cup.snapshot().phase)
        assertEquals(2, cup.snapshot().currentRound)
        assertEquals(1, cup.snapshot().completedRounds)
        assertEquals("game-b", cup.snapshot().currentGameId)
    }

    @Test
    fun completingTheFinalRoundEndsTheCupWithoutASeparatePresentationPhase() {
        val cup = startCup("cup-final-round", listOf("game-a"))

        assertTrue(cup.acceptResult(GameResult.completed("cup-final-round", "game-a")))

        val snapshot = cup.snapshot()
        assertEquals(CupPhase.COMPLETE, snapshot.phase)
        assertEquals(1, snapshot.completedRounds)
        assertEquals(null, snapshot.currentGameId)
    }

    @Test
    fun foreignFutureLateAndErrorResultsDoNotAdvanceTheActiveRound() {
        val cup = startCup("cup-result-identity", listOf("game-a", "game-b", "game-c"))

        assertFalse(cup.acceptResult(GameResult.completed("other-session", "game-a")))
        assertFalse(cup.acceptResult(GameResult.completed("cup-result-identity", "game-b")))
        assertFalse(
            cup.acceptResult(
                GameResult.error("cup-result-identity", "game-a", "engine failed")
            )
        )
        assertEquals("game-a", cup.snapshot().currentGameId)

        assertTrue(cup.acceptResult(GameResult.completed("cup-result-identity", "game-a")))
        assertFalse(cup.acceptResult(GameResult.completed("cup-result-identity", "game-a")))
        assertEquals("game-b", cup.snapshot().currentGameId)
    }

    @Test
    fun cancellationResultForTheActiveRoundEndsTheCupAndRejectsLateResults() {
        val cup = startCup("cup-active-cancel", listOf("game-a", "game-b", "game-c"))

        assertTrue(cup.acceptResult(GameResult.completed("cup-active-cancel", "game-a")))
        assertTrue(cup.acceptResult(GameResult.cancelled("cup-active-cancel", "game-b")))
        assertEquals(CupPhase.CANCELLED, cup.snapshot().phase)
        assertEquals(0, cup.snapshot().completedRounds)
        assertEquals(null, cup.session.activeSessionId)
        assertFalse(cup.acceptResult(GameResult.completed("cup-active-cancel", "game-b")))
    }

    @Test
    fun cancellationFromThePreviousRoundCannotCancelTheCurrentRound() {
        val cup = startCup("cup-late-cancel", listOf("game-a", "game-b", "game-c"))

        assertTrue(cup.acceptResult(GameResult.completed("cup-late-cancel", "game-a")))
        assertFalse(cup.acceptResult(GameResult.cancelled("cup-late-cancel", "game-a")))
        assertEquals(CupPhase.GAMEPLAY, cup.snapshot().phase)
        assertEquals("game-b", cup.snapshot().currentGameId)
    }

    @Test
    fun manuallyCancellingTheCupMakesLateCallbacksInert() {
        val cup = startCup("cup-cancel", listOf("game-a", "game-b", "game-c"))

        assertTrue(cup.cancel())
        assertEquals(CupPhase.CANCELLED, cup.snapshot().phase)
        assertFalse(cup.acceptResult(GameResult.completed("cup-cancel", "game-a")))
        assertFalse(cup.cancel())
    }

    private fun startCup(sessionId: String, roundGameIds: List<String>): CupFlowController =
        CupFlowController.start(
            sessionId = sessionId,
            configuration = configureMultiplayerGame(
                playerCount = 2,
                mode = MultiplayerMode.NO_TEAMS,
                totalRounds = roundGameIds.size
            ),
            roundGameIds = roundGameIds
        )
}
