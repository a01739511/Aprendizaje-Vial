package mx.tec.a01739511.aprendizajevial.ui.home

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionDirection
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionLifecycle
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionLifecycleState
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InfoPopupAnimationTest {
    @Test
    fun fullProfilePopsInFromCenterAndShrinksOut() {
        val opening = PopupTransitionSpec.plan(
            profile = AnimationProfile.FULL,
            direction = PopupTransitionDirection.OPEN
        )
        val closing = PopupTransitionSpec.plan(
            profile = AnimationProfile.FULL,
            direction = PopupTransitionDirection.CLOSE
        )

        assertEquals(150, opening.durationMillis)
        assertEquals(0f, opening.start.alpha, 0f)
        assertEquals(.88f, opening.start.scale, 0f)
        assertEquals(1f, opening.end.alpha, 0f)
        assertEquals(1f, opening.end.scale, 0f)
        assertTrue(opening.overshootProgress > 1f)
        val overshootScale = opening.start.scale +
            (opening.end.scale - opening.start.scale) * opening.overshootProgress
        assertEquals(1.035f, overshootScale, .0001f)

        assertEquals(150, closing.durationMillis)
        assertEquals(1f, closing.start.alpha, 0f)
        assertEquals(1f, closing.start.scale, 0f)
        assertEquals(0f, closing.end.alpha, 0f)
        assertEquals(.88f, closing.end.scale, 0f)
    }

    @Test
    fun reducedProfileHalvesDurationAndSoftensTheOvershoot() {
        val plan = PopupTransitionSpec.plan(
            profile = AnimationProfile.REDUCED,
            direction = PopupTransitionDirection.OPEN
        )

        assertEquals(75, plan.durationMillis)
        assertEquals(.94f, plan.start.scale, 0f)
        val overshootScale = plan.start.scale +
            (plan.end.scale - plan.start.scale) * plan.overshootProgress
        assertEquals(1.01f, overshootScale, .0001f)
        assertTrue(plan.overshootProgress > 1f)
        assertTrue(!plan.isImmediate)
    }

    @Test
    fun offProfileSnapsToTheFinalState() {
        val opening = PopupTransitionSpec.plan(
            profile = AnimationProfile.OFF,
            direction = PopupTransitionDirection.OPEN
        )
        val closing = PopupTransitionSpec.plan(
            profile = AnimationProfile.OFF,
            direction = PopupTransitionDirection.CLOSE
        )

        assertEquals(0, opening.durationMillis)
        assertTrue(opening.isImmediate)
        assertEquals(opening.end, opening.start)
        assertEquals(1f, opening.end.alpha, 0f)
        assertEquals(1f, opening.end.scale, 0f)

        assertEquals(0, closing.durationMillis)
        assertTrue(closing.isImmediate)
        assertEquals(closing.end, closing.start)
        assertEquals(0f, closing.end.alpha, 0f)
        assertEquals(1f, closing.end.scale, 0f)
    }

    @Test
    fun dismissCallbackWaitsForExitAndRepeatedRequestsAreIgnored() {
        val lifecycle = PopupTransitionLifecycle(isImmediate = false)
        var dismissals = 0

        assertTrue(lifecycle.requestDismiss())
        assertEquals(PopupTransitionLifecycleState.EXITING, lifecycle.state)
        assertTrue(!lifecycle.requestDismiss())
        assertEquals(0, dismissals)

        assertTrue(lifecycle.completeExit { dismissals++ })
        assertEquals(1, dismissals)
        assertEquals(PopupTransitionLifecycleState.DISMISSED, lifecycle.state)
        assertTrue(!lifecycle.completeExit { dismissals++ })
        assertEquals(1, dismissals)
    }
}
