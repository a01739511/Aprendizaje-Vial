package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.app.Activity
import android.content.res.Configuration
import android.view.View
import java.util.Collections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GamePodiumEntry
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest

/** Version shared by the Android boundary and the Godot GDScript envelope. */
const val GODOT_CONTRACT_VERSION: Int = 1

enum class GodotMessageType {
    START,
    COMPLETED,
    CANCELLED,
    ERROR
}

/** Lazy scene registration; resolving this value never loads a Godot resource. */
data class GodotSceneRegistration(
    val gameId: String,
    val scenePath: String,
    val cupEnabled: Boolean = true,
    val individualEnabled: Boolean = false,
    val minPlayers: Int = 2,
    val maxPlayers: Int = 4,
    val supportsTeams: Boolean = true
) {
    init {
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Godot game id must use lowercase words separated by hyphens."
        }
        require(scenePath.startsWith("res://") && scenePath.endsWith(".tscn")) {
            "Godot scene path must be a res:// .tscn resource."
        }
        require(cupEnabled || individualEnabled) {
            "A Godot game must be enabled for at least one flow."
        }
        require(minPlayers in 1..4 && maxPlayers in minPlayers..4) {
            "Godot game player range must be within 1..4."
        }
        if (cupEnabled) {
            require(minPlayers >= 2) { "Cup games require at least two players." }
        }
    }

    fun supports(context: GameLaunchContext): Boolean = when (context.flow) {
        GameFlow.MULTIPLAYER -> cupEnabled &&
            context.activePlayers.size in minPlayers..maxPlayers &&
            (context.mode != MultiplayerMode.TEAMS || supportsTeams)
        GameFlow.INDIVIDUAL -> individualEnabled &&
            context.mode == null && context.activePlayers.size == 1
    }
}

/** Public registry used by the host to resolve a game only when it starts. */
class GodotGameRegistry(
    registrations: List<GodotSceneRegistration>
) {
    val registrations: List<GodotSceneRegistration> =
        Collections.unmodifiableList(registrations.toList())

    private val registrationsByGameId = registrations.associateBy(GodotSceneRegistration::gameId)

    init {
        require(this.registrations.size == registrationsByGameId.size) {
            "Godot game ids must be unique."
        }
    }

    fun resolve(gameId: String): GodotSceneRegistration? = registrationsByGameId[gameId]

    companion object {
        const val TRACER_SCENE_PATH = "res://scenes/Tracer.tscn"

        /** Selectable games and individual map games share the temporary tracer scene. */
        fun default(): GodotGameRegistry {
            val selectableGames = MiniGameCatalog.default().games.map { game ->
                GodotSceneRegistration(
                    gameId = game.id,
                    scenePath = TRACER_SCENE_PATH,
                    cupEnabled = true,
                    minPlayers = game.minPlayers,
                    maxPlayers = game.maxPlayers,
                    supportsTeams = game.supportsTeams
                )
            }
            val individualGames = IndividualPlaceManifest.default().places.map { place ->
                GodotSceneRegistration(
                    gameId = place.gameId,
                    scenePath = TRACER_SCENE_PATH,
                    cupEnabled = false,
                    individualEnabled = true,
                    minPlayers = 1,
                    maxPlayers = 1,
                    supportsTeams = false
                )
            }
            return GodotGameRegistry(
                selectableGames + individualGames + GodotSceneRegistration(
                    gameId = "tracer",
                    scenePath = TRACER_SCENE_PATH,
                    cupEnabled = true,
                    individualEnabled = true
                )
            )
        }
    }
}

sealed interface GodotMessage {
    val contractVersion: Int
    val type: GodotMessageType
    val sessionId: String
    val gameId: String
}

/** Versioned START envelope sent from Android to the active Godot scene. */
data class GodotStartMessage(
    val context: GameLaunchContext
) : GodotMessage {
    override val contractVersion: Int = context.contractVersion
    override val type: GodotMessageType = GodotMessageType.START
    override val sessionId: String = context.sessionId
    override val gameId: String = context.gameId

    init {
        require(contractVersion == GODOT_CONTRACT_VERSION) {
            "Unsupported Godot contract version: $contractVersion."
        }
    }

    /** Field names mirror the Dictionary consumed by `GameHost.start_game`. */
    fun toPayload(): Map<String, Any?> = buildMap {
        put("protocol_version", contractVersion)
        put("type", type.name)
        put("session_id", sessionId)
        put("game_id", gameId)
        put("flow", context.flow.name)
        put("mode", context.mode?.name)
        put("place_id", context.placeId)
        put("level", context.level)
        put("difficulty", context.difficulty)
        put("current_round", context.currentRound)
        put("total_rounds", context.totalRounds)
        put("seed", context.seed)
        put("active_players", context.activePlayers.map { player ->
            buildMap {
                put("player_id", player.playerId)
                put("corner", player.corner.name)
                put("team_id", player.teamId)
                player.displayName?.let { put("display_name", it) }
            }
        })
        if (context.roundGameIds.isNotEmpty()) {
            put("round_game_ids", context.roundGameIds)
        }
    }
}

/** Versioned terminal envelope emitted by Godot and converted to GameResult. */
data class GodotResultMessage(
    override val contractVersion: Int,
    override val sessionId: String,
    override val gameId: String,
    val status: GameResultStatus,
    val points: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null,
    val completedGameIds: List<String> = emptyList(),
    val podium: List<GamePodiumEntry> = emptyList(),
    val passed: Boolean? = null
) : GodotMessage {
    override val type: GodotMessageType = when (status) {
        GameResultStatus.COMPLETED -> GodotMessageType.COMPLETED
        GameResultStatus.CANCELLED -> GodotMessageType.CANCELLED
        GameResultStatus.ERROR -> GodotMessageType.ERROR
    }

    init {
        require(contractVersion == GODOT_CONTRACT_VERSION) {
            "Unsupported Godot contract version: $contractVersion."
        }
        require(sessionId.isNotBlank()) { "Godot session id cannot be blank." }
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Godot game id must use lowercase words separated by hyphens."
        }
        require(points.keys.all { it.isNotBlank() } && points.values.all { it >= 0 }) {
            "Godot points require nonblank recipients and nonnegative values."
        }
        require(status != GameResultStatus.CANCELLED || points.isEmpty()) {
            "Cancelled Godot results cannot carry points."
        }
        require(status != GameResultStatus.ERROR || !errorMessage.isNullOrBlank()) {
            "Godot error results require a diagnostic message."
        }
        require(status == GameResultStatus.COMPLETED ||
            (completedGameIds.isEmpty() && podium.isEmpty() && passed == null)
        ) {
            "Only completed Godot results can carry cup or individual outcomes."
        }
        require(completedGameIds.all { GAME_ID_PATTERN.matches(it) } &&
            completedGameIds.toSet().size == completedGameIds.size
        ) {
            "Completed Godot game ids must be valid and unique."
        }
        require(podium.map { it.recipientId }.toSet().size == podium.size) {
            "Godot podium recipients must be unique."
        }
    }

    fun toGameResult(): GameResult = GameResult(
        sessionId = sessionId,
        gameId = gameId,
        status = status,
        points = points,
        errorMessage = errorMessage,
        completedGameIds = completedGameIds,
        podium = podium,
        passed = passed
    )

    fun toPayload(): Map<String, Any?> = buildMap {
        put("protocol_version", contractVersion)
        put("type", type.name)
        put("session_id", sessionId)
        put("game_id", gameId)
        put("points", points)
        if (errorMessage != null) put("error_message", errorMessage)
        if (completedGameIds.isNotEmpty()) put("completed_game_ids", completedGameIds)
        if (podium.isNotEmpty()) {
            put("podium", podium.map { entry ->
                mapOf(
                    "recipient_id" to entry.recipientId,
                    "display_name" to entry.displayName,
                    "points" to entry.points,
                    "rank" to entry.rank,
                    "is_team" to entry.isTeam,
                    "member_ids" to entry.memberIds,
                    "member_names" to entry.memberNames
                )
            })
        }
        if (passed != null) put("passed", passed)
    }

    companion object {
        fun from(result: GameResult): GodotResultMessage = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = result.sessionId,
            gameId = result.gameId,
            status = result.status,
            points = result.points,
            errorMessage = result.errorMessage,
            completedGameIds = result.completedGameIds,
            podium = result.podium,
            passed = result.passed
        )
    }
}

/** The only Android↔Godot engine seam. The engine implementation is replaceable. */
interface GodotEngineBridge {
    /** Emits whether the active Godot minigame has mounted and can be played. */
    val gameplayReadiness: Flow<Boolean>
        get() = flowOf(true)

    /** Reports asynchronous startup failures without blocking the native UI. */
    val initializationError: Flow<String?>
        get() = flowOf(null)

    val isGameplayReady: Boolean
        get() = true

    /** Initializes the process-owned engine without starting a game session. */
    fun prepareEngine(): Boolean = true

    /** Keeps Godot's shared speaker button aligned with the app audio switch. */
    fun setAudioEnabled(enabled: Boolean) = Unit

    /** Receives audio switch requests made from the Godot shared speaker button. */
    fun setAudioEnabledRequestListener(listener: ((Boolean) -> Unit)?) = Unit

    fun loadScene(
        scene: GodotSceneRegistration,
        start: GodotStartMessage,
        onMessage: (GodotMessage) -> Boolean
    ): Boolean

    fun cancelScene(sessionId: String): Boolean

    fun releaseScene()

    /** Closes the engine only when the owning Android process is destroyed. */
    fun close() = releaseScene()

    fun onHostStart() = Unit

    fun onHostResume() = Unit

    fun onHostPause() = Unit

    fun onHostStop() = Unit

    /** Reattaches the process-owned engine to the Activity currently hosting the app. */
    fun onHostActivityCreated() = Unit

    /** Detaches the current Activity while preserving the process-owned engine. */
    fun onHostActivityDestroyed(isChangingConfigurations: Boolean) = Unit

    fun onHostConfigurationChanged(newConfiguration: Configuration) = Unit
}

/** Supplies a fresh Activity reference without replacing the process-owned engine bridge. */
interface GodotActivityBoundEngineBridge {
    fun bindActivity(activity: Activity)
}

/** Render surface owned by the process host and reused across Compose entries. */
interface GodotRenderSurface {
    val renderView: View
}

private val GAME_ID_PATTERN = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
