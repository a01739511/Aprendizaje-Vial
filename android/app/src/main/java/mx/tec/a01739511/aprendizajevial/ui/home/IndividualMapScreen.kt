package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapScenes
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapTileSize
import mx.tec.a01739511.aprendizajevial.ui.home.map.drawRoadMap
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics

private val activeUnion = RoadMapScenes.union35TerraRectangularCity
private const val MinimumMapScale = .5f
private const val MaximumMapScale = 12f

/** Android entry point for the reusable, topology-driven map renderer. */
@Composable
fun IndividualMapScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var mapScale by remember { mutableFloatStateOf(1f) }
    var mapOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val mapWidth = activeUnion.columns * RoadMapTileSize
    val mapHeight = activeUnion.rows * RoadMapTileSize

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val oldScale = mapScale
                    val newScale = (oldScale * zoom).coerceIn(MinimumMapScale, MaximumMapScale)
                    val appliedZoom = newScale / oldScale
                    val viewportCenter = Offset(
                        x = viewportSize.width / 2f,
                        y = viewportSize.height / 2f
                    )
                    val focalPoint = centroid - viewportCenter

                    // graphicsLayer scales around the viewport center. Adjusting the
                    // translation by the centroid keeps the content under the fingers.
                    mapOffset = focalPoint + (mapOffset - focalPoint) * appliedZoom + pan
                    mapScale = newScale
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
                                mapScale = (mapScale * zoom).coerceIn(MinimumMapScale, MaximumMapScale)
                            }
                        }
                    }
                }
            }
    ) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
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
            val fitScale = minOf(size.width / mapWidth, size.height / mapHeight)
            withTransform({
                translate(
                    left = (size.width - mapWidth * fitScale) / 2f,
                    top = (size.height - mapHeight * fitScale) / 2f
                )
                scale(fitScale, fitScale, pivot = Offset.Zero)
            }) {
                drawRoadMap(activeUnion)
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(
                    horizontal = responsive.horizontalGutter,
                    vertical = responsive.topGutter
                )
                .height(if (responsive.isCompact) 44.dp else 56.dp)
        ) {
            AdoBackButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart),
                buttonSize = if (responsive.isCompact) 44.dp else 58.dp,
                iconSize = if (responsive.isCompact) 26.dp else 34.dp
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .height(if (responsive.isCompact) 40.dp else 52.dp),
                shape = RoundedCornerShape(16.dp),
                color = AdoWhite.copy(alpha = .96f)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = if (responsive.isCompact) 12.dp else 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "RUTA INDIVIDUAL",
                        color = AdoPurpleDeep,
                        fontSize = if (responsive.isCompact) 22.sp else 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(
                        width = if (responsive.isCompact) 122.dp else 150.dp,
                        height = if (responsive.isCompact) 36.dp else 44.dp
                    ),
                shape = RoundedCornerShape(22.dp),
                color = AdoWhite,
                border = BorderStroke(1.dp, AdoPurpleLight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "NIVEL 1  ·  0%",
                        color = AdoPurple,
                        fontSize = if (responsive.isCompact) 11.sp else 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
