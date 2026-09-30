package mx.tec.a01739511.aprendizajevial.core.store

import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec

interface StoreCatalogRepository {
    fun read(): StoreCatalog

    fun warmupSpec(): ScreenWarmupSpec
}

object StoreCatalogCacheKey {
    val CATALOG: CacheKey = CacheKey.of(namespace = "store", resourceId = "catalog")
}

class DefaultStoreCatalogRepository(
    private val cache: ResourceCache<StoreCatalog>
) : StoreCatalogRepository {
    override fun read(): StoreCatalog = cache.get(StoreCatalogCacheKey.CATALOG) ?: FALLBACK_CATALOG

    override fun warmupSpec(): ScreenWarmupSpec = ScreenWarmupSpec.prepared(
        key = TaskKey("store:catalog"),
        destination = AppDestination.STORE,
        prepare = { read() },
        publish = { catalog ->
            if (cache.get(StoreCatalogCacheKey.CATALOG) == null) {
                cache.put(StoreCatalogCacheKey.CATALOG, catalog)
            }
        }
    )

    private companion object {
        val FALLBACK_CATALOG = StoreCatalog.default()
    }
}
