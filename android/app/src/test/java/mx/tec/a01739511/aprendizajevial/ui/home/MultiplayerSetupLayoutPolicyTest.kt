package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.ui.unit.dp
import kotlin.math.abs
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerSetupLayoutPolicyTest {
    @Test
    fun tabletUsesAvailableHeightAndBalancesTheSafeBands() {
        val layout = multiplayerSetupLayout(
            maxWidth = 1280.dp,
            maxHeight = 800.dp,
            compact = false
        )

        val topClearance = layout.cardTop - layout.safeTop
        val lowerClearance = layout.buttonTop - layout.cardBottom
        val buttonBandCenter = (layout.buttonBandTop.value + layout.buttonBandBottom.value) / 2f

        assertTrue("Tablet cards must grow beyond the old 50% height", layout.cardHeight > 400.dp)
        assertTrue("Cards must stay below the header", layout.cardTop >= layout.safeTop)
        assertTrue("Cards must not invade the action button", layout.cardBottom <= layout.buttonTop)
        assertTrue("Action button must stay inside the safe bottom", layout.buttonBottom <= layout.safeBottom)
        assertTrue(
            "Tablet upper and lower clearances should be balanced",
            abs(topClearance.value - lowerClearance.value) <= 32f
        )
        assertEquals(buttonBandCenter, layout.buttonCenterY.value, .5f)
    }

    @Test
    fun compactBranchRetainsTheCurrentCardAndControlSizing() {
        val layout = multiplayerSetupLayout(
            maxWidth = 807.dp,
            maxHeight = 393.dp,
            compact = true
        )

        assertEquals(256f, layout.cardHeight.value, .5f)
        assertEquals(52f, (layout.buttonBottom - layout.buttonTop).value, .5f)
        assertEquals(12f, layout.cardGap.value, .5f)
        assertTrue(
            "Compact cards must leave space before the next button",
            layout.buttonTop - layout.cardBottom >= 9.dp
        )
    }

    @Test
    fun compactCardsLeaveAReadableGapBeforeTheNextButton() {
        val layout = multiplayerSetupLayout(
            maxWidth = 807.dp,
            maxHeight = 427.dp,
            compact = true
        )

        assertTrue(
            "Compact cards must not touch the next button",
            layout.buttonTop - layout.cardBottom >= 12.dp
        )
    }

    @Test
    fun shortNonCompactHeightKeepsTheAnchorsFiniteAndSeparated() {
        val layout = multiplayerSetupLayout(
            maxWidth = 900.dp,
            maxHeight = 500.dp,
            compact = false
        )

        assertTrue(layout.cardHeight > 0.dp)
        assertTrue(layout.cardBottom <= layout.buttonTop)
        assertTrue(layout.buttonBottom <= layout.safeBottom)
    }

    @Test
    fun selectionIndicatorUsesNormalizedOptionSlots() {
        assertEquals(0f, MultiplayerSetupSelectionPolicy.slotFraction(0, 3), .001f)
        assertEquals(.5f, MultiplayerSetupSelectionPolicy.slotFraction(1, 3), .001f)
        assertEquals(1f, MultiplayerSetupSelectionPolicy.slotFraction(2, 3), .001f)
    }

    @Test
    fun roundsUseRealTrackSlotsInsteadOfRawRoundNumbers() {
        val options = listOf(1, 2, 5)

        assertEquals(.5f, MultiplayerSetupSelectionPolicy.roundTrackFraction(2, options), .001f)
        assertEquals(1f, MultiplayerSetupSelectionPolicy.roundTrackFraction(5, options), .001f)
        assertEquals(5, MultiplayerSetupSelectionPolicy.roundAtTrackFraction(.75f, options))
    }

    @Test
    fun selectionTokenRespectsTheCurrentAnimationProfile() {
        assertEquals(
            220,
            MultiplayerSetupSelectionPolicy.animation(AnimationProfile.FULL).durationMillis
        )
        assertEquals(
            110,
            MultiplayerSetupSelectionPolicy.animation(AnimationProfile.REDUCED).durationMillis
        )
        assertTrue(MultiplayerSetupSelectionPolicy.animation(AnimationProfile.OFF).isImmediate)
    }

    @Test
    fun selectionTransitionRetargetsFromTheCurrentVisualFraction() {
        val transition = MultiplayerSetupSelectionPolicy.transition(
            currentVisualFraction = .25f,
            targetFraction = 1f,
            profile = AnimationProfile.FULL
        )

        assertEquals(.25f, transition.startFraction, .001f)
        assertEquals(.625f, transition.fractionAt(.5f), .001f)
        assertEquals(1f, transition.fractionAt(1f), .001f)
    }
}
