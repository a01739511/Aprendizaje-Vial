package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/** Public boundary for requesting and observing prepared road-map content. */
interface RoadMapContentAdapter : AutoCloseable {
    fun request(
        mapKey: String,
        priority: TaskPriority = TaskPriority.VISIBLE
    ): ResourceState<RoadMap>

    fun state(mapKey: String): ResourceState<RoadMap>

    fun observe(
        mapKey: String,
        listener: (ResourceState<RoadMap>) -> Unit
    ): AutoCloseable

    override fun close()
}

/** Connects map preparation to the shared resource cache. */
class DefaultRoadMapContentAdapter(
    private val preparer: MapContentPreparer<String, RoadMap>,
    private val cache: ResourceCache<RoadMap>
) : RoadMapContentAdapter {
    private val lock = Any()
    private val observers = mutableMapOf<CacheKey, CopyOnWriteArrayList<(ResourceState<RoadMap>) -> Unit>>()
    private val states = mutableMapOf<CacheKey, ResourceState<RoadMap>>()
    private val requestSequence = AtomicLong()
    private var activeRequest: ActiveRequest? = null
    private var closed = false

    override fun request(mapKey: String, priority: TaskPriority): ResourceState<RoadMap> {
        val key = cacheKey(mapKey)
        val cached = cache.get(key)
        if (cached != null) {
            val previousTask = synchronized(lock) {
                check(!closed) { "Road-map content adapter is closed." }
                val previousTask = activeRequest?.task
                activeRequest = null
                states[key] = ResourceState.Ready(cached)
                previousTask
            }
            previousTask?.cancel()
            notifyObservers(key, ResourceState.Ready(cached))
            return ResourceState.Ready(cached)
        }

        val pending = synchronized(lock) {
            check(!closed) { "Road-map content adapter is closed." }
            val current = activeRequest
            if (current?.key == key && states[key] is ResourceState.Loading) {
                return@synchronized null
            }

            val previousTask = current?.task
            val next = ActiveRequest(
                key = key,
                version = requestSequence.incrementAndGet()
            )
            activeRequest = next
            states[key] = ResourceState.Loading(states[key]?.content)
            PendingRequest(next, previousTask)
        }

        if (pending == null) return state(mapKey)

        pending.previousTask?.cancel()
        val loadingState = synchronized(lock) { states[key] ?: ResourceState.Loading() }
        notifyObservers(key, loadingState)

        val task = try {
            preparer.prepare(mapKey, priority)
        } catch (error: Throwable) {
            publishFailureIfCurrent(pending.request, error)
            return state(mapKey)
        }

        task.onComplete { result -> complete(pending.request, result) }
        synchronized(lock) {
            if (activeRequest?.version == pending.request.version && !closed) {
                activeRequest = pending.request.copy(task = task)
            } else {
                task.cancel()
            }
        }
        return state(mapKey)
    }

    override fun state(mapKey: String): ResourceState<RoadMap> {
        val key = cacheKey(mapKey)
        return cache.get(key)?.let { ResourceState.Ready(it) }
            ?: synchronized(lock) { states[key] ?: ResourceState.Idle }
    }

    override fun observe(
        mapKey: String,
        listener: (ResourceState<RoadMap>) -> Unit
    ): AutoCloseable {
        val key = cacheKey(mapKey)
        val current = synchronized(lock) {
            check(!closed) { "Road-map content adapter is closed." }
            val listeners = observers.getOrPut(key) { CopyOnWriteArrayList() }
            listeners += listener
            cache.get(key)?.let { ResourceState.Ready(it) }
                ?: states[key]
                ?: ResourceState.Idle
        }
        listener(current)
        return AutoCloseable {
            synchronized(lock) {
                observers[key]?.let { listeners ->
                    listeners.remove(listener)
                    if (listeners.isEmpty()) observers.remove(key)
                }
            }
        }
    }

    override fun close() {
        val task = synchronized(lock) {
            if (closed) return
            closed = true
            val task = activeRequest?.task
            activeRequest = null
            observers.clear()
            task
        }
        task?.cancel()
        preparer.close()
    }

    private fun complete(request: ActiveRequest, result: TaskResult<RoadMap>) {
        when (result) {
            is TaskResult.Success -> {
                cache.put(request.key, result.value)
                publishIfCurrent(request, ResourceState.Ready(result.value))
            }
            is TaskResult.Failure -> publishIfCurrent(
                request,
                ResourceState.Failed(result.error)
            )
            TaskResult.Cancelled -> publishIfCurrent(request, ResourceState.Idle)
        }
    }

    private fun publishFailureIfCurrent(request: ActiveRequest, error: Throwable) {
        publishIfCurrent(request, ResourceState.Failed(error))
    }

    private fun publishIfCurrent(
        request: ActiveRequest,
        nextState: ResourceState<RoadMap>
    ) {
        val shouldPublish = synchronized(lock) {
            if (closed || activeRequest?.version != request.version) {
                false
            } else {
                states[request.key] = nextState
                activeRequest = null
                true
            }
        }
        if (shouldPublish) notifyObservers(request.key, nextState)
    }

    private fun notifyObservers(key: CacheKey, state: ResourceState<RoadMap>) {
        val listeners = synchronized(lock) { observers[key]?.toList().orEmpty() }
        listeners.forEach { it(state) }
    }

    private fun cacheKey(mapKey: String): CacheKey = CacheKey.of("map", mapKey)

    private data class ActiveRequest(
        val key: CacheKey,
        val version: Long,
        val task: TaskHandle<RoadMap>? = null
    )

    private data class PendingRequest(
        val request: ActiveRequest,
        val previousTask: TaskHandle<RoadMap>?
    )
}
