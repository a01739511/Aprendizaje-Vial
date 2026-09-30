package mx.tec.a01739511.aprendizajevial.core.places

import java.util.Collections
import mx.tec.a01739511.aprendizajevial.core.minigames.DifficultyConfiguration
import mx.tec.a01739511.aprendizajevial.core.minigames.GameDefinition
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow

private const val INDIVIDUAL_LEVEL_COUNT = 5
private val PLACE_ID_PATTERN = Regex("G[0-9]+")
private val GAME_ID_PATTERN = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

/** World-space rectangle used by the individual map without changing its geometry. */
data class PlaceBounds(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
) {
    init {
        require(x >= 0) { "Place x must be non-negative." }
        require(y >= 0) { "Place y must be non-negative." }
        require(width > 0) { "Place width must be positive." }
        require(height > 0) { "Place height must be positive." }
    }

    val left: Int
        get() = x

    val top: Int
        get() = y

    val right: Int
        get() = x + width

    val bottom: Int
        get() = y + height

    fun contains(worldX: Float, worldY: Float): Boolean =
        worldX >= left && worldX < right && worldY >= top && worldY < bottom
}

/** One selectable level and its stable difficulty key for a place. */
data class IndividualPlaceLevel(
    val level: Int,
    val difficulty: DifficultyConfiguration
) {
    init {
        require(level > 0) { "Place level must be positive." }
        require(difficulty.level == level) {
            "Place difficulty level must match the place level."
        }
    }
}

/** Public identity and launch catalog entry for one individual place. */
class PlaceDefinition(
    val placeId: String,
    val name: String,
    val bounds: PlaceBounds,
    val gameId: String,
    levels: List<IndividualPlaceLevel>
) {
    val levels: List<IndividualPlaceLevel> =
        Collections.unmodifiableList(levels.toList())

    /** Compatibility alias for callers that refer to the level catalog explicitly. */
    val levelDefinitions: List<IndividualPlaceLevel>
        get() = levels

    /** The individual launch contract for every level in this place. */
    val gameDefinition: GameDefinition = GameDefinition(
        gameId = gameId,
        supportedFlows = setOf(GameFlow.INDIVIDUAL),
        supportedModes = emptySet(),
        difficulties = levels.map(IndividualPlaceLevel::difficulty),
        supportedPlayerCounts = setOf(1),
        supportedRoundCounts = setOf(1)
    )

    init {
        require(PLACE_ID_PATTERN.matches(placeId)) {
            "Place id must use G followed by digits."
        }
        require(name.isNotBlank()) { "Place name cannot be blank." }
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Place game id must use lowercase words separated by hyphens."
        }
        require(levels.size == INDIVIDUAL_LEVEL_COUNT) {
            "Every individual place must expose exactly five levels."
        }
        require(levels.map(IndividualPlaceLevel::level) == (1..INDIVIDUAL_LEVEL_COUNT).toList()) {
            "Place levels must be ordered from one to five."
        }
        require(levels.map { it.difficulty.key }.toSet().size == levels.size) {
            "Place difficulty keys must be unique."
        }
    }

    override fun equals(other: Any?): Boolean =
        other is PlaceDefinition &&
            placeId == other.placeId &&
            name == other.name &&
            bounds == other.bounds &&
            gameId == other.gameId &&
            levels == other.levels

    override fun hashCode(): Int = listOf(placeId, name, bounds, gameId, levels).hashCode()

    override fun toString(): String =
        "PlaceDefinition(placeId=$placeId, name=$name, bounds=$bounds, " +
            "gameId=$gameId, levels=$levels)"
}

/** Ordered source of truth for the individual map's interactive places. */
class IndividualPlaceManifest(
    places: List<PlaceDefinition>
) {
    val places: List<PlaceDefinition> = Collections.unmodifiableList(places.toList())

    private val placesById: Map<String, PlaceDefinition> =
        this.places.associateBy(PlaceDefinition::placeId)

    init {
        require(this.places.isNotEmpty()) { "The place manifest cannot be empty." }
        require(this.places.size == placesById.size) {
            "Place ids must be unique in the manifest."
        }
    }

    fun place(placeId: String): PlaceDefinition? = placesById[placeId]

    fun requirePlace(placeId: String): PlaceDefinition =
        requireNotNull(place(placeId)) { "Unknown individual place: $placeId" }

    fun nextPlaceId(placeId: String): String? {
        val index = places.indexOfFirst { it.placeId == placeId }
        return places.getOrNull(index + 1)?.placeId
    }

    companion object {
        const val G2 = "G2"
        const val G9 = "G9"
        const val G11 = "G11"

        val DEFAULT: IndividualPlaceManifest by lazy(LazyThreadSafetyMode.NONE) {
            IndividualPlaceManifest(
                places = listOf(
                    defaultPlace(
                        placeId = G2,
                        name = "ESCUELA",
                        bounds = PlaceBounds(9_388, 2_412, 512, 512),
                        gameId = "cruza-calle"
                    ),
                    defaultPlace(
                        placeId = G9,
                        name = "Laguna urbana",
                        bounds = PlaceBounds(2_413, 8_285, 512, 512),
                        gameId = "puntos-calma"
                    ),
                    defaultPlace(
                        placeId = G11,
                        name = "Lugar G11",
                        bounds = PlaceBounds(14_304, 9_003, 512, 512),
                        gameId = "frena-tiempo"
                    )
                )
            )
        }

        fun default(): IndividualPlaceManifest = DEFAULT

        private fun defaultPlace(
            placeId: String,
            name: String,
            bounds: PlaceBounds,
            gameId: String
        ): PlaceDefinition = PlaceDefinition(
            placeId = placeId,
            name = name,
            bounds = bounds,
            gameId = gameId,
            levels = (1..INDIVIDUAL_LEVEL_COUNT).map { level ->
                IndividualPlaceLevel(
                    level = level,
                    difficulty = DifficultyConfiguration(
                        level = level,
                        key = "nivel-$level",
                        parameters = mapOf("intensity" to level.toString())
                    )
                )
            }
        )

    }
}
