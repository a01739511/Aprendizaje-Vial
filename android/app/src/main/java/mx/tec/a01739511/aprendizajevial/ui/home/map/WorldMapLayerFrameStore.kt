package mx.tec.a01739511.aprendizajevial.ui.home.map

data class WorldMapLayerTransform(
    val fitScale: Double,
    val scale: Double,
    val translation: MapPoint
) {
    init {
        require(fitScale.isFinite() && fitScale > 0.0) {
            "World fit scale must be finite and positive."
        }
        require(scale.isFinite() && scale > 0.0) {
            "World scale must be finite and positive."
        }
    }
}

data class WorldMapLayerSnapshot<out F : Any, out R : Any>(
    val viewport: MapWorldBounds,
    val transform: WorldMapLayerTransform,
    val frame: F,
    val roads: R,
    val generation: Long = 0L
)

/** Publishes frame and roads atomically under one world transform. */
class WorldMapLayerFrameStore<F : Any, R : Any>(
    initial: WorldMapLayerSnapshot<F, R>
) {
    private var currentSnapshot = initial
    private var nextGeneration = initial.generation
    private var pending: PendingSnapshot<F, R>? = null

    @Synchronized
    fun current(): WorldMapLayerSnapshot<F, R> = currentSnapshot

    @Synchronized
    fun begin(
        viewport: MapWorldBounds,
        transform: WorldMapLayerTransform
    ): Long {
        val generation = ++nextGeneration
        pending = PendingSnapshot(
            generation = generation,
            viewport = viewport,
            transform = transform
        )
        return generation
    }

    @Synchronized
    fun publishFrame(generation: Long, frame: F) {
        val candidate = pending?.takeIf { it.generation == generation }
            ?: return
        pending = candidate.copy(frame = frame)
        publishIfComplete()
    }

    @Synchronized
    fun publishRoads(generation: Long, roads: R) {
        val candidate = pending?.takeIf { it.generation == generation }
            ?: return
        pending = candidate.copy(roads = roads)
        publishIfComplete()
    }

    private fun publishIfComplete() {
        val candidate = pending ?: return
        val frame = candidate.frame ?: return
        val roads = candidate.roads ?: return
        currentSnapshot = WorldMapLayerSnapshot(
            viewport = candidate.viewport,
            transform = candidate.transform,
            frame = frame,
            roads = roads,
            generation = candidate.generation
        )
        pending = null
    }

    private data class PendingSnapshot<F : Any, R : Any>(
        val generation: Long,
        val viewport: MapWorldBounds,
        val transform: WorldMapLayerTransform,
        val frame: F? = null,
        val roads: R? = null
    )
}
