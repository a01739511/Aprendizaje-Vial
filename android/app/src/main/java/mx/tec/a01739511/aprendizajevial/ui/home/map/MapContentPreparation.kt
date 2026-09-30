package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState

/** Supplies map content without owning the source or its heavy resources. */
fun interface MapContentSource<in Request, out Content> {
    fun prepare(request: Request): Content
}

/** Public preparation boundary shared by map content implementations. */
interface MapContentPreparer<Request, Content> : AutoCloseable {
    val state: ResourceState<Content>

    fun prepare(
        request: Request,
        priority: TaskPriority = TaskPriority.VISIBLE
    ): TaskHandle<Content>

    fun observe(listener: (ResourceState<Content>) -> Unit): AutoCloseable

    fun cancel(): Boolean

    override fun close()
}

/** Schedules one latest map-content preparation through the app scheduler. */
class ScheduledMapContentPreparer<Request, Content>(
    private val scheduler: AppTaskScheduler,
    private val source: MapContentSource<Request, Content>,
    private val taskKey: TaskKey
) : MapContentPreparer<Request, Content> {
    private val stateLock = Any()
    private val observers = CopyOnWriteArrayList<(ResourceState<Content>) -> Unit>()
    private val requestSequence = AtomicLong()
    private val closed = AtomicBoolean()
    private val scope = scheduler.createScope()

    private var currentState: ResourceState<Content> = ResourceState.Idle
    private var currentTask: TaskHandle<Content>? = null
    private var pendingRequest: PendingRequest<Content>? = null

    override val state: ResourceState<Content>
        get() = synchronized(stateLock) { currentState }

    override fun prepare(
        request: Request,
        priority: TaskPriority
    ): TaskHandle<Content> {
        val pending = synchronized(stateLock) {
            check(!closed.get()) { "Map content preparation is closed." }

            val next = PendingRequest(
                version = requestSequence.incrementAndGet(),
                stateBeforeRequest = currentState
            )
            pendingRequest = next
            currentState = ResourceState.Loading(currentState.content)
            next
        }
        notifyObservers(state)

        val task = try {
            scheduler.submit(
                key = taskKey,
                priority = priority,
                scope = scope
            ) {
                source.prepare(request)
            }
        } catch (error: Throwable) {
            publishIfCurrent(
                version = pending.version,
                nextState = ResourceState.Failed(
                    error = error,
                    content = pending.stateBeforeRequest.content
                )
            )
            throw error
        }

        task.onComplete { result ->
            val nextState = when (result) {
                is TaskResult.Success -> ResourceState.Ready(result.value)
                is TaskResult.Failure -> ResourceState.Failed(
                    error = result.error,
                    content = pending.stateBeforeRequest.content
                )
                TaskResult.Cancelled -> stateAfterCancellation(pending.stateBeforeRequest)
            }
            publishIfCurrent(pending.version, nextState)
        }

        synchronized(stateLock) {
            if (closed.get() || pendingRequest?.version != pending.version) {
                task.cancel()
            } else {
                currentTask = task
            }
        }
        return task
    }

    override fun observe(listener: (ResourceState<Content>) -> Unit): AutoCloseable {
        observers += listener
        listener(state)
        return AutoCloseable { observers.remove(listener) }
    }

    override fun cancel(): Boolean {
        val task = synchronized(stateLock) { currentTask }
        return task?.cancel() == true
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        scope.cancel()
        synchronized(stateLock) {
            currentTask = null
            pendingRequest = null
        }
        observers.clear()
    }

    private fun publishIfCurrent(
        version: Long,
        nextState: ResourceState<Content>
    ) {
        val shouldPublish = synchronized(stateLock) {
            if (closed.get() || pendingRequest?.version != version) {
                false
            } else {
                currentState = nextState
                currentTask = null
                pendingRequest = null
                true
            }
        }
        if (shouldPublish) notifyObservers(nextState)
    }

    private fun notifyObservers(nextState: ResourceState<Content>) {
        observers.forEach { it(nextState) }
    }

    private fun stateAfterCancellation(
        stateBeforeRequest: ResourceState<Content>
    ): ResourceState<Content> = when (stateBeforeRequest) {
        ResourceState.Idle -> ResourceState.Idle
        is ResourceState.Loading -> ResourceState.Loading(stateBeforeRequest.content)
        is ResourceState.Ready -> stateBeforeRequest
        is ResourceState.Failed -> stateBeforeRequest
    }

    private data class PendingRequest<Content>(
        val version: Long,
        val stateBeforeRequest: ResourceState<Content>
    )
}
