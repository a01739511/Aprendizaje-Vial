package mx.tec.a01739511.aprendizajevial.core.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCornerReentryAnimationTest {
    @Test
    fun returnHomeUsesOneSharedInversePlanAndIntroSnapsVisible() {
        val full = HomeCornerReentryAnimation.plan(
            profile = AnimationProfile.FULL,
            trigger = HomeCornerReentryTrigger.RETURN_FROM_DESTINATION
        )
        assertEquals(1f, full.startProgress, 0f)
        assertEquals(0f, full.targetProgress, 0f)
        assertEquals(500, full.durationMillis)
        assertFalse(full.isImmediate)
        assertTrue(full.isSharedAcrossCorners)

        val reduced = HomeCornerReentryAnimation.plan(
            profile = AnimationProfile.REDUCED,
            trigger = HomeCornerReentryTrigger.RETURN_FROM_DESTINATION
        )
        assertEquals(.5f, reduced.startProgress, 0f)
        assertEquals(0f, reduced.targetProgress, 0f)
        assertEquals(250, reduced.durationMillis)
        assertFalse(reduced.isImmediate)

        val off = HomeCornerReentryAnimation.plan(
            profile = AnimationProfile.OFF,
            trigger = HomeCornerReentryTrigger.RETURN_FROM_DESTINATION
        )
        assertEquals(0f, off.startProgress, 0f)
        assertEquals(0f, off.targetProgress, 0f)
        assertEquals(0, off.durationMillis)
        assertTrue(off.isImmediate)

        val intro = HomeCornerReentryAnimation.plan(
            profile = AnimationProfile.FULL,
            trigger = HomeCornerReentryTrigger.INTRO_TO_HOME
        )
        assertEquals(0f, intro.startProgress, 0f)
        assertEquals(0f, intro.targetProgress, 0f)
        assertEquals(0, intro.durationMillis)
        assertTrue(intro.isImmediate)
    }
}
