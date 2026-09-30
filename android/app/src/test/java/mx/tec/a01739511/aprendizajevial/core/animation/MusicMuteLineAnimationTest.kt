package mx.tec.a01739511.aprendizajevial.core.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicMuteLineAnimationTest {
    @Test
    fun normalizedProgressDrivesLineAndVolumeAndReversesFromCurrentFrame() {
        val transition = MusicMuteTransition(initialProgress = 0f)

        val mute = transition.setTarget(
            profile = AnimationProfile.FULL,
            musicEnabled = false
        )
        assertEquals(0f, mute.startProgress, 0f)
        assertEquals(1f, mute.targetProgress, 0f)
        assertEquals(143, mute.durationMillis)

        transition.advanceBy(71L)
        assertEquals(71f / 143f, transition.progress, 0.0001f)
        assertEquals(72f / 143f, transition.musicVolume, 0.0001f)

        val restore = transition.setTarget(
            profile = AnimationProfile.FULL,
            musicEnabled = true
        )
        assertEquals(71f / 143f, restore.startProgress, 0.0001f)
        assertEquals(0f, restore.targetProgress, 0f)
        assertEquals(71, restore.durationMillis)

        transition.advanceBy(25L)
        assertEquals(46f / 143f, transition.progress, 0.0001f)
        assertEquals(97f / 143f, transition.musicVolume, 0.0001f)
    }

    @Test
    fun musicMuteLineFollowsStateReversesFromCurrentProgressAndUsesCentralProfiles() {
        val initial = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.FULL,
            musicEnabled = true,
            currentProgress = 0f
        )
        assertEquals(0f, initial.startProgress, 0f)
        assertEquals(0f, initial.targetProgress, 0f)
        assertEquals(0, initial.durationMillis)
        assertTrue(initial.isImmediate)

        val mute = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.FULL,
            musicEnabled = false,
            currentProgress = 0f
        )
        assertEquals(0f, mute.startProgress, 0f)
        assertEquals(1f, mute.targetProgress, 0f)
        assertEquals(143, mute.durationMillis)
        assertFalse(mute.isImmediate)

        val restore = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.FULL,
            musicEnabled = true,
            currentProgress = 1f
        )
        assertEquals(1f, restore.startProgress, 0f)
        assertEquals(0f, restore.targetProgress, 0f)
        assertEquals(143, restore.durationMillis)

        val rapidReverse = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.FULL,
            musicEnabled = true,
            currentProgress = .4f
        )
        assertEquals(.4f, rapidReverse.startProgress, 0f)
        assertEquals(0f, rapidReverse.targetProgress, 0f)
        assertEquals(57, rapidReverse.durationMillis)

        val reduced = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.REDUCED,
            musicEnabled = false,
            currentProgress = 0f
        )
        assertEquals(72, reduced.durationMillis)
        assertFalse(reduced.isImmediate)

        val reducedRapidReverse = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.REDUCED,
            musicEnabled = true,
            currentProgress = .4f
        )
        assertEquals(.4f, reducedRapidReverse.startProgress, 0f)
        assertEquals(0f, reducedRapidReverse.targetProgress, 0f)
        assertEquals(29, reducedRapidReverse.durationMillis)

        val off = MusicMuteLineAnimation.plan(
            profile = AnimationProfile.OFF,
            musicEnabled = false,
            currentProgress = .4f
        )
        assertEquals(1f, off.startProgress, 0f)
        assertEquals(1f, off.targetProgress, 0f)
        assertEquals(0, off.durationMillis)
        assertTrue(off.isImmediate)
    }
}
