package mx.tec.a01739511.aprendizajevial.core.minigames

import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec

interface MiniGameCatalogRepository {
    fun read(): MiniGameCatalog

    fun warmupSpec(): ScreenWarmupSpec
}

object MiniGameCatalogCacheKey {
    val CATALOG: CacheKey = CacheKey.of(namespace = "minigames", resourceId = "catalog")
}

class DefaultMiniGameCatalogRepository(
    private val cache: ResourceCache<MiniGameCatalog>,
    private val bundledCatalog: MiniGameCatalog = FALLBACK_CATALOG
) : MiniGameCatalogRepository {
    override fun read(): MiniGameCatalog =
        cache.get(MiniGameCatalogCacheKey.CATALOG) ?: bundledCatalog

    override fun warmupSpec(): ScreenWarmupSpec = ScreenWarmupSpec.prepared(
        key = TaskKey("minigames:catalog"),
        destination = AppDestination.MINIGAMES,
        prepare = { read() },
        publish = { catalog ->
            if (cache.get(MiniGameCatalogCacheKey.CATALOG) == null) {
                cache.put(MiniGameCatalogCacheKey.CATALOG, catalog)
            }
        }
    )

    private companion object {
        val FALLBACK_CATALOG = MiniGameCatalog.default()
    }
}
