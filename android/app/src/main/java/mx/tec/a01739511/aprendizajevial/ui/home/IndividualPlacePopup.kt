package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionDirection
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionLifecycle
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionSpec
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.places.IndividualLevelState
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleMuted
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private const val INDIVIDUAL_PLACE_POPUP_SCALE = .825f

/**
 * The only individual-place popup. Its content is resolved from the supplied
 * place id so map markers cannot grow bespoke dialogs or progression rules.
 */
@Composable
fun IndividualPlacePopup(
    placeId: String,
    progression: IndividualPlaceProgression,
    onLevelSelected: (AppRoute.Gameplay) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = progression.popupState(placeId) ?: return
    val context = LocalContext.current
    val animationProfile = remember(context) { AnimationProfileProvider.current(context) }
    val openingPlan = remember(animationProfile) {
        PopupTransitionSpec.plan(
            profile = animationProfile,
            direction = PopupTransitionDirection.OPEN
        )
    }
    val closingPlan = remember(animationProfile) {
        PopupTransitionSpec.plan(
            profile = animationProfile,
            direction = PopupTransitionDirection.CLOSE
        )
    }
    val transitionProgress = remember(animationProfile) {
        Animatable(if (openingPlan.isImmediate) 1f else 0f)
    }
    val transitionLifecycle = remember(animationProfile) {
        PopupTransitionLifecycle(isImmediate = openingPlan.isImmediate)
    }
    var dismissRequested by remember { mutableStateOf(false) }
    var pendingRoute by remember { mutableStateOf<AppRoute.Gameplay?>(null) }

    LaunchedEffect(animationProfile, dismissRequested) {
        if (dismissRequested) {
            if (closingPlan.isImmediate) {
                transitionProgress.snapTo(0f)
            } else {
                transitionProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = closingPlan.animationSpec()
                )
            }
            transitionLifecycle.completeExit {
                val route = pendingRoute
                onDismiss()
                route?.let(onLevelSelected)
            }
        } else {
            if (openingPlan.isImmediate) {
                transitionProgress.snapTo(1f)
            } else {
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = openingPlan.animationSpec()
                )
            }
            transitionLifecycle.markEnterComplete()
        }
    }

    val requestDismiss = {
        if (transitionLifecycle.requestDismiss()) {
            dismissRequested = true
        }
    }
    BackHandler(onBack = requestDismiss)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compact = IndividualPlacePopupLayoutPolicy.isCompact(maxHeight)
        AdoPopupShell(
            modifier = Modifier
                .fillMaxSize()
                .testTag("individual-place-popup-overlay-$placeId"),
            onDismiss = requestDismiss,
            modalModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = INDIVIDUAL_PLACE_POPUP_SCALE
                    scaleY = INDIVIDUAL_PLACE_POPUP_SCALE
                }
                .popupScaleFade(
                    progress = { transitionProgress.value },
                    initialScale = openingPlan.start.scale
                )
                .testTag("individual-place-popup-surface-$placeId")
        ) {
            IndividualPlacePopupHeader(
                placeId = placeId,
                title = state.name,
                onDismiss = requestDismiss,
                compact = compact
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        start = if (compact) 19.5.dp else 24.dp,
                        top = if (compact) 12.5.dp else 20.dp,
                        end = if (compact) 12.dp else 16.dp,
                        bottom = if (compact) 14.dp else 20.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 11.5.dp else 16.dp)
            ) {
                IndividualPlaceLevelsColumn(
                    placeId = placeId,
                    maxLevelCompleted = state.maxLevelCompleted,
                    totalLevels = state.totalLevels,
                    levels = state.levels,
                    onLevelSelected = { level ->
                        val route = progression.selectLevel(
                            placeId = placeId,
                            level = level,
                            sessionId = "individual-${UUID.randomUUID()}",
                            seed = System.nanoTime()
                        ) ?: return@IndividualPlaceLevelsColumn
                        pendingRoute = route
                        requestDismiss()
                    },
                    modifier = Modifier
                        .weight(.456f)
                        .fillMaxSize()
                        .testTag("individual-place-popup-levels-column-$placeId")
                )
                IndividualPlacePopupArtwork(
                    placeId = placeId,
                    modifier = Modifier
                        .weight(.544f)
                        .fillMaxSize()
                        .testTag("individual-place-popup-front-$placeId")
                )
            }
        }
    }
}

@Composable
private fun IndividualPlacePopupHeader(
    placeId: String,
    title: String,
    onDismiss: () -> Unit,
    compact: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 58.dp else 82.dp)
            .background(AdoPurple),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.individual_place_nav_pattern),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = .42f }
        )
        Surface(
            shape = CircleShape,
            color = AdoPurple,
            border = BorderStroke(2.dp, AdoPurpleLight.copy(alpha = .95f))
        ) {
            Text(
                text = title,
                color = AdoWhite,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 22.sp else 38.sp,
                maxLines = 1,
                modifier = Modifier.padding(
                    horizontal = if (compact) 31.dp else 38.dp,
                    vertical = if (compact) 9.dp else 8.dp
                )
            )
        }
        RoundedPressable(
            action = RoundedPressableAction.CLOSE,
            onClick = onDismiss,
            color = AdoPurpleDeep,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = if (compact) 8.dp else 14.dp)
                .size(if (compact) 34.dp else 42.dp)
                .testTag("individual-place-popup-close-$placeId"),
            shape = RoundedCornerShape(if (compact) 17.dp else 21.dp),
            contentDescription = "Cerrar"
        ) {
            Text(
                "×",
                color = AdoWhite,
                fontSize = if (compact) 22.sp else 26.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun IndividualPlaceLevelsColumn(
    placeId: String,
    maxLevelCompleted: Int,
    totalLevels: Int,
    levels: List<IndividualLevelState>,
    onLevelSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val columnHeight = maxHeight
        val progressDotSize = (columnHeight.value * .043f).coerceIn(13f, 28f).dp
        val headingSize = (columnHeight.value * .082f).coerceIn(22f, 40f).sp
        val progressSize = (columnHeight.value * .033f).coerceIn(12f, 18f).sp
        val mainLevelSize = (columnHeight.value * .066f).coerceIn(19f, 38f).sp
        val cardLevelSize = (columnHeight.value * .054f).coerceIn(17f, 34f).sp
        val difficultySize = (columnHeight.value * .033f).coerceIn(12f, 18f).sp
        val cardDifficultySize = (columnHeight.value * .027f).coerceIn(10f, 14f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = -(columnHeight * .02f)),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(columnHeight * .16f),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    Modifier
                        .padding(top = 4.dp)
                        .offset(y = (-6.5).dp)
                ) {
                    Text(
                        text = "Niveles",
                        color = AdoPurpleDeep,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = headingSize,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(columnHeight * .006f))
                    Text(
                        text = "Progreso: $maxLevelCompleted/$totalLevels",
                        color = AdoPurpleMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = progressSize,
                        modifier = Modifier.testTag("individual-place-popup-progress-$placeId")
                    )
                }
                Spacer(Modifier.width(columnHeight * .011f))
                IndividualPlaceProgressTrack(
                    totalLevels = totalLevels,
                    maxLevelCompleted = maxLevelCompleted,
                    dotSize = progressDotSize,
                    modifier = Modifier
                        .width(columnHeight * .47f)
                        .align(Alignment.Bottom)
                        .padding(bottom = columnHeight * .012f)
                )
            }

            Spacer(Modifier.height(columnHeight * .045f))
            levels.firstOrNull()?.let { level ->
                IndividualPlaceLevelButton(
                    placeId = placeId,
                    level = level,
                    prominent = true,
                    scaleHeight = columnHeight,
                    levelFontSize = mainLevelSize,
                    difficultyFontSize = difficultySize,
                    onClick = { onLevelSelected(level.level) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(columnHeight * .1775f)
                )
            }

            val remainingLevels = levels.drop(1)
            remainingLevels.chunked(2).forEachIndexed { rowIndex, rowLevels ->
                Spacer(
                    Modifier.height(
                        columnHeight * if (rowIndex == 0) .0275f else .02625f
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(columnHeight * if (rowIndex == 0) .199f else .20375f),
                    horizontalArrangement = Arrangement.spacedBy(columnHeight * .02875f)
                ) {
                    rowLevels.forEach { level ->
                        IndividualPlaceLevelButton(
                            placeId = placeId,
                            level = level,
                            prominent = false,
                            scaleHeight = columnHeight,
                            levelFontSize = cardLevelSize,
                            difficultyFontSize = cardDifficultySize,
                            onClick = { onLevelSelected(level.level) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    if (rowLevels.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualPlaceLevelButton(
    placeId: String,
    level: IndividualLevelState,
    prominent: Boolean,
    scaleHeight: androidx.compose.ui.unit.Dp,
    levelFontSize: androidx.compose.ui.unit.TextUnit,
    difficultyFontSize: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (level.isSelectable) AdoRed else Color(0xFFE8E7EE)
    val labelColor = if (level.isSelectable) AdoWhite else AdoPurpleDeep
    val levelBorder = if (level.isSelectable) {
        AdoPurpleLight.copy(alpha = .72f)
    } else {
        Color(0xFFC648DE)
    }
    RoundedPressable(
        action = RoundedPressableAction.PLAY,
        onClick = onClick,
        enabled = level.isSelectable,
        color = backgroundColor,
        modifier = modifier
            .testTag("individual-place-level-$placeId-${level.level}")
            .graphicsLayer {
                alpha = if (level.isSelectable) 1f else .55f
            },
        shape = RoundedCornerShape(if (prominent) 15.dp else 16.dp),
        border = BorderStroke(1.dp, levelBorder),
        contentDescription = buildString {
            append("Nivel ${level.level}, ${difficultyLabel(level.level).lowercase()}")
            if (!level.isSelectable) append(", bloqueado")
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cardHeight = maxHeight
            val horizontalInset = (
                scaleHeight * if (prominent) .06f else .033f
            ).coerceIn(10.dp, 24.dp)
            if (prominent) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalInset),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(scaleHeight * .018f)
                ) {
                    Text(
                        text = "Nivel ${level.level}",
                        color = labelColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = levelFontSize,
                        maxLines = 1
                    )
                    IndividualPlaceDifficultyBadge(
                        level = level.level,
                        fontSize = difficultyFontSize,
                        scaleHeight = scaleHeight,
                        selectable = level.isSelectable
                    )
                    Spacer(Modifier.weight(1f))
                    Image(
                        painter = painterResource(
                            if (level.isSelectable) {
                                R.drawable.individual_place_play
                            } else {
                                R.drawable.individual_place_lock
                            }
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size((cardHeight * .56f).coerceIn(30.dp, 76.dp))
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalInset),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.wrapContentWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(scaleHeight * .015f)
                    ) {
                        Image(
                            painter = painterResource(
                                if (level.isSelectable) {
                                    R.drawable.individual_place_play
                                } else {
                                    R.drawable.individual_place_lock
                                }
                            ),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size((cardHeight * .42f).coerceIn(26.dp, 66.dp))
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Nivel ${level.level}",
                                color = labelColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = levelFontSize,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(scaleHeight * .012f))
                            IndividualPlaceDifficultyBadge(
                                level = level.level,
                                fontSize = difficultyFontSize,
                                scaleHeight = scaleHeight,
                                compact = true,
                                selectable = level.isSelectable
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualPlaceProgressTrack(
    totalLevels: Int,
    maxLevelCompleted: Int,
    dotSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.testTag("individual-place-progress-track"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalLevels) { index ->
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .background(
                        color = if (index < maxLevelCompleted) AdoPurpleLight else AdoWhite,
                        shape = CircleShape
                    )
                    .border(
                        BorderStroke(2.dp, AdoPurpleMuted),
                        CircleShape
                    )
            )
            if (index < totalLevels - 1) {
                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(AdoPurpleLight)
                )
            }
        }
    }
}

@Composable
private fun IndividualPlaceDifficultyBadge(
    level: Int,
    fontSize: androidx.compose.ui.unit.TextUnit,
    scaleHeight: androidx.compose.ui.unit.Dp,
    compact: Boolean = false,
    selectable: Boolean = false
) {
    val label = difficultyLabel(level)
    val background = if (selectable) {
        AdoWhite.copy(alpha = .28f)
    } else {
        when (level) {
            1 -> AdoWhite.copy(alpha = .28f)
            2, 3 -> Color(0xFFD56BDD)
            else -> AdoPurple
        }
    }
    val foreground = if (!selectable && (level == 2 || level == 3)) AdoPurpleDeep else AdoWhite
    Box(
        modifier = Modifier
            .background(background, CircleShape)
            .padding(
                horizontal = if (compact) {
                    (scaleHeight * .02f).coerceIn(6.dp, 12.dp)
                } else {
                    (scaleHeight * .028f).coerceIn(8.dp, 16.dp)
                },
                vertical = if (compact) {
                    (scaleHeight * .007f).coerceIn(2.dp, 4.dp)
                } else {
                    (scaleHeight * .009f).coerceIn(3.dp, 6.dp)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = foreground,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}

private fun difficultyLabel(level: Int): String = when (level) {
    1 -> "FÁCIL"
    2, 3 -> "MEDIO"
    else -> "DIFÍCIL"
}

@Composable
private fun IndividualPlacePopupArtwork(
    placeId: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = AdoPurpleLight.copy(alpha = .18f),
        border = BorderStroke(1.dp, Color(0xFFC648DE))
    ) {
        when (placeId) {
            IndividualPlaceManifest.G2 -> Image(
                painter = painterResource(R.drawable.escuela_frontal),
                contentDescription = "Fachada de la escuela",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            IndividualPlaceManifest.G9 -> Image(
                painter = painterResource(R.drawable.escuela_manejo_pista),
                contentDescription = "Pista urbana de práctica de manejo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            else -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.individual_place_front_pin),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(57.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "VISTA FRONTAL",
                    color = AdoPurpleDeep,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Imagen del lugar $placeId",
                    color = AdoPurpleMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}
