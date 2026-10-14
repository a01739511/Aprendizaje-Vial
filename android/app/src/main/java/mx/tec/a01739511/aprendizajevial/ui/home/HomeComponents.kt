package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private val BrandFont = FontFamily.SansSerif

/** Progress emitted by the session audio coordinator for every music icon. */
val LocalMusicMuteProgress = compositionLocalOf<Float?> { null }

enum class MobilityIcon {
    Star, Shield, Store, Settings, Info, Person, Group, Pin, Sign,
    Pedestrian, Crosswalk, TrafficLight, Bicycle, Bus, Speed, Visibility, SharedRoad,
    VolumeOn, VolumeOff, Coin, Woman, Leaf, TrafficCone, Volunteer
}

enum class AdoOfficialIcon {
    Challenge, Focus, Action, Results
}

@Composable
fun AdoOfficialIconView(
    icon: AdoOfficialIcon,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    contentDescription: String? = null
) {
    val resource = when (icon) {
        AdoOfficialIcon.Challenge -> R.drawable.ado_desafio
        AdoOfficialIcon.Focus -> R.drawable.ado_enfoque
        AdoOfficialIcon.Action -> R.drawable.ado_accion
        AdoOfficialIcon.Results -> R.drawable.ado_resultados
    }
    Image(
        painter = painterResource(resource),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = tint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it) }
    )
}

@Composable
fun TopStatChip(label: String, value: String, icon: MobilityIcon, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(2.dp, AdoWhite.copy(alpha = .92f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = icon, tint = AdoWhite, size = 35.dp)
            Text(
                text = label,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                color = AdoWhite,
                fontFamily = BrandFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false
            )
            Box(Modifier.width(2.dp).height(25.dp).background(AdoWhite.copy(alpha = .62f)))
            Text(
                text = value,
                modifier = Modifier.width(38.dp),
                color = AdoWhite,
                textAlign = TextAlign.Center,
                fontFamily = BrandFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }
    }
}

@Composable
fun UtilityButton(
    label: String,
    icon: MobilityIcon,
    iconRes: Int? = null,
    modifier: Modifier = Modifier,
    iconSize: Dp = 38.dp,
    labelSize: TextUnit = 12.sp,
    onClick: (() -> Unit)? = null,
    showBorder: Boolean = true,
    showLabel: Boolean = true,
    iconContent: (@Composable (Dp) -> Unit)? = null
) {
    Surface(
        modifier = modifier.then(
            if (onClick == null) Modifier else Modifier.interactiveClickable(onClick = onClick)
        ),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = if (showBorder) BorderStroke(2.dp, AdoWhite.copy(alpha = .95f)) else null
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconContent != null) {
                iconContent(iconSize)
            } else if (iconRes == null) {
                MobilityIconView(icon = icon, tint = AdoWhite, modifier = Modifier.size(iconSize))
            } else {
                FinalSpriteIcon(iconRes, Modifier.size(iconSize), label)
            }
            if (showLabel) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    color = AdoWhite,
                    fontFamily = BrandFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = labelSize
                )
            }
        }
    }
}

@Composable
fun MusicToggleButton(
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 38.dp,
    animationProfile: AnimationProfile? = null
) {
    val context = LocalContext.current
    val resolvedAnimationProfile = animationProfile
        ?: AnimationProfileProvider.rememberCurrent(context)

    UtilityButton(
        label = "MÚSICA",
        icon = MobilityIcon.VolumeOn,
        iconRes = R.drawable.ado_icon_music_on,
        modifier = modifier,
        iconSize = iconSize,
        onClick = onMusicToggle,
        showBorder = false,
        showLabel = false,
        iconContent = { size ->
            MusicMuteIcon(
                musicEnabled = musicEnabled,
                iconSize = size,
                animationProfile = resolvedAnimationProfile
            )
        }
    )
}

@Composable
private fun MusicMuteIcon(
    musicEnabled: Boolean,
    iconSize: Dp,
    animationProfile: AnimationProfile
) {
    val progress = LocalMusicMuteProgress.current
        ?: if (musicEnabled) 0f else 1f

    Box(
        modifier = Modifier
            .size(iconSize)
            .clip(RoundedCornerShape(0.dp))
    ) {
        FinalSpriteIcon(
            resource = R.drawable.ado_icon_music_on,
            modifier = Modifier.fillMaxSize(),
            contentDescription = "MÚSICA"
        )
        Canvas(Modifier.fillMaxSize()) {
            val start = Offset(size.width * .16f, size.height * .09f)
            val end = Offset(size.width * .90f, size.height * .83f)
            val normalizedProgress = progress.coerceIn(0f, 1f)
            if (normalizedProgress > 0f) {
                val currentEnd = Offset(
                    x = start.x + (end.x - start.x) * normalizedProgress,
                    y = start.y + (end.y - start.y) * normalizedProgress
                )
                clipRect {
                    drawLine(
                        color = AdoRed,
                        start = start,
                        end = currentEnd,
                        strokeWidth = size.minDimension * .105f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
fun BrandHeader(
    modifier: Modifier = Modifier,
    logoWidth: Dp = 220.dp,
    logoHeight: Dp = 31.dp
) {
    AdoOfficialLogo(modifier, logoWidth, logoHeight)
}

@Composable
private fun AdoOfficialLogo(modifier: Modifier = Modifier, logoWidth: Dp, logoHeight: Dp) {
    Image(
        painter = painterResource(R.drawable.ado_logo_native),
        contentDescription = "Fundación ADO",
        modifier = modifier.requiredSize(logoWidth, logoHeight),
        contentScale = ContentScale.Fit
    )
}

@Composable
fun ModeCard(
    label: String,
    icon: MobilityIcon,
    iconRes: Int? = null,
    headerColor: Color,
    modifier: Modifier = Modifier,
    footerLabel: String? = null,
    team: Boolean = false,
    backgroundRes: Int? = null,
    iconSize: Dp = 52.dp,
    labelSize: TextUnit = 18.sp,
    teamLabelSize: TextUnit = 17.sp,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.then(
            if (onClick == null) Modifier else Modifier.interactiveClickable(onClick = onClick)
        ),
        shape = RoundedCornerShape(cornerRadius),
        color = AdoWhite,
        border = BorderStroke(2.dp, AdoWhite)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(if (team) .50f else .55f).background(headerColor),
                contentAlignment = Alignment.Center
            ) {
                if (backgroundRes != null) {
                    Image(
                        painter = painterResource(backgroundRes),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().alpha(.22f),
                        contentScale = ContentScale.Crop
                    )
                }
                if (team) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FinalSpriteIcon(R.drawable.icon_team, Modifier.size(width = 48.dp, height = 42.dp), "Equipos")
                        VsSpriteIcon()
                        FinalSpriteIcon(R.drawable.icon_team, Modifier.size(width = 48.dp, height = 42.dp), "Equipos")
                    }
                } else if (iconRes != null) {
                    FinalSpriteIcon(iconRes, Modifier.size(iconSize), label)
                } else {
                    IconBadge(icon, AdoWhite, iconSize)
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().weight(if (team) .50f else .45f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (footerLabel == null) label else "$label\n$footerLabel",
                    color = AdoInk,
                    fontFamily = BrandFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (team) teamLabelSize else labelSize,
                    lineHeight = if (team) (teamLabelSize.value * 1.16f).sp else (labelSize.value * 1.04f).sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun FinalSpriteIcon(resource: Int, modifier: Modifier, contentDescription: String?) {
    Image(
        painter = painterResource(resource),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit
    )
}

@Composable
internal fun AdoBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 58.dp,
    iconSize: Dp = 34.dp,
    containerAlpha: Float = .78f,
    borderAlpha: Float = .82f
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .size(buttonSize)
            .clip(shape)
            .interactiveClickable(onClick = onClick)
            .testTag("app-back"),
        shape = shape,
        color = AdoPurpleDeep.copy(alpha = containerAlpha),
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = borderAlpha))
    ) {
        Box(contentAlignment = Alignment.Center) {
            FinalSpriteIcon(R.drawable.ado_icon_back, Modifier.size(iconSize), "Regresar")
        }
    }
}

@Composable
private fun VsSpriteIcon() {
    Box(
        modifier = Modifier.size(width = 74.dp, height = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        FinalSpriteIcon(R.drawable.icon_vs, Modifier.fillMaxSize(), "Versus")
        Text(
            text = "VS",
            color = AdoWhite,
            fontFamily = BrandFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun RouteAccent(modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val route = Path().apply {
                moveTo(size.width * .05f, size.height * .60f)
                cubicTo(size.width * .16f, size.height * .92f, size.width * .23f, size.height * .12f, size.width * .38f, size.height * .58f)
                moveTo(size.width * .62f, size.height * .58f)
                cubicTo(size.width * .77f, size.height * .12f, size.width * .84f, size.height * .92f, size.width * .95f, size.height * .42f)
            }
            drawPath(
                path = route,
                color = AdoWhite,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)))
            )
        }
        AdoOfficialIconView(
            icon = AdoOfficialIcon.Challenge,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(52.dp),
            tint = AdoWhite,
            contentDescription = null
        )
        AdoOfficialIconView(
            icon = AdoOfficialIcon.Results,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(52.dp),
            tint = AdoRed,
            contentDescription = null
        )
    }
}

@Composable
private fun IconBadge(icon: MobilityIcon, tint: Color, size: Dp) {
    Box(modifier = Modifier.size(size).border(2.dp, tint.copy(alpha = .9f), RoundedCornerShape(size / 2)), contentAlignment = Alignment.Center) {
        MobilityIconView(icon = icon, tint = tint, modifier = Modifier.size(size * .58f))
    }
}

@Composable
private fun VsBadge() {
    Box(modifier = Modifier.size(width = 46.dp, height = 54.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val path = Path().apply {
                moveTo(size.width / 2f, 2f); lineTo(size.width - 3f, 10f); lineTo(size.width * .88f, size.height * .72f)
                lineTo(size.width / 2f, size.height - 2f); lineTo(size.width * .12f, size.height * .72f); lineTo(3f, 10f); close()
            }
            drawPath(path, color = AdoPurpleDeep)
            drawPath(path, color = AdoWhite, style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Text("VS", color = AdoRed, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
}

@Composable
private fun AdoMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val mark = Path().apply {
            moveTo(size.width * .08f, size.height * .12f); lineTo(size.width * .45f, size.height * .50f); lineTo(size.width * .08f, size.height * .88f)
            moveTo(size.width * .38f, size.height * .12f); lineTo(size.width * .76f, size.height * .50f); lineTo(size.width * .38f, size.height * .88f)
        }
        drawPath(mark, color = AdoWhite, style = stroke)
        drawCircle(AdoRed, radius = size.minDimension * .12f, center = androidx.compose.ui.geometry.Offset(size.width * .88f, size.height * .50f))
    }
}

@Composable
fun MobilityIconView(icon: MobilityIcon, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawMobilityIcon(icon, size.minDimension, OffsetLike(size.width / 2f, size.height / 2f), tint)
    }
}

internal data class OffsetLike(val x: Float, val y: Float)

internal fun DrawScope.drawMobilityIcon(icon: MobilityIcon, iconSize: Float, center: OffsetLike, tint: Color) {
    val scale = iconSize / 100f
    val stroke = Stroke(width = 5f * scale.coerceAtLeast(.45f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val cx = center.x
    val cy = center.y
    fun x(v: Float) = cx + (v - 50f) * scale
    fun y(v: Float) = cy + (v - 50f) * scale
    when (icon) {
        MobilityIcon.Star -> {
            val path = Path()
            repeat(10) { index ->
                val angle = Math.PI / 2 + index * Math.PI / 5
                val radius = if (index % 2 == 0) 38f else 17f
                val px = x(50f + kotlin.math.cos(angle).toFloat() * radius)
                val py = y(50f - kotlin.math.sin(angle).toFloat() * radius)
                if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close(); drawPath(path, tint, style = Stroke(width = stroke.width, join = StrokeJoin.Round))
        }
        MobilityIcon.Shield -> {
            val path = Path().apply {
                moveTo(x(50f), y(12f)); lineTo(x(82f), y(24f)); lineTo(x(76f), y(62f))
                cubicTo(x(72f), y(78f), x(59f), y(88f), x(50f), y(92f)); cubicTo(x(41f), y(88f), x(28f), y(78f), x(24f), y(62f))
                lineTo(x(18f), y(24f)); close()
            }
            drawPath(path, tint, style = stroke)
        }
        MobilityIcon.Store -> {
            drawRoundRect(tint, androidx.compose.ui.geometry.Offset(x(16f), y(40f)), androidx.compose.ui.geometry.Size(68f * scale, 45f * scale), androidx.compose.ui.geometry.CornerRadius(4f * scale), style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(16f), y(40f)), androidx.compose.ui.geometry.Offset(x(84f), y(40f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(24f), y(20f)), androidx.compose.ui.geometry.Offset(x(76f), y(20f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(24f), y(20f)), androidx.compose.ui.geometry.Offset(x(16f), y(40f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(76f), y(20f)), androidx.compose.ui.geometry.Offset(x(84f), y(40f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(42f), y(85f)), androidx.compose.ui.geometry.Offset(x(42f), y(58f)), stroke.width)
        }
        MobilityIcon.Settings -> {
            drawCircle(tint, radius = 22f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
            drawCircle(tint, radius = 7f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
            repeat(8) { index ->
                val angle = index * Math.PI / 4
                drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f + kotlin.math.cos(angle).toFloat() * 23f), y(50f + kotlin.math.sin(angle).toFloat() * 23f)), androidx.compose.ui.geometry.Offset(x(50f + kotlin.math.cos(angle).toFloat() * 36f), y(50f + kotlin.math.sin(angle).toFloat() * 36f)), stroke.width)
            }
        }
        MobilityIcon.Info -> {
            drawCircle(tint, radius = 31f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(cx, y(43f)), androidx.compose.ui.geometry.Offset(cx, y(72f)), stroke.width)
            drawCircle(tint, radius = 3.5f * scale, center = androidx.compose.ui.geometry.Offset(cx, y(28f)))
        }
        MobilityIcon.Person -> drawPerson(this, ::x, ::y, tint, stroke)
        MobilityIcon.Group -> {
            drawPerson(this, ::x, ::y, tint, stroke, .74f, -19f); drawPerson(this, ::x, ::y, tint, stroke, 1f, 0f); drawPerson(this, ::x, ::y, tint, stroke, .74f, 19f)
        }
        MobilityIcon.Pin -> {
            val path = Path().apply {
                moveTo(x(50f), y(90f)); cubicTo(x(32f), y(69f), x(20f), y(59f), x(20f), y(42f)); cubicTo(x(20f), y(23f), x(33f), y(12f), x(50f), y(12f))
                cubicTo(x(67f), y(12f), x(80f), y(23f), x(80f), y(42f)); cubicTo(x(80f), y(59f), x(68f), y(69f), x(50f), y(90f))
            }
            drawPath(path, tint, style = stroke); drawCircle(tint, radius = 10f * scale, center = androidx.compose.ui.geometry.Offset(x(50f), y(40f)), style = stroke)
        }
        MobilityIcon.Sign -> {
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f), y(18f)), androidx.compose.ui.geometry.Offset(x(50f), y(88f)), stroke.width)
            drawRoundRect(tint, androidx.compose.ui.geometry.Offset(x(26f), y(24f)), androidx.compose.ui.geometry.Size(48f * scale, 22f * scale), androidx.compose.ui.geometry.CornerRadius(4f * scale), style = stroke)
        }
        MobilityIcon.Pedestrian -> {
            drawPerson(this, ::x, ::y, tint, stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(22f), y(84f)), androidx.compose.ui.geometry.Offset(x(78f), y(84f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(30f), y(90f)), androidx.compose.ui.geometry.Offset(x(44f), y(90f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(56f), y(90f)), androidx.compose.ui.geometry.Offset(x(70f), y(90f)), stroke.width)
        }
        MobilityIcon.Crosswalk -> repeat(4) { index ->
            val yy = 28f + index * 16f
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(20f), y(yy)), androidx.compose.ui.geometry.Offset(x(80f), y(yy)), stroke.width)
        }
        MobilityIcon.TrafficLight -> {
            drawRoundRect(tint, androidx.compose.ui.geometry.Offset(x(32f), y(12f)), androidx.compose.ui.geometry.Size(36f * scale, 68f * scale), androidx.compose.ui.geometry.CornerRadius(8f * scale), style = stroke)
            drawCircle(tint, radius = 6f * scale, center = androidx.compose.ui.geometry.Offset(x(50f), y(28f)), style = stroke)
            drawCircle(tint, radius = 6f * scale, center = androidx.compose.ui.geometry.Offset(x(50f), y(50f)), style = stroke)
            drawCircle(tint, radius = 6f * scale, center = androidx.compose.ui.geometry.Offset(x(50f), y(72f)), style = stroke)
        }
        MobilityIcon.Bicycle -> {
            drawCircle(tint, radius = 16f * scale, center = androidx.compose.ui.geometry.Offset(x(28f), y(70f)), style = stroke)
            drawCircle(tint, radius = 16f * scale, center = androidx.compose.ui.geometry.Offset(x(72f), y(70f)), style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(28f), y(70f)), androidx.compose.ui.geometry.Offset(x(45f), y(45f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(45f), y(45f)), androidx.compose.ui.geometry.Offset(x(58f), y(70f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(58f), y(70f)), androidx.compose.ui.geometry.Offset(x(28f), y(70f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(45f), y(45f)), androidx.compose.ui.geometry.Offset(x(40f), y(33f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(38f), y(33f)), androidx.compose.ui.geometry.Offset(x(48f), y(33f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(58f), y(70f)), androidx.compose.ui.geometry.Offset(x(68f), y(42f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(62f), y(42f)), androidx.compose.ui.geometry.Offset(x(74f), y(42f)), stroke.width)
        }
        MobilityIcon.Bus -> {
            drawRoundRect(tint, androidx.compose.ui.geometry.Offset(x(16f), y(24f)), androidx.compose.ui.geometry.Size(68f * scale, 50f * scale), androidx.compose.ui.geometry.CornerRadius(9f * scale), style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(22f), y(48f)), androidx.compose.ui.geometry.Offset(x(78f), y(48f)), stroke.width)
            drawCircle(tint, radius = 6f * scale, center = androidx.compose.ui.geometry.Offset(x(30f), y(78f)), style = stroke)
            drawCircle(tint, radius = 6f * scale, center = androidx.compose.ui.geometry.Offset(x(70f), y(78f)), style = stroke)
        }
        MobilityIcon.Speed -> {
            drawCircle(tint, radius = 31f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f), y(50f)), androidx.compose.ui.geometry.Offset(x(67f), y(31f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(32f), y(70f)), androidx.compose.ui.geometry.Offset(x(68f), y(70f)), stroke.width)
        }
        MobilityIcon.Visibility -> {
            val vest = Path().apply { moveTo(x(34f), y(16f)); lineTo(x(50f), y(28f)); lineTo(x(66f), y(16f)); lineTo(x(82f), y(82f)); lineTo(x(18f), y(82f)); close() }
            drawPath(vest, tint, style = stroke); drawLine(tint, androidx.compose.ui.geometry.Offset(x(31f), y(53f)), androidx.compose.ui.geometry.Offset(x(69f), y(53f)), stroke.width)
        }
        MobilityIcon.SharedRoad -> {
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(18f), y(80f)), androidx.compose.ui.geometry.Offset(x(82f), y(20f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(26f), y(23f)), androidx.compose.ui.geometry.Offset(x(74f), y(78f)), stroke.width)
            drawCircle(tint, radius = 9f * scale, center = androidx.compose.ui.geometry.Offset(x(31f), y(74f)), style = stroke)
            drawCircle(tint, radius = 9f * scale, center = androidx.compose.ui.geometry.Offset(x(69f), y(26f)), style = stroke)
        }
        MobilityIcon.VolumeOn, MobilityIcon.VolumeOff -> {
            val speaker = Path().apply {
                moveTo(x(18f), y(42f)); lineTo(x(34f), y(42f)); lineTo(x(52f), y(26f))
                lineTo(x(52f), y(74f)); lineTo(x(34f), y(58f)); lineTo(x(18f), y(58f)); close()
            }
            drawPath(speaker, tint, style = stroke)
            if (icon == MobilityIcon.VolumeOn) {
                drawArc(
                    color = tint,
                    startAngle = -48f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(x(44f), y(30f)),
                    size = androidx.compose.ui.geometry.Size(32f * scale, 40f * scale),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = -48f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(x(38f), y(20f)),
                    size = androidx.compose.ui.geometry.Size(44f * scale, 60f * scale),
                    style = stroke
                )
            } else {
                drawLine(tint, androidx.compose.ui.geometry.Offset(x(60f), y(34f)), androidx.compose.ui.geometry.Offset(x(84f), y(66f)), stroke.width)
                drawLine(tint, androidx.compose.ui.geometry.Offset(x(84f), y(34f)), androidx.compose.ui.geometry.Offset(x(60f), y(66f)), stroke.width)
            }
        }
        MobilityIcon.Coin -> {
            drawCircle(tint, radius = 30f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy))
            drawCircle(AdoWhite.copy(alpha = .72f), radius = 24f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
            drawCircle(AdoWhite.copy(alpha = .72f), radius = 8f * scale, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
        }
        MobilityIcon.Woman -> {
            drawCircle(tint, radius = 8f * scale, center = androidx.compose.ui.geometry.Offset(x(50f), y(24f)), style = stroke)
            val shoulders = Path().apply {
                moveTo(x(30f), y(78f)); cubicTo(x(31f), y(57f), x(38f), y(46f), x(50f), y(46f))
                cubicTo(x(62f), y(46f), x(69f), y(57f), x(70f), y(78f))
            }
            drawPath(shoulders, tint, style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(36f), y(50f)), androidx.compose.ui.geometry.Offset(x(28f), y(38f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(64f), y(50f)), androidx.compose.ui.geometry.Offset(x(72f), y(38f)), stroke.width)
        }
        MobilityIcon.Leaf -> {
            val leaf = Path().apply {
                moveTo(x(50f), y(78f)); cubicTo(x(43f), y(60f), x(48f), y(38f), x(76f), y(22f))
                cubicTo(x(78f), y(49f), x(68f), y(68f), x(50f), y(78f)); close()
            }
            drawPath(leaf, tint, style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f), y(78f)), androidx.compose.ui.geometry.Offset(x(68f), y(34f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f), y(78f)), androidx.compose.ui.geometry.Offset(x(34f), y(88f)), stroke.width)
        }
        MobilityIcon.TrafficCone -> {
            val cone = Path().apply {
                moveTo(x(50f), y(16f)); lineTo(x(76f), y(78f)); lineTo(x(24f), y(78f)); close()
            }
            drawPath(cone, tint, style = stroke)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(36f), y(52f)), androidx.compose.ui.geometry.Offset(x(64f), y(52f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(30f), y(66f)), androidx.compose.ui.geometry.Offset(x(70f), y(66f)), stroke.width)
            drawLine(tint, androidx.compose.ui.geometry.Offset(x(18f), y(86f)), androidx.compose.ui.geometry.Offset(x(82f), y(86f)), stroke.width)
        }
        MobilityIcon.Volunteer -> {
            val leftHand = Path().apply {
                moveTo(x(18f), y(72f)); cubicTo(x(26f), y(58f), x(36f), y(56f), x(45f), y(66f))
                cubicTo(x(38f), y(76f), x(28f), y(82f), x(18f), y(72f))
            }
            val rightHand = Path().apply {
                moveTo(x(82f), y(72f)); cubicTo(x(74f), y(58f), x(64f), y(56f), x(55f), y(66f))
                cubicTo(x(62f), y(76f), x(72f), y(82f), x(82f), y(72f))
            }
            drawPath(leftHand, tint, style = stroke); drawPath(rightHand, tint, style = stroke)
            val heart = Path().apply {
                moveTo(x(50f), y(68f)); cubicTo(x(40f), y(56f), x(31f), y(69f), x(50f), y(84f))
                cubicTo(x(69f), y(69f), x(60f), y(56f), x(50f), y(68f))
            }
            drawPath(heart, tint, style = stroke)
        }
    }
}

private fun drawPerson(scope: DrawScope, x: (Float) -> Float, y: (Float) -> Float, tint: Color, stroke: Stroke, scale: Float = 1f, shift: Float = 0f) {
    with(scope) {
        drawCircle(tint, radius = 8f * scale, center = androidx.compose.ui.geometry.Offset(x(50f + shift), y(23f)), style = stroke)
        drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f + shift), y(32f)), androidx.compose.ui.geometry.Offset(x(50f + shift), y(60f)), stroke.width)
        drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f + shift), y(40f)), androidx.compose.ui.geometry.Offset(x(36f + shift), y(51f)), stroke.width)
        drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f + shift), y(40f)), androidx.compose.ui.geometry.Offset(x(64f + shift), y(51f)), stroke.width)
        drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f + shift), y(60f)), androidx.compose.ui.geometry.Offset(x(38f + shift), y(82f)), stroke.width)
        drawLine(tint, androidx.compose.ui.geometry.Offset(x(50f + shift), y(60f)), androidx.compose.ui.geometry.Offset(x(62f + shift), y(82f)), stroke.width)
    }
}
