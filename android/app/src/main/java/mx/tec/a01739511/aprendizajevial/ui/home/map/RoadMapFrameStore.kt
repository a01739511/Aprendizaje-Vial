package mx.tec.a01739511.aprendizajevial.ui.home.map

enum class RoadMapFrameQuality {
    FALLBACK,
    REGIONAL
}

data class StaticMapFrame(
    val map: RoadMap,
    val quality: RoadMapFrameQuality,
    val viewport: RoadMapViewport? = null,
    val resourceRegionIds: List<MapRegionId> = emptyList()
)

/** Transform applied by the presentation layer without rebuilding the static map. */
data class StaticMapTransform(
    val scale: Float,
    val translationX: Float,
    val translationY: Float
)

data class StaticMapPresentation(
    val frame: StaticMapFrame,
    val transform: StaticMapTransform
)

/** Mutable presentation content rendered independently from the static city frame. */
sealed interface DynamicMapOverlay {
    data class SelectedRoute(val routeId: String) : DynamicMapOverlay {
        init {
            require(routeId.isNotBlank()) { "A selected route id cannot be blank." }
        }
    }
}

data class DynamicMapPresentation(
    val static: StaticMapPresentation,
    val overlay: DynamicMapOverlay
) {
    val frame: StaticMapFrame
        get() = static.frame

    val transform: StaticMapTransform
        get() = static.transform
}

/** Retains the vector frame while Compose/GraphicsLayer changes only its transform. */
class StaticMapFrameRetainer(initialFrame: StaticMapFrame) {
    private var frame = initialFrame

    fun current(): StaticMapFrame = frame

    fun present(transform: StaticMapTransform): StaticMapPresentation =
        StaticMapPresentation(frame = frame, transform = transform)

    fun present(
        transform: StaticMapTransform,
        overlay: DynamicMapOverlay
    ): DynamicMapPresentation = DynamicMapPresentation(
        static = present(transform),
        overlay = overlay
    )

    fun update(frame: StaticMapFrame) {
        this.frame = frame
    }
}

/** Source-compatible name retained for existing vector renderer callers. */
typealias RoadMapFrame = StaticMapFrame

/** Immutable identity of the viewport for which a frame was assembled. */
data class RoadMapViewport(
    val generation: Long,
    val visibleRegionIds: List<MapRegionId>
)

/** Keeps the last complete frame visible while regional content is loading. */
class RoadMapFrameStore(
    fallbackFrame: RoadMap,
    private val assembler: RoadMapRegionAssembler
) {
    private val lock = Any()
    private var currentFrame = StaticMapFrame(
        map = fallbackFrame,
        quality = RoadMapFrameQuality.FALLBACK
    )
    private var currentViewport = RoadMapViewport(
        generation = 0L,
        visibleRegionIds = emptyList()
    )

    fun current(): StaticMapFrame = synchronized(lock) { currentFrame }

    /** Starts a new immutable viewport generation when the visible regions change. */
    fun beginViewport(visibleRegionIds: Collection<MapRegionId>): RoadMapViewport =
        synchronized(lock) {
            val normalizedIds = normalize(visibleRegionIds)
            if (normalizedIds != currentViewport.visibleRegionIds) {
                currentViewport = RoadMapViewport(
                    generation = currentViewport.generation + 1L,
                    visibleRegionIds = normalizedIds
                )
            }
            currentViewport
        }

    /** Publishes a complete frame only if its viewport generation is still current. */
    fun publish(
        viewport: RoadMapViewport,
        assembledMap: RoadMap,
        resourceRegionIds: Collection<MapRegionId> = viewport.visibleRegionIds
    ): StaticMapFrame = synchronized(lock) {
        if (viewport == currentViewport && viewport.visibleRegionIds.isNotEmpty()) {
            currentFrame = StaticMapFrame(
                map = assembledMap,
                quality = RoadMapFrameQuality.REGIONAL,
                viewport = viewport,
                resourceRegionIds = resourceRegionIds.distinct()
                    .sortedWith(compareBy<MapRegionId> { it.row }.thenBy { it.column })
            )
        }
        currentFrame
    }

    fun update(
        visibleRegionIds: Collection<MapRegionId>,
        loadedRegions: Map<MapRegionId, RoadMapRegion>
    ): StaticMapFrame = synchronized(lock) {
        val viewport = beginViewport(visibleRegionIds)
        val distinctVisibleIds = viewport.visibleRegionIds
        if (distinctVisibleIds.isEmpty()) return@synchronized currentFrame

        val visibleRegions = distinctVisibleIds.mapNotNull { loadedRegions[it] }
        if (visibleRegions.size == distinctVisibleIds.size) {
            val assembledMap = assembler.assemble(visibleRegions)
            if (viewport == currentViewport) {
                currentFrame = StaticMapFrame(
                    map = assembledMap,
                    quality = RoadMapFrameQuality.REGIONAL,
                    viewport = viewport,
                    resourceRegionIds = distinctVisibleIds
                )
            }
        }
        currentFrame
    }

    private fun normalize(ids: Collection<MapRegionId>): List<MapRegionId> =
        ids.distinct().sortedWith(compareBy<MapRegionId> { it.row }.thenBy { it.column })
}
