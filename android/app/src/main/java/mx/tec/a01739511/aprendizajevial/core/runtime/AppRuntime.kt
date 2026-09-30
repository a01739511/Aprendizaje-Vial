package mx.tec.a01739511.aprendizajevial.core.runtime

import java.util.concurrent.atomic.AtomicBoolean
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpPerformanceMonitor
import mx.tec.a01739511.aprendizajevial.core.performance.PerformanceMonitor
import mx.tec.a01739511.aprendizajevial.core.performance.NavigationDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpNavigationDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.MapDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpMapDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.PatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpPatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupCoordinator

/** Root-owned infrastructure shared by application features. */
class AppRuntime(
    val taskScheduler: AppTaskScheduler = DefaultAppTaskScheduler(),
    val resourceCache: ResourceCache<*> = LruResourceCache<Any>(DEFAULT_CACHE_CAPACITY),
    val performanceMonitor: PerformanceMonitor = NoOpPerformanceMonitor,
    val navigationDiagnosticRecorder: NavigationDiagnosticRecorder = NoOpNavigationDiagnosticRecorder,
    val mapDiagnosticRecorder: MapDiagnosticRecorder = NoOpMapDiagnosticRecorder,
    val patternDiagnosticRecorder: PatternDiagnosticRecorder = NoOpPatternDiagnosticRecorder,
    val warmupCoordinator: ScreenWarmupCoordinator = DefaultScreenWarmupCoordinator(taskScheduler)
) : AutoCloseable {
    /** Keeps the original JVM constructor available to already-compiled callers. */
    constructor(
        taskScheduler: AppTaskScheduler,
        resourceCache: ResourceCache<*>
    ) : this(
        taskScheduler = taskScheduler,
        resourceCache = resourceCache,
        performanceMonitor = NoOpPerformanceMonitor,
        navigationDiagnosticRecorder = NoOpNavigationDiagnosticRecorder,
        mapDiagnosticRecorder = NoOpMapDiagnosticRecorder,
        patternDiagnosticRecorder = NoOpPatternDiagnosticRecorder,
        warmupCoordinator = DefaultScreenWarmupCoordinator(taskScheduler)
    )

    /** Keeps the previous three-argument JVM constructor available to callers. */
    constructor(
        taskScheduler: AppTaskScheduler,
        resourceCache: ResourceCache<*>,
        performanceMonitor: PerformanceMonitor
    ) : this(
        taskScheduler = taskScheduler,
        resourceCache = resourceCache,
        performanceMonitor = performanceMonitor,
        navigationDiagnosticRecorder = NoOpNavigationDiagnosticRecorder,
        mapDiagnosticRecorder = NoOpMapDiagnosticRecorder,
        patternDiagnosticRecorder = NoOpPatternDiagnosticRecorder,
        warmupCoordinator = DefaultScreenWarmupCoordinator(taskScheduler)
    )

    private val closed = AtomicBoolean(false)

    /**
     * Returns a typed view over the one shared resource cache.
     *
     * Cache keys must include a resource namespace owned by the caller. The
     * runtime deliberately owns storage and lifecycle; features own the value
     * type associated with their keys.
     */
    @Suppress("UNCHECKED_CAST")
    fun <V : Any> cacheFor(): ResourceCache<V> = resourceCache as ResourceCache<V>

    /** Releases warmup, scheduler, and cache at most once, in dependency order. */
    override fun close() {
        if (!closed.compareAndSet(false, true)) return

        var failure: Throwable? = null
        try {
            navigationDiagnosticRecorder.close()
        } catch (error: Throwable) {
            failure = error
        }

        try {
            mapDiagnosticRecorder.close()
        } catch (error: Throwable) {
            if (failure == null) {
                failure = error
            } else {
                failure?.addSuppressed(error)
            }
        }

        try {
            patternDiagnosticRecorder.close()
        } catch (error: Throwable) {
            if (failure == null) {
                failure = error
            } else {
                failure?.addSuppressed(error)
            }
        }

        try {
            warmupCoordinator.close()
        } catch (error: Throwable) {
            failure = error
        }

        try {
            taskScheduler.close()
        } catch (error: Throwable) {
            if (failure == null) {
                failure = error
            } else {
                failure?.addSuppressed(error)
            }
        }

        try {
            resourceCache.clear()
        } catch (error: Throwable) {
            if (failure == null) {
                failure = error
            } else {
                failure?.addSuppressed(error)
            }
        }

        failure?.let { throw it }
    }

    private companion object {
        const val DEFAULT_CACHE_CAPACITY = 64
    }
}
