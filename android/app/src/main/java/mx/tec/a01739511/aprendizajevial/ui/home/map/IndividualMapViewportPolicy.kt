package mx.tec.a01739511.aprendizajevial.ui.home.map

import kotlin.math.ceil
import kotlin.math.floor

internal const val INDIVIDUAL_MAP_MAXIMUM_SCALE = 8.0

data class MapDeviceViewportConfiguration(
    val widthDp: Double,
    val heightDp: Double,
    val density: Double
) {
    init {
        require(widthDp.isFinite() && widthDp > 0.0) { "Viewport width must be positive." }
        require(heightDp.isFinite() && heightDp > 0.0) { "Viewport height must be positive." }
        require(density.isFinite() && density > 0.0) { "Viewport density must be positive." }
    }

    val viewportSizePixels: MapPoint = MapPoint(
        x = widthDp * density,
        y = heightDp * density
    )

    companion object {
        fun fromPixels(width: Int, height: Int, density: Double): MapDeviceViewportConfiguration {
            require(width > 0) { "Viewport width must be positive." }
            require(height > 0) { "Viewport height must be positive." }
            require(density.isFinite() && density > 0.0) { "Viewport density must be positive." }
            return MapDeviceViewportConfiguration(
                widthDp = width / density,
                heightDp = height / density,
                density = density
            )
        }
    }
}

data class MapScreenBounds(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double
) {
    fun covers(viewportSize: MapPoint): Boolean =
        left <= 0.0 && top <= 0.0 &&
            right >= viewportSize.x && bottom >= viewportSize.y
}

data class IndividualMapViewportState(
    val frame: StaticMapFrame,
    val transform: MapViewport,
    val visibleRegionIds: List<MapRegionId>,
    val visibleCityWorldBounds: MapWorldBounds,
    val fitScale: Double,
    val minimumScale: Double,
    val limits: MapViewportLimits,
    val mapBoundsOnScreen: MapScreenBounds
) {
    val hasValidFirstFrame: Boolean
        get() = frame.map.pieces.isNotEmpty()
}

/** Shared viewport policy for phone and tablet map surfaces. */
class IndividualMapViewportPolicy(
    private val mapDimensions: MapDimensions,
    private val regionSize: RegionSize,
    private val boundedMapSize: MapPoint,
    private val cityOrigin: MapPoint,
    private val tileViewportController: TileViewportController = DefaultTileViewportController,
    private val minimumScale: Double = 1.0,
    private val maximumScale: Double = INDIVIDUAL_MAP_MAXIMUM_SCALE
) {
    init {
        require(boundedMapSize.x > 0.0 && boundedMapSize.y > 0.0) {
            "Bounded map size must be positive."
        }
        require(minimumScale > 0.0 && maximumScale >= minimumScale) {
            "Map scale range is invalid."
        }
    }

    fun resolve(
        device: MapDeviceViewportConfiguration,
        candidateTransform: MapViewport,
        frame: StaticMapFrame
    ): IndividualMapViewportState {
        val viewportSize = device.viewportSizePixels
        val fitScale = minOf(
            viewportSize.x / boundedMapSize.x,
            viewportSize.y / boundedMapSize.y
        )
        val fittedMapSize = MapPoint(
            x = boundedMapSize.x * fitScale,
            y = boundedMapSize.y * fitScale
        )
        val effectiveMinimumScale = maxOf(
            minimumScale,
            viewportSize.x / fittedMapSize.x,
            viewportSize.y / fittedMapSize.y
        )
        val limits = MapViewportLimits(
            viewportSize = viewportSize,
            mapSize = fittedMapSize,
            minimumScale = effectiveMinimumScale,
            maximumScale = maximumScale
        )
        val transform = candidateTransform.constrainedBy(limits)
        val visibleCityWorldBounds = cityWorldBoundsFor(
            viewportSize = viewportSize,
            transform = transform,
            fitScale = fitScale
        )
        val gridViewport = gridViewportFor(visibleCityWorldBounds)

        return IndividualMapViewportState(
            frame = frame,
            transform = transform,
            visibleRegionIds = tileViewportController.selectTiles(
                viewport = gridViewport,
                mapDimensions = mapDimensions,
                regionSize = regionSize
            ),
            visibleCityWorldBounds = visibleCityWorldBounds,
            fitScale = fitScale,
            minimumScale = effectiveMinimumScale,
            limits = limits,
            mapBoundsOnScreen = screenBounds(viewportSize, fittedMapSize, transform)
        )
    }

    private fun cityWorldBoundsFor(
        viewportSize: MapPoint,
        transform: MapViewport,
        fitScale: Double
    ): MapWorldBounds {
        val centerX = viewportSize.x / 2.0
        val centerY = viewportSize.y / 2.0
        val boundedLeft = (viewportSize.x - boundedMapSize.x * fitScale) / 2.0
        val boundedTop = (viewportSize.y - boundedMapSize.y * fitScale) / 2.0

        fun worldX(screenX: Double): Double =
            ((((screenX - centerX - transform.translation.x) / transform.scale) +
                centerX - boundedLeft) / fitScale) - cityOrigin.x

        fun worldY(screenY: Double): Double =
            ((((screenY - centerY - transform.translation.y) / transform.scale) +
                centerY - boundedTop) / fitScale) - cityOrigin.y

        return MapWorldBounds(
            left = minOf(worldX(0.0), worldX(viewportSize.x)),
            top = minOf(worldY(0.0), worldY(viewportSize.y)),
            right = maxOf(worldX(0.0), worldX(viewportSize.x)),
            bottom = maxOf(worldY(0.0), worldY(viewportSize.y))
        )
    }

    private fun gridViewportFor(worldBounds: MapWorldBounds): GridViewport {
        val left = floor(worldBounds.left / RoadMapTileSize).toInt()
        val right = ceil(worldBounds.right / RoadMapTileSize).toInt()
        val top = floor(worldBounds.top / RoadMapTileSize).toInt()
        val bottom = ceil(worldBounds.bottom / RoadMapTileSize).toInt()
        return GridViewport(
            left = left,
            top = top,
            right = maxOf(left + 1, right),
            bottom = maxOf(top + 1, bottom)
        )
    }

    private fun screenBounds(
        viewportSize: MapPoint,
        fittedMapSize: MapPoint,
        transform: MapViewport
    ): MapScreenBounds {
        val centerX = viewportSize.x / 2.0
        val centerY = viewportSize.y / 2.0
        val mapLeft = (viewportSize.x - fittedMapSize.x) / 2.0
        val mapTop = (viewportSize.y - fittedMapSize.y) / 2.0
        return MapScreenBounds(
            left = centerX + transform.translation.x +
                (mapLeft - centerX) * transform.scale,
            top = centerY + transform.translation.y +
                (mapTop - centerY) * transform.scale,
            right = centerX + transform.translation.x +
                (mapLeft + fittedMapSize.x - centerX) * transform.scale,
            bottom = centerY + transform.translation.y +
                (mapTop + fittedMapSize.y - centerY) * transform.scale
        )
    }
}
