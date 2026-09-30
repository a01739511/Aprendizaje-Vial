package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression

/** Geometry shared by the marker renderer and the map's screen-space hit-test. */
data class IndividualMapOverlayGeometry(
    val viewportSize: MapPoint,
    val boundedMapSize: MapPoint,
    val cityOrigin: MapPoint
) {
    init {
        require(viewportSize.x.isFinite() && viewportSize.x > 0.0) {
            "Viewport width must be finite and positive."
        }
        require(viewportSize.y.isFinite() && viewportSize.y > 0.0) {
            "Viewport height must be finite and positive."
        }
        require(boundedMapSize.x.isFinite() && boundedMapSize.x > 0.0) {
            "Bounded map width must be finite and positive."
        }
        require(boundedMapSize.y.isFinite() && boundedMapSize.y > 0.0) {
            "Bounded map height must be finite and positive."
        }
        require(cityOrigin.x.isFinite() && cityOrigin.y.isFinite()) {
            "City origin must be finite."
        }
    }

    /** Converts a city-world coordinate through the exact map viewport transform. */
    fun screenPointForWorld(
        worldPoint: MapPoint,
        transform: WorldMapLayerTransform
    ): MapPoint {
        val fitOrigin = fitOrigin(transform.fitScale)
        val fittedPoint = MapPoint(
            x = fitOrigin.x + (cityOrigin.x + worldPoint.x) * transform.fitScale,
            y = fitOrigin.y + (cityOrigin.y + worldPoint.y) * transform.fitScale
        )
        val viewportCenter = viewportCenter()
        return MapPoint(
            x = viewportCenter.x + transform.translation.x +
                (fittedPoint.x - viewportCenter.x) * transform.scale,
            y = viewportCenter.y + transform.translation.y +
                (fittedPoint.y - viewportCenter.y) * transform.scale
        )
    }

    /** Converts a screen coordinate back to the city-world coordinate system. */
    fun worldPointForScreen(
        screenPoint: MapPoint,
        transform: WorldMapLayerTransform
    ): MapPoint {
        val viewportCenter = viewportCenter()
        val fittedPoint = MapPoint(
            x = (screenPoint.x - viewportCenter.x - transform.translation.x) /
                transform.scale + viewportCenter.x,
            y = (screenPoint.y - viewportCenter.y - transform.translation.y) /
                transform.scale + viewportCenter.y
        )
        val fitOrigin = fitOrigin(transform.fitScale)
        return MapPoint(
            x = (fittedPoint.x - fitOrigin.x) / transform.fitScale - cityOrigin.x,
            y = (fittedPoint.y - fitOrigin.y) / transform.fitScale - cityOrigin.y
        )
    }

    private fun viewportCenter(): MapPoint = MapPoint(
        x = viewportSize.x / 2.0,
        y = viewportSize.y / 2.0
    )

    private fun fitOrigin(fitScale: Double): MapPoint = MapPoint(
        x = (viewportSize.x - boundedMapSize.x * fitScale) / 2.0,
        y = (viewportSize.y - boundedMapSize.y * fitScale) / 2.0
    )
}

/** One marker in city-world units; its radius scales with the map transform. */
data class IndividualMapPlaceMarker(
    val placeId: String,
    val worldCenter: MapPoint,
    val worldRadius: Double,
    val isUnlocked: Boolean
)

/** World-space Paint sizing shared by the marker renderer and projection tests. */
internal object IndividualMapPlaceMarkerLabelSizing {
    const val TEXT_SIZE_TO_DIAMETER_RATIO = 0.24f

    fun paintTextSizeForWorldDiameter(worldDiameter: Double): Float =
        (worldDiameter * TEXT_SIZE_TO_DIAMETER_RATIO).toFloat()
}

/** Public map contract for place marker layout and interaction. */
class IndividualMapPlaceOverlay(
    private val progression: IndividualPlaceProgression,
    val geometry: IndividualMapOverlayGeometry
) {
    fun markers(
        worldRadius: Double = DEFAULT_MARKER_RADIUS_WORLD
    ): List<IndividualMapPlaceMarker> {
        require(worldRadius.isFinite() && worldRadius > 0.0) {
            "Marker radius must be finite and positive."
        }
        return progression.manifest.places.map { place ->
            IndividualMapPlaceMarker(
                placeId = place.placeId,
                worldCenter = MapPoint(
                    x = place.bounds.x + place.bounds.width / 2.0,
                    y = place.bounds.y + place.bounds.height / 2.0
                ),
                worldRadius = worldRadius,
                isUnlocked = progression.isPlaceUnlocked(place.placeId)
            )
        }
    }

    /** Returns the place under the touch after converting it to map world coordinates. */
    fun hitTest(
        screenPoint: MapPoint,
        transform: WorldMapLayerTransform,
        worldRadius: Double = DEFAULT_MARKER_RADIUS_WORLD
    ): String? {
        require(worldRadius.isFinite() && worldRadius > 0.0) {
            "Marker hit radius must be finite and positive."
        }
        val worldPoint = geometry.worldPointForScreen(screenPoint, transform)
        val hitRadiusSquared = worldRadius * worldRadius
        return progression.manifest.places
            .firstOrNull { place ->
                if (!progression.isPlaceUnlocked(place.placeId)) {
                    false
                } else {
                    val centerX = place.bounds.x + place.bounds.width / 2.0
                    val centerY = place.bounds.y + place.bounds.height / 2.0
                    val deltaX = worldPoint.x - centerX
                    val deltaY = worldPoint.y - centerY
                    deltaX * deltaX + deltaY * deltaY <= hitRadiusSquared
                }
            }
            ?.placeId
    }

    companion object {
        val DEFAULT_MARKER_RADIUS_WORLD: Double =
            RoadMapTileSize.toDouble() / 4.0 * MARKER_DIAMETER_SCALE

        private const val MARKER_DIAMETER_SCALE = 2.25
    }
}
