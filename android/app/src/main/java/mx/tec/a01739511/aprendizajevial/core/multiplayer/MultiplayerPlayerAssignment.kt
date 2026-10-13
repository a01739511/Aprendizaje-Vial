package mx.tec.a01739511.aprendizajevial.core.multiplayer

import java.util.Collections
import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner

/** Stable team identifiers used by the local multiplayer contract. */
enum class MultiplayerTeam(val id: String) {
    LEFT("left"),
    RIGHT("right")
}

/** Android-owned, deterministic player/corner/team assignment for one setup. */
class MultiplayerPlayerAssignment private constructor(
    val mode: MultiplayerMode,
    players: List<ActivePlayer>
) {
    val players: List<ActivePlayer> =
        Collections.unmodifiableList(players.toList())

    val activePlayers: List<ActivePlayer>
        get() = players

    /** Stable team-to-player projection; empty when the mode is NO_TEAMS. */
    val playersByTeam: Map<String, List<String>> =
        Collections.unmodifiableMap(
            MultiplayerTeam.values().mapNotNull { team ->
                val teamPlayers = this.players
                    .filter { it.teamId == team.id }
                    .map { it.playerId }
                if (teamPlayers.isEmpty()) {
                    null
                } else {
                    team.id to Collections.unmodifiableList(teamPlayers)
                }
            }.toMap()
        )

    fun playerAt(corner: PlayerCorner): ActivePlayer? =
        players.firstOrNull { it.corner == corner }

    init {
        require(players.size in 2..4) {
            "Local multiplayer requires two to four players."
        }
        require(players.map { it.playerId }.toSet().size == players.size) {
            "Player identities must be unique."
        }
        require(players.map { it.corner }.toSet().size == players.size) {
            "Player corners must be unique."
        }
        when (mode) {
            MultiplayerMode.NO_TEAMS -> require(players.all { it.teamId == null }) {
                "NO_TEAMS assignments cannot contain team identities."
            }

            MultiplayerMode.TEAMS -> require(players.all { it.teamId != null }) {
                "TEAMS assignments require a team identity for every player."
            }
        }
    }

    companion object {
        private val FIXED_PLAYERS = listOf(
            "P1" to PlayerCorner.BOTTOM_RIGHT,
            "P2" to PlayerCorner.TOP_LEFT,
            "P3" to PlayerCorner.TOP_RIGHT,
            "P4" to PlayerCorner.BOTTOM_LEFT
        )

        fun forPlayerCount(
            playerCount: Int,
            mode: MultiplayerMode,
            playerNames: List<String> = emptyList()
        ): MultiplayerPlayerAssignment {
            require(playerCount in 2..FIXED_PLAYERS.size) {
                "Local multiplayer supports two to four players."
            }
            require(playerNames.isEmpty() || playerNames.size == playerCount) {
                "Provide either no custom names or exactly one name per player."
            }
            val players = FIXED_PLAYERS.take(playerCount).mapIndexed { index, (playerId, corner) ->
                ActivePlayer(
                    playerId = playerId,
                    corner = corner,
                    teamId = if (mode == MultiplayerMode.TEAMS) {
                        teamFor(playerId).id
                    } else {
                        null
                    },
                    displayName = playerNames.getOrNull(index)
                        ?.trim()
                        ?.takeIf(String::isNotEmpty)
                )
            }
            return MultiplayerPlayerAssignment(mode, players)
        }

        private fun teamFor(playerId: String): MultiplayerTeam = when (playerId) {
            "P2", "P4" -> MultiplayerTeam.LEFT
            "P1", "P3" -> MultiplayerTeam.RIGHT
            else -> error("Unknown fixed player identity: $playerId")
        }
    }

    override fun equals(other: Any?): Boolean =
        other is MultiplayerPlayerAssignment &&
            mode == other.mode &&
            players == other.players

    override fun hashCode(): Int = 31 * mode.hashCode() + players.hashCode()

    override fun toString(): String =
        "MultiplayerPlayerAssignment(mode=$mode, players=$players)"
}
