package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private const val CityWidth = 1440f
private const val CityHeight = 960f

private val RoadSurface = Color(0xFF57524F)
private val RoadMarking = Color(0xFFF8F4E8)
private val RoadYellow = Color(0xFFF5D52B)

/**
 * Individual route map.
 *
 * The map is intentionally drawn as native Compose geometry: the generated
 * road tiles are the visual/geometry source, while the final city is a
 * composed top-down network of their straight, corner, junction and
 * roundabout variants. Empty areas are left untouched; no buildings or
 * decorative scenery are drawn yet.
 */
@Composable
fun IndividualMapScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var mapScale by remember { mutableFloatStateOf(1f) }
    var mapOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    mapScale = (mapScale * zoom).coerceIn(.35f, 12f)
                    mapOffset += pan
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Scroll) {
                            val scroll = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (scroll != 0f) {
                                val zoom = if (scroll < 0f) 1.08f else .92f
                                mapScale = (mapScale * zoom).coerceIn(.35f, 12f)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin.Center
                    translationX = mapOffset.x
                    translationY = mapOffset.y
                    scaleX = mapScale
                    scaleY = mapScale
                }
        ) {
            val fitScale = minOf(size.width / CityWidth, size.height / CityHeight)
            withTransform({
                translate(
                    left = (size.width - CityWidth * fitScale) / 2f,
                    top = (size.height - CityHeight * fitScale) / 2f
                )
                // Scale from the translated top-left corner. Using the
                // default center pivot shifts the whole city toward the
                // upper-left on large tablets and leaves a false empty area.
                scale(fitScale, fitScale, pivot = Offset.Zero)
            }) {
                drawMiniCity()
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 42.dp, vertical = 18.dp)
                .height(56.dp)
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(58.dp)
                    .clickable(onClick = onBack),
                shape = RoundedCornerShape(16.dp),
                color = AdoPurpleDeep.copy(alpha = .78f),
                border = BorderStroke(1.dp, AdoWhite.copy(alpha = .82f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FinalSpriteIcon(R.drawable.ado_icon_back, Modifier.size(34.dp), "Regresar")
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                color = AdoWhite.copy(alpha = .96f)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "RUTA INDIVIDUAL",
                        color = AdoPurpleDeep,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 150.dp, height = 44.dp),
                shape = RoundedCornerShape(22.dp),
                color = AdoWhite,
                border = BorderStroke(1.dp, AdoPurpleLight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("NIVEL 1  ·  0%", color = AdoPurple, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun DrawScope.drawStreetSurface(path: Path, width: Float) {
    drawPath(path, RoadSurface, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawDashedSegment(start: Offset, end: Offset) {
    val path = Path().apply { moveTo(start.x, start.y); lineTo(end.x, end.y) }
    drawPath(
        path,
        RoadMarking,
        style = Stroke(width = 5f, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 24f)))
    )
}

private fun DrawScope.drawDashedHorizontal(y: Float, start: Float, end: Float) =
    drawDashedSegment(Offset(start, y), Offset(end, y))

private fun DrawScope.drawDashedVertical(x: Float, start: Float, end: Float) =
    drawDashedSegment(Offset(x, start), Offset(x, end))

private fun DrawScope.drawDashedPath(path: Path) {
    drawPath(
        path,
        RoadMarking,
        style = Stroke(
            width = 5f,
            cap = StrokeCap.Butt,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 24f))
        )
    )
}

private fun DrawScope.drawDashedHorizontalExcluding(
    y: Float,
    start: Float,
    end: Float,
    gaps: List<Pair<Float, Float>>
) {
    drawEdgeSegments(start, end, gaps) { a, b -> drawDashedHorizontal(y, a, b) }
}

private fun DrawScope.drawDashedVerticalExcluding(
    x: Float,
    start: Float,
    end: Float,
    gaps: List<Pair<Float, Float>>
) {
    drawEdgeSegments(start, end, gaps) { a, b -> drawDashedVertical(x, a, b) }
}

private fun DrawScope.drawCornerCenterline(turn: Offset, outgoingRight: Boolean, incomingStartY: Float) {
    val r = 29f
    val start = Offset(turn.x, incomingStartY)
    val end = Offset(if (outgoingRight) turn.x + 199f else turn.x - 199f, turn.y)
    val path = Path().apply {
        moveTo(start.x, start.y)
        lineTo(turn.x, turn.y - r)
        quadraticTo(turn.x, turn.y, turn.x + if (outgoingRight) r else -r, turn.y)
        lineTo(end.x, end.y)
    }
    drawPath(path, RoadMarking, style = Stroke(width = 5f, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 24f))))
}

private fun DrawScope.drawHorizontalEdges(
    y: Float,
    start: Float,
    end: Float,
    halfWidth: Float,
    gaps: List<Pair<Float, Float>>
) {
    drawEdgeSegments(start, end, gaps) { a, b ->
        drawLine(RoadYellow, Offset(a, y - halfWidth), Offset(b, y - halfWidth), strokeWidth = 5f, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(a, y + halfWidth), Offset(b, y + halfWidth), strokeWidth = 5f, cap = StrokeCap.Butt)
    }
}

private fun DrawScope.drawVerticalEdges(
    x: Float,
    start: Float,
    end: Float,
    halfWidth: Float,
    gaps: List<Pair<Float, Float>>
) {
    drawEdgeSegments(start, end, gaps) { a, b ->
        drawLine(RoadYellow, Offset(x - halfWidth, a), Offset(x - halfWidth, b), strokeWidth = 5f, cap = StrokeCap.Butt)
        drawLine(RoadYellow, Offset(x + halfWidth, a), Offset(x + halfWidth, b), strokeWidth = 5f, cap = StrokeCap.Butt)
    }
}

private fun DrawScope.drawEdgeSegments(
    start: Float,
    end: Float,
    gaps: List<Pair<Float, Float>>,
    drawSegment: DrawScope.(Float, Float) -> Unit
) {
    var cursor = start
    gaps.sortedBy { it.first }.forEach { (gapCenter, gapHalfWidth) ->
        val gapStart = maxOf(start, gapCenter - gapHalfWidth)
        val gapEnd = minOf(end, gapCenter + gapHalfWidth)
        if (gapStart > cursor) drawSegment(cursor, gapStart)
        cursor = maxOf(cursor, gapEnd)
    }
    if (cursor < end) drawSegment(cursor, end)
}

private fun DrawScope.drawCornerEdges(turn: Offset, outgoingRight: Boolean, incomingStartY: Float) {
    val r = 29f
    val outerX = if (outgoingRight) turn.x - r else turn.x + r
    val innerX = if (outgoingRight) turn.x + r else turn.x - r
    val horizontalStop = if (outgoingRight) turn.x + 199f else turn.x - 199f
    drawLine(RoadYellow, Offset(outerX, incomingStartY), Offset(outerX, turn.y), strokeWidth = 5f, cap = StrokeCap.Butt)
    drawArc(
        color = RoadYellow,
        startAngle = if (outgoingRight) 180f else 0f,
        sweepAngle = if (outgoingRight) 90f else 90f,
        useCenter = false,
        topLeft = Offset(turn.x - r, turn.y - r),
        size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
        style = Stroke(width = 5f)
    )
    drawLine(RoadYellow, Offset(turn.x, turn.y + r), Offset(horizontalStop, turn.y + r), strokeWidth = 5f, cap = StrokeCap.Butt)
    drawLine(RoadYellow, Offset(innerX, incomingStartY), Offset(innerX, turn.y - r), strokeWidth = 5f, cap = StrokeCap.Butt)
    drawArc(
        color = RoadYellow,
        startAngle = if (outgoingRight) 0f else 180f,
        sweepAngle = -90f,
        useCenter = false,
        topLeft = Offset(turn.x - r, turn.y - r),
        size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
        style = Stroke(width = 5f)
    )
    drawLine(RoadYellow, Offset(turn.x, turn.y - r), Offset(horizontalStop, turn.y - r), strokeWidth = 5f, cap = StrokeCap.Butt)
}

private enum class EndCapDirection { Left, Right, Up, Down }

private fun DrawScope.drawRoadEndCap(center: Offset, roadWidth: Float, direction: EndCapDirection) {
    val radius = roadWidth / 2f
    val startAngle = when (direction) {
        EndCapDirection.Left -> 90f
        EndCapDirection.Right -> 270f
        EndCapDirection.Up -> 180f
        EndCapDirection.Down -> 0f
    }
    drawArc(
        color = RoadYellow,
        startAngle = startAngle,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
        style = Stroke(width = 5f)
    )
}

private fun DrawScope.drawRoundaboutSurface(center: Offset, radius: Float, roadWidth: Float) {
    drawCircle(RoadSurface, radius = radius + roadWidth / 2f, center = center)
    drawCircle(Color.White, radius = radius - roadWidth / 2f, center = center)
}

private fun DrawScope.drawRoundaboutEdges(center: Offset, radius: Float, roadWidth: Float) {
    val outerRadius = radius + roadWidth / 2f
    val innerRadius = radius - roadWidth / 2f
    val openingFreeArcs = listOf(15f to 75f, 105f to 165f, 195f to 255f, 285f to 345f)
    openingFreeArcs.forEach { (start, end) ->
        drawArc(
            color = RoadYellow,
            startAngle = start,
            sweepAngle = end - start,
            useCenter = false,
            topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
            size = androidx.compose.ui.geometry.Size(outerRadius * 2f, outerRadius * 2f),
            style = Stroke(width = 5f)
        )
        drawArc(
            color = RoadMarking,
            startAngle = start,
            sweepAngle = end - start,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
            style = Stroke(width = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(23f, 20f)))
        )
    }
    // The inner yellow perimeter follows the same four openings as the
    // outer perimeter; a complete circle here would draw a curb across every
    // street entrance and make the ring look elevated.
    openingFreeArcs.forEach { (start, end) ->
        drawArc(
            color = RoadYellow,
            startAngle = start,
            sweepAngle = end - start,
            useCenter = false,
            topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
            size = androidx.compose.ui.geometry.Size(innerRadius * 2f, innerRadius * 2f),
            style = Stroke(width = 5f)
        )
    }
}

private fun DrawScope.drawCrosswalkOnHorizontal(x: Float, y: Float, roadWidth: Float, barCount: Int = 5) {
    val barWidth = 7f
    val gap = 5f
    val totalWidth = barCount * barWidth + (barCount - 1) * gap
    for (index in 0 until barCount) {
        drawRect(
            color = RoadMarking,
            topLeft = Offset(x - totalWidth / 2f + index * (barWidth + gap), y - roadWidth / 2f + 6f),
            size = androidx.compose.ui.geometry.Size(barWidth, roadWidth - 14f)
        )
    }
}

private fun DrawScope.drawCrosswalkOnVertical(x: Float, y: Float, roadWidth: Float, barCount: Int = 5) {
    val barHeight = 7f
    val gap = 5f
    val totalHeight = barCount * barHeight + (barCount - 1) * gap
    for (index in 0 until barCount) {
        drawRect(
            color = RoadMarking,
            topLeft = Offset(x - roadWidth / 2f + 6f, y - totalHeight / 2f + index * (barHeight + gap)),
            size = androidx.compose.ui.geometry.Size(roadWidth - 14f, barHeight)
        )
    }
}

private fun DrawScope.drawStopBar(x: Float, y: Float, horizontal: Boolean, roadWidth: Float = 58f) {
    if (horizontal) {
        drawRect(RoadMarking, topLeft = Offset(x - roadWidth / 2f, y - 4f), size = androidx.compose.ui.geometry.Size(roadWidth, 8f))
    } else {
        drawRect(RoadMarking, topLeft = Offset(x - 4f, y - roadWidth / 2f), size = androidx.compose.ui.geometry.Size(8f, roadWidth))
    }
}

private enum class ArrowDirection { Up, Down, Left, Right, DownLeft, DownRight }

private fun DrawScope.drawDirectionalArrow(center: Offset, direction: ArrowDirection) {
    val vector = when (direction) {
        ArrowDirection.Up -> Offset(0f, -1f)
        ArrowDirection.Down -> Offset(0f, 1f)
        ArrowDirection.Left -> Offset(-1f, 0f)
        ArrowDirection.Right -> Offset(1f, 0f)
        ArrowDirection.DownLeft -> Offset(-.7f, .7f)
        ArrowDirection.DownRight -> Offset(.7f, .7f)
    }
    val perpendicular = Offset(-vector.y, vector.x)
    val tip = center + vector * 28f
    val tail = center - vector * 22f
    drawLine(RoadMarking, tail, tip, strokeWidth = 7f, cap = StrokeCap.Round)
    drawLine(RoadMarking, tip, tip - vector * 14f + perpendicular * 11f, strokeWidth = 7f, cap = StrokeCap.Round)
    drawLine(RoadMarking, tip, tip - vector * 14f - perpendicular * 11f, strokeWidth = 7f, cap = StrokeCap.Round)
}

private fun DrawScope.drawLaneChevron(center: Offset, direction: ArrowDirection) {
    val vector = when (direction) {
        ArrowDirection.DownLeft -> Offset(-.7f, .7f)
        else -> Offset(.7f, .7f)
    }
    val perpendicular = Offset(-vector.y, vector.x)
    val point = center + vector * 25f
    val left = center - vector * 14f + perpendicular * 20f
    val right = center - vector * 14f - perpendicular * 20f
    drawLine(RoadMarking, left, point, strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(RoadMarking, point, right, strokeWidth = 6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawYieldTriangles(center: Offset, pointing: ArrowDirection) {
    val direction = when (pointing) {
        ArrowDirection.Up -> Offset(0f, -1f)
        ArrowDirection.Down -> Offset(0f, 1f)
        ArrowDirection.Left -> Offset(-1f, 0f)
        ArrowDirection.Right -> Offset(1f, 0f)
        ArrowDirection.DownLeft -> Offset(-.7f, .7f)
        ArrowDirection.DownRight -> Offset(.7f, .7f)
    }
    val perpendicular = Offset(-direction.y, direction.x)
    val tip = center + direction * 22f
    val base = center - direction * 18f
    val triangle = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(base.x + perpendicular.x * 20f, base.y + perpendicular.y * 20f)
        lineTo(base.x - perpendicular.x * 20f, base.y - perpendicular.y * 20f)
        close()
    }
    drawPath(triangle, RoadMarking, style = Stroke(width = 5f, join = StrokeJoin.Round))
}
private fun DrawScope.drawMiniCity() {
    val g = 60f
    val roadWidth = g * .72f
    val halfRoad = roadWidth / 2f
    val left = -40f
    val right = CityWidth + 40f
    val top = -40f
    val bottom = CityHeight + 40f
    val roundaboutCenter = Offset(12f * g, 8f * g)
    val roundaboutRadius = 56f
    val roundaboutOuter = roundaboutRadius + halfRoad

    // Eight long collectors form legible city blocks. The central horizontal
    // and vertical collectors stop at the roundabout instead of crossing it.
    drawStreetSurface(Path().apply { moveTo(left, 3f * g); lineTo(right, 3f * g) }, roadWidth)
    drawStreetSurface(Path().apply { moveTo(left, 13f * g); lineTo(right, 13f * g) }, roadWidth)
    drawStreetSurface(Path().apply { moveTo(3f * g, top); lineTo(3f * g, bottom) }, roadWidth)
    drawStreetSurface(Path().apply { moveTo(7f * g, top); lineTo(7f * g, bottom) }, roadWidth)
    drawStreetSurface(Path().apply { moveTo(17f * g, top); lineTo(17f * g, bottom) }, roadWidth)
    drawStreetSurface(Path().apply { moveTo(21f * g, top); lineTo(21f * g, bottom) }, roadWidth)
    drawStreetSurface(
        Path().apply {
            moveTo(left, 8f * g)
            lineTo(roundaboutCenter.x - roundaboutOuter, 8f * g)
        },
        roadWidth
    )
    drawStreetSurface(
        Path().apply {
            moveTo(roundaboutCenter.x + roundaboutOuter, 8f * g)
            lineTo(right, 8f * g)
        },
        roadWidth
    )
    drawStreetSurface(
        Path().apply {
            moveTo(12f * g, top)
            lineTo(12f * g, roundaboutCenter.y - roundaboutOuter)
        },
        roadWidth
    )
    drawStreetSurface(
        Path().apply {
            moveTo(12f * g, roundaboutCenter.y + roundaboutOuter)
            lineTo(12f * g, bottom)
        },
        roadWidth
    )

    // Four residential L streets. Their paths are single geometries, so each
    // curved yellow edge is generated once rather than duplicated by tiles.
    val northWest = Path().apply {
        moveTo(7f * g, 5f * g)
        lineTo(5.5f * g, 5f * g)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(5f * g, 4f * g, 6f * g, 5f * g),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(5f * g, 4.15f * g)
    }
    val northEast = Path().apply {
        moveTo(17f * g, 5f * g)
        lineTo(18.5f * g, 5f * g)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(18f * g, 4f * g, 19f * g, 5f * g),
            startAngleDegrees = 90f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false
        )
        lineTo(19f * g, 4.15f * g)
    }
    val southWest = Path().apply {
        moveTo(7f * g, 11f * g)
        lineTo(5.5f * g, 11f * g)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(5f * g, 11f * g, 6f * g, 12f * g),
            startAngleDegrees = 270f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false
        )
        lineTo(5f * g, 11.85f * g)
    }
    val southEast = Path().apply {
        moveTo(17f * g, 11f * g)
        lineTo(18.5f * g, 11f * g)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(18f * g, 11f * g, 19f * g, 12f * g),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(19f * g, 11.85f * g)
    }
    listOf(northWest, northEast, southWest, southEast).forEach { path ->
        drawStreetSurface(path, roadWidth)
        drawPath(path, RoadYellow, style = Stroke(width = roadWidth + 10f, cap = StrokeCap.Butt, join = StrokeJoin.Round))
        drawPath(path, RoadSurface, style = Stroke(width = roadWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawDashedPath(path)
    }
    drawRoadEndCap(Offset(5f * g, 4.15f * g), roadWidth + 10f, EndCapDirection.Up)
    drawRoadEndCap(Offset(19f * g, 4.15f * g), roadWidth + 10f, EndCapDirection.Up)
    drawRoadEndCap(Offset(5f * g, 11.85f * g), roadWidth + 10f, EndCapDirection.Down)
    drawRoadEndCap(Offset(19f * g, 11.85f * g), roadWidth + 10f, EndCapDirection.Down)

    // The ring is a single same-level surface; its yellow perimeters are
    // opened only at the four approaches.
    drawRoundaboutSurface(roundaboutCenter, roundaboutRadius, roadWidth)

    val collectorGaps = listOf(3f * g to halfRoad, 7f * g to halfRoad, 12f * g to halfRoad, 17f * g to halfRoad, 21f * g to halfRoad)
    val centralGaps = listOf(3f * g to halfRoad, 7f * g to halfRoad, 17f * g to halfRoad, 21f * g to halfRoad)

    // White lane marks are deliberately segmented around every conflict zone.
    drawDashedHorizontalExcluding(3f * g, left, right, collectorGaps)
    drawDashedHorizontalExcluding(13f * g, left, right, collectorGaps)
    drawDashedHorizontalExcluding(8f * g, left, roundaboutCenter.x - roundaboutOuter, centralGaps)
    drawDashedHorizontalExcluding(8f * g, roundaboutCenter.x + roundaboutOuter, right, centralGaps)
    drawDashedVerticalExcluding(3f * g, top, bottom, listOf(3f * g to halfRoad, 8f * g to halfRoad, 13f * g to halfRoad))
    drawDashedVerticalExcluding(7f * g, top, bottom, listOf(3f * g to halfRoad, 5f * g to halfRoad, 8f * g to halfRoad, 11f * g to halfRoad, 13f * g to halfRoad))
    drawDashedVerticalExcluding(17f * g, top, bottom, listOf(3f * g to halfRoad, 5f * g to halfRoad, 8f * g to halfRoad, 11f * g to halfRoad, 13f * g to halfRoad))
    drawDashedVerticalExcluding(21f * g, top, bottom, listOf(3f * g to halfRoad, 8f * g to halfRoad, 13f * g to halfRoad))
    drawDashedVerticalExcluding(12f * g, top, roundaboutCenter.y - roundaboutOuter, listOf(3f * g to halfRoad))
    drawDashedVerticalExcluding(12f * g, roundaboutCenter.y + roundaboutOuter, bottom, listOf(13f * g to halfRoad))

    // Exposed perimeter only. Shared edges are gaps in these intervals.
    drawHorizontalEdges(3f * g, left, right, halfRoad, collectorGaps)
    drawHorizontalEdges(13f * g, left, right, halfRoad, collectorGaps)
    drawHorizontalEdges(8f * g, left, roundaboutCenter.x - roundaboutOuter, halfRoad, listOf(3f * g to halfRoad, 7f * g to halfRoad))
    drawHorizontalEdges(8f * g, roundaboutCenter.x + roundaboutOuter, right, halfRoad, listOf(17f * g to halfRoad, 21f * g to halfRoad))
    drawVerticalEdges(3f * g, top, bottom, halfRoad, listOf(3f * g to halfRoad, 8f * g to halfRoad, 13f * g to halfRoad))
    drawVerticalEdges(7f * g, top, bottom, halfRoad, listOf(3f * g to halfRoad, 5f * g to halfRoad, 8f * g to halfRoad, 11f * g to halfRoad, 13f * g to halfRoad))
    drawVerticalEdges(17f * g, top, bottom, halfRoad, listOf(3f * g to halfRoad, 5f * g to halfRoad, 8f * g to halfRoad, 11f * g to halfRoad, 13f * g to halfRoad))
    drawVerticalEdges(21f * g, top, bottom, halfRoad, listOf(3f * g to halfRoad, 8f * g to halfRoad, 13f * g to halfRoad))
    drawVerticalEdges(12f * g, top, roundaboutCenter.y - roundaboutOuter, halfRoad, listOf(3f * g to halfRoad))
    drawVerticalEdges(12f * g, roundaboutCenter.y + roundaboutOuter, bottom, halfRoad, listOf(13f * g to halfRoad))

    drawRoundaboutEdges(roundaboutCenter, roundaboutRadius, roadWidth)

    // Four local T connections need a small shared-asphalt blend to hide the
    // rounded cap of the residential branch. Normal four-way intersections
    // already have their edges and lane marks cut by interval, so they need
    // no visible rectangle or overlay at all.
    // These short asphalt continuations erase only the rounded cap at the
    // residential mouth; they do not create a visible square/circle block.
    drawPath(
        Path().apply { moveTo(7f * g, 5f * g); lineTo(7f * g - 32f, 5f * g) },
        RoadSurface,
        style = Stroke(width = roadWidth + 10f, cap = StrokeCap.Butt)
    )
    drawPath(
        Path().apply { moveTo(17f * g, 5f * g); lineTo(17f * g + 32f, 5f * g) },
        RoadSurface,
        style = Stroke(width = roadWidth + 10f, cap = StrokeCap.Butt)
    )
    drawPath(
        Path().apply { moveTo(7f * g, 11f * g); lineTo(7f * g - 32f, 11f * g) },
        RoadSurface,
        style = Stroke(width = roadWidth + 10f, cap = StrokeCap.Butt)
    )
    drawPath(
        Path().apply { moveTo(17f * g, 11f * g); lineTo(17f * g + 32f, 11f * g) },
        RoadSurface,
        style = Stroke(width = roadWidth + 10f, cap = StrokeCap.Butt)
    )

    // Crossings are placed on approaches, not inside longitudinal marks.
    drawCrosswalkOnHorizontal(12f * g - 92f, 3f * g, roadWidth, barCount = 4)
    drawCrosswalkOnHorizontal(12f * g + 92f, 3f * g, roadWidth, barCount = 4)
    drawCrosswalkOnVertical(12f * g, 3f * g - 54f, roadWidth, barCount = 4)
    drawCrosswalkOnVertical(12f * g, 3f * g + 54f, roadWidth, barCount = 4)
    drawCrosswalkOnHorizontal(7f * g, 8f * g, roadWidth, barCount = 4)
    drawCrosswalkOnHorizontal(17f * g, 8f * g, roadWidth, barCount = 4)
    drawCrosswalkOnHorizontal(roundaboutCenter.x - roundaboutOuter - 72f, roundaboutCenter.y, roadWidth, barCount = 4)
    drawCrosswalkOnHorizontal(roundaboutCenter.x + roundaboutOuter + 72f, roundaboutCenter.y, roadWidth, barCount = 4)
    drawCrosswalkOnVertical(roundaboutCenter.x, roundaboutCenter.y - roundaboutOuter - 72f, roadWidth, barCount = 4)
    drawCrosswalkOnVertical(roundaboutCenter.x, roundaboutCenter.y + roundaboutOuter + 72f, roadWidth, barCount = 4)

    // Control markings are limited to the minor approaches and roundabout.
    drawStopBar(7f * g - 42f, 5f * g, horizontal = false, roadWidth = roadWidth)
    drawStopBar(17f * g + 42f, 5f * g, horizontal = false, roadWidth = roadWidth)
    drawStopBar(7f * g - 42f, 11f * g, horizontal = false, roadWidth = roadWidth)
    drawStopBar(17f * g + 42f, 11f * g, horizontal = false, roadWidth = roadWidth)
    drawYieldTriangles(Offset(roundaboutCenter.x - roundaboutOuter - 24f, roundaboutCenter.y), ArrowDirection.Right)
    drawYieldTriangles(Offset(roundaboutCenter.x + roundaboutOuter + 24f, roundaboutCenter.y), ArrowDirection.Left)
    drawYieldTriangles(Offset(roundaboutCenter.x, roundaboutCenter.y - roundaboutOuter - 24f), ArrowDirection.Down)
    drawYieldTriangles(Offset(roundaboutCenter.x, roundaboutCenter.y + roundaboutOuter + 24f), ArrowDirection.Up)
    drawDirectionalArrow(Offset(230f, 3f * g), ArrowDirection.Right)
    drawDirectionalArrow(Offset(12f * g, 14.2f * g), ArrowDirection.Up)
    drawDirectionalArrow(Offset(21f * g - 70f, 13f * g), ArrowDirection.Left)
}
