package mx.tec.a01739511.aprendizajevial.core.multiplayer

import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec

/** Boundary for reading and asynchronously preparing multiplayer setup data. */
interface MultiplayerSetupCatalogRepository {
    fun read(): MultiplayerSetupCatalog

    fun warmupSpec(): ScreenWarmupSpec
}

object MultiplayerSetupCatalogCacheKey {
    val CATALOG: CacheKey = CacheKey.of(
        namespace = "multiplayer",
        resourceId = "setup",
        variant = "catalog"
    )
}

class DefaultMultiplayerSetupCatalogRepository(
    private val cache: ResourceCache<MultiplayerSetupCatalog>
) : MultiplayerSetupCatalogRepository {
    override fun read(): MultiplayerSetupCatalog =
        cache.get(MultiplayerSetupCatalogCacheKey.CATALOG) ?: FALLBACK_CATALOG

    override fun warmupSpec(): ScreenWarmupSpec = ScreenWarmupSpec.prepared(
        key = TaskKey(MultiplayerSetupCatalogCacheKey.CATALOG.value),
        destination = AppDestination.MULTIPLAYER_SETUP,
        prepare = { read() },
        publish = { catalog ->
            if (cache.get(MultiplayerSetupCatalogCacheKey.CATALOG) == null) {
                cache.put(MultiplayerSetupCatalogCacheKey.CATALOG, catalog)
            }
        }
    )

    private companion object {
        val FALLBACK_CATALOG = MultiplayerSetupCatalog.default()
    }
}
