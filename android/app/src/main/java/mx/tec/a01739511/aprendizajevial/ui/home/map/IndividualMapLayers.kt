package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.graphics.Bitmap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope

/** Independently publishable map layers. Future layers remain opt-in. */
enum class IndividualMapLayer {
    FRAME,
    ROADS,
    CONSTRUCTIONS
}

/** Immutable bitmap shadow prepared away from the Compose UI path. */
data class IndividualMapFrameShadow(
    val bitmap: Bitmap,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val offsetX: Int,
    val offsetY: Int
)

/** Immutable frame result published to the map compositor. */
data class PreparedIndividualMapFrame(
    val frame: Bitmap,
    val shadow: IndividualMapFrameShadow
)

/** Public async boundary used to release map layers independently. */
interface IndividualMapLayerLoader : AutoCloseable {
    fun start(
        onFrameReady: (PreparedIndividualMapFrame) -> Unit,
        onRoadsReady: (RoadMap) -> Unit,
        onFailure: (IndividualMapLayer, Throwable) -> Unit
    )

    override fun close()
}

/** Schedules frame/shadow preparation first and the immutable road source second. */
class ScheduledIndividualMapLayerLoader(
    private val scheduler: AppTaskScheduler,
    private val frameSource: () -> PreparedIndividualMapFrame,
    private val roadsSource: () -> RoadMap,
    taskScope: TaskScope? = null
) : IndividualMapLayerLoader {
    private val closed = AtomicBoolean()
    private val started = AtomicBoolean()
    private val handles = CopyOnWriteArrayList<TaskHandle<*>>()
    private val ownsScope = taskScope == null
    private val scope = taskScope ?: scheduler.createScope()

    override fun start(
        onFrameReady: (PreparedIndividualMapFrame) -> Unit,
        onRoadsReady: (RoadMap) -> Unit,
        onFailure: (IndividualMapLayer, Throwable) -> Unit
    ) {
        check(started.compareAndSet(false, true)) {
            "An individual-map layer loader can only be started once."
        }
        if (closed.get()) return

        val frameTask = try {
            scheduler.submit(
                key = TaskKey("individual-map-layer:frame"),
                priority = TaskPriority.VISIBLE,
                scope = scope,
                work = frameSource
            )
        } catch (error: Throwable) {
            onFailure(IndividualMapLayer.FRAME, error)
            return
        }
        handles += frameTask
        frameTask.onComplete { result ->
            if (closed.get()) return@onComplete
            when (result) {
                is TaskResult.Success -> {
                    onFrameReady(result.value)
                    scheduleRoads(onRoadsReady, onFailure)
                }
                is TaskResult.Failure -> onFailure(IndividualMapLayer.FRAME, result.error)
                TaskResult.Cancelled -> Unit
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        handles.forEach { it.cancel() }
        handles.clear()
        if (ownsScope) scope.cancel()
    }

    private fun scheduleRoads(
        onRoadsReady: (RoadMap) -> Unit,
        onFailure: (IndividualMapLayer, Throwable) -> Unit
    ) {
        if (closed.get()) return
        val roadsTask = try {
            scheduler.submit(
                key = TaskKey("individual-map-layer:roads"),
                priority = TaskPriority.VISIBLE,
                scope = scope,
                work = roadsSource
            )
        } catch (error: Throwable) {
            onFailure(IndividualMapLayer.ROADS, error)
            return
        }
        handles += roadsTask
        roadsTask.onComplete { result ->
            if (closed.get()) return@onComplete
            when (result) {
                is TaskResult.Success -> onRoadsReady(result.value)
                is TaskResult.Failure -> onFailure(IndividualMapLayer.ROADS, result.error)
                TaskResult.Cancelled -> Unit
            }
        }
    }
}
