package mx.tec.a01739511.aprendizajevial.core.navigation

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameplayPlatformTransitionPolicyTest {
    @Test
    fun blackFadeIsOnlyUsedWhenCrossingBetweenAndroidAndGodot() {
        assertTrue(
            GameplayPlatformTransitionPolicy.crossesPlatformBoundary(
                AppDestination.INDIVIDUAL_MAP,
                AppDestination.GAMEPLAY
            )
        )
        assertTrue(
            GameplayPlatformTransitionPolicy.crossesPlatformBoundary(
                AppDestination.GAMEPLAY,
                AppDestination.MULTIPLAYER_SETUP
            )
        )
        assertFalse(
            GameplayPlatformTransitionPolicy.crossesPlatformBoundary(
                AppDestination.HOME,
                AppDestination.MULTIPLAYER_SETUP
            )
        )
        assertFalse(
            GameplayPlatformTransitionPolicy.crossesPlatformBoundary(
                AppDestination.GAMEPLAY,
                AppDestination.GAMEPLAY
            )
        )
    }

    @Test
    fun fadeRespectsFullReducedAndOffMotionProfiles() {
        assertEquals(
            GameplayPlatformTransitionPlan(220, 80L, 220),
            GameplayPlatformTransitionPolicy.plan(AnimationProfile.FULL)
        )
        assertEquals(
            GameplayPlatformTransitionPlan(110, 40L, 110),
            GameplayPlatformTransitionPolicy.plan(AnimationProfile.REDUCED)
        )
        assertTrue(
            GameplayPlatformTransitionPolicy.plan(AnimationProfile.OFF).isImmediate
        )
    }
}
