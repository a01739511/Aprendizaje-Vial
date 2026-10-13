package mx.tec.a01739511.aprendizajevial.core.minigames

import java.util.Collections
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode

/** Flow in which a game is hosted by Android. */
enum class GameFlow {
    INDIVIDUAL,
    MULTIPLAYER
}

/** Fixed physical corner available to a local multiplayer player. */
enum class PlayerCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_RIGHT,
    BOTTOM_LEFT
}

/** Player identity and its Android-owned corner/team assignment. */
data class ActivePlayer(
    val playerId: String,
    val corner: PlayerCorner,
    val teamId: String? = null,
    val displayName: String? = null
) {
    init {
        require(playerId.isNotBlank()) { "Player id cannot be blank." }
        require(teamId == null || teamId.isNotBlank()) {
            "Team id cannot be blank when supplied."
        }
        require(displayName == null || displayName.isNotBlank()) {
            "Display name cannot be blank when supplied."
        }
    }
}

/** Stable difficulty entry selected by a game level or a cup round. */
data class DifficultyConfiguration(
    val level: Int,
    val key: String,
    val parameters: Map<String, String> = emptyMap()
) {
    init {
        require(level > 0) { "Difficulty level must be positive." }
        require(key.isNotBlank()) { "Difficulty key cannot be blank." }
    }
}

/** Versioned, complete input passed from Android to the active game host. */
class GameLaunchContext(
    val contractVersion: Int,
    val sessionId: String,
    val gameId: String,
    val flow: GameFlow,
    val mode: MultiplayerMode?,
    val level: Int,
    val difficulty: String,
    activePlayers: List<ActivePlayer>,
    val currentRound: Int,
    val totalRounds: Int,
    val seed: Long,
    /** Android-owned individual place identity; null keeps multiplayer compatibility. */
    val placeId: String? = null,
    /** Complete platform-selected cup order. Empty preserves the legacy single-round launch. */
    roundGameIds: List<String> = emptyList()
) {
    val activePlayers: List<ActivePlayer> =
        Collections.unmodifiableList(activePlayers.toList())
    val roundGameIds: List<String> = Collections.unmodifiableList(roundGameIds.toList())

    val players: List<ActivePlayer>
        get() = activePlayers

    val corners: List<PlayerCorner>
        get() = activePlayers.map { it.corner }

    /** Player-to-team mapping; it is empty for individual and NO_TEAMS flows. */
    val teams: Map<String, String>
        get() = activePlayers.mapNotNull { player ->
            player.teamId?.let { teamId -> player.playerId to teamId }
        }.toMap()

    init {
        require(contractVersion > 0) { "Contract version must be positive." }
        require(sessionId.isNotBlank()) { "Session id cannot be blank." }
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Game id must use lowercase words separated by hyphens."
        }
        require(placeId == null || PLACE_ID_PATTERN.matches(placeId)) {
            "Place id must use G followed by digits when supplied."
        }
        require(level > 0) { "Game level must be positive." }
        require(difficulty.isNotBlank()) { "Difficulty cannot be blank." }
        require(currentRound in 1..totalRounds) {
            "Current round must be within the total round count."
        }
        require(activePlayers.isNotEmpty()) { "At least one active player is required." }
        require(activePlayers.size <= 4) { "At most four active players are supported." }
        require(activePlayers.map { it.playerId }.toSet().size == activePlayers.size) {
            "Active player ids must be unique."
        }
        require(activePlayers.map { it.corner }.toSet().size == activePlayers.size) {
            "Active player corners must be unique."
        }
        require(roundGameIds.all { GAME_ID_PATTERN.matches(it) }) {
            "Cup game ids must use lowercase words separated by hyphens."
        }
        require(roundGameIds.toSet().size == roundGameIds.size) {
            "Cup game ids must be unique."
        }
        if (roundGameIds.isNotEmpty()) {
            require(flow == GameFlow.MULTIPLAYER) {
                "Only multiplayer launches may provide a cup game order."
            }
            require(roundGameIds.size == totalRounds) {
                "Cup game order must contain one game per round."
            }
            require(roundGameIds.first() == gameId) {
                "The launch game id must be the first game in the selected cup order."
            }
            require(currentRound == 1) {
                "A Godot-orchestrated cup starts at its first round."
            }
        }

        when (flow) {
            GameFlow.INDIVIDUAL -> {
                require(mode == null) { "Individual games do not use a team mode." }
                require(activePlayers.size == 1) {
                    "Individual games require exactly one active player."
                }
                require(totalRounds == 1) {
                    "Individual games use one round."
                }
            }

            GameFlow.MULTIPLAYER -> {
                require(mode != null) { "Multiplayer games require a team mode." }
                require(activePlayers.size in 2..4) {
                    "Multiplayer games require two to four active players."
                }
                when (mode) {
                    MultiplayerMode.NO_TEAMS -> require(activePlayers.all { it.teamId == null }) {
                        "NO_TEAMS launches cannot assign teams."
                    }

                    MultiplayerMode.TEAMS -> require(activePlayers.all { it.teamId != null }) {
                        "TEAMS launches require a team for every player."
                    }
                }
            }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is GameLaunchContext &&
            contractVersion == other.contractVersion &&
            sessionId == other.sessionId &&
            gameId == other.gameId &&
            flow == other.flow &&
            mode == other.mode &&
            level == other.level &&
            difficulty == other.difficulty &&
            activePlayers == other.activePlayers &&
            currentRound == other.currentRound &&
            totalRounds == other.totalRounds &&
            seed == other.seed &&
            placeId == other.placeId &&
            roundGameIds == other.roundGameIds

    override fun hashCode(): Int = listOf(
        contractVersion,
        sessionId,
        gameId,
        flow,
        mode,
        level,
        difficulty,
        activePlayers,
        currentRound,
        totalRounds,
        seed,
        placeId,
        roundGameIds
    ).hashCode()

    override fun toString(): String =
        "GameLaunchContext(contractVersion=$contractVersion, sessionId=$sessionId, " +
            "gameId=$gameId, flow=$flow, mode=$mode, level=$level, difficulty=$difficulty, " +
            "activePlayers=$activePlayers, currentRound=$currentRound, " +
            "totalRounds=$totalRounds, seed=$seed, placeId=$placeId, " +
            "roundGameIds=$roundGameIds)"
}

/** Terminal state emitted once by a game. */
enum class GameResultStatus {
    COMPLETED,
    CANCELLED,
    ERROR
}

/** Version-neutral result envelope consumed by Android after a game ends. */
data class GameResult(
    val sessionId: String,
    val gameId: String,
    val status: GameResultStatus,
    val points: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null,
    /** Full selected order, echoed only when Godot closes a complete multiplayer cup. */
    val completedGameIds: List<String> = emptyList(),
    /** Final ordered standings produced by Godot's shared podium model. */
    val podium: List<GamePodiumEntry> = emptyList(),
    /** Individual level outcome; null remains accepted for older completed payloads. */
    val passed: Boolean? = null
) {
    init {
        require(sessionId.isNotBlank()) { "Session id cannot be blank." }
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Game id must use lowercase words separated by hyphens."
        }
        require(points.keys.all { it.isNotBlank() }) {
            "Point target ids cannot be blank."
        }
        require(points.values.all { it >= 0 }) {
            "Points cannot be negative."
        }
        require(status != GameResultStatus.CANCELLED || points.isEmpty()) {
            "Cancelled results cannot carry points."
        }
        require(status != GameResultStatus.ERROR || !errorMessage.isNullOrBlank()) {
            "Error results require a diagnostic message."
        }
        require(completedGameIds.all { GAME_ID_PATTERN.matches(it) }) {
            "Completed game ids must use lowercase words separated by hyphens."
        }
        require(completedGameIds.toSet().size == completedGameIds.size) {
            "Completed game ids must be unique."
        }
        require(status == GameResultStatus.COMPLETED ||
            (completedGameIds.isEmpty() && podium.isEmpty() && passed == null)
        ) {
            "Only completed results can carry cup or individual outcomes."
        }
        require(podium.all { it.rank > 0 && it.points >= 0 && it.displayName.isNotBlank() }) {
            "Podium entries require a positive rank, nonnegative points, and a display name."
        }
    }

    companion object {
        fun completed(
            sessionId: String,
            gameId: String,
            points: Map<String, Int> = emptyMap(),
            completedGameIds: List<String> = emptyList(),
            podium: List<GamePodiumEntry> = emptyList(),
            passed: Boolean? = null
        ): GameResult = GameResult(
            sessionId = sessionId,
            gameId = gameId,
            status = GameResultStatus.COMPLETED,
            points = points,
            completedGameIds = completedGameIds,
            podium = podium,
            passed = passed
        )

        fun cancelled(sessionId: String, gameId: String): GameResult =
            GameResult(sessionId, gameId, GameResultStatus.CANCELLED)

        fun error(sessionId: String, gameId: String, message: String): GameResult =
            GameResult(
                sessionId = sessionId,
                gameId = gameId,
                status = GameResultStatus.ERROR,
                errorMessage = message
            )
    }
}

/** One final player or team row returned from the Godot cup podium. */
data class GamePodiumEntry(
    val recipientId: String,
    val displayName: String,
    val points: Int,
    val rank: Int,
    val isTeam: Boolean,
    val memberIds: List<String> = emptyList(),
    val memberNames: List<String> = emptyList()
) {
    init {
        require(recipientId.isNotBlank()) { "Podium recipient cannot be blank." }
        require(displayName.isNotBlank()) { "Podium display name cannot be blank." }
        require(points >= 0) { "Podium points cannot be negative." }
        require(rank > 0) { "Podium rank must be positive." }
        require(memberIds.size == memberNames.size) {
            "Podium member ids and names must have matching sizes."
        }
    }
}

/** Idempotent Android-owned gate for the one result of a game session. */
class GameResultDelivery(
    val sessionId: String,
    val gameId: String
) {
    private val lock = Any()
    private var cancelled = false
    private var deliveredResult: GameResult? = null

    val result: GameResult?
        get() = synchronized(lock) { deliveredResult }

    val isCancelled: Boolean
        get() = synchronized(lock) { cancelled }

    /** Accepts the first matching result only. */
    fun deliver(candidate: GameResult): Boolean = synchronized(lock) {
        if (cancelled || deliveredResult != null) return false
        if (candidate.sessionId != sessionId || candidate.gameId != gameId) return false

        deliveredResult = candidate
        if (candidate.status == GameResultStatus.CANCELLED) {
            cancelled = true
        }
        true
    }

    /** Closes the gate before a late engine callback can publish anything. */
    fun cancel(): Boolean = synchronized(lock) {
        if (cancelled || deliveredResult != null) return false
        cancelled = true
        true
    }
}

/** Public registration contract for a game that can be launched by Android. */
class GameDefinition(
    val gameId: String,
    supportedFlows: Set<GameFlow>,
    supportedModes: Set<MultiplayerMode>,
    difficulties: List<DifficultyConfiguration>,
    supportedPlayerCounts: Set<Int>,
    supportedRoundCounts: Set<Int>
) {
    val supportedFlows: Set<GameFlow> =
        Collections.unmodifiableSet(supportedFlows.toSet())
    val supportedModes: Set<MultiplayerMode> =
        Collections.unmodifiableSet(supportedModes.toSet())
    val difficulties: List<DifficultyConfiguration> =
        Collections.unmodifiableList(difficulties.toList())
    val supportedPlayerCounts: Set<Int> =
        Collections.unmodifiableSet(supportedPlayerCounts.toSet())
    val supportedRoundCounts: Set<Int> =
        Collections.unmodifiableSet(supportedRoundCounts.toSet())

    init {
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Game id must use lowercase words separated by hyphens."
        }
        require(supportedFlows.isNotEmpty()) { "At least one game flow is required." }
        require(difficulties.isNotEmpty()) { "At least one difficulty is required." }
        require(difficulties.map { it.level }.toSet().size == difficulties.size) {
            "Difficulty levels must be unique."
        }
        require(supportedPlayerCounts.isNotEmpty()) {
            "At least one supported player count is required."
        }
        require(supportedPlayerCounts.all { it in 1..4 }) {
            "Supported player counts must be between one and four."
        }
        require(supportedRoundCounts.isNotEmpty()) {
            "At least one supported round count is required."
        }
        require(supportedRoundCounts.all { it > 0 }) {
            "Supported round counts must be positive."
        }
        if (GameFlow.MULTIPLAYER in supportedFlows) {
            require(supportedModes.isNotEmpty()) {
                "Multiplayer games must declare at least one supported mode."
            }
        }
    }

    /** Returns whether the supplied public launch choices are accepted. */
    fun supports(
        flow: GameFlow,
        difficultyLevel: Int,
        mode: MultiplayerMode? = null,
        playerCount: Int? = null,
        roundCount: Int? = null
    ): Boolean {
        if (flow !in supportedFlows) return false
        if (difficulties.none { it.level == difficultyLevel }) return false
        if (flow == GameFlow.MULTIPLAYER && mode !in supportedModes) return false
        if (flow == GameFlow.INDIVIDUAL && mode != null) return false
        if (playerCount != null && playerCount !in supportedPlayerCounts) return false
        if (roundCount != null && roundCount !in supportedRoundCounts) return false
        return true
    }

    /** Validates the complete Android-owned context, including difficulty key. */
    fun supports(context: GameLaunchContext): Boolean {
        if (context.gameId != gameId) return false
        if (difficulties.none {
                it.level == context.level && it.key == context.difficulty
            }
        ) {
            return false
        }
        return supports(
            flow = context.flow,
            difficultyLevel = context.level,
            mode = context.mode,
            playerCount = context.activePlayers.size,
            roundCount = context.totalRounds
        )
    }

    /** Fails fast at the Android/Godot boundary when a launch is not supported. */
    fun requireSupported(
        flow: GameFlow,
        difficultyLevel: Int,
        mode: MultiplayerMode? = null,
        playerCount: Int? = null,
        roundCount: Int? = null
    ) {
        require(supports(flow, difficultyLevel, mode, playerCount, roundCount)) {
            "Unsupported launch for game '$gameId'."
        }
    }

    fun requireSupported(context: GameLaunchContext) {
        require(supports(context)) {
            "Unsupported launch for game '$gameId'."
        }
    }

    override fun equals(other: Any?): Boolean =
        other is GameDefinition &&
            gameId == other.gameId &&
            supportedFlows == other.supportedFlows &&
            supportedModes == other.supportedModes &&
            difficulties == other.difficulties &&
            supportedPlayerCounts == other.supportedPlayerCounts &&
            supportedRoundCounts == other.supportedRoundCounts

    override fun hashCode(): Int = listOf(
        gameId,
        supportedFlows,
        supportedModes,
        difficulties,
        supportedPlayerCounts,
        supportedRoundCounts
    ).hashCode()

    override fun toString(): String =
        "GameDefinition(gameId=$gameId, supportedFlows=$supportedFlows, " +
            "supportedModes=$supportedModes, difficulties=$difficulties, " +
            "supportedPlayerCounts=$supportedPlayerCounts, " +
            "supportedRoundCounts=$supportedRoundCounts)"

}

private val GAME_ID_PATTERN = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
private val PLACE_ID_PATTERN = Regex("G[0-9]+")
