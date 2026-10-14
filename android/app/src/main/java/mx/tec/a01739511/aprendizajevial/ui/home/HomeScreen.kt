package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.withFrameNanos
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpPatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.PatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.minigames.PlayerCorner
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.HomeCornerReentryAnimation
import mx.tec.a01739511.aprendizajevial.core.animation.HomeCornerReentryTrigger

private const val CompactHomeCornerScale = 1.3f

@Composable
fun AprendizajeVialHome(
    modifier: Modifier = Modifier,
    animateHome: Boolean = true,
    showBackground: Boolean = true,
    showCorners: Boolean = true,
    showSideUtilities: Boolean = true,
    onIndividualClick: () -> Unit = {},
    onMultiplayerClick: () -> Unit = {},
    onStoreClick: () -> Unit = {},
    onInfoClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    musicEnabled: Boolean = true,
    onMusicToggle: () -> Unit = {},
    visibleHomeCorners: Set<PlayerCorner> = PlayerCorner.values().toSet(),
    enabledHomeCorners: Set<PlayerCorner> = emptySet(),
    onHomeCornerClick: (PlayerCorner) -> Unit = {},
    animationProfile: AnimationProfile = AnimationProfile.FULL
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val responsive = appResponsiveMetrics(screenWidth, screenHeight)
        // The source lockup is 2172:724 (3:1). Keep that ratio so the complete
        // Fundación ADO + Aprendizaje Vial logo is rendered without letterboxing.
        val baseLogoWidth = minOf(screenWidth * .90f, screenHeight * 1.40f)
            .value
            .coerceIn(340f, 720f)
            .dp
        val logoWidth = if (responsive.isCompact) baseLogoWidth * .75f else baseLogoWidth
        val logoHeight = (logoWidth.value * 724f / 2172f).dp
        val modeCardHeight = screenHeight * .22f
        // Tablet cards use a 24 dp radius at a 176 dp height. Scale that
        // radius linearly for compact screens while keeping the tablet exact.
        val modeCardCornerRadius = if (responsive.isCompact) {
            (24f * (modeCardHeight.value / 176f)).coerceAtLeast(6f).dp
        } else {
            24.dp
        }
        val utilityButtonSize = minOf(screenHeight * .16f, screenWidth * .11f)
            .coerceIn(76.dp, 112.dp)
        val sideIconSize = (utilityButtonSize.value * .44f).coerceIn(32f, 46f).dp
        val compactLabelScale = if (responsive.isCompact) .95f else 1f
        val sideLabelSize = ((utilityButtonSize.value * .14f).coerceIn(12f, 16f) * compactLabelScale).sp
        val modeIconSize = if (responsive.isCompact) {
            (screenHeight.value * .045f).coerceIn(34f, 42f).dp
        } else {
            (screenHeight.value * .065f).coerceIn(52f, 64f).dp
        }
        val modeLabelSize = ((screenHeight.value * .028f).coerceIn(18f, 24f) * compactLabelScale).sp
        val homeCornerSize = minOf(screenWidth, screenHeight) *
            (if (responsive.isCompact) .28f * CompactHomeCornerScale else .22f)
        Box(Modifier.fillMaxSize()) {
            if (showBackground) {
                MobilityBackground(
                    modifier = Modifier.fillMaxSize(),
                    animatePattern = animateHome,
                    showFocusMask = true,
                    animationProfile = animationProfile
                )
            }
            if (showCorners) {
                val cornerExitProgress = rememberHomeCornerExitProgress(animateHome)
                HomeCornerQuarters(
                    size = homeCornerSize,
                    topStartExitProgress = cornerExitProgress.topStart,
                    topEndExitProgress = cornerExitProgress.topEnd,
                    bottomEndExitProgress = cornerExitProgress.bottomEnd,
                    bottomStartExitProgress = cornerExitProgress.bottomStart,
                    visibleCorners = visibleHomeCorners,
                    enabledCorners = enabledHomeCorners,
                    onCornerClick = onHomeCornerClick
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(.60f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BrandHeader(logoWidth = logoWidth, logoHeight = logoHeight)
                Spacer(Modifier.height(screenHeight * .006f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(responsive.cardGap / 2)
                ) {
                    ModeCard(
                        label = "INDIVIDUAL",
                        icon = MobilityIcon.Person,
                        iconRes = R.drawable.icon_person,
                        headerColor = AdoRed,
                        backgroundRes = R.drawable.bg_single,
                        iconSize = modeIconSize,
                        labelSize = modeLabelSize,
                        cornerRadius = modeCardCornerRadius,
                        modifier = Modifier
                            .weight(1f)
                            .height(modeCardHeight)
                            .testTag("home-individual"),
                        onClick = onIndividualClick
                    )
                    ModeCard(
                        label = "MULTIJUGADOR",
                        icon = MobilityIcon.Group,
                        iconRes = R.drawable.icon_group,
                        headerColor = AdoPurple,
                        backgroundRes = R.drawable.bg_group,
                        iconSize = modeIconSize,
                        labelSize = modeLabelSize,
                        cornerRadius = modeCardCornerRadius,
                        modifier = Modifier.weight(1f).height(modeCardHeight),
                        onClick = onMultiplayerClick
                    )
                }
            }

            if (showSideUtilities) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = screenWidth * .035f),
                    verticalArrangement = Arrangement.spacedBy(responsive.sectionGap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UtilityButton(
                        "TIENDA",
                        MobilityIcon.Store,
                        iconRes = R.drawable.icon_store,
                        modifier = Modifier.size(utilityButtonSize),
                        iconSize = sideIconSize,
                        labelSize = sideLabelSize,
                        onClick = onStoreClick
                    )
                    UtilityButton(
                        "GUARDAR",
                        MobilityIcon.Person,
                        iconRes = R.drawable.ado_icon_login,
                        modifier = Modifier.size(utilityButtonSize),
                        iconSize = sideIconSize,
                        labelSize = sideLabelSize,
                        onClick = onLoginClick
                    )
                }
            }

            val utilityRowModifier = if (responsive.isCompact) {
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = screenHeight * .025f)
            } else {
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = maxOf(responsive.horizontalGutter, screenHeight * .025f),
                        bottom = maxOf(responsive.horizontalGutter, screenHeight * .025f)
                    )
            }
            Row(
                modifier = utilityRowModifier,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UtilityButton(
                    label = "INFO",
                    icon = MobilityIcon.Info,
                    iconRes = R.drawable.ado_icon_info,
                    modifier = Modifier.size(width = utilityButtonSize, height = utilityButtonSize * .82f),
                    iconSize = sideIconSize,
                    labelSize = sideLabelSize,
                    onClick = onInfoClick,
                    showBorder = false,
                    showLabel = false
                )
                MusicToggleButton(
                    musicEnabled = musicEnabled,
                    onMusicToggle = onMusicToggle,
                    modifier = Modifier.size(width = utilityButtonSize, height = utilityButtonSize * .82f),
                    iconSize = sideIconSize,
                )
            }
        }
    }
}

@Composable
fun AprendizajeVialBackground(
    modifier: Modifier = Modifier,
    animatePattern: Boolean = true,
    showFocusMask: Boolean = false,
    showCorners: Boolean = true,
    animationProfile: AnimationProfile = AnimationProfile.FULL,
    homeReentrySignal: Long = 0L,
    patternDiagnosticRecorder: PatternDiagnosticRecorder = NoOpPatternDiagnosticRecorder,
    diagnosticScreen: String = "UNKNOWN"
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        MobilityBackground(
            modifier = Modifier.fillMaxSize(),
            animatePattern = animatePattern,
            showFocusMask = showFocusMask,
            patternDiagnosticRecorder = patternDiagnosticRecorder,
            diagnosticScreen = diagnosticScreen,
            animationProfile = animationProfile
        )
        if (showCorners) {
            val compact = appResponsiveMetrics(maxWidth, maxHeight).isCompact
            val cornerSizeMultiplier = if (compact) .22f * CompactHomeCornerScale else .22f
            val cornerExitProgress = rememberHomeCornerExitProgress(
                enabled = animatePattern && homeReentrySignal == 0L
            )
            val cornerReentryProgress = rememberHomeCornerReentryProgress(
                animationProfile = animationProfile,
                homeReentrySignal = homeReentrySignal
            )
            val cornerProgress = if (homeReentrySignal == 0L) {
                cornerExitProgress
            } else {
                HomeCornerExitProgress(
                    topStart = cornerReentryProgress,
                    topEnd = cornerReentryProgress,
                    bottomEnd = cornerReentryProgress,
                    bottomStart = cornerReentryProgress
                )
            }
            HomeCornerQuarters(
                size = minOf(maxWidth, maxHeight) * cornerSizeMultiplier,
                topStartExitProgress = cornerProgress.topStart,
                topEndExitProgress = cornerProgress.topEnd,
                bottomEndExitProgress = cornerProgress.bottomEnd,
                bottomStartExitProgress = cornerProgress.bottomStart
            )
        }
    }
}

@Composable
private fun rememberHomeCornerReentryProgress(
    animationProfile: AnimationProfile,
    homeReentrySignal: Long
): Float {
    val trigger = if (homeReentrySignal == 0L) {
        HomeCornerReentryTrigger.INTRO_TO_HOME
    } else {
        HomeCornerReentryTrigger.RETURN_FROM_DESTINATION
    }
    val plan = remember(animationProfile, homeReentrySignal) {
        HomeCornerReentryAnimation.plan(
            profile = animationProfile,
            trigger = trigger
        )
    }
    val progress = remember(animationProfile, homeReentrySignal) {
        Animatable(plan.startProgress)
    }

    LaunchedEffect(animationProfile, homeReentrySignal) {
        if (plan.isImmediate) {
            progress.snapTo(plan.targetProgress)
        } else {
            progress.animateTo(
                targetValue = plan.targetProgress,
                animationSpec = tween(
                    durationMillis = plan.durationMillis,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    return progress.value
}

private data class HomeCornerExitProgress(
    val topStart: Float,
    val topEnd: Float,
    val bottomEnd: Float,
    val bottomStart: Float
)

@Composable
private fun rememberHomeCornerExitProgress(enabled: Boolean): HomeCornerExitProgress {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val topStart = remember { Animatable(0f) }
    val topEnd = remember { Animatable(0f) }
    val bottomEnd = remember { Animatable(0f) }
    val bottomStart = remember { Animatable(0f) }

    LaunchedEffect(lifecycle, enabled) {
        if (!enabled) {
            topStart.snapTo(0f)
            topEnd.snapTo(0f)
            bottomEnd.snapTo(0f)
            bottomStart.snapTo(0f)
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            topStart.snapTo(0f)
            topEnd.snapTo(0f)
            bottomEnd.snapTo(0f)
            bottomStart.snapTo(0f)
            // Start a short hold after the first frame is presented.
            withFrameNanos { }
            delay(850L)
            // Stagger the circles while the previous one is still moving.
            val exitAnimation = tween<Float>(
                durationMillis = 640,
                easing = FastOutSlowInEasing
            )
            val circles = listOf(topStart, topEnd, bottomEnd, bottomStart)
            coroutineScope {
                circles.forEachIndexed { index, circle ->
                    launch {
                        delay(index * 420L)
                        circle.animateTo(targetValue = 1f, animationSpec = exitAnimation)
                    }
                }
            }
        }
    }

    return HomeCornerExitProgress(
        topStart = topStart.value,
        topEnd = topEnd.value,
        bottomEnd = bottomEnd.value,
        bottomStart = bottomStart.value
    )
}
