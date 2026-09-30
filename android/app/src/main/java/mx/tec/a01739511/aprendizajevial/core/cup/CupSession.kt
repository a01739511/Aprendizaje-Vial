package mx.tec.a01739511.aprendizajevial.core.cup

import java.util.Collections
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus

/** Android-owned in-memory state for one local cup session. */
class CupSession(
    val sessionId: String,
    roundGameIds: List<String>,
    activePlayerIds: Set<String> = emptySet()
) {
    private val lock = Any()
    private val completedGames = mutableSetOf<String>()
    private val pointsByTarget = mutableMapOf<String, Int>()
    private var cancelled = false

    val roundGameIds: List<String> =
        Collections.unmodifiableList(roundGameIds.toList())
    val activePlayerIds: Set<String> =
        Collections.unmodifiableSet(activePlayerIds.toSet())
    val totalRounds: Int
        get() = roundGameIds.size

    val completedRoundCount: Int
        get() = synchronized(lock) { completedGames.size }

    val currentRound: Int
        get() = synchronized(lock) {
            if (cancelled) 0 else (completedGames.size + 1).coerceAtMost(roundGameIds.size)
        }

    val isComplete: Boolean
        get() = synchronized(lock) { !cancelled && completedGames.size == roundGameIds.size }

    val activeSessionId: String?
        get() = synchronized(lock) { if (cancelled) null else sessionId }

    val isCancelled: Boolean
        get() = synchronized(lock) { cancelled }

    val points: Map<String, Int>
        get() = synchronized(lock) {
            Collections.unmodifiableMap(pointsByTarget.toMap())
        }

    init {
        require(sessionId.isNotBlank()) { "Cup session id cannot be blank." }
        require(roundGameIds.isNotEmpty()) { "A cup must contain at least one round." }
        require(roundGameIds.all { it.isNotBlank() }) {
            "Cup game ids cannot be blank."
        }
        require(roundGameIds.toSet().size == roundGameIds.size) {
            "A cup cannot repeat a game id."
        }
        require(activePlayerIds.all { it.isNotBlank() }) {
            "Cup scoring target ids cannot be blank."
        }
    }

    /** Applies one completed result for the current round exactly once. */
    fun recordResult(result: GameResult): Boolean = synchronized(lock) {
        if (cancelled) return false
        if (result.sessionId != sessionId) return false
        if (result.status == GameResultStatus.CANCELLED) {
            cancelLocked()
            return true
        }
        if (result.status != GameResultStatus.COMPLETED) return false
        if (completedGames.size >= roundGameIds.size) return false
        if (result.gameId != roundGameIds[completedGames.size]) return false
        if (activePlayerIds.isNotEmpty() && result.points.keys.any { it !in activePlayerIds }) {
            return false
        }

        result.points.forEach { (targetId, score) ->
            pointsByTarget[targetId] = (pointsByTarget[targetId] ?: 0) + score
        }
        completedGames += result.gameId
        true
    }

    /** Cancels the cup and removes all accumulated scoring state. */
    fun cancel(): Boolean = synchronized(lock) {
        if (cancelled) return false
        cancelLocked()
        true
    }

    private fun cancelLocked() {
        cancelled = true
        pointsByTarget.clear()
        completedGames.clear()
    }
}
