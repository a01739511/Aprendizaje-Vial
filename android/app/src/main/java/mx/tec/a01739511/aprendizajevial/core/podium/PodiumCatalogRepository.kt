package mx.tec.a01739511.aprendizajevial.core.podium

import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec

interface PodiumCatalogRepository {
    fun read(): PodiumCatalog

    fun warmupSpec(): ScreenWarmupSpec
}

object PodiumCatalogCacheKey {
    val CATALOG: CacheKey = CacheKey.of(namespace = "podium", resourceId = "catalog")
}

class DefaultPodiumCatalogRepository(
    private val cache: ResourceCache<PodiumCatalog>
) : PodiumCatalogRepository {
    override fun read(): PodiumCatalog =
        cache.get(PodiumCatalogCacheKey.CATALOG) ?: FALLBACK_CATALOG

    override fun warmupSpec(): ScreenWarmupSpec = ScreenWarmupSpec.prepared(
        key = TaskKey("podium:catalog"),
        destination = AppDestination.PODIUM,
        prepare = { read() },
        publish = { catalog ->
            if (cache.get(PodiumCatalogCacheKey.CATALOG) == null) {
                cache.put(PodiumCatalogCacheKey.CATALOG, catalog)
            }
        }
    )

    private companion object {
        val FALLBACK_CATALOG = PodiumCatalog.default()
    }
}
