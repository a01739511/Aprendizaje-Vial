package mx.tec.a01739511.aprendizajevial.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundedPressableContractTest {
    @Test
    fun closeRandomAndPlayAreRoundedRippleActions() {
        val actions = listOf(
            RoundedPressableAction.CLOSE,
            RoundedPressableAction.RANDOM,
            RoundedPressableAction.PLAY
        )

        actions.forEach { action ->
            val contract = RoundedPressableContract.forAction(action)
            assertEquals(action, contract.action)
            assertTrue(contract.rippleEnabled)
            assertTrue(
                contract.shape == RoundedPressableShape.ROUNDED ||
                    contract.shape == RoundedPressableShape.CIRCLE
            )
        }

        assertEquals(
            RoundedPressableShape.CIRCLE,
            RoundedPressableContract.forAction(RoundedPressableAction.RANDOM).shape
        )
        assertEquals(
            RoundedPressableShape.ROUNDED,
            RoundedPressableContract.forAction(RoundedPressableAction.PLAY).shape
        )
    }
}
