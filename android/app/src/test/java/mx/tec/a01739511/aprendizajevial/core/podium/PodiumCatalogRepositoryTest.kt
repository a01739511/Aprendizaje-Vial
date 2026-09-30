package mx.tec.a01739511.aprendizajevial.core.podium

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PodiumCatalogRepositoryTest {
    @Test
    fun fallbackContainsEveryStaticPodiumDescriptorBeforeWarmup() {
        val repository = DefaultPodiumCatalogRepository(LruResourceCache(capacity = 1))

        val catalog = repository.read()

        assertEquals((1..4).toList(), catalog.individualBases.map { it.rank })
        assertEquals((1..2).toList(), catalog.teamBases.map { it.rank })
        assertEquals((1..4).toList(), catalog.characters.map { it.playerNumber })
        assertEquals(
            listOf(
                "podium_base_individual_rank_1",
                "podium_base_individual_rank_2",
                "podium_base_individual_rank_3",
                "podium_base_individual_rank_4"
            ),
            catalog.individualBases.map { it.assetKey }
        )
        assertEquals(
            listOf("podium_base_team_rank_1", "podium_base_team_rank_2"),
            catalog.teamBases.map { it.assetKey }
        )
        assertEquals(
            listOf(
                "podium_character_player_1",
                "podium_character_player_2",
                "podium_character_player_3",
                "podium_character_player_4"
            ),
            catalog.characters.map { it.assetKey }
        )
        assertEquals(catalog.individualBases[0], catalog.baseFor(rank = 1, isTeam = false))
        assertEquals(catalog.teamBases[1], catalog.baseFor(rank = 2, isTeam = true))
        assertEquals(catalog.characters[3], catalog.characterFor(playerNumber = 4))
        assertSame(catalog, repository.read())
    }

    @Test
    fun descriptorsExposeStaticLayoutMetadataWithoutLoadingRuntimeResources() {
        val catalog = PodiumCatalog.default()

        val individualFirst = requireNotNull(catalog.baseFor(rank = 1, isTeam = false))
        assertFalse(individualFirst.isTeam)
        assertEquals(338f, individualFirst.widthUnits, 0f)
        assertEquals(278f, individualFirst.heightUnits, 0f)
        assertEquals(.04f, individualFirst.labelTopFraction, 0f)
        assertEquals(.11f, individualFirst.labelHeightFraction, 0f)

        val teamFirst = requireNotNull(catalog.baseFor(rank = 1, isTeam = true))
        assertTrue(teamFirst.isTeam)
        assertEquals(1484f, teamFirst.widthUnits, 0f)
        assertEquals(697f, teamFirst.heightUnits, 0f)
        assertEquals(.18f, teamFirst.characterBaseFraction, 0f)

        assertEquals(763f / 1000f, catalog.characters.first().aspectRatio, 0f)
    }

    @Test
    fun catalogListsCannotBeMutatedThroughThePublicInterface() {
        val catalog = PodiumCatalog.default()

        @Suppress("UNCHECKED_CAST")
        val bases = catalog.individualBases as MutableList<PodiumBaseDescriptor>

        try {
            bases.add(catalog.individualBases.first())
        } catch (error: UnsupportedOperationException) {
            return
        }

        error("Podium descriptor list must be immutable.")
    }

    @Test
    fun catalogCacheKeyHasStablePodiumNamespace() {
        assertEquals("podium:catalog", PodiumCatalogCacheKey.CATALOG.value)
    }

    @Test
    fun readingReturnsTheExistingCachedCatalogImmediately() {
        val cache = LruResourceCache<PodiumCatalog>(capacity = 1)
        val cachedCatalog = PodiumCatalog.default()
        cache.put(PodiumCatalogCacheKey.CATALOG, cachedCatalog)

        val catalog = DefaultPodiumCatalogRepository(cache).read()

        assertSame(cachedCatalog, catalog)
    }

    @Test
    fun warmupTargetsPodiumAndCachesFallbackOnlyAfterSuccess() {
        val cache = LruResourceCache<PodiumCatalog>(capacity = 1)
        val repository = DefaultPodiumCatalogRepository(cache)
        val fallback = repository.read()
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec()

            assertEquals(AppDestination.PODIUM, spec.destination)
            assertEquals("podium:catalog", spec.key.value)
            assertTrue(coordinator.submit(spec))
            assertFalse(coordinator.submit(repository.warmupSpec()))
            assertNull(cache.get(PodiumCatalogCacheKey.CATALOG))

            coordinator.enable()

            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            assertNull(cache.get(PodiumCatalogCacheKey.CATALOG))

            scheduler.runNext()

            assertSame(fallback, cache.get(PodiumCatalogCacheKey.CATALOG))
            assertSame(fallback, repository.read())
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun cancelledWarmupDoesNotPublishThePreparedCatalog() {
        val cache = LruResourceCache<PodiumCatalog>(capacity = 1)
        val repository = DefaultPodiumCatalogRepository(cache)
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            coordinator.submit(repository.warmupSpec())
            coordinator.enable()

            assertTrue(coordinator.cancel(TaskKey("podium:catalog")))
            scheduler.runNext()

            assertNull(cache.get(PodiumCatalogCacheKey.CATALOG))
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
