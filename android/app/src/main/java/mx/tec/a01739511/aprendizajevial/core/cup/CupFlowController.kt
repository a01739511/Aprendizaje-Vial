package mx.tec.a01739511.aprendizajevial.core.cup

import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerSetupConfiguration

/** State of Android's round sequence; game presentations are owned by the game host. */
enum class CupPhase {
    GAMEPLAY,
    COMPLETE,
    CANCELLED,
    ERROR
}

/** Read-only state required to launch and validate the active cup round. */
data class CupFlowSnapshot(
    val sessionId: String,
    val configuration: MultiplayerSetupConfiguration,
    val roundGameIds: List<String>,
    val phase: CupPhase,
    val currentRound: Int,
    val completedRounds: Int,
    val currentGameId: String?
)

/** Sequences the selected multiplayer games and accepts one result per round. */
class CupFlowController private constructor(
    val session: CupSession,
    val configuration: MultiplayerSetupConfiguration
) {
    private val lock = Any()
    private var phase = CupPhase.GAMEPLAY
    var finalResult: GameResult? = null
        private set

    fun snapshot(): CupFlowSnapshot = synchronized(lock) {
        CupFlowSnapshot(
            sessionId = session.sessionId,
            configuration = configuration,
            roundGameIds = session.roundGameIds,
            phase = phase,
            currentRound = session.currentRound,
            completedRounds = session.completedRoundCount,
            currentGameId = if (phase == CupPhase.GAMEPLAY) {
                session.roundGameIds.getOrNull(session.completedRoundCount)
            } else {
                null
            }
        )
    }

    /** Accepts one matching terminal result and advances immediately to the next game. */
    fun acceptResult(result: GameResult): Boolean = synchronized(lock) {
        if (phase != CupPhase.GAMEPLAY) return false
        if (!session.recordResult(result)) return false

        phase = when {
            result.status == GameResultStatus.CANCELLED -> CupPhase.CANCELLED
            session.isComplete -> CupPhase.COMPLETE
            else -> CupPhase.GAMEPLAY
        }
        true
    }

    /** Accepts the one terminal result after Godot runs the entire selected cup. */
    fun acceptFinalResult(result: GameResult): Boolean = synchronized(lock) {
        if (phase != CupPhase.GAMEPLAY) return false
        if (result.sessionId != session.sessionId || result.gameId != session.roundGameIds.first()) {
            return false
        }

        when (result.status) {
            GameResultStatus.COMPLETED -> {
                if (!session.recordCupResult(result)) return false
                phase = CupPhase.COMPLETE
                finalResult = result
            }
            GameResultStatus.CANCELLED -> {
                if (result.points.isNotEmpty() || result.completedGameIds.isNotEmpty() || result.podium.isNotEmpty()) {
                    return false
                }
                session.cancel()
                phase = CupPhase.CANCELLED
            }
            GameResultStatus.ERROR -> {
                session.cancel()
                phase = CupPhase.ERROR
                finalResult = result
            }
        }
        true
    }

    /** Cancels the sequence and makes late engine callbacks inert. */
    fun cancel(): Boolean = synchronized(lock) {
        if (phase == CupPhase.CANCELLED || phase == CupPhase.COMPLETE || phase == CupPhase.ERROR) return false
        session.cancel()
        phase = CupPhase.CANCELLED
        true
    }

    companion object {
        fun start(
            sessionId: String,
            configuration: MultiplayerSetupConfiguration,
            roundGameIds: List<String>
        ): CupFlowController {
            require(configuration.totalRounds > 0) {
                "A cup must contain at least one round."
            }
            require(roundGameIds.size == configuration.totalRounds) {
                "A cup requires exactly one game id per selected round."
            }
            val scoringTargetIds = if (configuration.mode == MultiplayerMode.TEAMS) {
                configuration.assignment.playersByTeam.keys
            } else {
                configuration.players.map { it.playerId }.toSet()
            }
            return CupFlowController(
                session = CupSession(
                    sessionId = sessionId,
                    roundGameIds = roundGameIds,
                    activePlayerIds = scoringTargetIds
                ),
                configuration = configuration
            )
        }
    }
}
