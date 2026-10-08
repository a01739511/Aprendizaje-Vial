package mx.tec.a01739511.aprendizajevial.core.places

import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotStartMessage
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualPlaceProgressIsolationTest {
    @Test
    fun completedIndividualResultAdvancesOnlyItsPlace() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        val route = checkNotNull(
            progression.selectLevel(
                placeId = "G2",
                level = 1,
                sessionId = "individual-g2-1"
            )
        )
        assertEquals("G2", route.context.placeId)
        assertEquals("G2", GodotStartMessage(route.context).toPayload()["place_id"])

        assertTrue(
            progression.acceptResult(
                context = route.context,
                result = GameResult.completed(
                    sessionId = route.context.sessionId,
                    gameId = route.context.gameId
                )
            )
        )

        assertEquals(1, progression.maxLevelCompleted("G2"))
        assertEquals(0, progression.maxLevelCompleted("G9"))
        assertTrue(progression.isPlaceUnlocked("G9"))
        assertEquals(listOf(1), progression.selectableLevels("G9"))
    }

    @Test
    fun nonCompletedOrIncompleteResultsDoNotAdvanceProgress() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        val route = checkNotNull(
            progression.selectLevel(
                placeId = "G2",
                level = 1,
                sessionId = "individual-g2-invalid"
            )
        )

        assertTrue(
            !progression.acceptResult(
                context = route.context,
                result = GameResult.cancelled(route.context.sessionId, route.context.gameId)
            )
        )
        assertTrue(
            !progression.acceptResult(
                context = route.context,
                result = GameResult.error(
                    route.context.sessionId,
                    route.context.gameId,
                    "aborted"
                )
            )
        )
        val incompleteContext = GameLaunchContext(
            contractVersion = route.context.contractVersion,
            sessionId = route.context.sessionId,
            gameId = route.context.gameId,
            flow = GameFlow.INDIVIDUAL,
            mode = null,
            level = route.context.level,
            difficulty = route.context.difficulty,
            activePlayers = listOf(ActivePlayer("P1", PlayerCorner.BOTTOM_RIGHT)),
            currentRound = 1,
            totalRounds = 1,
            seed = route.context.seed
        )
        assertTrue(
            !progression.acceptResult(
                context = incompleteContext,
                result = GameResult.completed(
                    incompleteContext.sessionId,
                    incompleteContext.gameId
                )
            )
        )
        assertTrue(
            !progression.acceptResult(
                context = route.context,
                result = GameResult(
                    sessionId = route.context.sessionId,
                    gameId = route.context.gameId,
                    status = GameResultStatus.COMPLETED,
                    errorMessage = "incomplete"
                )
            )
        )

        assertEquals(0, progression.maxLevelCompleted("G2"))
    }

    @Test
    fun futureContractVersionDoesNotAdvanceIndividualProgress() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        val route = checkNotNull(
            progression.selectLevel(
                placeId = "G2",
                level = 1,
                sessionId = "individual-g2-future-contract"
            )
        )
        val futureContext = GameLaunchContext(
            contractVersion = route.context.contractVersion + 1,
            sessionId = route.context.sessionId,
            gameId = route.context.gameId,
            flow = route.context.flow,
            mode = route.context.mode,
            level = route.context.level,
            difficulty = route.context.difficulty,
            activePlayers = route.context.activePlayers,
            currentRound = route.context.currentRound,
            totalRounds = route.context.totalRounds,
            seed = route.context.seed,
            placeId = route.context.placeId
        )

        assertTrue(
            !progression.acceptResult(
                context = futureContext,
                result = GameResult.completed(
                    futureContext.sessionId,
                    futureContext.gameId
                )
            )
        )
        assertEquals(0, progression.maxLevelCompleted("G2"))
    }

    @Test
    fun foreignIdentityPlaceAndSkippedLevelDoNotAdvanceProgress() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        val route = checkNotNull(
            progression.selectLevel(
                placeId = "G2",
                level = 1,
                sessionId = "individual-g2-identity"
            )
        )
        val completed = GameResult.completed(
            route.context.sessionId,
            route.context.gameId
        )

        assertTrue(
            !progression.acceptResult(
                context = contextFrom(route.context, sessionId = "other-session"),
                result = completed
            )
        )
        assertTrue(
            !progression.acceptResult(
                context = route.context,
                result = GameResult.completed(
                    route.context.sessionId,
                    "puntos-calma"
                )
            )
        )
        val foreignPlace = contextFrom(
            route.context,
            sessionId = "individual-g9-identity",
            gameId = "puntos-calma",
            placeId = "G9"
        )
        assertTrue(
            !progression.acceptResult(
                context = foreignPlace,
                result = GameResult.completed(
                    foreignPlace.sessionId,
                    foreignPlace.gameId
                )
            )
        )
        val skippedLevel = contextFrom(
            route.context,
            sessionId = "individual-g2-skipped",
            level = 2,
            difficulty = "nivel-2"
        )
        assertTrue(
            !progression.acceptResult(
                context = skippedLevel,
                result = GameResult.completed(
                    skippedLevel.sessionId,
                    skippedLevel.gameId
                )
            )
        )
        assertEquals(0, progression.maxLevelCompleted("G2"))
        assertEquals(0, progression.maxLevelCompleted("G9"))
    }

    private fun contextFrom(
        base: GameLaunchContext,
        contractVersion: Int = base.contractVersion,
        sessionId: String = base.sessionId,
        gameId: String = base.gameId,
        level: Int = base.level,
        difficulty: String = base.difficulty,
        placeId: String? = base.placeId
    ): GameLaunchContext = GameLaunchContext(
        contractVersion = contractVersion,
        sessionId = sessionId,
        gameId = gameId,
        flow = base.flow,
        mode = base.mode,
        level = level,
        difficulty = difficulty,
        activePlayers = base.activePlayers,
        currentRound = base.currentRound,
        totalRounds = base.totalRounds,
        seed = base.seed,
        placeId = placeId
    )

    @Test
    fun levelsAdvanceIndependentlyWithinEachPlace() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        val secondPlace = checkNotNull(
            progression.selectLevel("G9", 1, "individual-g9-1")
        )

        assertTrue(
            progression.acceptResult(
                secondPlace.context,
                GameResult.completed(
                    secondPlace.context.sessionId,
                    secondPlace.context.gameId
                )
            )
        )
        assertTrue(
            !progression.acceptResult(
                secondPlace.context,
                GameResult.completed(
                    secondPlace.context.sessionId,
                    secondPlace.context.gameId
                )
            )
        )
        assertEquals(1, progression.maxLevelCompleted("G9"))
        assertEquals(0, progression.maxLevelCompleted("G2"))
        assertEquals(listOf(1), progression.selectableLevels("G2"))

        (2..5).forEach { level ->
            assertTrue(progression.completeLevel("G9", level))
        }
        assertEquals(5, progression.maxLevelCompleted("G9"))

        assertTrue(progression.completeLevel("G2", 1))
        assertEquals(1, progression.maxLevelCompleted("G2"))
        assertEquals(5, progression.maxLevelCompleted("G9"))
        assertEquals(listOf(1, 2), progression.selectableLevels("G2"))
    }
}
