package mx.tec.a01739511.aprendizajevial.core.cup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CupRoundSelectorTest {
    @Test
    fun sameSeedSelectsTheSameExactDistinctRounds() {
        val catalog = listOf("a", "b", "c", "d", "e")

        val first = CupRoundSelector.selectGameIds(catalog, totalRounds = 3, seed = 42L)
        val repeated = CupRoundSelector.selectGameIds(catalog, totalRounds = 3, seed = 42L)

        assertEquals(first, repeated)
        assertEquals(3, first.size)
        assertEquals(3, first.toSet().size)
        assertTrue(first.all { it in catalog })
        assertNotEquals(
            first,
            CupRoundSelector.selectGameIds(catalog, totalRounds = 3, seed = 43L)
        )
    }

    @Test
    fun onlyOneThreeAndFiveRoundsAreValidAndCatalogMustCoverTheExactCount() {
        assertEquals(listOf(1, 3, 5), CupRoundSelector.supportedRoundCounts.sorted())

        listOf(1, 3, 5).forEach { rounds ->
            assertEquals(
                rounds,
                CupRoundSelector.selectGameIds(
                    availableGameIds = listOf("a", "b", "c", "d", "e"),
                    totalRounds = rounds,
                    seed = 7L
                ).size
            )
        }

        try {
            CupRoundSelector.selectGameIds(listOf("a", "b", "c"), 5, 7L)
            throw AssertionError("Expected the catalog insufficiency to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("at least 5"))
        }
    }
}
