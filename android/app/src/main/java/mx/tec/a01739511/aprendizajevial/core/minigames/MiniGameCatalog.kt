package mx.tec.a01739511.aprendizajevial.core.minigames

import java.util.Collections

/** Platform-neutral definition of one selectable minigame entry. */
data class MiniGameDefinition(
    val id: String,
    val title: String,
    /** Opaque ARGB color value retained for the platform UI layer. */
    val accentArgb: Long,
    /** Stable semantic key that the platform UI maps to its artwork resource. */
    val artworkKey: String
) {
    init {
        require(id.isNotBlank()) { "Minigame id cannot be blank." }
        require(title.isNotBlank()) { "Minigame title cannot be blank." }
        require(artworkKey.isNotBlank()) { "Minigame artwork key cannot be blank." }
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
                MiniGameDefinition("memorama-2", "Memorama 2", 0xFF7A45A7L, "minigame_memorama"),
                MiniGameDefinition("memorama-3", "Memorama 3", 0xFF7A45A7L, "minigame_memorama"),
                MiniGameDefinition("cruza-calle", "Cruza la calle", 0xFF16A9CFL, "minigame_cruza_calle"),
                MiniGameDefinition("cruza-calle-2", "Cruza la calle 2", 0xFF16A9CFL, "minigame_cruza_calle"),
                MiniGameDefinition("cruza-calle-3", "Cruza la calle 3", 0xFF16A9CFL, "minigame_cruza_calle"),
                MiniGameDefinition("puntos-calma", "Puntos de calma", 0xFF4FB5A5L, "minigame_puntos_calma"),
                MiniGameDefinition("puntos-calma-2", "Puntos de calma 2", 0xFF4FB5A5L, "minigame_puntos_calma"),
                MiniGameDefinition("puntos-calma-3", "Puntos de calma 3", 0xFF4FB5A5L, "minigame_puntos_calma"),
                MiniGameDefinition("frena-tiempo", "Frena a tiempo", 0xFF1B2DBAL, "minigame_frena_tiempo"),
                MiniGameDefinition("frena-tiempo-2", "Frena a tiempo 2", 0xFF1B2DBAL, "minigame_frena_tiempo"),
                MiniGameDefinition("frena-tiempo-3", "Frena a tiempo 3", 0xFF1B2DBAL, "minigame_frena_tiempo")
            )
        )
    }
}
