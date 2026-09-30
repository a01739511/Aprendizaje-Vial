package mx.tec.a01739511.aprendizajevial.core.cup

import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerSetupConfiguration

/** One ranked scoring target. Equal scores intentionally share the same rank. */
data class CupStanding(
    val targetId: String,
    val points: Int,
    val rank: Int,
    val memberIds: List<String>
)

/** Podium data derived from the Android-owned cup configuration and points. */
data class CupPodiumData(
    val mode: MultiplayerMode,
    val standings: List<CupStanding>
)

object CupStandings {
    fun from(
        configuration: MultiplayerSetupConfiguration,
        points: Map<String, Int>
    ): CupPodiumData {
        val membersByTarget = when (configuration.mode) {
            MultiplayerMode.NO_TEAMS -> configuration.players.associate {
                it.playerId to listOf(it.playerId)
            }

            MultiplayerMode.TEAMS -> configuration.assignment.playersByTeam
        }
        val targetOrder = membersByTarget.keys.toList()
        val orderedTargets = targetOrder.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<String>> { points[it.value] ?: 0 }
                    .thenBy { it.index }
            )

        var previousPoints: Int? = null
        var currentRank = 0
        val standings = orderedTargets.mapIndexed { index, indexedTarget ->
            val targetId = indexedTarget.value
            val targetPoints = points[targetId] ?: 0
            if (previousPoints != targetPoints) {
                currentRank = index + 1
                previousPoints = targetPoints
            }
            CupStanding(
                targetId = targetId,
                points = targetPoints,
                rank = currentRank,
                memberIds = membersByTarget.getValue(targetId).toList()
            )
        }
        return CupPodiumData(configuration.mode, standings)
    }
}
