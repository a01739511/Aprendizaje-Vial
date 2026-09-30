package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState

/** Loads one region from the partitioned road-map source. */
fun interface RoadMapRegionSource {
    fun load(id: MapRegionId): RoadMapRegion
}

/** Stable cache identity shared by visible loads and Individual warmup. */
fun roadMapRegionCacheKey(id: MapRegionId): CacheKey =
    CacheKey.of("road-map-region", "${id.column},${id.row}")

/** Partitions the map only when the first scheduled region load reaches the source. */
class PartitionedRoadMapRegionSource(
    private val roadMap: RoadMap,
    private val partitioner: RoadMapRegionPartitioner
) : RoadMapRegionSource {
    private val lock = Any()
    private var regionsById: Map<MapRegionId, RoadMapRegion>? = null

    override fun load(id: MapRegionId): RoadMapRegion = synchronized(lock) {
        val regions = regionsById ?: partitioner.partition(roadMap)
            .associateBy(RoadMapRegion::id)
            .also { regionsById = it }

        regions[id] ?: throw NoSuchElementException("Unknown road-map region: $id")
    }
}

/** Public lifecycle and resource-state boundary for road-map regions. */
interface RoadMapRegionRepository : AutoCloseable {
    fun request(
        id: MapRegionId,
        priority: TaskPriority = TaskPriority.VISIBLE
    ): ResourceState<RoadMapRegion>

    fun state(id: MapRegionId): ResourceState<RoadMapRegion>

    fun observe(
        id: MapRegionId,
        listener: (ResourceState<RoadMapRegion>) -> Unit
    ): AutoCloseable

    fun cancel(id: MapRegionId): Boolean

    override fun close()
}

/** Schedules region loads, deduplicates them, and stores successful regions in a shared cache. */
class DefaultRoadMapRegionRepository(
    private val scheduler: AppTaskScheduler,
    private val source: RoadMapRegionSource,
    private val cache: ResourceCache<RoadMapRegion>,
    taskScope: TaskScope? = null
) : RoadMapRegionRepository {
    /** Keeps the original JVM constructor available to already-compiled callers. */
    constructor(
        scheduler: AppTaskScheduler,
        source: RoadMapRegionSource,
        cache: ResourceCache<RoadMapRegion>
    ) : this(scheduler, source, cache, null)

    private val lock = Any()
    private val observers = mutableMapOf<CacheKey, CopyOnWriteArrayList<(ResourceState<RoadMapRegion>) -> Unit>>()
    private val states = mutableMapOf<CacheKey, ResourceState<RoadMapRegion>>()
    private val requestSequence = AtomicLong()
    private val closed = AtomicBoolean()
    private val scope = taskScope ?: scheduler.createScope()
    private val activeRequests = mutableMapOf<CacheKey, ActiveRequest>()

    override fun request(
        id: MapRegionId,
        priority: TaskPriority
    ): ResourceState<RoadMapRegion> {
        val key = cacheKey(id)
        val cached = cache.get(key)
        if (cached != null) {
            val task = synchronized(lock) {
                check(!closed.get()) { "Road-map region repository is closed." }
                states[key] = ResourceState.Ready(cached)
                activeRequests.remove(key)?.task
            }
            task?.cancel()
            notifyObservers(key, ResourceState.Ready(cached))
            return ResourceState.Ready(cached)
        }

        val pending = synchronized(lock) {
            check(!closed.get()) { "Road-map region repository is closed." }
            val current = activeRequests[key]
            if (current != null && states[key] is ResourceState.Loading) {
                return@synchronized null
            }

            val request = ActiveRequest(
                key = key,
                version = requestSequence.incrementAndGet(),
                stateBeforeRequest = states[key] ?: ResourceState.Idle
            )
            activeRequests[key] = request
            states[key] = ResourceState.Loading(request.stateBeforeRequest.content)
            request
        }

        if (pending == null) return state(id)

        notifyObservers(key, ResourceState.Loading(pending.stateBeforeRequest.content))

        val task = try {
            scheduler.submit(
                key = taskKey(id),
                priority = priority,
                scope = scope
            ) {
                source.load(id)
            }
        } catch (error: Throwable) {
            publishIfCurrent(
                request = pending,
                nextState = ResourceState.Failed(
                    error = error,
                    content = pending.stateBeforeRequest.content
                )
            )
            return state(id)
        }

        task.onComplete { result -> complete(pending, result) }
        synchronized(lock) {
            if (closed.get() || activeRequests[pending.key]?.version != pending.version) {
                task.cancel()
            } else {
                activeRequests[pending.key] = pending.copy(task = task)
            }
        }
        return state(id)
    }

    override fun state(id: MapRegionId): ResourceState<RoadMapRegion> {
        val key = cacheKey(id)
        return cache.get(key)?.let { ResourceState.Ready(it) }
            ?: synchronized(lock) { states[key] ?: ResourceState.Idle }
    }

    override fun observe(
        id: MapRegionId,
        listener: (ResourceState<RoadMapRegion>) -> Unit
    ): AutoCloseable {
        val key = cacheKey(id)
        val current = synchronized(lock) {
            check(!closed.get()) { "Road-map region repository is closed." }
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

    override fun cancel(id: MapRegionId): Boolean {
        val cancelled = synchronized(lock) {
            activeRequests.remove(cacheKey(id))?.let { active ->
                val nextState = stateAfterCancellation(active.stateBeforeRequest)
                states[active.key] = nextState
                CancelledRequest(active, nextState)
            }
        } ?: return false

        notifyObservers(cancelled.request.key, cancelled.nextState)
        return cancelled.request.task?.cancel() ?: true
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(lock) {
            activeRequests.clear()
            observers.clear()
        }
        scope.cancel()
    }

    private fun complete(
        request: ActiveRequest,
        result: TaskResult<RoadMapRegion>
    ) {
        when (result) {
            is TaskResult.Success -> publishSuccessIfCurrent(request, result.value)
            is TaskResult.Failure -> publishIfCurrent(
                request = request,
                nextState = ResourceState.Failed(
                    error = result.error,
                    content = request.stateBeforeRequest.content
                )
            )
            TaskResult.Cancelled -> publishIfCurrent(
                request = request,
                nextState = stateAfterCancellation(request.stateBeforeRequest)
            )
        }
    }

    private fun publishSuccessIfCurrent(
        request: ActiveRequest,
        region: RoadMapRegion
    ) {
        val shouldPublish = synchronized(lock) {
            if (closed.get() || activeRequests[request.key]?.version != request.version) {
                false
            } else {
                cache.put(request.key, region)
                states[request.key] = ResourceState.Ready(region)
                activeRequests.remove(request.key)
                true
            }
        }
        if (shouldPublish) notifyObservers(request.key, ResourceState.Ready(region))
    }

    private fun publishIfCurrent(
        request: ActiveRequest,
        nextState: ResourceState<RoadMapRegion>
    ) {
        val shouldPublish = synchronized(lock) {
            if (closed.get() || activeRequests[request.key]?.version != request.version) {
                false
            } else {
                states[request.key] = nextState
                activeRequests.remove(request.key)
                true
            }
        }
        if (shouldPublish) notifyObservers(request.key, nextState)
    }

    private fun notifyObservers(
        key: CacheKey,
        nextState: ResourceState<RoadMapRegion>
    ) {
        val listeners = synchronized(lock) { observers[key]?.toList().orEmpty() }
        listeners.forEach { it(nextState) }
    }

    private fun stateAfterCancellation(
        stateBeforeRequest: ResourceState<RoadMapRegion>
    ): ResourceState<RoadMapRegion> = when (stateBeforeRequest) {
        ResourceState.Idle -> ResourceState.Idle
        is ResourceState.Loading -> ResourceState.Loading(stateBeforeRequest.content)
        is ResourceState.Ready -> stateBeforeRequest
        is ResourceState.Failed -> stateBeforeRequest
    }

    private fun cacheKey(id: MapRegionId): CacheKey = roadMapRegionCacheKey(id)

    private fun taskKey(id: MapRegionId): TaskKey =
        TaskKey("road-map-region:${id.column},${id.row}")

    private data class ActiveRequest(
        val key: CacheKey,
        val version: Long,
        val stateBeforeRequest: ResourceState<RoadMapRegion>,
        val task: TaskHandle<RoadMapRegion>? = null
    )

    private data class CancelledRequest(
        val request: ActiveRequest,
        val nextState: ResourceState<RoadMapRegion>
    )
}
