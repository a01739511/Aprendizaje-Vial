package mx.tec.a01739511.aprendizajevial.core.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationProfileTest {
    @Test
    fun resolvesFullReducedAndOffProfilesThroughOnePublicContract() {
        val token = AnimationToken(
            fullDurationMillis = 500,
            fullDistance = 16f
        )

        assertEquals(500, AnimationProfile.FULL.resolve(token).durationMillis)
        assertEquals(16f, AnimationProfile.FULL.resolve(token).distance, 0f)
        assertEquals(250, AnimationProfile.REDUCED.resolve(token).durationMillis)
        assertEquals(8f, AnimationProfile.REDUCED.resolve(token).distance, 0f)
        assertTrue(AnimationProfile.OFF.resolve(token).isImmediate)
        assertEquals(0, AnimationProfile.OFF.resolve(token).durationMillis)
    }

    @Test
    fun centralResolverPrioritizesOffThenReducedThenFull() {
        assertEquals(
            AnimationProfile.OFF,
            AnimationProfileResolver.resolve(
                AnimationSystemSignals(
                    powerSaveMode = true,
                    reduceMotionRequested = true,
                    animatorDurationScale = 1f
                )
            )
        )
        assertEquals(
            AnimationProfile.OFF,
            AnimationProfileResolver.resolve(
                AnimationSystemSignals(animatorDurationScale = 0f)
            )
        )
        assertEquals(
            AnimationProfile.REDUCED,
            AnimationProfileResolver.resolve(
                AnimationSystemSignals(powerSaveMode = true)
            )
        )
        assertEquals(
            AnimationProfile.FULL,
            AnimationProfileResolver.resolve(AnimationSystemSignals())
        )
    }

    @Test
    fun sessionObservesSignalChangesInsteadOfFreezingInitialProfile() {
        val session = AnimationProfileSession(AnimationSystemSignals())

        assertEquals(AnimationProfile.FULL, session.profile.value)

        session.update(AnimationSystemSignals(powerSaveMode = true))
        assertEquals(AnimationProfile.REDUCED, session.profile.value)

        session.update(
            AnimationSystemSignals(
                powerSaveMode = true,
                reduceMotionRequested = true
            )
        )
        assertEquals(AnimationProfile.OFF, session.profile.value)

        session.update(AnimationSystemSignals(animatorDurationScale = 0f))
        assertEquals(AnimationProfile.OFF, session.profile.value)

        session.update(AnimationSystemSignals())
        assertEquals(AnimationProfile.FULL, session.profile.value)
    }
}
