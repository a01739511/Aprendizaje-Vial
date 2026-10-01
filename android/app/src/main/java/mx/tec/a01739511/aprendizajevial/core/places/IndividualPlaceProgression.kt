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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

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

/** Stable global progress derived from the ordered individual place manifest. */
data class IndividualGlobalProgressState(
    val maxLevelsCompletedByPlace: Map<String, Int>,
    val completedLevels: Int,
    val totalLevels: Int,
    val nextLevel: Int,
    val percentage: Int
) {
    val isComplete: Boolean
        get() = completedLevels >= totalLevels
}

/** Android-owned unlock, level selection and launch rules for the individual map. */
class IndividualPlaceProgression(
    val manifest: IndividualPlaceManifest,
    val progress: IndividualProgress
) {
    private val globalStateMutable = MutableStateFlow(deriveGlobalState())

    /** Observable global state; it changes only when a completion advances progress. */
    val globalState: StateFlow<IndividualGlobalProgressState> =
        globalStateMutable.asStateFlow()

    fun maxLevelCompleted(placeId: String): Int =
        manifest.place(placeId)?.let { place ->
            progress.maxLevelCompleted(place.placeId).coerceIn(0, place.levels.size)
        } ?: 0

    fun isPlaceUnlocked(placeId: String): Boolean {
        val index = manifest.places.indexOfFirst { it.placeId == placeId }
        if (index < 0) return false
        if (index == 0) return true

        val previousPlace = manifest.places[index - 1]
        return maxLevelCompleted(previousPlace.placeId) >= previousPlace.levels.size
    }

    fun levelState(placeId: String, level: Int): IndividualLevelState? {
        val place = manifest.place(placeId) ?: return null
        if (level !in 1..place.levels.size) return null

        val maxCompleted = maxLevelCompleted(placeId)
        return IndividualLevelState(
            level = level,
            isCompleted = level <= maxCompleted,
            isSelectable = isPlaceUnlocked(placeId) && level <= maxCompleted + 1
        )
    }

    fun selectableLevels(placeId: String): List<Int> {
        val place = manifest.place(placeId) ?: return emptyList()
        if (!isPlaceUnlocked(placeId)) return emptyList()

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
                        isSelectable = unlocked && level.level <= maxCompleted + 1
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
        if (!isPlaceUnlocked(placeId) || level !in selectableLevels(placeId)) return false
        val advanced = progress.completeLevel(place.placeId, level)
        if (advanced) globalStateMutable.value = deriveGlobalState()
        return advanced
    }

    /**
     * Accepts one terminal individual result only when its route context is
     * complete and matches the result identity. Invalid terminal states do not
     * affect local or global progression.
     */
    fun acceptResult(context: GameLaunchContext, result: GameResult): Boolean {
        val placeId = context.placeId ?: return false
        if (context.flow != GameFlow.INDIVIDUAL ||
            context.contractVersion != CONTRACT_VERSION ||
            result.status != GameResultStatus.COMPLETED ||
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

    private fun deriveGlobalState(): IndividualGlobalProgressState {
        val maxLevelsByPlace = manifest.places.associate { place ->
            place.placeId to maxLevelCompleted(place.placeId)
        }
        val totalLevels = manifest.places.sumOf { it.levels.size }
        val completedLevels = maxLevelsByPlace.values.sum()
        var nextLevel = totalLevels
        var globalLevel = 1
        for (place in manifest.places) {
            val completed = maxLevelsByPlace.getValue(place.placeId)
            if (completed < place.levels.size) {
                nextLevel = globalLevel + completed
                break
            }
            globalLevel += place.levels.size
        }
        return IndividualGlobalProgressState(
            maxLevelsCompletedByPlace = Collections.unmodifiableMap(maxLevelsByPlace),
            completedLevels = completedLevels,
            totalLevels = totalLevels,
            nextLevel = nextLevel.coerceAtMost(totalLevels),
            percentage = if (totalLevels == 0) 0 else {
                (completedLevels * 100.0 / totalLevels).roundToInt()
            }
        )
    }

    companion object {
        const val CONTRACT_VERSION = 1
    }
}
