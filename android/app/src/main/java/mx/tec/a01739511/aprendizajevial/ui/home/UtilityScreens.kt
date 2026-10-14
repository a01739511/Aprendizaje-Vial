package mx.tec.a01739511.aprendizajevial.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionDirection
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionLifecycle
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionSpec
import mx.tec.a01739511.aprendizajevial.core.info.FundacionAdoInfoContract
import mx.tec.a01739511.aprendizajevial.core.info.FundacionAdoPopupGeometry
import mx.tec.a01739511.aprendizajevial.core.store.StoreCatalog
import mx.tec.a01739511.aprendizajevial.core.store.StoreCategory
import mx.tec.a01739511.aprendizajevial.core.store.StoreIcon
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics
import mx.tec.a01739511.aprendizajevial.ui.theme.chromeEdgeInset

private val UtilityFont = FontFamily.SansSerif

private data class FundacionInfoMetrics(
    val popupGeometry: FundacionAdoPopupGeometry,
    val headerHeight: androidx.compose.ui.unit.Dp,
    val contentHorizontalPadding: androidx.compose.ui.unit.Dp,
    val contentVerticalPadding: androidx.compose.ui.unit.Dp,
    val contentBottomPadding: androidx.compose.ui.unit.Dp,
    val introFontSize: Float,
    val introLineHeight: Float,
    val introToSectionSpacing: androidx.compose.ui.unit.Dp,
    val sectionRuleSpacing: androidx.compose.ui.unit.Dp,
    val sectionFontSize: Float,
    val sectionToCardsSpacing: androidx.compose.ui.unit.Dp,
    val cardRowSpacing: androidx.compose.ui.unit.Dp,
    val cardColumnSpacing: androidx.compose.ui.unit.Dp,
    val cardHeight: androidx.compose.ui.unit.Dp,
    val cardIconSize: androidx.compose.ui.unit.Dp,
    val cardIconStartPadding: androidx.compose.ui.unit.Dp,
    val cardTextStartPadding: androidx.compose.ui.unit.Dp,
    val cardTextEndPadding: androidx.compose.ui.unit.Dp,
    val cardTitleFontSize: Float,
    val cardTitleLineHeight: Float,
    val cardTitleToDescriptionSpacing: androidx.compose.ui.unit.Dp,
    val cardDescriptionFontSize: Float,
    val cardDescriptionLineHeight: Float,
    val cardsToButtonSpacing: androidx.compose.ui.unit.Dp,
    val buttonWidthFraction: Float,
    val buttonHeight: androidx.compose.ui.unit.Dp,
    val buttonFontSize: Float
)

private fun fundacionInfoMetrics(
    maxWidth: androidx.compose.ui.unit.Dp,
    maxHeight: androidx.compose.ui.unit.Dp
): FundacionInfoMetrics {
    // The local width/height cutoff is shared with the popup geometry contract.
    val compact = FundacionAdoPopupGeometry.isCompactViewport(
        maxWidthDp = maxWidth.value,
        maxHeightDp = maxHeight.value
    )
    val popupGeometry = FundacionAdoPopupGeometry.forViewport(
        maxWidthDp = maxWidth.value,
        maxHeightDp = maxHeight.value
    )

    return if (compact) {
        FundacionInfoMetrics(
            popupGeometry = popupGeometry,
            headerHeight = 68.dp,
            contentHorizontalPadding = 18.dp,
            contentVerticalPadding = 10.dp,
            contentBottomPadding = 10.dp,
            introFontSize = 13f,
            introLineHeight = 17f,
            introToSectionSpacing = 9.dp,
            sectionRuleSpacing = 14.dp,
            sectionFontSize = 17f,
            sectionToCardsSpacing = 8.dp,
            cardRowSpacing = 10.dp,
            cardColumnSpacing = 12.dp,
            cardHeight = 84.dp,
            cardIconSize = 64.dp,
            cardIconStartPadding = 10.dp,
            cardTextStartPadding = 8.dp,
            cardTextEndPadding = 12.dp,
            cardTitleFontSize = 12f,
            cardTitleLineHeight = 14f,
            cardTitleToDescriptionSpacing = 5.dp,
            cardDescriptionFontSize = 10.5f,
            cardDescriptionLineHeight = 13f,
            cardsToButtonSpacing = 10.dp,
            buttonWidthFraction = .42f,
            buttonHeight = 40.dp,
            buttonFontSize = 12f
        )
    } else {
        FundacionInfoMetrics(
            popupGeometry = popupGeometry,
            headerHeight = 114.dp,
            contentHorizontalPadding = 54.dp,
            contentVerticalPadding = 32.dp,
            contentBottomPadding = 16.dp,
            introFontSize = 18f,
            introLineHeight = 25f,
            introToSectionSpacing = 24.dp,
            sectionRuleSpacing = 22.dp,
            sectionFontSize = 23f,
            sectionToCardsSpacing = 20.dp,
            cardRowSpacing = 16.dp,
            cardColumnSpacing = 20.dp,
            cardHeight = 156.dp,
            cardIconSize = 116.dp,
            cardIconStartPadding = 22.dp,
            cardTextStartPadding = 20.dp,
            cardTextEndPadding = 22.dp,
            cardTitleFontSize = 17f,
            cardTitleLineHeight = 21f,
            cardTitleToDescriptionSpacing = 10.dp,
            cardDescriptionFontSize = 15f,
            cardDescriptionLineHeight = 20f,
            cardsToButtonSpacing = 28.dp,
            buttonWidthFraction = .36f,
            buttonHeight = 58.dp,
            buttonFontSize = 16f
        )
    }
}

@Composable
fun FundacionAdoInfoPopup(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    animationProfile: AnimationProfile? = null
) {
    val context = LocalContext.current
    val resolvedAnimationProfile = animationProfile
        ?: AnimationProfileProvider.rememberCurrent(context)
    val openingPlan = remember(resolvedAnimationProfile) {
        PopupTransitionSpec.plan(
            profile = resolvedAnimationProfile,
            direction = PopupTransitionDirection.OPEN
        )
    }
    val closingPlan = remember(resolvedAnimationProfile) {
        PopupTransitionSpec.plan(
            profile = resolvedAnimationProfile,
            direction = PopupTransitionDirection.CLOSE
        )
    }
    val transitionProgress = remember(resolvedAnimationProfile) {
        Animatable(if (openingPlan.isImmediate) 1f else 0f)
    }
    val transitionLifecycle = remember(resolvedAnimationProfile) {
        PopupTransitionLifecycle(isImmediate = openingPlan.isImmediate)
    }
    var dismissRequested by remember { mutableStateOf(false) }

    LaunchedEffect(resolvedAnimationProfile, dismissRequested) {
        if (dismissRequested) {
            if (closingPlan.isImmediate) {
                transitionProgress.snapTo(0f)
            } else {
                transitionProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = closingPlan.animationSpec()
                )
            }
            transitionLifecycle.completeExit(onDismiss)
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
    var externalLinkError by rememberSaveable { mutableStateOf<String?>(null) }
    val routes = listOf(
        FundacionRoute(
            title = "DESARROLLO DE MUJERES",
            description = "Impulsamos grupos de mujeres organizadas para consolidar emprendimientos productivos.",
            iconRes = R.drawable.fundacion_route_women
        ),
        FundacionRoute(
            title = "CUIDADO DEL MEDIO AMBIENTE",
            description = "Fomentamos estrategias de manejo sostenible de los recursos naturales.",
            iconRes = R.drawable.fundacion_route_environment
        ),
        FundacionRoute(
            title = "EDUCACIÓN VIAL Y PROTECCIÓN CIVIL",
            description = "Fortalecemos iniciativas de protección civil y promovemos opciones de movilidad.",
            iconRes = R.drawable.fundacion_route_road_safety
        ),
        FundacionRoute(
            title = "VOLUNTARIADO CORPORATIVO",
            description = "Fortalecemos capacidades a través de los conocimientos de nuestros voluntarios.",
            iconRes = R.drawable.fundacion_route_volunteering
        )
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val metrics = fundacionInfoMetrics(maxWidth, maxHeight)

        AdoPopupShell(
            modifier = Modifier.fillMaxSize(),
            onDismiss = requestDismiss,
            modalModifier = Modifier
                .fillMaxWidth(metrics.popupGeometry.widthFraction)
                .heightIn(max = maxHeight * metrics.popupGeometry.heightFraction)
                .popupScaleFade(
                    progress = { transitionProgress.value },
                    initialScale = openingPlan.start.scale
                ),
            contentWrapsHeight = true
        ) {
            FundacionAdoInfoHeader(metrics = metrics, onDismiss = requestDismiss)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = metrics.contentHorizontalPadding,
                        top = metrics.contentVerticalPadding,
                        end = metrics.contentHorizontalPadding,
                        bottom = metrics.contentBottomPadding
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Trabajamos por comunidades sostenibles en el Sur, Golfo y Sureste de México.",
                    modifier = Modifier.fillMaxWidth(),
                    color = AdoInk,
                    fontFamily = UtilityFont,
                    fontSize = metrics.introFontSize.sp,
                    lineHeight = metrics.introLineHeight.sp,
                    textAlign = TextAlign.Center,
                    maxLines = if (metrics.introFontSize < 16f) 2 else Int.MAX_VALUE
                )
                Spacer(Modifier.height(metrics.introToSectionSpacing))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(metrics.sectionRuleSpacing)
                ) {
                    Box(Modifier.weight(1f).height(2.dp).background(AdoPurple))
                    Text(
                        text = "NUESTRAS RUTAS",
                        color = AdoPurple,
                        fontFamily = UtilityFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = metrics.sectionFontSize.sp,
                        letterSpacing = .4.sp,
                        maxLines = 1
                    )
                    Box(Modifier.weight(1f).height(2.dp).background(AdoPurple))
                }
                Spacer(Modifier.height(metrics.sectionToCardsSpacing))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(metrics.cardRowSpacing)
                ) {
                    routes.chunked(2).forEach { rowRoutes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(metrics.cardColumnSpacing)
                        ) {
                            rowRoutes.forEach { route ->
                                FundacionRouteCard(route, metrics, Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(metrics.cardsToButtonSpacing))
                RoundedPressable(
                    modifier = Modifier
                        .fillMaxWidth(metrics.buttonWidthFraction)
                        .height(metrics.buttonHeight),
                    onClick = {
                        val result = FundacionAdoInfoContract.openCanonicalLink { url ->
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                true
                            } catch (_: ActivityNotFoundException) {
                                false
                            } catch (_: SecurityException) {
                                false
                            }
                        }
                        externalLinkError = result.visibleMessage
                    },
                    shape = RoundedCornerShape(50.dp),
                    color = AdoRed,
                    action = RoundedPressableAction.EXTERNAL_LINK
                ) {
                    Text(
                        text = "CONOCE MÁS",
                        color = AdoWhite,
                        fontFamily = UtilityFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = metrics.buttonFontSize.sp,
                        letterSpacing = .25.sp
                    )
                }
                externalLinkError?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message,
                        modifier = Modifier.testTag("fundacion-info-link-error"),
                        color = AdoRed,
                        fontFamily = UtilityFont,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private data class FundacionRoute(
    val title: String,
    val description: String,
    val iconRes: Int
)

@Composable
private fun FundacionAdoInfoHeader(
    metrics: FundacionInfoMetrics,
    onDismiss: () -> Unit
) {
    val closeButtonSize = if (metrics.headerHeight < 100.dp) 36.dp else 44.dp
    val closeButtonEndPadding = FundacionAdoPopupGeometry.centeredButtonMarginDp(
        containerDp = metrics.headerHeight.value,
        buttonDp = closeButtonSize.value
    ).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.headerHeight)
            .background(AdoPurple)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = closeButtonEndPadding,
                    end = closeButtonEndPadding
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.fundacion_ado_horizontal_header),
                contentDescription = "Fundación ADO",
                modifier = Modifier.size(
                    width = if (metrics.headerHeight < 100.dp) 204.dp else 277.dp,
                    height = if (metrics.headerHeight < 100.dp) 28.dp else 38.dp
                ),
                contentScale = ContentScale.Fit
            )
            Spacer(Modifier.width(if (metrics.headerHeight < 100.dp) 12.dp else 24.dp))
            Text(
                text = "La parte más humana de MOBILITY ADO®",
                modifier = Modifier.weight(1f),
                color = AdoWhite,
                fontFamily = UtilityFont,
                fontSize = if (metrics.headerHeight < 100.dp) 12.sp else 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(if (metrics.headerHeight < 100.dp) 12.dp else 24.dp))
            RoundedPressable(
                modifier = Modifier
                    .size(closeButtonSize)
                    .testTag("fundacion-info-close"),
                action = RoundedPressableAction.CLOSE,
                onClick = onDismiss,
                shape = CircleShape,
                color = AdoPurpleDeep,
                contentDescription = "Cerrar"
            ) {
                Text("×", color = AdoWhite, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(5.dp)
                .background(AdoRed)
        )
    }
}

@Composable
fun AdoPopupShell(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    modalModifier: Modifier,
    contentWrapsHeight: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = .58f))
            .interactiveClickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = modalModifier.pointerInput(Unit) {
                detectTapGestures(onTap = {})
            },
            shape = RoundedCornerShape(8.dp),
            color = AdoWhite,
            border = BorderStroke(1.dp, AdoPurpleLight.copy(alpha = .70f))
        ) {
            val contentModifier = if (contentWrapsHeight) {
                Modifier.fillMaxWidth().wrapContentHeight()
            } else {
                Modifier.fillMaxSize()
            }
            Column(contentModifier, content = content)
        }
    }
}

@Composable
private fun AdoModalHeader(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    showRouteMotif: Boolean = true
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(94.dp).background(AdoPurple),
        contentAlignment = Alignment.Center
    ) {
        if (showRouteMotif) Canvas(Modifier.fillMaxSize()) {
            val routeStroke = Stroke(
                width = 3.5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
            drawLine(
                color = AdoWhite.copy(alpha = .92f),
                start = androidx.compose.ui.geometry.Offset(size.width * .04f, size.height * .55f),
                end = androidx.compose.ui.geometry.Offset(size.width * .11f, size.height * .55f),
                strokeWidth = routeStroke.width,
                cap = StrokeCap.Round,
                pathEffect = routeStroke.pathEffect
            )
            val chevron = Path().apply {
                moveTo(size.width * .13f, size.height * .26f)
                lineTo(size.width * .18f, size.height * .50f)
                lineTo(size.width * .13f, size.height * .74f)
                moveTo(size.width * .20f, size.height * .26f)
                lineTo(size.width * .25f, size.height * .50f)
                lineTo(size.width * .20f, size.height * .74f)
            }
            drawPath(chevron, AdoWhite, style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(
                color = AdoRed,
                start = androidx.compose.ui.geometry.Offset(size.width * .27f, size.height * .26f),
                end = androidx.compose.ui.geometry.Offset(size.width * .32f, size.height * .50f),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = AdoRed,
                start = androidx.compose.ui.geometry.Offset(size.width * .32f, size.height * .50f),
                end = androidx.compose.ui.geometry.Offset(size.width * .27f, size.height * .74f),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                color = AdoWhite,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            )
            Text(
                text = subtitle,
                color = AdoWhite,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        RoundedPressable(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(38.dp)
                .testTag("modal-close"),
            action = RoundedPressableAction.CLOSE,
            onClick = onDismiss,
            shape = CircleShape,
            color = AdoPurpleDeep,
            contentDescription = "Cerrar"
        ) {
            Text("×", color = AdoWhite, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FundacionRouteCard(
    route: FundacionRoute,
    metrics: FundacionInfoMetrics,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(metrics.cardHeight)
            .background(Color(0xFFF6F4F6)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(route.iconRes),
            contentDescription = route.title,
            modifier = Modifier
                .padding(start = metrics.cardIconStartPadding)
                .size(metrics.cardIconSize),
            contentScale = ContentScale.Fit
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = metrics.cardTextStartPadding,
                    end = metrics.cardTextEndPadding
                ),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = route.title,
                color = AdoPurple,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = metrics.cardTitleFontSize.sp,
                lineHeight = metrics.cardTitleLineHeight.sp
            )
            Spacer(Modifier.height(metrics.cardTitleToDescriptionSpacing))
            Text(
                text = route.description,
                color = AdoInk,
                fontFamily = UtilityFont,
                fontSize = metrics.cardDescriptionFontSize.sp,
                lineHeight = metrics.cardDescriptionLineHeight.sp
            )
        }
    }
}

@Composable
fun LoginPopup(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }

    AdoPopupShell(
        modifier = modifier,
        onDismiss = onDismiss,
        modalModifier = Modifier.fillMaxWidth(.48f).fillMaxHeight(.72f)
    ) {
                AdoModalHeader(
                    title = "GUARDA TU PROGRESO",
                    subtitle = "GUARDA Y RECUPERA TU PROGRESO",
                    onDismiss = onDismiss,
                    showRouteMotif = false
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Usuario") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(48.dp).interactiveClickable {
                            message = "El guardado de progreso estará disponible próximamente."
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = AdoRed
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("GUARDAR", color = AdoWhite, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "RECUPERAR PROGRESO",
                        modifier = Modifier.interactiveClickable { message = "La recuperación de progreso estará disponible próximamente." },
                        color = AdoPurple,
                        fontFamily = UtilityFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    if (message.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(message, color = AdoPurpleDeep, fontFamily = UtilityFont, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
    }
}

private data class StoreItem(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val icon: MobilityIcon,
    val cost: Int,
    val accent: Color
)

@Composable
fun StoreScreen(
    onBack: () -> Unit,
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    catalog: StoreCatalog = StoreCatalog.default(),
    modifier: Modifier = Modifier,
    animationProfile: AnimationProfile? = null
) {
    val items = remember(catalog) {
        catalog.items.map { definition ->
            StoreItem(
                id = definition.id,
                name = definition.name,
                description = definition.description,
                category = definition.category.displayLabel(),
                icon = definition.icon.toMobilityIcon(),
                cost = definition.cost,
                accent = AdoPurple
            )
        }
    }
    var selectedTab by rememberSaveable { mutableStateOf("TODOS") }
    var coins by rememberSaveable { mutableStateOf(1250) }
    var ownedItems by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val visibleItems = if (selectedTab == "TODOS") items else items.filter { it.category == selectedTab }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        val horizontalPadding = if (responsive.isCompact) 16.dp
        else (maxWidth * .07f).coerceIn(24.dp, 96.dp)
        Column(
            modifier = Modifier.fillMaxSize().padding(
                horizontal = horizontalPadding,
                vertical = if (responsive.isCompact) 8.dp else 18.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().height(if (responsive.isCompact) 44.dp else 64.dp)) {
                AdoBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart),
                    buttonSize = if (responsive.isCompact) 44.dp else 58.dp,
                    iconSize = if (responsive.isCompact) 26.dp else 34.dp
                )
                Text(
                    text = "TIENDA",
                    modifier = Modifier.align(Alignment.Center),
                    color = AdoWhite,
                    fontFamily = UtilityFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (responsive.isCompact) 22.sp else 32.sp
                )
                CoinBalance(coins, Modifier.align(Alignment.CenterEnd), responsive.isCompact)
            }
            Spacer(Modifier.height(if (responsive.isCompact) 6.dp else 12.dp))
            Row(
                Modifier.fillMaxWidth().height(if (responsive.isCompact) 44.dp else 56.dp),
                horizontalArrangement = Arrangement.spacedBy(if (responsive.isCompact) 6.dp else 12.dp)
            ) {
                listOf("TODOS", "PERSONAJES", "VEHÍCULOS", "ACCESORIOS").forEach { tab ->
                    StoreTab(tab, selectedTab == tab, Modifier.weight(1f), responsive.isCompact) { selectedTab = tab }
                }
            }
            Spacer(Modifier.height(if (responsive.isCompact) 8.dp else 14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (responsive.isCompact) 8.dp else 18.dp),
                        verticalArrangement = Arrangement.spacedBy(if (responsive.isCompact) 8.dp else 16.dp)
            ) {
                items(visibleItems) { item ->
                    StoreItemCard(
                        item = item,
                        owned = item.id in ownedItems,
                        compact = responsive.isCompact,
                        onBuy = {
                            if (item.id !in ownedItems && coins >= item.cost) {
                                coins -= item.cost
                                ownedItems = ownedItems + item.id
                            }
                        }
                    )
                }
            }
        }

        val musicInset = if (responsive.isCompact) {
            responsive.chromeEdgeInset()
        } else {
            maxOf(responsive.horizontalGutter / 2, responsive.bottomGutter)
        }
        MusicToggleButton(
            musicEnabled = musicEnabled,
            onMusicToggle = onMusicToggle,
            animationProfile = animationProfile,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = musicInset, bottom = musicInset)
                .size(responsive.utilityButtonSize),
            iconSize = if (responsive.isCompact) 30.dp else 42.dp
        )
    }
}

private fun StoreCategory.displayLabel(): String = when (this) {
    StoreCategory.CHARACTERS -> "PERSONAJES"
    StoreCategory.VEHICLES -> "VEHÍCULOS"
    StoreCategory.ACCESSORIES -> "ACCESORIOS"
}

private fun StoreIcon.toMobilityIcon(): MobilityIcon = when (this) {
    StoreIcon.PERSON -> MobilityIcon.Person
    StoreIcon.BUS -> MobilityIcon.Bus
    StoreIcon.SHIELD -> MobilityIcon.Shield
    StoreIcon.VISIBILITY -> MobilityIcon.Visibility
}

@Composable
private fun CoinBalance(coins: Int, modifier: Modifier = Modifier, compact: Boolean = false) {
    Surface(
        modifier = modifier.size(
            width = if (compact) 132.dp else 190.dp,
            height = if (compact) 38.dp else 48.dp
        ),
        shape = RoundedCornerShape(24.dp),
        color = AdoWhite,
        border = BorderStroke(1.dp, AdoPurpleLight.copy(alpha = .7f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            FinalSpriteIcon(R.drawable.ado_icon_coin, Modifier.size(if (compact) 24.dp else 30.dp), "Monedas")
            Spacer(Modifier.width(if (compact) 5.dp else 8.dp))
            Text(coins.toString(), color = AdoInk, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 15.sp else 18.sp)
        }
    }
}

@Composable
private fun StoreTab(label: String, selected: Boolean, modifier: Modifier, compact: Boolean = false, onClick: () -> Unit) {
    Column(modifier = modifier.interactiveClickable(onClick = onClick)) {
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).background(
                if (selected) AdoWhite else Color.Transparent,
                RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) AdoRed else AdoWhite,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 10.sp else 13.sp,
                textAlign = TextAlign.Center
            )
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (selected) AdoRed else AdoWhite.copy(alpha = .30f)))
    }
}

@Composable
private fun StoreItemCard(item: StoreItem, owned: Boolean, compact: Boolean = false, onBuy: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(if (compact) 154.dp else 218.dp),
        shape = RoundedCornerShape(10.dp),
        color = AdoWhite,
        border = BorderStroke(1.dp, AdoPurpleLight.copy(alpha = .65f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(if (compact) 8.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(
                    width = if (compact) 74.dp else 138.dp,
                    height = if (compact) 136.dp else 174.dp
                ).background(item.accent.copy(alpha = .13f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                MobilityIconView(item.icon, item.accent, Modifier.size(if (compact) 54.dp else 88.dp))
            }
            Spacer(Modifier.width(if (compact) 8.dp else 18.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(item.name, color = AdoInk, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 14.sp else 18.sp, maxLines = 1)
                Spacer(Modifier.height(if (compact) 2.dp else 5.dp))
                Text(item.description, color = AdoInk.copy(alpha = .72f), fontFamily = UtilityFont, fontSize = if (compact) 10.sp else 13.sp, lineHeight = if (compact) 12.sp else 17.sp, maxLines = 2)
                Spacer(Modifier.height(if (compact) 5.dp else 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FinalSpriteIcon(R.drawable.ado_icon_coin, Modifier.size(if (compact) 18.dp else 24.dp), "Moneda")
                    Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
                    Text(item.cost.toString(), color = AdoInk, fontFamily = UtilityFont, fontWeight = FontWeight.Bold, fontSize = if (compact) 13.sp else 16.sp)
                }
                Spacer(Modifier.height(if (compact) 5.dp else 10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth().height(if (compact) 28.dp else 38.dp).interactiveClickable(onClick = onBuy),
                    shape = RoundedCornerShape(19.dp),
                    color = if (owned) AdoPurpleLight.copy(alpha = .40f) else AdoRed,
                    border = BorderStroke(1.dp, AdoWhite)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (owned) "ADQUIRIDO" else "ADQUIRIR", color = if (owned) AdoInk else AdoWhite, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 9.sp else 12.sp)
                    }
                }
            }
        }
    }
}
