package mx.tec.a01739511.aprendizajevial.core.cup

import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import org.junit.Assert.assertEquals
import org.junit.Test

class CupStandingsTest {
    @Test
    fun standingsKeepPlayerTiesAndExposeTeamMembersWithoutDuplicatingIdentities() {
        val noTeams = configureMultiplayerGame(3, MultiplayerMode.NO_TEAMS, 1)
        val playerStandings = CupStandings.from(
            configuration = noTeams,
            points = mapOf("P1" to 20, "P2" to 20, "P3" to 5)
        ).standings

        assertEquals(listOf("P1", "P2", "P3"), playerStandings.map { it.targetId })
        assertEquals(listOf(1, 1, 3), playerStandings.map { it.rank })
        assertEquals(listOf(listOf("P1"), listOf("P2"), listOf("P3")), playerStandings.map { it.memberIds })

        val teams = configureMultiplayerGame(4, MultiplayerMode.TEAMS, 1)
        val teamStandings = CupStandings.from(
            configuration = teams,
            points = mapOf("left" to 12, "right" to 12)
        ).standings

        assertEquals(listOf("left", "right"), teamStandings.map { it.targetId })
        assertEquals(listOf(1, 1), teamStandings.map { it.rank })
        assertEquals(listOf(listOf("P2", "P4"), listOf("P1", "P3")), teamStandings.map { it.memberIds })
    }
}
