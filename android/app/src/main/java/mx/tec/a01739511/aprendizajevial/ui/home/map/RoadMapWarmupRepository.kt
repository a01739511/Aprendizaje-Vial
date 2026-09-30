package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.Collections
import java.util.LinkedHashMap
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec

/** Compose-agnostic boundary for preparing Individual's regional map content. */
interface RoadMapWarmupRepository {
    /** Returns the cached region, or its immutable fallback when available. */
    fun read(id: MapRegionId): RoadMapRegion?

    /** Creates one low-priority preparation for the explicitly requested regions. */
    fun warmupSpec(regionIds: Collection<MapRegionId>): ScreenWarmupSpec
}

/** Prepares missing regions off the UI path and publishes them as one cache update. */
class DefaultRoadMapWarmupRepository(
    private val source: RoadMapRegionSource,
    private val cache: ResourceCache<RoadMapRegion>,
    fallbackRegions: Map<MapRegionId, RoadMapRegion> = emptyMap()
) : RoadMapWarmupRepository {
    private val fallback = immutableFallback(fallbackRegions)

    override fun read(id: MapRegionId): RoadMapRegion? =
        cache.get(roadMapRegionCacheKey(id)) ?: fallback[id]

    override fun warmupSpec(regionIds: Collection<MapRegionId>): ScreenWarmupSpec {
        val requestedIds = immutableRegionIds(regionIds)
        return ScreenWarmupSpec.prepared(
            key = RoadMapWarmupKey.INDIVIDUAL,
            destination = AppDestination.INDIVIDUAL_MAP,
            prepare = {
                val prepared = LinkedHashMap<MapRegionId, RoadMapRegion>()
                requestedIds.forEach { id ->
                    checkNotInterrupted()
                    if (cache.get(roadMapRegionCacheKey(id)) != null) return@forEach

                    val region = source.load(id)
                    checkNotInterrupted()
                    require(region.id == id) {
                        "Road-map source returned ${region.id} for requested region $id."
                    }
                    prepared[id] = region
                }
                Collections.unmodifiableMap(prepared)
            },
            publish = { prepared ->
                prepared.forEach { (id, region) ->
                    val key = roadMapRegionCacheKey(id)
                    if (cache.get(key) == null) cache.put(key, region)
                }
            }
        )
    }

    private fun checkNotInterrupted() {
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedException("Road-map warmup was interrupted.")
        }
    }

    private companion object {
        fun immutableRegionIds(regionIds: Collection<MapRegionId>): List<MapRegionId> =
            Collections.unmodifiableList(regionIds.distinct())

        fun immutableFallback(
            fallbackRegions: Map<MapRegionId, RoadMapRegion>
        ): Map<MapRegionId, RoadMapRegion> {
            fallbackRegions.forEach { (id, region) ->
                require(id == region.id) {
                    "Fallback region key $id does not match region id ${region.id}."
                }
            }
            return Collections.unmodifiableMap(fallbackRegions.toMap())
        }
    }
}

/** Stable task identity for Individual's regional warmup. */
object RoadMapWarmupKey {
    val INDIVIDUAL: TaskKey = TaskKey("road-map-warmup:individual")
}
