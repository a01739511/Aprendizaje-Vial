package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens
import mx.tec.a01739511.aprendizajevial.core.animation.ResolvedAnimation

private val CompactCardGap = 12.dp
private val CompactContentTop = 58.dp
private val CompactContentBottom = 60.dp
private val CompactBottomGutter = 8.dp
private val CompactButtonHeight = 52.dp
private val CompactMaximumCardHeight = 256.dp
private val TabletCardGap = 36.dp
private val TabletSafeTop = 18.dp + 56.dp + 18.dp
private val TabletBottomGutter = 22.dp
private val TabletButtonHeight = 82.dp
private val TabletCardButtonGap = 24.dp
private val TabletMinimumCardHeight = 390.dp
private val TabletReferenceMaximumCardHeight = 540.dp
private val TabletMaximumCardHeight = 500.dp

/**
 * Public, deterministic policy for the setup selectors.
 *
 * Fractions describe visual slots, not raw domain values. This keeps the
 * rounds thumb aligned with the actual track positions when the option values
 * are not evenly spaced.
 */
object MultiplayerSetupSelectionPolicy {
    fun slotFraction(index: Int, slotCount: Int): Float {
        require(slotCount > 0) { "A selector must expose at least one slot." }
        require(index in 0 until slotCount) { "Selection index is outside the slots." }
        return if (slotCount == 1) 0f else index.toFloat() / (slotCount - 1).toFloat()
    }

    fun roundTrackFraction(value: Int, options: List<Int>): Float {
        require(options.isNotEmpty()) { "Rounds selector options cannot be empty." }
        val selectedIndex = options.indexOf(value).takeIf { it >= 0 }
            ?: options.indices.minBy { kotlin.math.abs(options[it] - value) }
        return slotFraction(selectedIndex, options.size)
    }

    fun roundAtTrackFraction(fraction: Float, options: List<Int>): Int {
        require(options.isNotEmpty()) { "Rounds selector options cannot be empty." }
        require(fraction.isFinite()) { "Track fraction must be finite." }
        val index = (fraction.coerceIn(0f, 1f) * (options.lastIndex))
            .roundToInt()
            .coerceIn(0, options.lastIndex)
        return options[index]
    }

    fun animation(profile: AnimationProfile): ResolvedAnimation =
        profile.resolve(AnimationTokens.Selection)

    fun transition(
        currentVisualFraction: Float,
        targetFraction: Float,
        profile: AnimationProfile
    ): MultiplayerSetupSelectionTransition {
        require(currentVisualFraction.isFinite() && targetFraction.isFinite()) {
            "Selection fractions must be finite."
        }
        return MultiplayerSetupSelectionTransition(
            startFraction = currentVisualFraction.coerceIn(0f, 1f),
            targetFraction = targetFraction.coerceIn(0f, 1f),
            animation = animation(profile)
        )
    }
}

data class MultiplayerSetupSelectionTransition(
    val startFraction: Float,
    val targetFraction: Float,
    val animation: ResolvedAnimation
) {
    fun fractionAt(progress: Float): Float {
        val clampedProgress = progress.coerceIn(0f, 1f)
        return startFraction + (targetFraction - startFraction) * clampedProgress
    }
}

/** Pure geometry contract for the three setup cards and the primary action. */
internal data class MultiplayerSetupLayout(
    val cardWidth: Dp,
    val cardHeight: Dp,
    val cardGap: Dp,
    val rowTop: Dp,
    val rowHeight: Dp,
    val safeTop: Dp,
    val safeBottom: Dp,
    val buttonBandTop: Dp,
    val buttonBandBottom: Dp,
    val buttonTop: Dp,
    val buttonHeight: Dp,
    val buttonCenterY: Dp
) {
    val cardTop: Dp get() = rowTop
    val cardBottom: Dp get() = rowTop + rowHeight
    val buttonBottom: Dp get() = buttonTop + buttonHeight
}

/**
 * Calculates setup geometry from the available root constraints.
 *
 * The compact branch deliberately mirrors the existing phone layout. The
 * non-compact branch allocates the tablet height between the cards and the
 * lower action band, with a bounded card size and a small-height fallback.
 */
internal fun multiplayerSetupLayout(
    maxWidth: Dp,
    maxHeight: Dp,
    compact: Boolean
): MultiplayerSetupLayout {
    val cardGap = if (compact) CompactCardGap else TabletCardGap
    val cardWidth = if (compact) {
        ((maxWidth * .92f) - cardGap * 2) / 3
    } else {
        minOf(maxWidth * .27f, 500.dp)
    }

    return if (compact) {
        val cardAreaTop = CompactContentTop
        val cardAreaBottom = maxHeight - CompactContentBottom
        val availableCardHeight = (cardAreaBottom - cardAreaTop).coerceAtLeast(0.dp)
        val cardHeight = (maxHeight * .95f)
            .coerceIn(240.dp, CompactMaximumCardHeight)
            .coerceAtMost(availableCardHeight)
        val rowTop = cardAreaTop + (cardAreaBottom - cardAreaTop - cardHeight) / 2
        val buttonHeight = CompactButtonHeight
        val safeBottom = maxHeight - CompactBottomGutter
        val buttonBandTop = rowTop + cardHeight
        val buttonBandBottom = maxHeight
        val buttonBandHeight = (buttonBandBottom - buttonBandTop).coerceAtLeast(0.dp)
        val buttonTop = if (buttonBandHeight >= buttonHeight) {
            buttonBandTop + (buttonBandHeight - buttonHeight) / 2
        } else {
            safeBottom - buttonHeight
        }
        val buttonCenterY = buttonTop + buttonHeight / 2

        MultiplayerSetupLayout(
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            cardGap = cardGap,
            rowTop = rowTop,
            rowHeight = cardHeight,
            safeTop = cardAreaTop,
            safeBottom = safeBottom,
            buttonBandTop = buttonBandTop,
            buttonBandBottom = buttonBandBottom,
            buttonTop = buttonTop,
            buttonHeight = buttonHeight,
            buttonCenterY = buttonCenterY
        )
    } else {
        val safeTop = TabletSafeTop
        val safeBottom = maxHeight - TabletBottomGutter
        val buttonHeight = TabletButtonHeight
        val cardButtonGap = TabletCardButtonGap
        val availableHeight = (safeBottom - safeTop).coerceAtLeast(0.dp)
        val referenceCardHeight = tabletCardHeight(
            availableHeight = availableHeight,
            buttonHeight = buttonHeight,
            cardButtonGap = cardButtonGap
        ).coerceAtMost(TabletReferenceMaximumCardHeight)
        val cardHeight = referenceCardHeight.coerceAtMost(TabletMaximumCardHeight)
        val referenceContentHeight = referenceCardHeight + buttonHeight + cardButtonGap * 2
        val referenceExtraSpace = (availableHeight - referenceContentHeight).coerceAtLeast(0.dp)
        val referenceRowTop = safeTop + referenceExtraSpace / 2
        // Shorten the cards and move their row down by the same amount. This
        // preserves the card row's lower edge and the tablet button position.
        val rowTop = referenceRowTop + (referenceCardHeight - cardHeight)
        val cardBottom = rowTop + cardHeight
        val buttonBandTop = cardBottom + cardButtonGap
        val buttonBandBottom = safeBottom
        val buttonCenterY = (buttonBandTop + buttonBandBottom) / 2
        val buttonTop = buttonCenterY - buttonHeight / 2

        MultiplayerSetupLayout(
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            cardGap = cardGap,
            rowTop = rowTop,
            rowHeight = cardHeight,
            safeTop = safeTop,
            safeBottom = safeBottom,
            buttonBandTop = buttonBandTop,
            buttonBandBottom = buttonBandBottom,
            buttonTop = buttonTop,
            buttonHeight = buttonHeight,
            buttonCenterY = buttonCenterY
        )
    }
}

private fun tabletCardHeight(
    availableHeight: Dp,
    buttonHeight: Dp,
    cardButtonGap: Dp
): Dp {
    val contentBasedCardHeight = availableHeight - buttonHeight - cardButtonGap * 2
    return if (contentBasedCardHeight >= TabletMinimumCardHeight) {
        contentBasedCardHeight.coerceAtMost(TabletReferenceMaximumCardHeight)
    } else {
        // At an unusually short non-compact height, keep all anchors finite
        // and non-overlapping even if card content must compress.
        contentBasedCardHeight.coerceAtLeast(1.dp)
    }
}
