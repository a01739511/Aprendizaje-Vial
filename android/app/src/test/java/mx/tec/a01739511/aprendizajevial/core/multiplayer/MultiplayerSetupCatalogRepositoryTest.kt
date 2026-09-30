package mx.tec.a01739511.aprendizajevial.core.multiplayer

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerSetupCatalogRepositoryTest {
    @Test
    fun readingBeforeWarmupReturnsCompleteFallbackSetup() {
        val repository = DefaultMultiplayerSetupCatalogRepository(LruResourceCache(capacity = 1))

        val catalog = repository.read()

        assertEquals(listOf(2, 3, 4), catalog.playerCounts)
        assertEquals(listOf(MultiplayerMode.NO_TEAMS, MultiplayerMode.TEAMS), catalog.modes)
        assertEquals(listOf(1, 3, 5), catalog.roundCounts)
        assertSame(catalog, repository.read())
    }

    @Test(expected = UnsupportedOperationException::class)
    fun fallbackOptionsCannotBeMutatedThroughPublicLists() {
        val repository = DefaultMultiplayerSetupCatalogRepository(LruResourceCache(capacity = 1))

        @Suppress("UNCHECKED_CAST")
        val playerCounts = repository.read().playerCounts as MutableList<Int>
        playerCounts.add(6)
    }

    @Test
    fun cacheKeyHasStableMultiplayerSetupNamespace() {
        assertEquals("multiplayer:setup:catalog", MultiplayerSetupCatalogCacheKey.CATALOG.value)
    }

    @Test
    fun repositoryReadsTheCachedCatalogWithoutReplacingItsIdentity() {
        val cache = LruResourceCache<MultiplayerSetupCatalog>(capacity = 1)
        val cachedCatalog = MultiplayerSetupCatalog.of(
            playerCounts = listOf(2, 4),
            modes = listOf(MultiplayerMode.TEAMS),
            roundCounts = listOf(1)
        )
        cache.put(MultiplayerSetupCatalogCacheKey.CATALOG, cachedCatalog)
        val repository = DefaultMultiplayerSetupCatalogRepository(cache)

        assertSame(cachedCatalog, repository.read())
    }

    @Test
    fun warmupPublishesFallbackOnlyAfterSuccessAndRunsAsOnePrefetchTask() {
        val cache = LruResourceCache<MultiplayerSetupCatalog>(capacity = 1)
        val repository = DefaultMultiplayerSetupCatalogRepository(cache)
        val fallback = repository.read()
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec()

            assertEquals(AppDestination.MULTIPLAYER_SETUP, spec.destination)
            assertEquals(MultiplayerSetupCatalogCacheKey.CATALOG.value, spec.key.value)
            assertTrue(coordinator.submit(spec))
            assertFalse(coordinator.submit(repository.warmupSpec()))
            assertNull(cache.get(MultiplayerSetupCatalogCacheKey.CATALOG))

            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            assertEquals(WarmupState.RUNNING, coordinator.state(spec.key))
            assertNull(cache.get(MultiplayerSetupCatalogCacheKey.CATALOG))

            scheduler.runNext()

            assertEquals(WarmupState.READY, coordinator.state(spec.key))
            assertSame(fallback, cache.get(MultiplayerSetupCatalogCacheKey.CATALOG))
            assertSame(fallback, repository.read())
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancellingWarmupBeforeCompletionDoesNotPublishToCache() {
        val cache = LruResourceCache<MultiplayerSetupCatalog>(capacity = 1)
        val repository = DefaultMultiplayerSetupCatalogRepository(cache)
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec()
            assertTrue(coordinator.submit(spec))
            coordinator.enable()

            assertTrue(coordinator.cancel(spec.key))
            assertEquals(WarmupState.CANCELLED, coordinator.state(spec.key))
            assertNull(cache.get(MultiplayerSetupCatalogCacheKey.CATALOG))
        } finally {
            coordinator.close()
        }
    }
}

private class ControlledTaskScheduler : AppTaskScheduler {
    val tasks = mutableListOf<ControlledTask<*>>()

    override fun createScope(): TaskScope = ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = ControlledTask(key, priority, scope, work).also { tasks += it }

    override fun cancel(key: TaskKey): Boolean = tasks.firstOrNull { it.key == key }?.cancel() ?: false

    fun runNext() {
        tasks.firstOrNull { !it.isDone }?.run()
    }

    override fun close() = Unit
}

private class ControlledTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority,
    private val scope: TaskScope?,
    private val work: () -> T
) : TaskHandle<T> {
    private val listeners = mutableListOf<(TaskResult<T>) -> Unit>()
    private var result: TaskResult<T>? = null

    override val isDone: Boolean
        get() = result != null

    override fun cancel(): Boolean {
        if (isDone) return false
        complete(TaskResult.Cancelled)
        return true
    }

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        val completed = result
        if (completed == null) listeners += listener else listener(completed)
    }

    fun run() {
        if (isDone || scope?.isCancelled == true) return
        val taskResult = try {
            TaskResult.Success(work())
        } catch (error: Throwable) {
            TaskResult.Failure(error)
        }
        complete(taskResult)
    }

    private fun complete(taskResult: TaskResult<T>) {
        if (isDone) return
        result = taskResult
        listeners.toList().also { listeners.clear() }.forEach { it(taskResult) }
    }
}

private class ControlledTaskScope : TaskScope {
    override var isCancelled: Boolean = false
        private set

    override fun cancel(): Boolean {
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}
