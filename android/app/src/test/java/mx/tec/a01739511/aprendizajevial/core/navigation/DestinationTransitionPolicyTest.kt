package mx.tec.a01739511.aprendizajevial.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationTransitionPolicyTest {
    @Test
    fun everyDestinationUsesOnlyAnInteractive220MillisecondFadeIn() {
        val policies = AppDestination.entries.map(DestinationTransitionPolicy::forDestination)

        assertEquals(AppDestination.entries.toList(), policies.map { it.destination })
        policies.forEach { policy ->
            assertEquals(220, policy.fadeInDurationMillis)
            assertFalse(policy.fadesOut)
            assertFalse(policy.animatesBackground)
            assertFalse(policy.includesRuntimeWork)
            assertTrue(policy.preservesInteraction)
        }
    }
}
