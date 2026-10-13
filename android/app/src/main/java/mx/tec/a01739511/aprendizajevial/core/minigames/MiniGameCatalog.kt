package mx.tec.a01739511.aprendizajevial.core.minigames

import java.util.Collections

/** Platform-neutral definition of one selectable minigame entry. */
data class MiniGameDefinition(
    val id: String,
    val title: String,
    /** Opaque ARGB color value retained for the platform UI layer. */
    val accentArgb: Long,
    /** Stable semantic key that the platform UI maps to its artwork resource. */
    val artworkKey: String,
    val minPlayers: Int = MIN_PLAYERS,
    val maxPlayers: Int = MAX_PLAYERS,
    val supportsTeams: Boolean = true
) {
    init {
        require(id.isNotBlank()) { "Minigame id cannot be blank." }
        require(title.isNotBlank()) { "Minigame title cannot be blank." }
        require(artworkKey.isNotBlank()) { "Minigame artwork key cannot be blank." }
        require(minPlayers in MIN_PLAYERS..MAX_PLAYERS) {
            "Minigame minimum player count must be between $MIN_PLAYERS and $MAX_PLAYERS."
        }
        require(maxPlayers in minPlayers..MAX_PLAYERS) {
            "Minigame maximum player count must be between minPlayers and $MAX_PLAYERS."
        }
    }

    fun supports(players: Int, teams: Boolean): Boolean =
        players in minPlayers..maxPlayers && (!teams || supportsTeams)

    private companion object {
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 4
    }
}

/** Immutable collection of the minigames available to the selection screens. */
class MiniGameCatalog private constructor(
    games: List<MiniGameDefinition>
) {
    val games: List<MiniGameDefinition> = Collections.unmodifiableList(games.toList())

    override fun equals(other: Any?): Boolean =
        other is MiniGameCatalog && games == other.games

    override fun hashCode(): Int = games.hashCode()

    override fun toString(): String = "MiniGameCatalog(games=$games)"

    companion object {
        fun of(games: List<MiniGameDefinition>): MiniGameCatalog {
            require(games.map { it.id }.toSet().size == games.size) {
                "Minigame ids must be unique within a catalog."
            }
            return MiniGameCatalog(games)
        }

        fun default(): MiniGameCatalog = of(
            listOf(
                MiniGameDefinition("memorama", "Memorama", 0xFF7A45A7L, "minigame_memorama"),
                MiniGameDefinition(
                    "carrera-reacciones",
                    "Carrera de Reacciones",
                    0xFF1B2DBAL,
                    "minigame_carrera_reacciones"
                )
            )
        )
    }
}
