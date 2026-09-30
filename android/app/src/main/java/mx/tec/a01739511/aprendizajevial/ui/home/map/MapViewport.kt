package mx.tec.a01739511.aprendizajevial.ui.home.map

/** Point in the map's world or screen coordinate space. */
data class MapPoint(
    val x: Double,
    val y: Double
)

/** Real screen-space bounds that the playable map must cover. */
data class MapViewportLimits(
    val viewportSize: MapPoint,
    val mapSize: MapPoint,
    val minimumScale: Double,
    val maximumScale: Double
) {
    init {
        require(viewportSize.x.isFinite() && viewportSize.x > 0.0) {
            "viewport width must be finite and positive."
        }
        require(viewportSize.y.isFinite() && viewportSize.y > 0.0) {
            "viewport height must be finite and positive."
        }
        require(mapSize.x.isFinite() && mapSize.x > 0.0) {
            "map width must be finite and positive."
        }
        require(mapSize.y.isFinite() && mapSize.y > 0.0) {
            "map height must be finite and positive."
        }
        require(minimumScale.isFinite() && minimumScale > 0.0) {
            "minimumScale must be finite and positive."
        }
        require(maximumScale.isFinite() && maximumScale >= minimumScale) {
            "maximumScale must be finite and at least minimumScale."
        }
    }
}

/** Pure map transform used by interaction code independently of Compose. */
data class MapViewport(
    val scale: Double,
    val translation: MapPoint
) {
    init {
        require(scale.isFinite() && scale > 0.0) {
            "scale must be finite and positive."
        }
    }

    fun screenPointFor(worldPoint: MapPoint): MapPoint = MapPoint(
        x = worldPoint.x * scale + translation.x,
        y = worldPoint.y * scale + translation.y
    )

    fun worldPointFor(screenPoint: MapPoint): MapPoint = MapPoint(
        x = (screenPoint.x - translation.x) / scale,
        y = (screenPoint.y - translation.y) / scale
    )

    /** Applies a screen-space pan without scaling the finger delta. */
    fun pannedBy(screenDelta: MapPoint): MapViewport = copy(
        translation = MapPoint(
            x = translation.x + screenDelta.x,
            y = translation.y + screenDelta.y
        )
    )

    fun zoomAround(
        worldFocus: MapPoint,
        screenFocus: MapPoint,
        zoomFactor: Double
    ): MapViewport {
        require(zoomFactor.isFinite() && zoomFactor > 0.0) {
            "zoomFactor must be finite and positive."
        }
        val newScale = scale * zoomFactor
        val newTranslation = MapPoint(
            x = screenFocus.x - worldFocus.x * newScale,
            y = screenFocus.y - worldFocus.y * newScale
        )
        return MapViewport(
            scale = newScale,
            translation = newTranslation
        )
    }

    /** Clamps scale and translation so the complete playable map covers the screen. */
    fun constrainedBy(limits: MapViewportLimits): MapViewport {
        val constrainedScale = scale.coerceIn(limits.minimumScale, limits.maximumScale)
        val viewportCenterX = limits.viewportSize.x / 2.0
        val viewportCenterY = limits.viewportSize.y / 2.0
        val mapLeft = (limits.viewportSize.x - limits.mapSize.x) / 2.0
        val mapTop = (limits.viewportSize.y - limits.mapSize.y) / 2.0
        val mapRight = mapLeft + limits.mapSize.x
        val mapBottom = mapTop + limits.mapSize.y

        val minTranslationX = limits.viewportSize.x - viewportCenterX -
            (mapRight - viewportCenterX) * constrainedScale
        val maxTranslationX = -viewportCenterX -
            (mapLeft - viewportCenterX) * constrainedScale
        val minTranslationY = limits.viewportSize.y - viewportCenterY -
            (mapBottom - viewportCenterY) * constrainedScale
        val maxTranslationY = -viewportCenterY -
            (mapTop - viewportCenterY) * constrainedScale

        return MapViewport(
            scale = constrainedScale,
            translation = MapPoint(
                x = clampToRange(translation.x, minTranslationX, maxTranslationX),
                y = clampToRange(translation.y, minTranslationY, maxTranslationY)
            )
        )
    }

    private fun clampToRange(value: Double, minimum: Double, maximum: Double): Double =
        if (minimum <= maximum) value.coerceIn(minimum, maximum) else (minimum + maximum) / 2.0
}
