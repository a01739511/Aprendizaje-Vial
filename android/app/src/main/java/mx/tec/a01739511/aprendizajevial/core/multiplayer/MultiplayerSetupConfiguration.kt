package mx.tec.a01739511.aprendizajevial.core.multiplayer

import mx.tec.a01739511.aprendizajevial.core.minigames.ActivePlayer

/** Complete Android-owned multiplayer selection ready for a launch context. */
data class MultiplayerSetupConfiguration(
    val assignment: MultiplayerPlayerAssignment,
    val totalRounds: Int
) {
    val mode: MultiplayerMode
        get() = assignment.mode

    val players: List<ActivePlayer>
        get() = assignment.players

    val playerCount: Int
        get() = players.size

    init {
        require(totalRounds > 0) { "Total rounds must be positive." }
    }
}

/** Resolves setup input once and publishes only validated configuration. */
fun configureMultiplayerGame(
    playerCount: Int,
    mode: MultiplayerMode,
    totalRounds: Int,
    playerNames: List<String> = emptyList(),
    onConfigured: (MultiplayerSetupConfiguration) -> Unit = {}
): MultiplayerSetupConfiguration {
    val configuration = MultiplayerSetupConfiguration(
        assignment = MultiplayerPlayerAssignment.forPlayerCount(playerCount, mode, playerNames),
        totalRounds = totalRounds
    )
    onConfigured(configuration)
    return configuration
}
