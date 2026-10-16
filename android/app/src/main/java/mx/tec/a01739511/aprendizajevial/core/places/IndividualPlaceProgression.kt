package mx.tec.a01739511.aprendizajevial.core.places

import java.util.Collections
import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress

/** Public state for one level as shown by the single place popup. */
data class IndividualLevelState(
    val level: Int,
    val isCompleted: Boolean,
    val isSelectable: Boolean
)

/** Public state for one place, derived from the manifest and max-level progress. */
data class IndividualPlaceState(
    val placeId: String,
    val name: String,
    val isUnlocked: Boolean,
    val maxLevelCompleted: Int,
    val levels: List<IndividualLevelState>
)

/** Data consumed by the one reusable place popup. */
data class IndividualPlacePopupState(
    val placeId: String,
    val name: String,
    val maxLevelCompleted: Int,
    val totalLevels: Int,
    val levels: List<IndividualLevelState>
)

/** Aggregate individual progress across every place in the manifest. */
data class IndividualOverallProgress(
    val approvedLevels: Int,
    val totalLevels: Int
) {
    val fraction: Float
        get() = approvedLevels.toFloat() / totalLevels

    init {
        require(totalLevels > 0) { "Total individual levels must be positive." }
        require(approvedLevels in 0..totalLevels) {
            "Approved individual levels must be within the manifest total."
        }
    }
}

/** Android-owned unlock, level selection and launch rules for the individual map. */
class IndividualPlaceProgression(
    val manifest: IndividualPlaceManifest,
    val progress: IndividualProgress
) {
    /** Counts approved levels across all places, independent of difficulty or zone. */
    fun overallProgress(): IndividualOverallProgress {
        val completedByPlace = progress.snapshot()
        val totalLevels = manifest.places.sumOf { place -> place.levels.size }
        val approvedLevels = manifest.places.sumOf { place ->
            (completedByPlace[place.placeId] ?: 0).coerceIn(0, place.levels.size)
        }
        return IndividualOverallProgress(
            approvedLevels = approvedLevels,
            totalLevels = totalLevels
        )
    }

    fun maxLevelCompleted(placeId: String): Int =
        manifest.place(placeId)?.let { place ->
            progress.maxLevelCompleted(place.placeId).coerceIn(0, place.levels.size)
        } ?: 0

    fun isPlaceUnlocked(placeId: String): Boolean = manifest.place(placeId) != null

    fun levelState(placeId: String, level: Int): IndividualLevelState? {
        val place = manifest.place(placeId) ?: return null
        if (level !in 1..place.levels.size) return null

        val maxCompleted = maxLevelCompleted(placeId)
        return IndividualLevelState(
            level = level,
            isCompleted = level <= maxCompleted,
            isSelectable = level <= maxCompleted + 1
        )
    }

    fun selectableLevels(placeId: String): List<Int> {
        val place = manifest.place(placeId) ?: return emptyList()
        val maxCompleted = maxLevelCompleted(placeId)
        return (1..place.levels.size)
            .filter { level -> level <= maxCompleted + 1 }
    }

    fun state(placeId: String): IndividualPlaceState? {
        val place = manifest.place(placeId) ?: return null
        val maxCompleted = maxLevelCompleted(placeId)
        val unlocked = isPlaceUnlocked(placeId)
        return IndividualPlaceState(
            placeId = place.placeId,
            name = place.name,
            isUnlocked = unlocked,
            maxLevelCompleted = maxCompleted,
            levels = Collections.unmodifiableList(
                place.levels.map { level ->
                    IndividualLevelState(
                        level = level.level,
                        isCompleted = level.level <= maxCompleted,
                        isSelectable = level.level <= maxCompleted + 1
                    )
                }
            )
        )
    }

    /** Resolves the popup payload by place id; unknown map slots have no popup. */
    fun popupState(placeId: String): IndividualPlacePopupState? {
        val place = manifest.place(placeId) ?: return null
        val placeState = state(placeId) ?: return null
        return IndividualPlacePopupState(
            placeId = place.placeId,
            name = place.name,
            maxLevelCompleted = placeState.maxLevelCompleted,
            totalLevels = place.levels.size,
            levels = placeState.levels
        )
    }

    /** Records a valid completion without allowing a skipped level or regression. */
    fun completeLevel(placeId: String, level: Int): Boolean {
        val place = manifest.place(placeId) ?: return false
        if (level !in selectableLevels(placeId)) return false
        return progress.completeLevel(place.placeId, level)
    }

    /**
     * Accepts one terminal individual result only when its route context is
     * complete and matches the result identity. Invalid terminal states do not
     * affect progression for that place.
     */
    fun acceptResult(context: GameLaunchContext, result: GameResult): Boolean {
        val placeId = context.placeId ?: return false
        if (context.flow != GameFlow.INDIVIDUAL ||
            context.contractVersion != CONTRACT_VERSION ||
            result.status != GameResultStatus.COMPLETED ||
            result.passed == false ||
            result.sessionId != context.sessionId ||
            result.gameId != context.gameId ||
            result.errorMessage != null
        ) {
            return false
        }

        val place = manifest.place(placeId) ?: return false
        if (place.gameId != context.gameId || !place.gameDefinition.supports(context)) {
            return false
        }
        return completeLevel(placeId, context.level)
    }

    /** Builds the typed individual gameplay route; invalid or locked choices do not navigate. */
    fun selectLevel(
        placeId: String,
        level: Int,
        sessionId: String = "individual-${placeId.lowercase()}-$level",
        seed: Long = level.toLong()
    ): AppRoute.Gameplay? {
        val place = manifest.place(placeId) ?: return null
        val selectedLevel = levelState(placeId, level) ?: return null
        if (!selectedLevel.isSelectable) return null

        val levelDefinition = place.levels[level - 1]
        val context = GameLaunchContext(
            contractVersion = CONTRACT_VERSION,
            sessionId = sessionId,
            gameId = place.gameId,
            flow = GameFlow.INDIVIDUAL,
            mode = null,
            level = levelDefinition.level,
            difficulty = levelDefinition.difficulty.key,
            activePlayers = listOf(
                ActivePlayer(
                    playerId = "P1",
                    corner = PlayerCorner.BOTTOM_RIGHT
                )
            ),
            currentRound = 1,
            totalRounds = 1,
            seed = seed,
            placeId = place.placeId
        )
        place.gameDefinition.requireSupported(context)
        return AppRoute.Gameplay(context)
    }

    companion object {
        const val CONTRACT_VERSION = 1
    }
}
