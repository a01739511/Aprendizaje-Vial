package mx.tec.a01739511.aprendizajevial.core.multiplayer

import java.util.Collections

/** The scoring/grouping modes offered by the multiplayer setup flow. */
enum class MultiplayerMode {
    /** Multiple players compete on the same device without forming teams. */
    NO_TEAMS,
    TEAMS
}

/** Immutable static options required to build the multiplayer setup screen. */
class MultiplayerSetupCatalog private constructor(
    playerCounts: List<Int>,
    modes: List<MultiplayerMode>,
    roundCounts: List<Int>
) {
    val playerCounts: List<Int> = Collections.unmodifiableList(playerCounts.toList())
    val modes: List<MultiplayerMode> = Collections.unmodifiableList(modes.toList())
    val roundCounts: List<Int> = Collections.unmodifiableList(roundCounts.toList())

    /** Clips configured round counts to this catalog, filling a partial gap to the next point. */
    fun availableRoundCounts(gameCount: Int): List<Int> {
        if (gameCount <= 0) return emptyList()

        val configuredCounts = roundCounts.sorted()
        val availableCounts = configuredCounts.filter { it <= gameCount }.toMutableList()
        val nextConfiguredCount = configuredCounts.firstOrNull { it > gameCount }
        if (nextConfiguredCount != null) {
            val lastAvailableCount = availableCounts.lastOrNull() ?: 0
            availableCounts += (lastAvailableCount + 1..gameCount)
        }
        return availableCounts.distinct()
    }

    override fun equals(other: Any?): Boolean =
        other is MultiplayerSetupCatalog &&
            playerCounts == other.playerCounts &&
            modes == other.modes &&
            roundCounts == other.roundCounts

    override fun hashCode(): Int =
        31 * (31 * playerCounts.hashCode() + modes.hashCode()) + roundCounts.hashCode()

    override fun toString(): String =
        "MultiplayerSetupCatalog(playerCounts=$playerCounts, modes=$modes, roundCounts=$roundCounts)"

    companion object {
        fun of(
            playerCounts: List<Int>,
            modes: List<MultiplayerMode>,
            roundCounts: List<Int>
        ): MultiplayerSetupCatalog {
            require(playerCounts.isNotEmpty()) { "Player count options cannot be empty." }
            require(modes.isNotEmpty()) { "Multiplayer mode options cannot be empty." }
            require(roundCounts.isNotEmpty()) { "Round count options cannot be empty." }
            require(playerCounts.all { it > 0 }) { "Player count options must be positive." }
            require(roundCounts.all { it > 0 }) { "Round count options must be positive." }
            require(playerCounts.toSet().size == playerCounts.size) {
                "Player count options must be unique."
            }
            require(modes.toSet().size == modes.size) {
                "Multiplayer mode options must be unique."
            }
            require(roundCounts.toSet().size == roundCounts.size) {
                "Round count options must be unique."
            }
            return MultiplayerSetupCatalog(playerCounts, modes, roundCounts)
        }

        fun default(): MultiplayerSetupCatalog = of(
            playerCounts = listOf(2, 3, 4),
            modes = listOf(MultiplayerMode.NO_TEAMS, MultiplayerMode.TEAMS),
            roundCounts = listOf(1, 3, 5)
        )
    }
}
