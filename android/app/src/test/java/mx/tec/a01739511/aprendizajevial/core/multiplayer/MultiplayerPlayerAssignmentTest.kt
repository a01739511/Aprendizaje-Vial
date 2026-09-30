package mx.tec.a01739511.aprendizajevial.core.multiplayer

import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MultiplayerPlayerAssignmentTest {
    @Test
    fun twoPlayersWithoutTeamsUseTheFixedDiagonalCorners() {
        val assignment = MultiplayerPlayerAssignment.forPlayerCount(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS
        )

        assertEquals(listOf("P1", "P2"), assignment.players.map { it.playerId })
        assertEquals(
            listOf(PlayerCorner.BOTTOM_RIGHT, PlayerCorner.TOP_LEFT),
            assignment.players.map { it.corner }
        )
        assertEquals(listOf(null, null), assignment.players.map { it.teamId })
    }

    @Test
    fun fourPlayersUseTheStableClockwiseCornerContract() {
        val assignment = MultiplayerPlayerAssignment.forPlayerCount(
            playerCount = 4,
            mode = MultiplayerMode.NO_TEAMS
        )

        assertEquals(
            listOf(
                PlayerCorner.BOTTOM_RIGHT,
                PlayerCorner.TOP_LEFT,
                PlayerCorner.TOP_RIGHT,
                PlayerCorner.BOTTOM_LEFT
            ),
            assignment.players.map { it.corner }
        )
    }

    @Test
    fun threePlayersInTeamsKeepTheColumnBasedTeamAssociation() {
        val assignment = MultiplayerPlayerAssignment.forPlayerCount(
            playerCount = 3,
            mode = MultiplayerMode.TEAMS
        )

        assertEquals(
            listOf("right", "left", "right"),
            assignment.players.map { it.teamId }
        )
        assertEquals(
            listOf(PlayerCorner.BOTTOM_RIGHT, PlayerCorner.TOP_LEFT, PlayerCorner.TOP_RIGHT),
            assignment.players.map { it.corner }
        )
        assertEquals(
            mapOf(
                "left" to listOf("P2"),
                "right" to listOf("P1", "P3")
            ),
            assignment.playersByTeam
        )
    }

    @Test
    fun fourPlayersInTeamsKeepBothColumnGroupsWithoutDuplicatePlayers() {
        val assignment = MultiplayerPlayerAssignment.forPlayerCount(
            playerCount = 4,
            mode = MultiplayerMode.TEAMS
        )

        assertEquals(
            mapOf(
                "left" to listOf("P2", "P4"),
                "right" to listOf("P1", "P3")
            ),
            assignment.playersByTeam
        )
        assertEquals(4, assignment.playersByTeam.values.flatten().toSet().size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun onePlayerIsRejectedByTheLocalMultiplayerContract() {
        MultiplayerPlayerAssignment.forPlayerCount(
            playerCount = 1,
            mode = MultiplayerMode.NO_TEAMS
        )
    }

    @Test
    fun validSetupPublishesTheResolvedConfigurationThroughItsPublicCallback() {
        var received: MultiplayerSetupConfiguration? = null

        val configuration = configureMultiplayerGame(
            playerCount = 3,
            mode = MultiplayerMode.TEAMS,
            totalRounds = 5,
            onConfigured = { received = it }
        )

        assertEquals(configuration, received)
        assertEquals(MultiplayerMode.TEAMS, configuration.mode)
        assertEquals(5, configuration.totalRounds)
        assertEquals(listOf("P1", "P2", "P3"), configuration.players.map { it.playerId })
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveRoundCountIsRejectedBeforeTheCallback() {
        configureMultiplayerGame(
            playerCount = 2,
            mode = MultiplayerMode.NO_TEAMS,
            totalRounds = 0,
            onConfigured = { error("Invalid setup must not publish a callback.") }
        )
    }
}
