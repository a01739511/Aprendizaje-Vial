package mx.tec.a01739511.aprendizajevial.core.podium

import java.util.Collections

/** Static drawable-independent classification for one podium base. */
data class PodiumBaseDescriptor(
    val assetKey: String,
    val rank: Int,
    val isTeam: Boolean,
    val widthUnits: Float,
    val heightUnits: Float,
    val labelTopFraction: Float,
    val labelHeightFraction: Float,
    val characterBaseFraction: Float
) {
    init {
        require(assetKey.isNotBlank()) { "Podium base asset key cannot be blank." }
        require(rank > 0) { "Podium rank must be positive." }
        require(widthUnits.isFinite() && widthUnits > 0f) {
            "Podium base width must be finite and positive."
        }
        require(heightUnits.isFinite() && heightUnits > 0f) {
            "Podium base height must be finite and positive."
        }
        require(labelTopFraction.isFinite() && labelTopFraction >= 0f) {
            "Podium label top fraction must be finite and non-negative."
        }
        require(labelHeightFraction.isFinite() && labelHeightFraction > 0f) {
            "Podium label height fraction must be finite and positive."
        }
        require(characterBaseFraction.isFinite() && characterBaseFraction >= 0f) {
            "Podium character base fraction must be finite and non-negative."
        }
    }
}

/** Static drawable-independent descriptor for one podium character asset. */
data class PodiumCharacterDescriptor(
    val assetKey: String,
    val playerNumber: Int,
    val aspectRatio: Float
) {
    init {
        require(assetKey.isNotBlank()) { "Podium character asset key cannot be blank." }
        require(playerNumber > 0) { "Podium player number must be positive." }
        require(aspectRatio.isFinite() && aspectRatio > 0f) {
            "Podium character aspect ratio must be finite and positive."
        }
    }
}

/** Complete immutable set of static descriptors required by PodiumScreen. */
class PodiumCatalog private constructor(
    individualBases: List<PodiumBaseDescriptor>,
    teamBases: List<PodiumBaseDescriptor>,
    characters: List<PodiumCharacterDescriptor>
) {
    val individualBases: List<PodiumBaseDescriptor> =
        Collections.unmodifiableList(individualBases.toList())
    val teamBases: List<PodiumBaseDescriptor> =
        Collections.unmodifiableList(teamBases.toList())
    val characters: List<PodiumCharacterDescriptor> =
        Collections.unmodifiableList(characters.toList())

    fun baseFor(rank: Int, isTeam: Boolean): PodiumBaseDescriptor? =
        (if (isTeam) teamBases else individualBases).firstOrNull { it.rank == rank }

    fun characterFor(playerNumber: Int): PodiumCharacterDescriptor? =
        characters.firstOrNull { it.playerNumber == playerNumber }

    override fun equals(other: Any?): Boolean =
        other is PodiumCatalog &&
            individualBases == other.individualBases &&
            teamBases == other.teamBases &&
            characters == other.characters

    override fun hashCode(): Int =
        listOf(individualBases, teamBases, characters).hashCode()

    override fun toString(): String =
        "PodiumCatalog(individualBases=$individualBases, teamBases=$teamBases, characters=$characters)"

    companion object {
        fun of(
            individualBases: List<PodiumBaseDescriptor>,
            teamBases: List<PodiumBaseDescriptor>,
            characters: List<PodiumCharacterDescriptor>
        ): PodiumCatalog {
            require(individualBases.map { it.rank } == (1..4).toList()) {
                "Podium individual bases must cover ranks 1 through 4 in order."
            }
            require(teamBases.map { it.rank } == (1..2).toList()) {
                "Podium team bases must cover ranks 1 through 2 in order."
            }
            require(characters.map { it.playerNumber } == (1..4).toList()) {
                "Podium characters must cover players 1 through 4 in order."
            }
            require(individualBases.all { !it.isTeam }) {
                "Individual podium bases cannot be marked as team assets."
            }
            require(teamBases.all { it.isTeam }) {
                "Team podium bases must be marked as team assets."
            }

            val assetKeys = individualBases.map { it.assetKey } +
                teamBases.map { it.assetKey } +
                characters.map { it.assetKey }
            require(assetKeys.toSet().size == assetKeys.size) {
                "Podium asset keys must be unique within a catalog."
            }

            return PodiumCatalog(individualBases, teamBases, characters)
        }

        fun default(): PodiumCatalog = of(
            individualBases = listOf(
                PodiumBaseDescriptor(
                    assetKey = "podium_base_individual_rank_1",
                    rank = 1,
                    isTeam = false,
                    widthUnits = 338f,
                    heightUnits = 278f,
                    labelTopFraction = .04f,
                    labelHeightFraction = .11f,
                    characterBaseFraction = 0f
                ),
                PodiumBaseDescriptor(
                    assetKey = "podium_base_individual_rank_2",
                    rank = 2,
                    isTeam = false,
                    widthUnits = 294f,
                    heightUnits = 218f,
                    labelTopFraction = .04f,
                    labelHeightFraction = .11f,
                    characterBaseFraction = 0f
                ),
                PodiumBaseDescriptor(
                    assetKey = "podium_base_individual_rank_3",
                    rank = 3,
                    isTeam = false,
                    widthUnits = 304f,
                    heightUnits = 181f,
                    labelTopFraction = .04f,
                    labelHeightFraction = .11f,
                    characterBaseFraction = 0f
                ),
                PodiumBaseDescriptor(
                    assetKey = "podium_base_individual_rank_4",
                    rank = 4,
                    isTeam = false,
                    widthUnits = 294f,
                    heightUnits = 165f,
                    labelTopFraction = .04f,
                    labelHeightFraction = .11f,
                    characterBaseFraction = 0f
                )
            ),
            teamBases = listOf(
                PodiumBaseDescriptor(
                    assetKey = "podium_base_team_rank_1",
                    rank = 1,
                    isTeam = true,
                    widthUnits = 1484f,
                    heightUnits = 697f,
                    labelTopFraction = .05f,
                    labelHeightFraction = .11f,
                    characterBaseFraction = .18f
                ),
                PodiumBaseDescriptor(
                    assetKey = "podium_base_team_rank_2",
                    rank = 2,
                    isTeam = true,
                    widthUnits = 1303f,
                    heightUnits = 638f,
                    labelTopFraction = .05f,
                    labelHeightFraction = .11f,
                    characterBaseFraction = .20f
                )
            ),
            characters = listOf(
                PodiumCharacterDescriptor(
                    assetKey = "podium_character_player_1",
                    playerNumber = 1,
                    aspectRatio = 763f / 1000f
                ),
                PodiumCharacterDescriptor(
                    assetKey = "podium_character_player_2",
                    playerNumber = 2,
                    aspectRatio = 736f / 973f
                ),
                PodiumCharacterDescriptor(
                    assetKey = "podium_character_player_3",
                    playerNumber = 3,
                    aspectRatio = 734f / 970f
                ),
                PodiumCharacterDescriptor(
                    assetKey = "podium_character_player_4",
                    playerNumber = 4,
                    aspectRatio = 795f / 945f
                )
            )
        )
    }
}
