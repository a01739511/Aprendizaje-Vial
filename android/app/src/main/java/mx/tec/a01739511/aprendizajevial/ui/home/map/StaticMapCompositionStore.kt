package mx.tec.a01739511.aprendizajevial.ui.home.map

enum class StaticMapCompositionStage {
    BASE,
    FRAME,
    ROADS,
    OBJECTS,
    FINAL
}

data class StaticMapCompositionSnapshot<out F : Any, out R : Any, out O : Any>(
    val stage: StaticMapCompositionStage,
    val viewport: MapWorldBounds,
    val transform: WorldMapLayerTransform,
    val frame: F,
    val roads: R? = null,
    val objects: O? = null,
    val generation: Long = 0L
)

/** Progressively publishes valid static layers without exposing partial finals. */
class StaticMapCompositionStore<F : Any, R : Any, O : Any>(
    initial: StaticMapCompositionSnapshot<F, R, O>
) {
    private var currentSnapshot = initial
    private var nextGeneration = initial.generation
    private var pending: PendingComposition<F, R, O>? = null

    @Synchronized
    fun current(): StaticMapCompositionSnapshot<F, R, O> = currentSnapshot

    @Synchronized
    fun begin(viewport: MapWorldBounds, transform: WorldMapLayerTransform): Long {
        val generation = ++nextGeneration
        pending = PendingComposition(
            generation = generation,
            viewport = viewport,
            transform = transform
        )
        return generation
    }

    @Synchronized
    fun publishFrame(generation: Long, frame: F) {
        val candidate = pending?.takeIf { it.generation == generation } ?: return
        pending = candidate.copy(frame = frame)
        publishProgress()
    }

    @Synchronized
    fun publishRoads(generation: Long, roads: R) {
        val candidate = pending?.takeIf { it.generation == generation } ?: return
        pending = candidate.copy(roads = roads)
        publishProgress()
    }

    @Synchronized
    fun publishObjects(generation: Long, objects: O) {
        val candidate = pending?.takeIf { it.generation == generation } ?: return
        pending = candidate.copy(objects = objects)
        publishProgress()
    }

    @Synchronized
    fun publishFinal(generation: Long) {
        val candidate = pending?.takeIf { it.generation == generation } ?: return
        val frame = candidate.frame ?: return
        val roads = candidate.roads ?: return
        val objects = candidate.objects ?: return
        currentSnapshot = StaticMapCompositionSnapshot(
            stage = StaticMapCompositionStage.FINAL,
            viewport = candidate.viewport,
            transform = candidate.transform,
            frame = frame,
            roads = roads,
            objects = objects,
            generation = generation
        )
        pending = null
    }

    private fun publishProgress() {
        // A complete composition is the fallback for a new viewport. Do not
        // replace it with a cross-generation partial whose layers could be
        // spatially incompatible while the next area is still loading.
        if (currentSnapshot.stage == StaticMapCompositionStage.FINAL) return
        val candidate = pending ?: return
        val frame = candidate.frame ?: return
        val roads = candidate.roads
        val objects = candidate.objects.takeIf { roads != null }
        val stage = when {
            roads == null -> StaticMapCompositionStage.FRAME
            objects == null -> StaticMapCompositionStage.ROADS
            else -> StaticMapCompositionStage.OBJECTS
        }
        currentSnapshot = StaticMapCompositionSnapshot(
            stage = stage,
            viewport = candidate.viewport,
            transform = candidate.transform,
            frame = frame,
            roads = roads,
            objects = objects,
            generation = candidate.generation
        )
    }

    private data class PendingComposition<F : Any, R : Any, O : Any>(
        val generation: Long,
        val viewport: MapWorldBounds,
        val transform: WorldMapLayerTransform,
        val frame: F? = null,
        val roads: R? = null,
        val objects: O? = null
    )
}
