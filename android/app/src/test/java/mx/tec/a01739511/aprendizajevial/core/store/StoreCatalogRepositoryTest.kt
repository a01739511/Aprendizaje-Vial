package mx.tec.a01739511.aprendizajevial.core.store

import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreCatalogRepositoryTest {
    @Test
    fun readingBeforeWarmupReturnsTheCompleteFallbackCatalog() {
        val repository = DefaultStoreCatalogRepository(LruResourceCache(capacity = 1))

        val catalog = repository.read()

        assertEquals(4, catalog.items.size)
        assertEquals(
            listOf(
                "road_patrol" to ("Patrulla vial" to (StoreCategory.CHARACTERS to (StoreIcon.PERSON to 350))),
                "school_bus" to ("Autobús escolar" to (StoreCategory.VEHICLES to (StoreIcon.BUS to 800))),
                "safety_helmet" to ("Casco seguro" to (StoreCategory.ACCESSORIES to (StoreIcon.SHIELD to 250))),
                "reflective_vest" to ("Chaleco reflectante" to (StoreCategory.ACCESSORIES to (StoreIcon.VISIBILITY to 200)))
            ),
            catalog.items.map { it.id to (it.name to (it.category to (it.icon to it.cost))) }
        )
        assertEquals(4, catalog.items.map { it.id }.toSet().size)
        assertEquals("Promueve la seguridad en cada camino.", catalog.items[0].description)
        assertSame(catalog, repository.read())
    }

    @Test
    fun catalogCacheKeyHasStableStoreNamespace() {
        assertEquals("store:catalog", StoreCatalogCacheKey.CATALOG.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogRejectsDuplicateItemIds() {
        StoreCatalog.of(
            listOf(
                StoreItem("same", "Uno", "Primero", StoreCategory.ACCESSORIES, StoreIcon.SHIELD, 1),
                StoreItem("same", "Dos", "Segundo", StoreCategory.ACCESSORIES, StoreIcon.BUS, 2)
            )
        )
    }

    @Test(expected = UnsupportedOperationException::class)
    fun catalogItemsCannotBeMutatedThroughThePublicList() {
        val repository = DefaultStoreCatalogRepository(LruResourceCache(capacity = 1))

        @Suppress("UNCHECKED_CAST")
        val items = repository.read().items as MutableList<StoreItem>
        items.add(
            StoreItem("extra", "Extra", "No debe agregarse.", StoreCategory.ACCESSORIES, StoreIcon.SHIELD, 1)
        )
    }

    @Test
    fun warmupCachesTheFallbackAndSubsequentReadsUseTheSameEntry() {
        val cache = LruResourceCache<StoreCatalog>(capacity = 1)
        val repository = DefaultStoreCatalogRepository(cache)
        val fallback = repository.read()
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            assertTrue(coordinator.submit(repository.warmupSpec()))
            coordinator.enable()
            scheduler.runNext()

            assertSame(fallback, cache.get(StoreCatalogCacheKey.CATALOG))
            assertSame(fallback, repository.read())
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun warmupSpecTargetsStoreAndCoordinatorRunsItOnceAsPrefetch() {
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val cache = LruResourceCache<StoreCatalog>(capacity = 1)
        val repository = DefaultStoreCatalogRepository(cache)
        val spec = repository.warmupSpec()

        try {
            assertEquals(AppDestination.STORE, spec.destination)
            assertEquals("store:catalog", spec.key.value)
            assertTrue(coordinator.submit(spec))
            assertFalse(coordinator.submit(repository.warmupSpec()))

            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            scheduler.runNext()

            assertEquals(4, repository.read().items.size)
            assertSame(cache.get(StoreCatalogCacheKey.CATALOG), repository.read())
            assertFalse(coordinator.submit(repository.warmupSpec()))
            assertEquals(1, scheduler.tasks.size)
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
