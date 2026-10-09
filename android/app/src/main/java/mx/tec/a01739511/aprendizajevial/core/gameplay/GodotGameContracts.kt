package mx.tec.a01739511.aprendizajevial.core.gameplay

import android.app.Activity
import android.content.res.Configuration
import android.view.View
import java.util.Collections
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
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
    val scenePath: String
) {
    init {
        require(GAME_ID_PATTERN.matches(gameId)) {
            "Godot game id must use lowercase words separated by hyphens."
        }
        require(scenePath.startsWith("res://") && scenePath.endsWith(".tscn")) {
            "Godot scene path must be a res:// .tscn resource."
        }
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
            val gameIds = MiniGameCatalog.default().games.map { it.id } +
                IndividualPlaceManifest.default().places.map { it.gameId } +
                "tracer"
            return GodotGameRegistry(
                gameIds.distinct().map { gameId ->
                    GodotSceneRegistration(gameId = gameId, scenePath = TRACER_SCENE_PATH)
                }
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
    fun toPayload(): Map<String, Any?> = mapOf(
        "protocol_version" to contractVersion,
        "type" to type.name,
        "session_id" to sessionId,
        "game_id" to gameId,
        "flow" to context.flow.name,
        "mode" to context.mode?.name,
        "place_id" to context.placeId,
        "level" to context.level,
        "difficulty" to context.difficulty,
        "current_round" to context.currentRound,
        "total_rounds" to context.totalRounds,
        "seed" to context.seed,
        "active_players" to context.activePlayers.map { player ->
            mapOf(
                "player_id" to player.playerId,
                "corner" to player.corner.name,
                "team_id" to player.teamId
            )
        }
    )
}

/** Versioned terminal envelope emitted by Godot and converted to GameResult. */
data class GodotResultMessage(
    override val contractVersion: Int,
    override val sessionId: String,
    override val gameId: String,
    val status: GameResultStatus,
    val points: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null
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
        require(status != GameResultStatus.CANCELLED || points.isEmpty()) {
            "Cancelled Godot results cannot carry points."
        }
        require(status != GameResultStatus.ERROR || !errorMessage.isNullOrBlank()) {
            "Godot error results require a diagnostic message."
        }
    }

    fun toGameResult(): GameResult = GameResult(
        sessionId = sessionId,
        gameId = gameId,
        status = status,
        points = points,
        errorMessage = errorMessage
    )

    fun toPayload(): Map<String, Any?> = mapOf(
        "protocol_version" to contractVersion,
        "type" to type.name,
        "session_id" to sessionId,
        "game_id" to gameId,
        "points" to points,
        "error_message" to errorMessage
    )

    companion object {
        fun from(result: GameResult): GodotResultMessage = GodotResultMessage(
            contractVersion = GODOT_CONTRACT_VERSION,
            sessionId = result.sessionId,
            gameId = result.gameId,
            status = result.status,
            points = result.points,
            errorMessage = result.errorMessage
        )
    }
}

/** The only Android↔Godot engine seam. The engine implementation is replaceable. */
interface GodotEngineBridge {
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
