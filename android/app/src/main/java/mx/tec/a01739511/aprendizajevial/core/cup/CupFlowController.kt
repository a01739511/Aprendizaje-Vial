package mx.tec.a01739511.aprendizajevial.core.cup

import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerSetupConfiguration

/** Android-owned phase of the active cup round. */
enum class CupPhase {
    GAMEPLAY,
    RECAP,
    PODIUM,
    CANCELLED
}

/** Immutable public view consumed by Compose and navigation tests. */
data class CupFlowSnapshot(
    val sessionId: String,
    val configuration: MultiplayerSetupConfiguration,
    val roundGameIds: List<String>,
    val phase: CupPhase,
    val currentRound: Int,
    val completedRounds: Int,
    val currentGameId: String?,
    val lastResult: GameResult?,
    val points: Map<String, Int>,
    val scoringTargetIds: Set<String>,
    val podium: CupPodiumData
)

/** State machine for one ordered local cup. */
class CupFlowController private constructor(
    val session: CupSession,
    val configuration: MultiplayerSetupConfiguration
) {
    private val lock = Any()
    private var phase: CupPhase = CupPhase.GAMEPLAY
    private var lastResult: GameResult? = null

    fun snapshot(): CupFlowSnapshot = synchronized(lock) {
        val currentRound = session.currentRound
        CupFlowSnapshot(
            sessionId = session.sessionId,
            configuration = configuration,
            roundGameIds = session.roundGameIds,
            phase = phase,
            currentRound = currentRound,
            completedRounds = session.completedRoundCount,
            currentGameId = if (phase == CupPhase.GAMEPLAY) {
                session.roundGameIds.getOrNull(session.completedRoundCount)
            } else {
                null
            },
            lastResult = lastResult,
            points = session.points,
            scoringTargetIds = session.activePlayerIds,
            podium = CupStandings.from(configuration, session.points)
        )
    }

    /** Accepts exactly one terminal result for the active gameplay round. */
    fun acceptResult(result: GameResult): Boolean = synchronized(lock) {
        if (phase != CupPhase.GAMEPLAY) return false
        if (!session.recordResult(result)) return false

        lastResult = result
        phase = if (result.status == GameResultStatus.CANCELLED) {
            CupPhase.CANCELLED
        } else {
            CupPhase.RECAP
        }
        true
    }

    /** Leaves recap only after its result has been accepted. */
    fun continueAfterRecap(): Boolean = synchronized(lock) {
        if (phase != CupPhase.RECAP) return false
        phase = if (session.isComplete) {
            CupPhase.PODIUM
        } else {
            CupPhase.GAMEPLAY
        }
        true
    }

    /** Cancels the active cup and makes late engine callbacks inert. */
    fun cancel(): Boolean = synchronized(lock) {
        if (phase == CupPhase.CANCELLED) return false
        session.cancel()
        phase = CupPhase.CANCELLED
        lastResult = null
        true
    }

    companion object {
        fun start(
            sessionId: String,
            configuration: MultiplayerSetupConfiguration,
            roundGameIds: List<String>
        ): CupFlowController {
            require(configuration.totalRounds in CupRoundSelector.supportedRoundCounts) {
                "A cup must contain exactly 1, 3, or 5 rounds."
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
