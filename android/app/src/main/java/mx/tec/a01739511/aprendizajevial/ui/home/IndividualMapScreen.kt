package mx.tec.a01739511.aprendizajevial.ui.home

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Trace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.LruMapTileCache
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.performance.MapDiagnosticGestureState
import mx.tec.a01739511.aprendizajevial.core.performance.BaselineVisualState
import mx.tec.a01739511.aprendizajevial.core.places.IndividualOverallProgress
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.ui.home.map.DefaultRoadMapRegionRepository
import mx.tec.a01739511.aprendizajevial.ui.home.map.DefaultAdjacentMapRegionSelector
import mx.tec.a01739511.aprendizajevial.ui.home.map.HysteresisTileViewportController
import mx.tec.a01739511.aprendizajevial.ui.home.map.HysteresisRasterMapTileSelectionController
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapConfiguration
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapFrameShadow
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayer
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayerLoader
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapRevealIdentity
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapRevealPolicy
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayerRevealLedger
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapRevealResourceKey
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapOverlayGeometry
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapPlaceMarker
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapPlaceMarkerLabelSizing
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapPlaceOverlay
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapChromeLayout
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapChromeLayoutPolicy
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapPresentationState
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapViewportPolicy
import mx.tec.a01739511.aprendizajevial.ui.home.map.INDIVIDUAL_MAP_MAXIMUM_SCALE
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapDeviceViewportConfiguration
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapDimensions
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapPoint
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRegionId
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapTileKey
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererFeatureFlags
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererMode
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapTileVariant
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapTileVariantCatalog
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapViewport
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMap
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapRegion
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapRegionAssembler
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapRegionPrefetchCoordinator
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapFrameStore
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapContainerColor
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapTileSize
import mx.tec.a01739511.aprendizajevial.ui.home.map.RasterMapFrame
import mx.tec.a01739511.aprendizajevial.ui.home.map.RasterMapTileKey
import mx.tec.a01739511.aprendizajevial.ui.home.map.RasterMapTileSelection
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapRasterTileStore
import mx.tec.a01739511.aprendizajevial.ui.home.map.PreparedIndividualMapFrame
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapFrameQuality
import mx.tec.a01739511.aprendizajevial.ui.home.map.ScheduledIndividualMapLayerLoader
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticMapFrameRetainer
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticMapDecorationRetainer
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticMapFrame
import mx.tec.a01739511.aprendizajevial.ui.home.map.TileViewportController
import mx.tec.a01739511.aprendizajevial.ui.home.map.AssetBitmapWorldMapTileSource
import mx.tec.a01739511.aprendizajevial.ui.home.map.IllustratedMapTileBundle
import mx.tec.a01739511.aprendizajevial.ui.home.map.IllustratedMapTileRuntime
import mx.tec.a01739511.aprendizajevial.ui.home.map.IllustratedMapTileSnapshot
import mx.tec.a01739511.aprendizajevial.ui.home.map.resolveIllustratedMapViewportPublication
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapTileCacheWorldMapTileStore
import mx.tec.a01739511.aprendizajevial.ui.home.map.OfflineMapTileBundleRoots
import mx.tec.a01739511.aprendizajevial.ui.home.map.PrebuiltWorldMapTileProvider
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticObjectsRasterTileProvider
import mx.tec.a01739511.aprendizajevial.ui.home.map.PinnedStaticObjectsTileStore
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticObjectsTileResidency
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticObjectsTilePlacement
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticObjectsTileRuntime
import mx.tec.a01739511.aprendizajevial.ui.home.map.StaticObjectsTileSnapshot
import mx.tec.a01739511.aprendizajevial.ui.home.map.WorldMapLayerTransform
import mx.tec.a01739511.aprendizajevial.ui.home.map.WorldTileGrid
import mx.tec.a01739511.aprendizajevial.ui.home.map.drawRoadMap
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics
import mx.tec.a01739511.aprendizajevial.ui.theme.chromeEdgeInset

private val activeUnion: RoadMap by lazy(LazyThreadSafetyMode.NONE) {
    IndividualMapConfiguration.fallbackMap()
}
// The massive PNG uses a 0.5x raster scale and has a final 1,068 px margin
// from the outermost road pixel to the image edge. The source city already
// contributes 356 logical units (178 px at export scale), so the container
// must add exactly 1,780 logical units beyond the city tile edge.
private const val IndividualMapContainerPadding = 1_780f
private const val MinimumMapScale = 1f
private const val IndividualMapFrameShadowBlurRadiusPx = 18f
private const val IndividualMapFrameShadowOffsetYPx = 7f
private const val IndividualMapFrameShadowAlpha = 76
private const val DiagnosticMapLoadDelayExtra = "diagnostic_map_load_delay_ms"
private const val DiagnosticStaticObjectsEnabledExtra = "diagnostic_static_objects_enabled"

/**
 * Receives pointer deltas from the untransformed viewport surface. The map
 * renderer owns the transform state, while this controller keeps pointer
 * coordinates out of the transformed world layer.
 */
private class IndividualMapGestureController {
    var onTransformGesture: (Offset, Offset, Float) -> Unit = { _, _, _ -> }
    var onScrollGesture: (Float) -> Unit = {}
    var onInteractionChanged: (Boolean) -> Unit = {}
    private var interactionActive = false

    fun transform(centroid: Offset, pan: Offset, zoom: Float) {
        beginInteraction()
        onTransformGesture(centroid, pan, zoom)
    }

    fun scroll(delta: Float) {
        beginInteraction()
        onScrollGesture(delta)
    }

    fun finishInteraction() {
        if (!interactionActive) return
        interactionActive = false
        onInteractionChanged(false)
    }

    fun clear() {
        finishInteraction()
        onTransformGesture = { _, _, _ -> }
        onScrollGesture = {}
        onInteractionChanged = {}
    }

    private fun beginInteraction() {
        if (interactionActive) return
        interactionActive = true
        onInteractionChanged(true)
    }
}

/**
 * Reports the complete screen-space delta from the first pointer move.
 * Compose's stock detector waits for touch-slop before reporting pan, which
 * makes the map visibly lag behind the finger by that discarded distance.
 */
private suspend fun PointerInputScope.detectTransformGesturesWithoutTouchSlop(
    onGesture: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
    onTap: (Offset) -> Unit = {},
    onGestureFinished: () -> Unit = {}
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var previousPointerSpan: Float? = null
        var moved = false
        do {
            val event = awaitPointerEvent()
            if (event.changes.size > 1) moved = true
            val centroid = event.calculateCentroid(useCurrent = false)
            if (centroid != Offset.Unspecified) {
                val currentPointerSpan = event.changes
                    .takeIf { it.size >= 2 }
                    ?.let { changes ->
                        (changes[0].position - changes[1].position).getDistance()
                    }
                    ?.takeIf { it.isFinite() && it > 0f }
                val zoom = if (currentPointerSpan != null && previousPointerSpan != null) {
                    (currentPointerSpan / previousPointerSpan!!)
                        .takeIf { it.isFinite() && it > 0f }
                        ?: 1f
                } else {
                    1f
                }
                val frameworkZoom = event.calculateZoom()
                val pan = event.calculatePan()
                if (pan.getDistance() > 1f || abs(frameworkZoom - 1f) > .001f) {
                    moved = true
                }
                onGesture(
                    centroid,
                    pan,
                    if (abs(frameworkZoom - 1f) > .001f) frameworkZoom else zoom
                )
                previousPointerSpan = currentPointerSpan
            }
            event.changes.forEach { change ->
                if (change.positionChanged()) change.consume()
            }
        } while (event.changes.any { it.pressed })
        onGestureFinished()
        if (!moved) onTap(down.position)
    }
}

private fun createIndividualMapFrameShadow(outerFrame: ImageBitmap): IndividualMapFrameShadow {
    return createIndividualMapFrameShadow(outerFrame.asAndroidBitmap())
}

private fun createIndividualMapFrameShadow(source: Bitmap): IndividualMapFrameShadow {
    val offsets = IntArray(2)
    val shadowBitmap = source.extractAlpha(
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(
                IndividualMapFrameShadowBlurRadiusPx,
                BlurMaskFilter.Blur.NORMAL
            )
        },
        offsets
    )
    return IndividualMapFrameShadow(
        bitmap = shadowBitmap,
        sourceWidth = source.width,
        sourceHeight = source.height,
        offsetX = offsets[0],
        offsetY = offsets[1]
    )
}

private fun prepareIndividualMapFrame(context: Context): PreparedIndividualMapFrame {
    val frame = requireNotNull(
        BitmapFactory.decodeResource(
            context.resources,
            R.drawable.individual_map_outer_frame
        )
    )
    return PreparedIndividualMapFrame(
        frame = frame,
        shadow = createIndividualMapFrameShadow(frame)
    )
}

@Composable
private fun rememberIndividualMapDecorationRetainer(): StaticMapDecorationRetainer<
    ImageBitmap,
    IndividualMapFrameShadow
> {
    val context = LocalContext.current
    val outerFrame = remember {
        BitmapFactory.decodeResource(
            context.resources,
            R.drawable.individual_map_outer_frame
        ).asImageBitmap()
    }
    return remember(outerFrame) {
        StaticMapDecorationRetainer(outerFrame, ::createIndividualMapFrameShadow)
    }
}

/** Renders the complete map without the interactive chrome for visual QA. */
@Composable
internal fun IndividualMapFullContentPreview(
    modifier: Modifier = Modifier
) {
    val mapDecoration = rememberIndividualMapDecorationRetainer().current()
    val completeMap = remember {
        val source = IndividualMapConfiguration.source()
        val regions = IndividualMapConfiguration.regionIds.map(source::load)
        RoadMapRegionAssembler(
            columns = activeUnion.columns,
            rows = activeUnion.rows,
            routes = activeUnion.routes
        ).assemble(regions)
    }
    val cityMapWidth = activeUnion.columns * RoadMapTileSize
    val cityMapHeight = activeUnion.rows * RoadMapTileSize
    val boundedMapWidth = cityMapWidth + IndividualMapContainerPadding * 2f
    val boundedMapHeight = cityMapHeight + IndividualMapContainerPadding * 2f
    val cityOriginX = (boundedMapWidth - cityMapWidth) / 2f
    val cityOriginY = (boundedMapHeight - cityMapHeight) / 2f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("individual-map-full-content")
    ) {
        val fitScale = minOf(
            size.width / boundedMapWidth,
            size.height / boundedMapHeight
        )
        withTransform({
            translate(
                left = (size.width - boundedMapWidth * fitScale) / 2f,
                top = (size.height - boundedMapHeight * fitScale) / 2f
            )
            scale(fitScale, fitScale, pivot = Offset.Zero)
        }) {
            drawIndividualMapContainer(
                renderedMap = completeMap,
                outerFrame = mapDecoration.frame,
                outerFrameShadow = mapDecoration.shadow,
                cityOriginX = cityOriginX,
                cityOriginY = cityOriginY,
                boundedMapWidth = boundedMapWidth,
                boundedMapHeight = boundedMapHeight
            )
        }
    }
}

/** Android entry point for the reusable, topology-driven map renderer. */
@Composable
fun IndividualMapScreen(
    onBack: () -> Unit,
    runtime: AppRuntime,
    taskScope: TaskScope? = null,
    modifier: Modifier = Modifier,
    showChrome: Boolean = true,
    musicEnabled: Boolean = true,
    onMusicToggle: () -> Unit = {},
    rendererModeOverride: MapRendererMode? = null,
    onPresentationStateChanged: (IndividualMapPresentationState) -> Unit = {},
    layerLoader: IndividualMapLayerLoader? = null,
    onLayerStateChanged: (IndividualMapLayer) -> Unit = {},
    onIndividualGameplay: (AppRoute.Gameplay) -> Unit = {},
    placeProgression: IndividualPlaceProgression? = null
) {
    val context = LocalContext.current
    val animationProfile = AnimationProfileProvider.rememberCurrent(context)
    val selectedRendererMode = remember(context, rendererModeOverride) {
        rendererModeOverride ?: MapRendererFeatureFlags.from(context).rendererMode
    }
    val illustratedRendererEnabled = selectedRendererMode == MapRendererMode.ILLUSTRATED
    val effectivePlaceProgression = placeProgression ?: remember(context) {
        IndividualPlaceProgression(
            manifest = IndividualMapConfiguration.placeManifest,
            progress = IndividualProgress(
                InMemoryIndividualProgressStore()
            )
        )
    }
    var selectedPlaceId by remember { mutableStateOf<String?>(null) }
    val layerLoadDelayMillis = (context as? Activity)
        ?.intent
        ?.getLongExtra(DiagnosticMapLoadDelayExtra, 0L)
        ?.coerceAtLeast(0L)
        ?: 0L
    val staticObjectsEnabled = (context as? Activity)
        ?.intent
        ?.getBooleanExtra(DiagnosticStaticObjectsEnabledExtra, true)
        ?: true
    val activeLayerLoader = layerLoader ?: remember(
        runtime,
        taskScope,
        context,
        layerLoadDelayMillis
    ) {
        ScheduledIndividualMapLayerLoader(
            scheduler = runtime.taskScheduler,
            frameSource = {
                delayForDiagnosticLoad(layerLoadDelayMillis)
                prepareIndividualMapFrame(context)
            },
            roadsSource = {
                delayForDiagnosticLoad(layerLoadDelayMillis)
                IndividualMapConfiguration.fallbackMap()
            },
            taskScope = taskScope
        )
    }
    var presentationState by remember(activeLayerLoader) {
        mutableStateOf(IndividualMapPresentationState.SHELL)
    }
    var illustratedMapImageReady by remember(activeLayerLoader, illustratedRendererEnabled) {
        mutableStateOf(false)
    }
    var contentRequested by remember(activeLayerLoader) { mutableStateOf(false) }
    var preparedFrame by remember(activeLayerLoader) {
        mutableStateOf<PreparedIndividualMapFrame?>(null)
    }
    var preparedRoads by remember(activeLayerLoader) { mutableStateOf<RoadMap?>(null) }
    val frameTileVariant = remember(context) {
        MapTileVariantCatalog.resolve(
            context = context,
            availableMinimumLod = OfflineMapTileBundleRoots.MINIMUM_LOD,
            availableMaximumLod = OfflineMapTileBundleRoots.MAXIMUM_LOD
        )
    }

    LaunchedEffect(activeLayerLoader, illustratedRendererEnabled) {
        publishIndividualMapPresentationState(
            state = IndividualMapPresentationState.SHELL,
            onPresentationStateChanged = onPresentationStateChanged
        )
        withFrameNanos { }
        contentRequested = true
        presentationState = IndividualMapPresentationState.CONTENT_LOADING
        publishIndividualMapPresentationState(
            state = IndividualMapPresentationState.CONTENT_LOADING,
            onPresentationStateChanged = onPresentationStateChanged
        )
        if (illustratedRendererEnabled) return@LaunchedEffect

        activeLayerLoader.start(
            onFrameReady = { frame ->
                if (preparedFrame == null) {
                    preparedFrame = frame
                    publishIndividualMapLayer(
                        layer = IndividualMapLayer.FRAME,
                        onLayerStateChanged = onLayerStateChanged
                    )
                }
            },
            onRoadsReady = { roads ->
                if (preparedFrame != null && preparedRoads == null) {
                    preparedRoads = roads
                    publishIndividualMapLayer(
                        layer = IndividualMapLayer.ROADS,
                        onLayerStateChanged = onLayerStateChanged
                    )
                }
            },
            onFailure = { layer, _ ->
                Trace.beginSection(
                    "AprendizajeVial.map.${layer.name.lowercase()}.failed"
                )
                try {
                    Unit
                } finally {
                    Trace.endSection()
                }
            }
        )
    }
    DisposableEffect(activeLayerLoader) {
        onDispose { activeLayerLoader.close() }
    }

    var viewportSize by remember(activeLayerLoader) {
        mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)
    }
    var initialTransformReady by remember(activeLayerLoader) {
        mutableStateOf(false)
    }
    var synchronizedMapTransform by remember(activeLayerLoader) {
        mutableStateOf(
            WorldMapLayerTransform(
                fitScale = 1.0,
                scale = 1.0,
                translation = MapPoint(0.0, 0.0)
            )
        )
    }
    var mapGestureController by remember(activeLayerLoader) {
        mutableStateOf<IndividualMapGestureController?>(null)
    }
    val frameRevealIdentity = preparedFrame?.let { prepared ->
        IndividualMapRevealIdentity(
            layer = IndividualMapLayer.FRAME,
            generation = 0L,
            resourceKey = "frame-${System.identityHashCode(prepared.frame)}"
        )
    }
    val frameLayerAlpha = rememberIndividualMapLayerAlpha(
        identity = frameRevealIdentity,
        animationProfile = animationProfile
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(RoadMapContainerColor)
            .testTag("individual-map-shell")
            .onSizeChanged { viewportSize = it }
            .semantics {
                stateDescription = presentationState.name
                contentDescription = when (presentationState) {
                    IndividualMapPresentationState.SHELL -> "Abriendo mapa"
                    IndividualMapPresentationState.CONTENT_LOADING -> "Cargando mapa"
                    IndividualMapPresentationState.CONTENT_READY -> "Mapa listo"
                    IndividualMapPresentationState.CONTENT_READY_WITH_FALLBACK ->
                        "Mapa listo con vista general"
                }
            }
    ) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        val frame = preparedFrame
        val roads = preparedRoads
        val mapDimensions = IndividualMapConfiguration.mapDimensions
        val boundedMapWidth =
            mapDimensions.width * RoadMapTileSize + IndividualMapContainerPadding * 2f
        val boundedMapHeight =
            mapDimensions.height * RoadMapTileSize + IndividualMapContainerPadding * 2f
        val cityOriginX = IndividualMapContainerPadding
        val cityOriginY = IndividualMapContainerPadding
        val viewportProbeController = remember(activeLayerLoader) {
            HysteresisTileViewportController()
        }
        val viewportProbePolicy = remember(
            activeLayerLoader,
            mapDimensions,
            viewportProbeController
        ) {
            IndividualMapViewportPolicy(
                mapDimensions = mapDimensions,
                regionSize = IndividualMapConfiguration.regionSize,
                boundedMapSize = MapPoint(
                    x = boundedMapWidth.toDouble(),
                    y = boundedMapHeight.toDouble()
                ),
                cityOrigin = MapPoint(
                    x = IndividualMapContainerPadding.toDouble(),
                    y = IndividualMapContainerPadding.toDouble()
                ),
                tileViewportController = viewportProbeController,
                minimumScale = MinimumMapScale.toDouble(),
                maximumScale = INDIVIDUAL_MAP_MAXIMUM_SCALE
            )
        }
        val viewportProbeFrame = remember(mapDimensions) {
            StaticMapFrame(
                map = RoadMap(
                    columns = mapDimensions.width,
                    rows = mapDimensions.height,
                    pieces = emptyList()
                ),
                quality = RoadMapFrameQuality.FALLBACK
            )
        }
        val deviceDensity = LocalDensity.current.density.toDouble()
        val chromeLayout: IndividualMapChromeLayout? = remember(viewportSize, deviceDensity) {
            IndividualMapChromeLayoutPolicy.resolve(
                viewportWidthPx = viewportSize.width,
                viewportHeightPx = viewportSize.height,
                density = deviceDensity
            )
        }
        val viewportState = if (viewportSize.width > 0 && viewportSize.height > 0) {
            viewportProbePolicy.resolve(
                device = MapDeviceViewportConfiguration.fromPixels(
                    width = viewportSize.width,
                    height = viewportSize.height,
                    density = deviceDensity
                ),
                candidateTransform = MapViewport(
                    scale = 1.0,
                    translation = MapPoint(0.0, 0.0)
                ),
                frame = viewportProbeFrame
            )
        } else {
            null
        }
        LaunchedEffect(viewportSize) {
            initialTransformReady = false
            if (viewportState != null) {
                synchronizedMapTransform = synchronizedMapTransform.copy(
                    fitScale = viewportState.fitScale
                )
                withFrameNanos { }
                initialTransformReady = true
                Trace.beginSection("AprendizajeVial.map.viewport.initialized")
                try {
                    Unit
                } finally {
                    Trace.endSection()
                }
            }
        }
        val mapViewportReady = viewportState != null && initialTransformReady
        val resolvedWorldFitScale = synchronizedMapTransform.fitScale
            .takeIf { it > 0.0 }
            ?: viewportState?.fitScale
            ?: 1.0
        val placeOverlay = if (viewportSize.width > 0 && viewportSize.height > 0) {
            remember(
                viewportSize,
                boundedMapWidth,
                boundedMapHeight,
                cityOriginX,
                cityOriginY,
                effectivePlaceProgression
            ) {
                IndividualMapPlaceOverlay(
                    progression = effectivePlaceProgression,
                    geometry = IndividualMapOverlayGeometry(
                        viewportSize = MapPoint(
                            x = viewportSize.width.toDouble(),
                            y = viewportSize.height.toDouble()
                        ),
                        boundedMapSize = MapPoint(
                            x = boundedMapWidth.toDouble(),
                            y = boundedMapHeight.toDouble()
                        ),
                        cityOrigin = MapPoint(
                            x = cityOriginX.toDouble(),
                            y = cityOriginY.toDouble()
                        )
                    )
                )
            }
        } else {
            null
        }
        val placeMarkers = remember(placeOverlay) {
            placeOverlay?.markers().orEmpty()
        }
        val placeMarkersReady = (
            if (illustratedRendererEnabled) illustratedMapImageReady
            else presentationState == IndividualMapPresentationState.CONTENT_READY
        ) && placeMarkers.isNotEmpty()
        val placeMarkersRevealIdentity = if (placeMarkersReady) {
            IndividualMapRevealIdentity(
                layer = IndividualMapLayer.CONSTRUCTIONS,
                generation = 0L,
                resourceKey = "individual-map-place-markers"
            )
        } else {
            null
        }
        val placeMarkersAlpha = rememberIndividualMapLayerAlpha(
            identity = placeMarkersRevealIdentity,
            animationProfile = animationProfile
        )
        val latestPlayInteractionSound = rememberUpdatedState(LocalInteractiveButtonSound.current)
        val placeTapHandler = rememberUpdatedState<(Offset) -> Unit> { position ->
            if (!placeMarkersReady) return@rememberUpdatedState
            val overlay = placeOverlay ?: return@rememberUpdatedState
            val tappedPlaceId = overlay.hitTest(
                screenPoint = MapPoint(
                    x = position.x.toDouble(),
                    y = position.y.toDouble()
                ),
                transform = synchronizedMapTransform.copy(
                    fitScale = resolvedWorldFitScale
                )
            )
            selectedPlaceId = tappedPlaceId
            if (tappedPlaceId != null) latestPlayInteractionSound.value?.invoke()
        }

        if (!mapViewportReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("individual-map-viewport-not-ready")
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("individual-map-viewport-initialized")
            ) {
                if (frame != null || illustratedRendererEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin.Center
                                translationX = synchronizedMapTransform.translation.x.toFloat()
                                translationY = synchronizedMapTransform.translation.y.toFloat()
                                scaleX = synchronizedMapTransform.scale.toFloat()
                                scaleY = synchronizedMapTransform.scale.toFloat()
                            }
                            .testTag("individual-map-world-layer")
                    ) {
                        if (frame != null) {
                            IndividualMapFrameLayer(
                                frame = frame,
                                boundedMapWidth = boundedMapWidth,
                                boundedMapHeight = boundedMapHeight,
                                layerAlpha = frameLayerAlpha,
                                fitScale = resolvedWorldFitScale.toFloat(),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (contentRequested &&
                            (roads != null || illustratedRendererEnabled)
                        ) {
                            IndividualMapContent(
                                runtime = runtime,
                                taskScope = taskScope,
                                animationProfile = animationProfile,
                                modifier = Modifier.fillMaxSize(),
                                rendererModeOverride = rendererModeOverride,
                                baseMap = roads ?: remember(mapDimensions) {
                                    RoadMap(
                                        columns = mapDimensions.width,
                                        rows = mapDimensions.height,
                                        pieces = emptyList()
                                    )
                                },
                                onRenderTransformChanged = { transform ->
                                    synchronizedMapTransform = transform
                                },
                                onGestureControllerChanged = { controller ->
                                    mapGestureController = controller
                                },
                                frameTileVariant = frameTileVariant,
                                staticObjectsEnabled = staticObjectsEnabled,
                                onContentReady = { usedOverviewFallback ->
                                    val readyState = if (usedOverviewFallback) {
                                        IndividualMapPresentationState.CONTENT_READY_WITH_FALLBACK
                                    } else {
                                        IndividualMapPresentationState.CONTENT_READY
                                    }
                                    if (presentationState != readyState) {
                                        presentationState = readyState
                                        publishIndividualMapPresentationState(
                                            state = readyState,
                                            onPresentationStateChanged = onPresentationStateChanged
                                        )
                                    }
                                },
                                onMapImageReady = { illustratedMapImageReady = true }
                            )
                        }
                        IndividualMapPlaceMarkers(
                            markers = if (placeMarkersReady) placeMarkers else emptyList(),
                            geometry = placeOverlay?.geometry,
                            fitScale = resolvedWorldFitScale.toFloat(),
                            alpha = placeMarkersAlpha,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // The interaction surface stays outside the transformed world.
                // Gesture deltas are consequently measured in viewport pixels.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("individual-map-viewport")
                        .pointerInput(mapGestureController) {
                            detectTransformGesturesWithoutTouchSlop(
                                onGesture = { centroid, pan, zoom ->
                                    mapGestureController?.transform(centroid, pan, zoom)
                                },
                                onTap = { position -> placeTapHandler.value(position) },
                                onGestureFinished = { mapGestureController?.finishInteraction() }
                            )
                        }
                        .pointerInput(mapGestureController) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Scroll) {
                                        val scroll = event.changes.firstOrNull()
                                            ?.scrollDelta
                                            ?.y
                                            ?: 0f
                                        if (scroll != 0f) {
                                            mapGestureController?.scroll(scroll)
                                        }
                                    }
                                }
                            }
                        }
                )

            }
        }
        val chromeSpec = individualMapChromeSpec(showChrome)
        if (chromeSpec.musicToggleVisible) {
            IndividualMapChrome(
                responsive = responsive,
                onBack = onBack,
                overallProgress = effectivePlaceProgression.overallProgress(),
                musicEnabled = musicEnabled,
                onMusicToggle = onMusicToggle,
                animationProfile = animationProfile,
                titleLayout = chromeLayout,
                musicToggleAnchor = chromeSpec.musicToggleAnchor,
                musicToggleOwner = chromeSpec.musicToggleOwner,
                musicToggleTag = chromeSpec.musicToggleTag
            )
        }
        selectedPlaceId?.let { placeId ->
            IndividualPlacePopup(
                placeId = placeId,
                progression = effectivePlaceProgression,
                onLevelSelected = { route ->
                    selectedPlaceId = null
                    onIndividualGameplay(route)
                },
                onDismiss = { selectedPlaceId = null }
            )
        }
    }
}

private fun delayForDiagnosticLoad(delayMillis: Long) {
    if (delayMillis > 0L) Thread.sleep(delayMillis)
}

@Composable
private fun IndividualMapPlaceMarkers(
    markers: List<IndividualMapPlaceMarker>,
    geometry: IndividualMapOverlayGeometry?,
    fitScale: Float,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            textAlign = AndroidPaint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }
    Canvas(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .testTag("individual-map-place-markers")
            .semantics {
                stateDescription = markers.joinToString(",") { it.placeId }
            }
    ) {
        val resolvedGeometry = geometry ?: return@Canvas
        withTransform({
            translate(
                left = (resolvedGeometry.viewportSize.x.toFloat() -
                    resolvedGeometry.boundedMapSize.x.toFloat() * fitScale) / 2f,
                top = (resolvedGeometry.viewportSize.y.toFloat() -
                    resolvedGeometry.boundedMapSize.y.toFloat() * fitScale) / 2f
            )
            scale(fitScale, fitScale, pivot = Offset.Zero)
        }) {
            withTransform({
                translate(
                    left = resolvedGeometry.cityOrigin.x.toFloat(),
                    top = resolvedGeometry.cityOrigin.y.toFloat()
                )
            }) {
                markers.forEachIndexed { index, marker ->
                    val center = Offset(
                        x = marker.worldCenter.x.toFloat(),
                        y = marker.worldCenter.y.toFloat()
                    )
                    val markerColor = if (marker.isUnlocked) {
                        Color(0xFF4FB5A5)
                    } else {
                        Color(0xFF7D7D7D)
                    }
                    val markerRadius = marker.worldRadius.toFloat()
                    drawCircle(
                        color = markerColor,
                        radius = markerRadius,
                        center = center
                    )
                    drawCircle(
                        color = Color.White,
                        radius = markerRadius * MARKER_INNER_RADIUS_RATIO,
                        center = center
                    )
                    drawIntoCanvas { canvas ->
                        labelPaint.color = markerColor.toArgb()
                        labelPaint.textSize = IndividualMapPlaceMarkerLabelSizing
                            .paintTextSizeForWorldDiameter(marker.worldRadius * 2.0)
                        canvas.nativeCanvas.drawText(
                            (index + 1).toString(),
                            center.x,
                            center.y - (labelPaint.ascent() + labelPaint.descent()) / 2f,
                            labelPaint
                        )
                    }
                }
            }
        }
    }
}

private const val MARKER_INNER_RADIUS_RATIO = 43f / 54f

@Composable
private fun IndividualMapFrameLayer(
    frame: PreparedIndividualMapFrame?,
    boundedMapWidth: Float,
    boundedMapHeight: Float,
    layerAlpha: Float,
    fitScale: Float? = null,
    modifier: Modifier = Modifier
) {
    val prepared = frame ?: return
    val image = remember(prepared) { prepared.frame.asImageBitmap() }
    val visualState = BaselineVisualState.BITMAP_VISIBLE
    val bitmapBytes = prepared.frame.allocationByteCount.toLong() +
        prepared.shadow.bitmap.allocationByteCount.toLong()
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("individual-map-frame-ready")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("individual-map-baseline-telemetry")
                .semantics {
                    stateDescription =
                        "${visualState.name};bitmapBytes=$bitmapBytes"
                }
            ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = layerAlpha }
                    .testTag("individual-map-bitmap-frame-ready")
            ) {
                val resolvedFitScale = fitScale ?: minOf(
                    size.width / boundedMapWidth,
                    size.height / boundedMapHeight
                )
                withTransform({
                    translate(
                        left = (size.width - boundedMapWidth * resolvedFitScale) / 2f,
                        top = (size.height - boundedMapHeight * resolvedFitScale) / 2f
                    )
                    scale(resolvedFitScale, resolvedFitScale, pivot = Offset.Zero)
                }) {
                    drawIndividualMapFrame(
                        outerFrame = image,
                        outerFrameShadow = prepared.shadow,
                        boundedMapWidth = boundedMapWidth,
                        boundedMapHeight = boundedMapHeight
                    )
                }
            }
        }
    }
}

private fun publishIndividualMapPresentationState(
    state: IndividualMapPresentationState,
    onPresentationStateChanged: (IndividualMapPresentationState) -> Unit
) {
    val traceName = when (state) {
        IndividualMapPresentationState.SHELL -> "AprendizajeVial.map.shell"
        IndividualMapPresentationState.CONTENT_LOADING -> "AprendizajeVial.map.content.loading"
        IndividualMapPresentationState.CONTENT_READY -> "AprendizajeVial.map.content.ready"
        IndividualMapPresentationState.CONTENT_READY_WITH_FALLBACK ->
            "AprendizajeVial.map.content.ready_with_fallback"
    }
    Trace.beginSection(traceName)
    try {
        onPresentationStateChanged(state)
    } finally {
        Trace.endSection()
    }
}

private fun publishIndividualMapLayer(
    layer: IndividualMapLayer,
    onLayerStateChanged: (IndividualMapLayer) -> Unit
) {
    val traceName = when (layer) {
        IndividualMapLayer.FRAME -> "AprendizajeVial.map.frame"
        IndividualMapLayer.ROADS -> "AprendizajeVial.map.roads"
        IndividualMapLayer.CONSTRUCTIONS -> "AprendizajeVial.map.constructions"
    }
    Trace.beginSection(traceName)
    try {
        onLayerStateChanged(layer)
    } finally {
        Trace.endSection()
    }
}

@Composable
private fun rememberIndividualMapLayerAlpha(
    identity: IndividualMapRevealIdentity?,
    animationProfile: AnimationProfile
): Float {
    val alpha = remember(identity) {
        Animatable(if (identity == null) 1f else 0f)
    }
    val latestAnimationProfile = rememberUpdatedState(animationProfile)
    LaunchedEffect(identity) {
        val revealIdentity = identity
        if (revealIdentity == null) {
            alpha.snapTo(1f)
            return@LaunchedEffect
        }
        var firstReveal = true
        snapshotFlow { latestAnimationProfile.value }.collectLatest { profile ->
            val isInitialReveal = firstReveal
            val plan = if (isInitialReveal) {
                firstReveal = false
                IndividualMapRevealPolicy.plan(
                    profile = profile,
                    identity = revealIdentity
                )
            } else {
                IndividualMapRevealPolicy.retarget(
                    profile = profile,
                    identity = revealIdentity,
                    currentAlpha = alpha.value
                )
            }
            if (isInitialReveal) alpha.snapTo(plan.startAlpha)
            if (plan.isImmediate) {
                alpha.snapTo(plan.targetAlpha)
            } else {
                alpha.animateTo(
                    targetValue = plan.targetAlpha,
                    animationSpec = tween(plan.durationMillis)
                )
            }
        }
    }
    return alpha.value
}

@Composable
private fun rememberIndividualMapLayerResourceAlphas(
    layer: IndividualMapLayer,
    resourceKeys: Collection<String>,
    animationProfile: AnimationProfile
): Map<String, Float> {
    val ledger = remember(layer) { IndividualMapLayerRevealLedger(layer) }
    val alphas = remember(layer) {
        mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>()
    }
    val normalizedKeys = resourceKeys.distinct().sorted()

    LaunchedEffect(normalizedKeys, animationProfile) {
        val currentAlphas = alphas.mapValues { (_, alpha) -> alpha.value }
        val plans = ledger.reconcile(
            profile = animationProfile,
            resourceKeys = normalizedKeys,
            currentAlphas = currentAlphas
        )
        coroutineScope {
            plans.values.forEach { plan ->
                launch {
                    val alpha = alphas[plan.resourceKey] ?: Animatable(plan.startAlpha).also {
                        alphas[plan.resourceKey] = it
                    }
                    if (plan.shouldRestart) alpha.snapTo(plan.startAlpha)
                    if (plan.isImmediate) {
                        alpha.snapTo(plan.targetAlpha)
                    } else if (alpha.value < plan.targetAlpha) {
                        alpha.animateTo(
                            targetValue = plan.targetAlpha,
                            animationSpec = tween(plan.durationMillis)
                        )
                    }
                }
            }
        }
    }

    return normalizedKeys.associateWith { key ->
        alphas[key]?.value ?: if (animationProfile == AnimationProfile.OFF) 1f else 0f
    }
}

enum class IndividualMapChromeControlAnchor {
    BOTTOM_END
}

enum class IndividualMapChromeControlOwner {
    GUI_CHROME
}

data class IndividualMapChromeSpec(
    val musicToggleVisible: Boolean,
    val musicToggleAnchor: IndividualMapChromeControlAnchor =
        IndividualMapChromeControlAnchor.BOTTOM_END,
    val musicToggleOwner: IndividualMapChromeControlOwner =
        IndividualMapChromeControlOwner.GUI_CHROME,
    val musicToggleTag: String = "individual-map-music-toggle"
)

fun individualMapChromeSpec(showChrome: Boolean): IndividualMapChromeSpec =
    IndividualMapChromeSpec(musicToggleVisible = showChrome)

@Composable
private fun BoxScope.IndividualMapChrome(
    responsive: mx.tec.a01739511.aprendizajevial.ui.theme.AppResponsiveMetrics,
    onBack: () -> Unit,
    overallProgress: IndividualOverallProgress,
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    animationProfile: AnimationProfile,
    titleLayout: IndividualMapChromeLayout?,
    musicToggleAnchor: IndividualMapChromeControlAnchor,
    musicToggleOwner: IndividualMapChromeControlOwner,
    musicToggleTag: String
) {
    val chromeInset = responsive.chromeEdgeInset()
    val backButtonSize = if (responsive.isCompact) 44.dp else 58.dp
    val progressBadgeWidth = if (responsive.isCompact) 76.dp else 100.dp
    val sideGap = if (responsive.isCompact) 8.dp else 12.dp
    BoxWithConstraints(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(
                start = chromeInset,
                top = titleLayout?.titleTopInsetDp?.dp ?: chromeInset,
                end = chromeInset
            )
            .height(if (responsive.isCompact) 44.dp else 56.dp)
    ) {
        val titleMaxWidth = (
            maxWidth - (maxOf(backButtonSize, progressBadgeWidth) + sideGap) * 2f
        ).coerceAtLeast(160.dp)
        AdoBackButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
            buttonSize = backButtonSize,
            iconSize = if (responsive.isCompact) 26.dp else 34.dp
        )
        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = titleMaxWidth)
                .height(
                    titleLayout?.titleHeightDp?.dp
                        ?: if (responsive.isCompact) 40.dp else 52.dp
                ),
            shape = RoundedCornerShape(16.dp),
            color = AdoWhite.copy(alpha = .96f)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = if (responsive.isCompact) 12.dp else 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MAPA INDIVIDUAL",
                    color = AdoPurpleDeep,
                    fontSize = if (responsive.isCompact) 22.sp else 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IndividualMapOverallProgressBadge(
            progress = overallProgress,
            isCompact = responsive.isCompact,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
    if (musicToggleOwner == IndividualMapChromeControlOwner.GUI_CHROME) {
        Surface(
            modifier = Modifier
                .align(
                    when (musicToggleAnchor) {
                        IndividualMapChromeControlAnchor.BOTTOM_END -> Alignment.BottomEnd
                    }
                )
                .padding(
                    end = chromeInset,
                    bottom = chromeInset
                )
                .size(
                    width = responsive.utilityButtonSize,
                    height = responsive.utilityButtonSize * .82f
                )
                .testTag(musicToggleTag),
            shape = RoundedCornerShape(16.dp),
            color = AdoPurpleDeep.copy(alpha = .78f),
            border = BorderStroke(1.dp, AdoWhite.copy(alpha = .82f))
        ) {
            MusicToggleButton(
                musicEnabled = musicEnabled,
                onMusicToggle = onMusicToggle,
                animationProfile = animationProfile,
                modifier = Modifier.fillMaxSize(),
                iconSize = (responsive.utilityButtonSize.value * .44f)
                    .coerceIn(32f, 46f)
                    .dp
            )
        }
    }
}

@Composable
private fun IndividualMapOverallProgressBadge(
    progress: IndividualOverallProgress,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(
                width = if (isCompact) 76.dp else 100.dp,
                height = if (isCompact) 38.dp else 46.dp
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "Progreso general de niveles individuales"
                stateDescription = progress.approvedLevels.toString() + " de " +
                    progress.totalLevels + " niveles aprobados"
            }
            .testTag("individual-map-overall-progress"),
        shape = RoundedCornerShape(if (isCompact) 12.dp else 16.dp),
        color = AdoWhite.copy(alpha = .96f),
        border = BorderStroke(1.dp, AdoPurpleDeep.copy(alpha = .24f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 6.dp else 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(modifier = Modifier.size(if (isCompact) 16.dp else 22.dp)) {
                val strokeWidth = size.minDimension * .14f
                val inset = strokeWidth / 2f
                val arcSize = Size(
                    width = size.width - strokeWidth,
                    height = size.height - strokeWidth
                )
                val arcTopLeft = Offset(inset, inset)
                drawArc(
                    color = AdoPurpleLight.copy(alpha = .7f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )
                if (progress.fraction > 0f) {
                    drawArc(
                        color = AdoPurpleDeep,
                        startAngle = -90f,
                        sweepAngle = 360f * progress.fraction,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )
                }
            }
            Spacer(modifier = Modifier.width(if (isCompact) 5.dp else 7.dp))
            Text(
                text = progress.approvedLevels.toString() + "/" + progress.totalLevels,
                color = AdoPurpleDeep,
                fontSize = if (isCompact) 13.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IndividualMapContent(
    runtime: AppRuntime,
    taskScope: TaskScope? = null,
    animationProfile: AnimationProfile,
    modifier: Modifier = Modifier,
    rendererModeOverride: MapRendererMode? = null,
    baseMap: RoadMap,
    onRenderTransformChanged: (WorldMapLayerTransform) -> Unit = {},
    onGestureControllerChanged: (IndividualMapGestureController?) -> Unit = {},
    frameTileVariant: MapTileVariant,
    staticObjectsEnabled: Boolean = true,
    onContentReady: (usedOverviewFallback: Boolean) -> Unit = {},
    onMapImageReady: () -> Unit = {}
) {
    val context = LocalContext.current
    val rendererMode = remember(context, rendererModeOverride) {
        rendererModeOverride ?: MapRendererFeatureFlags.from(context).rendererMode
    }
    if (rendererMode == MapRendererMode.ILLUSTRATED) {
        IndividualMapIllustratedContent(
            runtime = runtime,
            animationProfile = animationProfile,
            modifier = modifier,
            onRenderTransformChanged = onRenderTransformChanged,
            onGestureControllerChanged = onGestureControllerChanged,
            frameTileVariant = frameTileVariant,
            onContentReady = onContentReady,
            onMapImageReady = onMapImageReady
        )
        return
    }
    val regionalRendererEnabled = rendererMode == MapRendererMode.REGIONAL
    val rasterRendererEnabled = rendererMode == MapRendererMode.RASTER
    var mapScale by remember { mutableFloatStateOf(1f) }
    var mapOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val gestureController = remember { IndividualMapGestureController() }
    LaunchedEffect(runtime.mapDiagnosticRecorder) {
        runtime.mapDiagnosticRecorder.gestureStateChanged(
            state = MapDiagnosticGestureState.FIT_BASELINE,
            timestampNanos = System.nanoTime()
        )
    }
    val regionSize = IndividualMapConfiguration.regionSize
    val tileViewportController: TileViewportController = remember {
        HysteresisTileViewportController()
    }
    val rasterTileSelectionController = remember {
        HysteresisRasterMapTileSelectionController()
    }
    val regionRepository = remember(runtime) {
        DefaultRoadMapRegionRepository(
            scheduler = runtime.taskScheduler,
            source = IndividualMapConfiguration.source(),
            cache = runtime.cacheFor<RoadMapRegion>(),
            taskScope = taskScope
        )
    }
    val prefetchCoordinator = remember(regionRepository) {
        RoadMapRegionPrefetchCoordinator(regionRepository)
    }
    val regionAssembler = remember {
        RoadMapRegionAssembler(
            columns = baseMap.columns,
            rows = baseMap.rows,
            routes = baseMap.routes
        )
    }
    val frameStore = remember(regionAssembler, rendererMode) {
        RoadMapFrameStore(
            fallbackFrame = baseMap,
            assembler = regionAssembler
        )
    }
    val prebuiltRoadTileSource = remember(context) {
        AssetBitmapWorldMapTileSource(
            assets = context.assets,
            bundleRoot = OfflineMapTileBundleRoots.ROADS
        )
    }
    val rasterTileStore = remember(frameTileVariant, prebuiltRoadTileSource) {
        RoadMapRasterTileStore(
            maxBytes = frameTileVariant.cacheByteBudget,
            prebuiltSource = prebuiltRoadTileSource
        )
    }
    val staticObjectsTileRuntime = remember(
        runtime,
        context,
        frameTileVariant,
        staticObjectsEnabled
    ) {
        if (!staticObjectsEnabled) {
            null
        } else {
            val residentKeys = StaticObjectsTileResidency.keys(
                grid = IndividualMapConfiguration.offlineTileGrid,
                mapVersion = IndividualMapConfiguration.mapManifest.mapVersion
            )
            val store = PinnedStaticObjectsTileStore<Bitmap>(
                maxBytes = StaticObjectsTileResidency.MAX_DECODED_BYTES,
                byteCost = { bitmap -> bitmap.allocationByteCount.toLong() },
                // Keep this as a bounded LRU. Pinning the entire generated
                // residency index would retain more decoded pixels than its
                // 96 MiB budget can hold.
                pinnedKeys = emptySet()
            )
            StaticObjectsTileRuntime(
                provider = StaticObjectsRasterTileProvider(
                    scheduler = runtime.taskScheduler,
                    store = store,
                    source = AssetBitmapWorldMapTileSource(
                        assets = context.assets,
                        bundleRoot = OfflineMapTileBundleRoots.STATIC_OBJECTS
                    )
                ),
                grid = IndividualMapConfiguration.offlineTileGrid,
                mapVersion = IndividualMapConfiguration.mapManifest.mapVersion,
                variant = frameTileVariant,
                residentKeys = residentKeys,
                releaseResources = store::clear
            )
        }
    }
    var rasterFrame by remember(rendererMode) {
        mutableStateOf(RasterMapFrame<Bitmap>(keys = emptyList(), tiles = emptyMap()))
    }
    var staticObjectsSnapshot by remember(staticObjectsTileRuntime) {
        mutableStateOf<StaticObjectsTileSnapshot<Bitmap>?>(null)
    }
    var loadedRegions by remember(regionRepository) {
        mutableStateOf<Map<MapRegionId, RoadMapRegion>>(emptyMap())
    }
    var visibleContentGeneration by remember(regionRepository) {
        mutableLongStateOf(0L)
    }
    DisposableEffect(regionRepository) {
        onDispose {
            prefetchCoordinator.close()
            regionRepository.close()
        }
    }
    DisposableEffect(rasterTileStore) {
        onDispose { rasterTileStore.close() }
    }
    DisposableEffect(staticObjectsTileRuntime) {
        onDispose { staticObjectsTileRuntime?.close() }
    }

    val cityMapWidth = baseMap.columns * RoadMapTileSize
    val cityMapHeight = baseMap.rows * RoadMapTileSize
    val boundedMapWidth = cityMapWidth + IndividualMapContainerPadding * 2f
    val boundedMapHeight = cityMapHeight + IndividualMapContainerPadding * 2f
    val cityOriginX = (boundedMapWidth - cityMapWidth) / 2f
    val cityOriginY = (boundedMapHeight - cityMapHeight) / 2f
    val deviceDensity = LocalDensity.current.density.toDouble()
    val viewportPolicy = remember(tileViewportController, regionSize) {
        IndividualMapViewportPolicy(
            mapDimensions = MapDimensions(baseMap.columns, baseMap.rows),
            regionSize = regionSize,
            boundedMapSize = MapPoint(
                x = boundedMapWidth.toDouble(),
                y = boundedMapHeight.toDouble()
            ),
            cityOrigin = MapPoint(
                x = cityOriginX.toDouble(),
                y = cityOriginY.toDouble()
            ),
            tileViewportController = tileViewportController,
            minimumScale = MinimumMapScale.toDouble(),
            maximumScale = INDIVIDUAL_MAP_MAXIMUM_SCALE
        )
    }
    val viewportState = if (viewportSize.width > 0 && viewportSize.height > 0) {
        viewportPolicy.resolve(
            device = MapDeviceViewportConfiguration.fromPixels(
                width = viewportSize.width,
                height = viewportSize.height,
                density = deviceDensity
            ),
            candidateTransform = MapViewport(
                scale = mapScale.toDouble(),
                translation = MapPoint(
                    x = mapOffset.x.toDouble(),
                    y = mapOffset.y.toDouble()
                )
            ),
            frame = frameStore.current()
        )
    } else {
        null
    }
    val fitScale = viewportState?.fitScale?.toFloat() ?: 1f
    val minimumMapScale = viewportState?.minimumScale?.toFloat() ?: MinimumMapScale
    val viewportLimits = viewportState?.limits
    val effectiveMapScale = viewportState?.transform?.scale?.toFloat()
        ?: mapScale.coerceIn(minimumMapScale, INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat())
    val renderedMapScale = viewportState?.transform?.scale?.toFloat()
        ?: mapScale.coerceIn(minimumMapScale, INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat())
    val renderedMapOffset = viewportState?.transform?.translation?.let { translation ->
        Offset(translation.x.toFloat(), translation.y.toFloat())
    } ?: mapOffset
    LaunchedEffect(viewportSize, minimumMapScale, fitScale, deviceDensity) {
        val constrainedTransform = viewportState?.transform
        mapScale = constrainedTransform?.scale?.toFloat() ?: effectiveMapScale
        mapOffset = constrainedTransform?.translation?.let { translation ->
            Offset(translation.x.toFloat(), translation.y.toFloat())
        } ?: Offset.Zero
    }
    val visibleRegionIds = if (regionalRendererEnabled) {
        viewportState?.visibleRegionIds.orEmpty()
    } else {
        emptyList()
    }
    val viewport = remember(frameStore, visibleRegionIds) {
        frameStore.beginViewport(visibleRegionIds)
    }
    val regionGridColumns = (baseMap.columns + regionSize.width - 1) / regionSize.width
    val regionGridRows = (baseMap.rows + regionSize.height - 1) / regionSize.height
    DisposableEffect(regionRepository, visibleRegionIds) {
        val subscriptions = visibleRegionIds.map { id ->
            regionRepository.observe(id) { state ->
                state.content?.let { region ->
                    if (id in visibleRegionIds && loadedRegions[id] !== region) {
                        loadedRegions = loadedRegions + (id to region)
                        visibleContentGeneration += 1L
                    }
                }

            }
        }
        onDispose {
            subscriptions.forEach { it.close() }
        }
    }
    DisposableEffect(prefetchCoordinator, visibleRegionIds) {
        val prefetchRegionIds = DefaultAdjacentMapRegionSelector.selectPreloadRegions(
            visibleRegions = visibleRegionIds,
            gridColumns = regionGridColumns,
            gridRows = regionGridRows
        )
        prefetchCoordinator.update(
            visibleRegions = visibleRegionIds,
            prefetchRegions = prefetchRegionIds
        )
        onDispose { }
    }
    val staticFrameRetainer = remember(frameStore) {
        StaticMapFrameRetainer(frameStore.current())
    }
    var renderedFrame by remember(staticFrameRetainer) {
        mutableStateOf(staticFrameRetainer.current())
    }
    LaunchedEffect(frameStore, viewport, visibleContentGeneration) {
        val regions = viewport.visibleRegionIds.mapNotNull { loadedRegions[it] }
        if (viewport.visibleRegionIds.isNotEmpty() &&
            regions.size == viewport.visibleRegionIds.size
        ) {
            val retainedRegions = loadedRegions.values.sortedWith(
                compareBy<RoadMapRegion> { it.id.row }.thenBy { it.id.column }
            )
            val assembledMap = withContext(Dispatchers.Default) {
                Trace.beginSection("AprendizajeVial.map.region-assembly")
                try {
                    regionAssembler.assemble(retainedRegions)
                } finally {
                    Trace.endSection()
                }
            }
            val publishedFrame = frameStore.publish(
                viewport = viewport,
                assembledMap = assembledMap,
                resourceRegionIds = loadedRegions.keys
            )
            staticFrameRetainer.update(publishedFrame)
            renderedFrame = staticFrameRetainer.current()
        }
    }
    val renderedMap = renderedFrame.map
    val regionalFrameCoversViewport = regionalRendererEnabled &&
        renderedFrame.quality == RoadMapFrameQuality.REGIONAL &&
        visibleRegionIds.isNotEmpty() &&
        visibleRegionIds.all { it in renderedFrame.resourceRegionIds }
    SideEffect {
        onRenderTransformChanged(
            WorldMapLayerTransform(
                scale = renderedMapScale.toDouble(),
                translation = MapPoint(
                    x = renderedMapOffset.x.toDouble(),
                    y = renderedMapOffset.y.toDouble()
                ),
                fitScale = fitScale.toDouble()
            )
        )
    }
    // Regional mode partitions the live vector geometry. Only the explicit
    // raster diagnostic mode is allowed to replace those vectors with tiles.
    val roadRasterizationEnabled = rasterRendererEnabled
    val rasterTileSpecs = if (roadRasterizationEnabled && viewportState != null) {
        rasterTileSelectionController.selectSpecs(
            worldBounds = viewportState.visibleCityWorldBounds,
            mapWidth = cityMapWidth.toInt(),
            mapHeight = cityMapHeight.toInt(),
            contentScale = (fitScale * effectiveMapScale).toDouble(),
            maximumLod = frameTileVariant.resolveMaximumLod(
                OfflineMapTileBundleRoots.MINIMUM_LOD,
                OfflineMapTileBundleRoots.MAXIMUM_LOD
            )
        )
    } else {
        emptyList()
    }
    val rasterTileKeys = rasterTileSpecs.map { it.key }
    LaunchedEffect(
        rasterTileKeys,
        roadRasterizationEnabled,
        visibleContentGeneration
    ) {
        if (!roadRasterizationEnabled || rasterTileKeys.isEmpty()) {
            rasterFrame = RasterMapFrame(keys = emptyList(), tiles = emptyMap())
            return@LaunchedEffect
        }
        val mapSnapshot = if (regionalRendererEnabled) baseMap else renderedMap
        val loadedTiles = withContext(Dispatchers.Default) {
            rasterTileKeys.associateWith { key ->
                Trace.beginSection("AprendizajeVial.map.raster-tile")
                try {
                    rasterTileStore.getOrRender(mapSnapshot, key)
                } finally {
                    Trace.endSection()
                }
            }
        }
        val nextGeneration = if (
            rasterFrame.keys == rasterTileKeys && rasterFrame.isComplete
        ) {
            rasterFrame.generation
        } else {
            rasterFrame.generation + 1L
        }
        rasterFrame = RasterMapFrame(
            keys = rasterTileKeys,
            tiles = loadedTiles,
            generation = nextGeneration
        )
    }
    val readyRasterTiles = rasterFrame.tiles.takeIf {
        roadRasterizationEnabled &&
            rasterTileKeys.isNotEmpty() &&
            rasterFrame.keys == rasterTileKeys &&
            rasterFrame.isComplete
    }
    LaunchedEffect(
        staticObjectsEnabled,
        staticObjectsTileRuntime,
        viewportState?.visibleCityWorldBounds,
        fitScale,
        effectiveMapScale
    ) {
        if (!staticObjectsEnabled) {
            staticObjectsSnapshot = null
            return@LaunchedEffect
        }
        val staticRuntime = staticObjectsTileRuntime ?: return@LaunchedEffect
        val visibleBounds = viewportState?.visibleCityWorldBounds
        if (visibleBounds == null) return@LaunchedEffect

        // Viewport bounds can change once per gesture frame. Debounce the
        // selection request so panning does not turn selection/prefetch into
        // a frame-bound workload; the current published tiles remain visible
        // until the new generation is ready.
        delay(48L)
        if (!isActive) return@LaunchedEffect

        var snapshot = withContext(Dispatchers.Default) {
            Trace.beginSection("AprendizajeVial.map.static-objects-selection")
            try {
                staticRuntime.update(
                    viewport = visibleBounds,
                    contentScale = (fitScale * effectiveMapScale).toDouble()
                )
            } finally {
                Trace.endSection()
            }
        }
        staticObjectsSnapshot = snapshot
        while (isActive && !snapshot.isSettled) {
            // This loop exists only while a selected generation is loading;
            // bitmap decoding stays on the scheduler's background workers.
            delay(64L)
            snapshot = withContext(Dispatchers.Default) {
                staticRuntime.update(
                    viewport = visibleBounds,
                    contentScale = (fitScale * effectiveMapScale).toDouble()
                )
            }
            staticObjectsSnapshot = snapshot
        }
    }
    val readyStaticObjects = staticObjectsSnapshot?.readyTiles?.takeIf {
        it.isNotEmpty()
    }
    val roadMapVersion = IndividualMapConfiguration.mapManifest.mapVersion
    val roadFrameResourceKey = "road-frame:$roadMapVersion"
    val roadResourceKeys = buildList {
        if (!regionalRendererEnabled) {
            add(roadFrameResourceKey)
        }
        readyRasterTiles?.keys
            ?.takeUnless { regionalRendererEnabled }
            ?.forEach { key ->
                add(IndividualMapRevealResourceKey.raster(key, roadMapVersion))
            }
    }
    val roadsResourceAlphas = rememberIndividualMapLayerResourceAlphas(
        layer = IndividualMapLayer.ROADS,
        resourceKeys = roadResourceKeys,
        animationProfile = animationProfile
    )
    val roadFrameAlpha = roadsResourceAlphas[roadFrameResourceKey]
        ?: if (animationProfile == AnimationProfile.OFF || regionalRendererEnabled) 1f else 0f
    val rasterRoadAlphas = readyRasterTiles?.keys?.associateWith { key ->
        val resourceKey = IndividualMapRevealResourceKey.raster(key, roadMapVersion)
        roadsResourceAlphas[resourceKey]
            ?: if (animationProfile == AnimationProfile.OFF || regionalRendererEnabled) 1f else 0f
    }.orEmpty()
    val staticObjectResourceKeys = readyStaticObjects?.keys.orEmpty().map(
        IndividualMapRevealResourceKey::staticObjects
    )
    val staticObjectResourceAlphas = rememberIndividualMapLayerResourceAlphas(
        layer = IndividualMapLayer.CONSTRUCTIONS,
        resourceKeys = staticObjectResourceKeys,
        animationProfile = animationProfile
    )
    val staticObjectsLayerAlphas = readyStaticObjects?.keys?.associateWith { key ->
        val resourceKey = IndividualMapRevealResourceKey.staticObjects(key)
        staticObjectResourceAlphas[resourceKey]
            ?: if (animationProfile == AnimationProfile.OFF) 1f else 0f
    }.orEmpty()
    val contentReady = when {
        rasterRendererEnabled -> readyRasterTiles != null
        regionalRendererEnabled -> regionalFrameCoversViewport
        else -> renderedMap.pieces.isNotEmpty()
    }
    LaunchedEffect(contentReady, viewportState != null) {
        if (contentReady && viewportState != null) onContentReady(false)
    }

    fun applyTransformGesture(centroid: Offset, pan: Offset, zoom: Float) {
        val state = when {
            abs(zoom - 1f) > .001f && (pan.x != 0f || pan.y != 0f) ->
                MapDiagnosticGestureState.ZOOM_PAN_ALTERNATING
            zoom > 1.001f -> MapDiagnosticGestureState.ZOOM_IN_GRADUAL
            zoom < .999f -> MapDiagnosticGestureState.ZOOM_OUT_GRADUAL
            mapScale <= 1.25f -> MapDiagnosticGestureState.PAN_LOW
            mapScale <= 3.5f -> MapDiagnosticGestureState.PAN_MEDIUM
            else -> MapDiagnosticGestureState.PAN_HIGH
        }
        Trace.beginSection("AprendizajeVial.map.gesture.$state")
        try {
            runtime.mapDiagnosticRecorder.gestureStateChanged(
                state = state,
                timestampNanos = System.nanoTime()
            )
        } finally {
            Trace.endSection()
        }
        val oldScale = mapScale.coerceIn(
            minimumMapScale,
            INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat()
        )
        val newScale = (oldScale * zoom).coerceIn(
            minimumMapScale,
            INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat()
        )
        val appliedZoom = newScale / oldScale
        val viewportCenter = Offset(
            x = viewportSize.width / 2f,
            y = viewportSize.height / 2f
        )
        val focalPoint = centroid - viewportCenter

        // graphicsLayer scales around the viewport center. Keep the world
        // point under the centroid stable while the scale changes.
        val transform = MapViewport(
            scale = oldScale.toDouble(),
            translation = MapPoint(
                x = mapOffset.x.toDouble(),
                y = mapOffset.y.toDouble()
            )
        )
        val screenFocus = MapPoint(
            x = focalPoint.x.toDouble(),
            y = focalPoint.y.toDouble()
        )
        val worldFocus = transform.worldPointFor(screenFocus)
        val zoomedTransform = transform.zoomAround(
            worldFocus = worldFocus,
            screenFocus = screenFocus,
            zoomFactor = appliedZoom.toDouble()
        )
        val candidateTransform = zoomedTransform.pannedBy(
            MapPoint(x = pan.x.toDouble(), y = pan.y.toDouble())
        )
        val constrainedTransform = viewportLimits?.let {
            candidateTransform.constrainedBy(it)
        }
        mapScale = constrainedTransform?.scale?.toFloat() ?: newScale
        mapOffset = constrainedTransform?.translation?.let { translation ->
            Offset(translation.x.toFloat(), translation.y.toFloat())
        } ?: Offset.Zero
    }

    fun applyScrollGesture(scroll: Float) {
        val zoom = if (scroll < 0f) 1.08f else .92f
        val newScale = (mapScale * zoom)
            .coerceIn(minimumMapScale, INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat())
        val transform = MapViewport(
            scale = newScale.toDouble(),
            translation = MapPoint(
                x = mapOffset.x.toDouble(),
                y = mapOffset.y.toDouble()
            )
        )
        val constrainedTransform = viewportLimits?.let {
            transform.constrainedBy(it)
        }
        mapScale = constrainedTransform?.scale?.toFloat() ?: newScale
        mapOffset = constrainedTransform?.translation?.let { translation ->
            Offset(translation.x.toFloat(), translation.y.toFloat())
        } ?: Offset.Zero
    }

    gestureController.onTransformGesture = ::applyTransformGesture
    gestureController.onScrollGesture = ::applyScrollGesture
    SideEffect {
        onGestureControllerChanged(gestureController)
    }
    DisposableEffect(gestureController) {
        onDispose {
            gestureController.clear()
            onGestureControllerChanged(null)
        }
    }

    if (viewportState == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("individual-map-viewport-not-ready")
                .onSizeChanged { viewportSize = it }
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("individual-map-content-viewport")
            .onSizeChanged { viewportSize = it }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("individual-map-synchronized-transform")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(
                        if (rasterRendererEnabled) {
                            if (readyRasterTiles != null) {
                                "individual-map-content-ready"
                            } else {
                                "individual-map-content-loading"
                            }
                        } else if (contentReady) {
                            "individual-map-content-ready"
                        } else {
                            "individual-map-content-loading"
                        }
                    )
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("individual-map-roads-ready")
                ) {
                    withTransform({
                        translate(
                            left = (size.width - boundedMapWidth * fitScale) / 2f,
                            top = (size.height - boundedMapHeight * fitScale) / 2f
                        )
                        scale(fitScale, fitScale, pivot = Offset.Zero)
                    }) {
                        drawIndividualMapRoads(
                            renderedMap = baseMap,
                            cityOriginX = cityOriginX,
                            cityOriginY = cityOriginY,
                            rasterTiles = readyRasterTiles,
                            rasterTileAlphas = rasterRoadAlphas,
                            fallbackRoadAlpha = roadFrameAlpha
                        )
                    }
                }
                if (readyStaticObjects != null) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("individual-map-static-objects-ready")
                    ) {
                        withTransform({
                            translate(
                                left = (size.width - boundedMapWidth * fitScale) / 2f,
                                top = (size.height - boundedMapHeight * fitScale) / 2f
                            )
                            scale(fitScale, fitScale, pivot = Offset.Zero)
                        }) {
                            withTransform({
                                translate(left = cityOriginX, top = cityOriginY)
                            }) {
                                clipRect(
                                    left = 0f,
                                    top = 0f,
                                    right = cityMapWidth,
                                    bottom = cityMapHeight
                                ) {
                                    drawStaticObjectsTiles(
                                        tiles = readyStaticObjects,
                                        grid = IndividualMapConfiguration.offlineTileGrid,
                                        alphas = staticObjectsLayerAlphas
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

    }
}

/** Renders the standalone city illustration from visible, prebuilt image tiles. */
@Composable
private fun IndividualMapIllustratedContent(
    runtime: AppRuntime,
    animationProfile: AnimationProfile,
    modifier: Modifier,
    onRenderTransformChanged: (WorldMapLayerTransform) -> Unit,
    onGestureControllerChanged: (IndividualMapGestureController?) -> Unit,
    frameTileVariant: MapTileVariant,
    onContentReady: (usedOverviewFallback: Boolean) -> Unit,
    onMapImageReady: () -> Unit
) {
    val context = LocalContext.current
    val dimensions = IndividualMapConfiguration.mapDimensions
    val cityMapWidth = dimensions.width * RoadMapTileSize
    val cityMapHeight = dimensions.height * RoadMapTileSize
    val boundedMapWidth = cityMapWidth + IndividualMapContainerPadding * 2f
    val boundedMapHeight = cityMapHeight + IndividualMapContainerPadding * 2f
    val cityOriginX = IndividualMapContainerPadding
    val cityOriginY = IndividualMapContainerPadding
    var mapScale by remember { mutableFloatStateOf(1f) }
    var mapOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var gestureInProgress by remember { mutableStateOf(false) }
    var scrollInteractionGeneration by remember { mutableLongStateOf(0L) }
    val deviceDensity = LocalDensity.current.density.toDouble()
    val gestureController = remember { IndividualMapGestureController() }
    val tileViewportController: TileViewportController = remember {
        HysteresisTileViewportController()
    }
    val tileCache = remember(frameTileVariant) {
        LruMapTileCache<Bitmap>(frameTileVariant.cacheByteBudget) { bitmap ->
            bitmap.allocationByteCount.toLong()
        }
    }
    val tileRuntime = remember(runtime, context, frameTileVariant, tileCache) {
        IllustratedMapTileRuntime(
            provider = PrebuiltWorldMapTileProvider(
                scheduler = runtime.taskScheduler,
                store = MapTileCacheWorldMapTileStore(tileCache),
                source = AssetBitmapWorldMapTileSource(
                    assets = context.assets,
                    bundleRoot = IllustratedMapTileBundle.ROOT,
                    fileExtension = IllustratedMapTileBundle.FILE_EXTENSION
                )
            ),
            grid = IndividualMapConfiguration.illustratedTileGrid,
            mapVersion = IllustratedMapTileBundle.MAP_VERSION,
            variant = frameTileVariant,
            releaseResources = tileCache::clear
        )
    }
    var tileSnapshot by remember(tileRuntime) {
        mutableStateOf<IllustratedMapTileSnapshot<Bitmap>?>(null)
    }
    var visibleTilesSettled by remember(tileRuntime) { mutableStateOf(false) }
    var visibleTilesUseOverviewFallback by remember(tileRuntime) {
        mutableStateOf(false)
    }
    var overviewBitmap by remember(tileRuntime) { mutableStateOf<Bitmap?>(null) }
    var preparedIllustratedFrame by remember(tileRuntime) {
        mutableStateOf<PreparedIndividualMapFrame?>(null)
    }
    val bitmapPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            isDither = true
        }
    }
    val tileBitmapPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            isDither = true
        }
    }
    val frameShadowPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            alpha = IndividualMapFrameShadowAlpha
            isFilterBitmap = true
            colorFilter = PorterDuffColorFilter(
                AndroidColor.BLACK,
                PorterDuff.Mode.SRC_IN
            )
        }
    }
    DisposableEffect(tileRuntime) {
        onDispose { tileRuntime.close() }
    }

    LaunchedEffect(tileRuntime, context) {
        coroutineScope {
            val frame = async(Dispatchers.IO) {
                prepareIndividualMapFrame(context)
            }
            overviewBitmap = withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inScaled = false
                }
                context.assets.open(IllustratedMapTileBundle.OVERVIEW_ASSET).use { input ->
                    requireNotNull(BitmapFactory.decodeStream(input, null, options)) {
                        "The packaged illustrated-map overview could not be decoded."
                    }
                }
            }
            preparedIllustratedFrame = frame.await()
        }
    }
    LaunchedEffect(overviewBitmap != null) {
        if (overviewBitmap != null) onMapImageReady()
    }

    LaunchedEffect(runtime.mapDiagnosticRecorder) {
        runtime.mapDiagnosticRecorder.gestureStateChanged(
            state = MapDiagnosticGestureState.FIT_BASELINE,
            timestampNanos = System.nanoTime()
        )
    }

    val viewportPolicy = remember(dimensions, tileViewportController) {
        IndividualMapViewportPolicy(
            mapDimensions = dimensions,
            regionSize = IndividualMapConfiguration.regionSize,
            boundedMapSize = MapPoint(
                x = boundedMapWidth.toDouble(),
                y = boundedMapHeight.toDouble()
            ),
            cityOrigin = MapPoint(cityOriginX.toDouble(), cityOriginY.toDouble()),
            tileViewportController = tileViewportController,
            minimumScale = MinimumMapScale.toDouble(),
            maximumScale = INDIVIDUAL_MAP_MAXIMUM_SCALE
        )
    }
    val emptyViewportFrame = remember(dimensions) {
        StaticMapFrame(
            map = RoadMap(
                columns = dimensions.width,
                rows = dimensions.height,
                pieces = emptyList()
            ),
            quality = RoadMapFrameQuality.FALLBACK
        )
    }
    val viewportState = if (viewportSize.width > 0 && viewportSize.height > 0) {
        viewportPolicy.resolve(
            device = MapDeviceViewportConfiguration.fromPixels(
                width = viewportSize.width,
                height = viewportSize.height,
                density = deviceDensity
            ),
            candidateTransform = MapViewport(
                scale = mapScale.toDouble(),
                translation = MapPoint(mapOffset.x.toDouble(), mapOffset.y.toDouble())
            ),
            frame = emptyViewportFrame
        )
    } else {
        null
    }
    val fitScale = viewportState?.fitScale?.toFloat() ?: 1f
    val minimumMapScale = viewportState?.minimumScale?.toFloat() ?: MinimumMapScale
    val viewportLimits = viewportState?.limits
    val effectiveMapScale = viewportState?.transform?.scale?.toFloat()
        ?: mapScale.coerceIn(minimumMapScale, INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat())
    val renderedMapScale = effectiveMapScale
    val renderedMapOffset = viewportState?.transform?.translation?.let { translation ->
        Offset(translation.x.toFloat(), translation.y.toFloat())
    } ?: mapOffset
    LaunchedEffect(viewportSize, fitScale, minimumMapScale, deviceDensity) {
        val constrainedTransform = viewportState?.transform
        mapScale = constrainedTransform?.scale?.toFloat() ?: effectiveMapScale
        mapOffset = constrainedTransform?.translation?.let { translation ->
            Offset(translation.x.toFloat(), translation.y.toFloat())
        } ?: Offset.Zero
    }

    SideEffect {
        onRenderTransformChanged(
            WorldMapLayerTransform(
                scale = renderedMapScale.toDouble(),
                translation = MapPoint(
                    renderedMapOffset.x.toDouble(),
                    renderedMapOffset.y.toDouble()
                ),
                fitScale = fitScale.toDouble()
            )
        )
    }

    fun applyTransformGesture(centroid: Offset, pan: Offset, zoom: Float) {
        val state = when {
            abs(zoom - 1f) > .001f && (pan.x != 0f || pan.y != 0f) ->
                MapDiagnosticGestureState.ZOOM_PAN_ALTERNATING
            zoom > 1.001f -> MapDiagnosticGestureState.ZOOM_IN_GRADUAL
            zoom < .999f -> MapDiagnosticGestureState.ZOOM_OUT_GRADUAL
            mapScale <= 1.25f -> MapDiagnosticGestureState.PAN_LOW
            mapScale <= 3.5f -> MapDiagnosticGestureState.PAN_MEDIUM
            else -> MapDiagnosticGestureState.PAN_HIGH
        }
        runtime.mapDiagnosticRecorder.gestureStateChanged(
            state = state,
            timestampNanos = System.nanoTime()
        )
        val oldScale = mapScale.coerceIn(
            minimumMapScale,
            INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat()
        )
        val newScale = (oldScale * zoom).coerceIn(
            minimumMapScale,
            INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat()
        )
        val viewportCenter = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
        val focalPoint = centroid - viewportCenter
        val transform = MapViewport(
            scale = oldScale.toDouble(),
            translation = MapPoint(mapOffset.x.toDouble(), mapOffset.y.toDouble())
        )
        val screenFocus = MapPoint(focalPoint.x.toDouble(), focalPoint.y.toDouble())
        val worldFocus = transform.worldPointFor(screenFocus)
        val candidateTransform = transform.zoomAround(
            worldFocus = worldFocus,
            screenFocus = screenFocus,
            zoomFactor = (newScale / oldScale).toDouble()
        ).pannedBy(MapPoint(pan.x.toDouble(), pan.y.toDouble()))
        val constrainedTransform = viewportLimits?.let(candidateTransform::constrainedBy)
        mapScale = constrainedTransform?.scale?.toFloat() ?: newScale
        mapOffset = constrainedTransform?.translation?.let { translation ->
            Offset(translation.x.toFloat(), translation.y.toFloat())
        } ?: Offset.Zero
    }

    fun applyScrollGesture(scroll: Float) {
        scrollInteractionGeneration += 1L
        val nextScale = (mapScale * if (scroll < 0f) 1.08f else .92f)
            .coerceIn(minimumMapScale, INDIVIDUAL_MAP_MAXIMUM_SCALE.toFloat())
        val candidateTransform = MapViewport(
            scale = nextScale.toDouble(),
            translation = MapPoint(mapOffset.x.toDouble(), mapOffset.y.toDouble())
        )
        val constrainedTransform = viewportLimits?.let(candidateTransform::constrainedBy)
        mapScale = constrainedTransform?.scale?.toFloat() ?: nextScale
        mapOffset = constrainedTransform?.translation?.let { translation ->
            Offset(translation.x.toFloat(), translation.y.toFloat())
        } ?: Offset.Zero
    }

    gestureController.onTransformGesture = ::applyTransformGesture
    gestureController.onScrollGesture = ::applyScrollGesture
    gestureController.onInteractionChanged = { active -> gestureInProgress = active }
    SideEffect { onGestureControllerChanged(gestureController) }
    DisposableEffect(gestureController) {
        onDispose {
            gestureController.clear()
            onGestureControllerChanged(null)
        }
    }

    val visibleBounds = viewportState?.visibleCityWorldBounds
    val contentScale = (fitScale * effectiveMapScale).toDouble()
    LaunchedEffect(scrollInteractionGeneration) {
        if (scrollInteractionGeneration == 0L) return@LaunchedEffect
        gestureController.finishInteraction()
    }
    LaunchedEffect(tileRuntime, visibleBounds, contentScale, gestureInProgress) {
        if (gestureInProgress) return@LaunchedEffect
        val bounds = visibleBounds ?: return@LaunchedEffect
        var candidate = withContext(Dispatchers.Default) {
            tileRuntime.update(bounds, contentScale)
        }
        while (isActive) {
            val publication = resolveIllustratedMapViewportPublication(
                previousCompleteSnapshot = tileSnapshot,
                candidate = candidate
            )
            if (publication != null) {
                tileSnapshot = publication.snapshot
                visibleTilesSettled = true
                visibleTilesUseOverviewFallback = publication.usesOverviewFallback
                break
            }
            if (candidate.isSettled) break
            delay(64L)
            candidate = withContext(Dispatchers.Default) {
                tileRuntime.update(bounds, contentScale)
            }
        }
    }
    val illustrationReady = overviewBitmap != null && preparedIllustratedFrame != null
    val illustrationRevealIdentity = if (overviewBitmap != null) {
        IndividualMapRevealIdentity(
            layer = IndividualMapLayer.ROADS,
            generation = 0L,
            resourceKey = "illustrated-map-${IllustratedMapTileBundle.MAP_VERSION}"
        )
    } else {
        null
    }
    val illustratedMapAlpha = rememberIndividualMapLayerAlpha(
        identity = illustrationRevealIdentity,
        animationProfile = animationProfile
    )
    val illustratedFrameRevealIdentity = preparedIllustratedFrame?.let { prepared ->
        IndividualMapRevealIdentity(
            layer = IndividualMapLayer.FRAME,
            generation = 0L,
            resourceKey = "illustrated-map-frame-${System.identityHashCode(prepared.frame)}"
        )
    }
    val illustratedFrameAlpha = rememberIndividualMapLayerAlpha(
        identity = illustratedFrameRevealIdentity,
        animationProfile = animationProfile
    )
    val mapResourcesReady = illustrationReady &&
        viewportState != null &&
        (tileSnapshot?.isComplete == true || visibleTilesSettled) &&
        illustratedMapAlpha >= 1f
    LaunchedEffect(mapResourcesReady, visibleTilesUseOverviewFallback) {
        if (mapResourcesReady) onContentReady(visibleTilesUseOverviewFallback)
    }

    if (viewportState == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("individual-map-viewport-not-ready")
                .onSizeChanged { viewportSize = it }
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("individual-map-content-viewport")
            .onSizeChanged { viewportSize = it }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = illustratedMapAlpha }
                .testTag(
                    if (illustrationReady) {
                        "individual-map-content-ready"
                    } else {
                        "individual-map-content-loading"
                    }
                )
                .testTag("individual-map-illustrated-tiles")
        ) {
            withTransform({
                translate(
                    left = (size.width - boundedMapWidth * fitScale) / 2f,
                    top = (size.height - boundedMapHeight * fitScale) / 2f
                )
                scale(fitScale, fitScale, pivot = Offset.Zero)
            }) {
                drawRect(
                    color = RoadMapContainerColor,
                    size = Size(boundedMapWidth, boundedMapHeight)
                )
                if (overviewBitmap != null) {
                    overviewBitmap?.let { overview ->
                        drawIllustratedMapBitmap(
                            bitmap = overview,
                            destination = RectF(
                                cityOriginX,
                                cityOriginY,
                                cityOriginX + cityMapWidth,
                                cityOriginY + cityMapHeight
                            ),
                            paint = bitmapPaint
                        )
                    }
                    withTransform({ translate(left = cityOriginX, top = cityOriginY) }) {
                        clipRect(
                            left = 0f,
                            top = 0f,
                            right = cityMapWidth,
                            bottom = cityMapHeight
                        ) {
                            tileSnapshot?.let { snapshot ->
                                drawStaticObjectsTiles(
                                    tiles = snapshot.readyTiles,
                                    grid = IndividualMapConfiguration.illustratedTileGrid,
                                    paint = tileBitmapPaint
                                )
                            }
                        }
                    }
                }
            }
        }
        preparedIllustratedFrame?.let { prepared ->
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = illustratedFrameAlpha }
                    .testTag("individual-map-illustrated-frame")
            ) {
                withTransform({
                    translate(
                        left = (size.width - boundedMapWidth * fitScale) / 2f,
                        top = (size.height - boundedMapHeight * fitScale) / 2f
                    )
                    scale(fitScale, fitScale, pivot = Offset.Zero)
                }) {
                    drawIndividualMapFrameShadow(
                        shadow = prepared.shadow,
                        boundedMapWidth = boundedMapWidth,
                        boundedMapHeight = boundedMapHeight,
                        paint = frameShadowPaint
                    )
                    drawIllustratedMapBitmap(
                        bitmap = prepared.frame,
                        destination = RectF(
                            0f,
                            0f,
                            boundedMapWidth,
                            boundedMapHeight
                        ),
                        paint = bitmapPaint
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIllustratedMapBitmap(
    bitmap: Bitmap,
    destination: RectF,
    paint: AndroidPaint
) {
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawBitmap(bitmap, null, destination, paint)
    }
}

/**
 * Draws the complete map surface as one centered component. The container is
 * meadow-green throughout; unoccupied space is intentionally left unpainted by
 * the road renderer so that the road geometry controls the only non-background
 * pixels.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIndividualMapContainer(
    renderedMap: RoadMap,
    outerFrame: ImageBitmap,
    outerFrameShadow: IndividualMapFrameShadow,
    cityOriginX: Float,
    cityOriginY: Float,
    boundedMapWidth: Float,
    boundedMapHeight: Float,
    rasterTiles: Map<RasterMapTileKey, Bitmap>? = null
) {
    drawIndividualMapFrame(
        outerFrame = outerFrame,
        outerFrameShadow = outerFrameShadow,
        boundedMapWidth = boundedMapWidth,
        boundedMapHeight = boundedMapHeight
    )
    drawIndividualMapRoads(
        renderedMap = renderedMap,
        cityOriginX = cityOriginX,
        cityOriginY = cityOriginY,
        rasterTiles = rasterTiles
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIndividualMapFrame(
    outerFrame: ImageBitmap,
    outerFrameShadow: IndividualMapFrameShadow,
    boundedMapWidth: Float,
    boundedMapHeight: Float
) {
    drawRect(
        color = RoadMapContainerColor,
        size = Size(boundedMapWidth, boundedMapHeight)
    )
    clipRect(
        left = 0f,
        top = 0f,
        right = boundedMapWidth,
        bottom = boundedMapHeight
    ) {
        drawIndividualMapFrameShadow(
            shadow = outerFrameShadow,
            boundedMapWidth = boundedMapWidth,
            boundedMapHeight = boundedMapHeight
        )
        drawImage(
            image = outerFrame,
            dstSize = androidx.compose.ui.unit.IntSize(
                boundedMapWidth.toInt(),
                boundedMapHeight.toInt()
            )
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIndividualMapRoads(
    renderedMap: RoadMap,
    cityOriginX: Float,
    cityOriginY: Float,
    rasterTiles: Map<RasterMapTileKey, Bitmap>? = null,
    rasterTileAlphas: Map<RasterMapTileKey, Float> = emptyMap(),
    fallbackRoadAlpha: Float = 1f
) {
    Trace.beginSection("AprendizajeVial.map.render")
    try {
        withTransform({
            translate(left = cityOriginX, top = cityOriginY)
        }) {
            clipRect(
                left = 0f,
                top = 0f,
                right = renderedMap.columns * RoadMapTileSize,
                bottom = renderedMap.rows * RoadMapTileSize
            ) {
                val revealRasterOverRetainedRoads = rasterTiles != null &&
                    rasterTileAlphas.values.any { it < 1f }
                if (rasterTiles == null || revealRasterOverRetainedRoads) {
                    drawRoadMapAtAlpha(
                        alpha = fallbackRoadAlpha,
                        bounds = RectF(
                            0f,
                            0f,
                            renderedMap.columns * RoadMapTileSize,
                            renderedMap.rows * RoadMapTileSize
                        )
                    ) {
                        drawRoadMap(renderedMap)
                    }
                }
                if (rasterTiles != null) {
                    drawRasterMapTiles(
                        tiles = rasterTiles,
                        mapWidth = (renderedMap.columns * RoadMapTileSize).toInt(),
                        mapHeight = (renderedMap.rows * RoadMapTileSize).toInt(),
                        alphas = rasterTileAlphas
                    )
                }
            }
        }
    } finally {
        Trace.endSection()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoadMapAtAlpha(
    alpha: Float,
    bounds: RectF,
    draw: () -> Unit
) {
    val normalizedAlpha = alpha.coerceIn(0f, 1f)
    if (normalizedAlpha <= 0f) return
    if (normalizedAlpha >= 1f) {
        draw()
        return
    }

    drawIntoCanvas { canvas ->
        val layerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (normalizedAlpha * 255f).roundToInt()
        }
        val saveCount = canvas.nativeCanvas.saveLayer(bounds, layerPaint)
        draw()
        canvas.nativeCanvas.restoreToCount(saveCount)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRasterMapTiles(
    tiles: Map<RasterMapTileKey, Bitmap>,
    mapWidth: Int,
    mapHeight: Int,
    alphas: Map<RasterMapTileKey, Float>
) {
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }
    drawIntoCanvas { canvas ->
        tiles.forEach { (key, bitmap) ->
            paint.alpha = (alphas[key] ?: 1f).coerceIn(0f, 1f)
                .let { (it * 255f).roundToInt() }
            val spec = RasterMapTileSelection.specFor(key)
            val sourceBounds = RasterMapTileSelection.PrebuiltRoadTile.sourceBounds(
                key = key,
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                mapWidth = mapWidth,
                mapHeight = mapHeight
            )
            canvas.nativeCanvas.drawBitmap(
                bitmap,
                Rect(
                    sourceBounds.left,
                    sourceBounds.top,
                    sourceBounds.right,
                    sourceBounds.bottom
                ),
                RectF(
                    spec.worldLeft.toFloat(),
                    spec.worldTop.toFloat(),
                    minOf(spec.worldLeft + spec.worldSize, mapWidth.toDouble()).toFloat(),
                    minOf(spec.worldTop + spec.worldSize, mapHeight.toDouble()).toFloat()
                ),
                paint
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStaticObjectsTiles(
    tiles: Map<MapTileKey, Bitmap>,
    grid: WorldTileGrid,
    alphas: Map<MapTileKey, Float> = emptyMap(),
    paint: AndroidPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }
) {
    drawIntoCanvas { canvas ->
        tiles.forEach { (key, bitmap) ->
            paint.alpha = (alphas[key] ?: 1f).coerceIn(0f, 1f)
                .let { (it * 255f).roundToInt() }
            val destination = StaticObjectsTilePlacement.destinationFor(
                key = key,
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                grid = grid
            )
            canvas.nativeCanvas.drawBitmap(
                bitmap,
                null,
                RectF(
                    destination.left.toFloat(),
                    destination.top.toFloat(),
                    destination.right.toFloat(),
                    destination.bottom.toFloat()
                ),
                paint
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIndividualMapFrameShadow(
    shadow: IndividualMapFrameShadow,
    boundedMapWidth: Float,
    boundedMapHeight: Float,
    paint: AndroidPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        alpha = IndividualMapFrameShadowAlpha
        isFilterBitmap = true
        colorFilter = PorterDuffColorFilter(
            AndroidColor.BLACK,
            PorterDuff.Mode.SRC_IN
        )
    }
) {
    val scaleX = boundedMapWidth / shadow.sourceWidth.toFloat()
    val scaleY = boundedMapHeight / shadow.sourceHeight.toFloat()
    val destination = RectF(
        shadow.offsetX * scaleX,
        (shadow.offsetY + IndividualMapFrameShadowOffsetYPx) * scaleY,
        (shadow.offsetX + shadow.bitmap.width) * scaleX,
        (shadow.offsetY + shadow.bitmap.height + IndividualMapFrameShadowOffsetYPx) * scaleY
    )
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawBitmap(
            shadow.bitmap,
            null,
            destination,
            paint
        )
    }
}
