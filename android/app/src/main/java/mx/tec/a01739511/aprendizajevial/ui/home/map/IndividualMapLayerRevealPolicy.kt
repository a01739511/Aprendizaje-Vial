package mx.tec.a01739511.aprendizajevial.ui.home.map

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens

/** Stable public identity for one asynchronously published map-layer resource. */
data class IndividualMapRevealIdentity(
    val layer: IndividualMapLayer,
    val generation: Long,
    val resourceKey: String
) {
    init {
        require(generation >= 0L) { "Map reveal generations cannot be negative." }
        require(resourceKey.isNotBlank()) { "Map reveal resource keys cannot be blank." }
    }
}

/** Deterministic output consumed by the Compose layer compositor. */
data class IndividualMapRevealPlan(
    val startAlpha: Float,
    val targetAlpha: Float,
    val durationMillis: Int,
    val isImmediate: Boolean,
    val shouldRestart: Boolean,
    val keepPreviousVisible: Boolean,
    val fadeOut: Boolean
)

/** Reveal output for one stable region or tile inside an aggregated map layer. */
data class IndividualMapResourceRevealPlan(
    val resourceKey: String,
    val startAlpha: Float,
    val targetAlpha: Float,
    val durationMillis: Int,
    val isImmediate: Boolean,
    val shouldRestart: Boolean,
    val fadeOut: Boolean
)

/** Stable per-resource keys; viewport generations are deliberately excluded. */
object IndividualMapRevealResourceKey {
    fun raster(
        key: RasterMapTileKey,
        mapVersion: String = "individual-terra-v1"
    ): String {
        require(mapVersion.isNotBlank()) { "Road-map version cannot be blank." }
        return "raster-road:$mapVersion:${key.level}:${key.column}:${key.row}"
    }

    fun regionalRoad(mapVersion: String, region: MapRegionId): String {
        require(mapVersion.isNotBlank()) { "Road-map version cannot be blank." }
        return "regional-road:$mapVersion:${region.column}:${region.row}"
    }

    fun staticObjects(key: MapTileKey): String {
        require(key.layer == MapTileLayer.STATIC_OBJECTS) {
            "Construction reveal identities require static-object tiles."
        }
        return buildString {
            append("static-object:")
            append(key.mapVersion)
            append(':')
            append(key.layer.manifestId)
            append(':')
            append(key.lod)
            append(':')
            append(key.column)
            append(':')
            append(key.row)
            append(':')
            append(key.tilePixelSize)
            append(':')
            append(key.paddingWorld.toBits())
            append(':')
            append(key.resourceHash.orEmpty())
        }
    }
}

/** Remembers which resources have appeared so viewport changes do not replay them. */
class IndividualMapLayerRevealLedger(
    private val layer: IndividualMapLayer
) {
    private val knownResourceKeys = linkedSetOf<String>()

    fun reconcile(
        profile: AnimationProfile,
        resourceKeys: Collection<String>,
        currentAlphas: Map<String, Float>
    ): Map<String, IndividualMapResourceRevealPlan> {
        val normalizedKeys = resourceKeys.distinct().sorted()
        require(normalizedKeys.all(String::isNotBlank)) {
            "Map reveal resource keys cannot be blank."
        }
        require(currentAlphas.values.all { it.isFinite() && it in 0f..1f }) {
            "Current map reveal alphas must be finite and normalized."
        }

        val plans = linkedMapOf<String, IndividualMapResourceRevealPlan>()
        normalizedKeys.forEach { resourceKey ->
            val currentAlpha = currentAlphas[resourceKey]
            val isNewResource = resourceKey !in knownResourceKeys
            val identity = IndividualMapRevealIdentity(
                layer = layer,
                generation = 0L,
                resourceKey = resourceKey
            )
            val plan = when {
                isNewResource -> IndividualMapRevealPolicy.plan(profile, identity)
                currentAlpha == null -> IndividualMapRevealPolicy.plan(
                    profile = profile,
                    identity = identity,
                    visibleIdentity = identity
                )
                currentAlpha >= 1f -> IndividualMapRevealPolicy.plan(
                    profile = profile,
                    identity = identity,
                    visibleIdentity = identity
                )
                else -> IndividualMapRevealPolicy.retarget(
                    profile = profile,
                    identity = identity,
                    currentAlpha = currentAlpha
                )
            }
            plans[resourceKey] = IndividualMapResourceRevealPlan(
                resourceKey = resourceKey,
                startAlpha = plan.startAlpha,
                targetAlpha = plan.targetAlpha,
                durationMillis = plan.durationMillis,
                isImmediate = plan.isImmediate,
                shouldRestart = isNewResource && plan.shouldRestart,
                fadeOut = false
            )
            knownResourceKeys += resourceKey
        }
        return plans
    }
}

/** Central policy for all asynchronous individual-map layer reveals. */
object IndividualMapRevealPolicy {
    fun plan(
        profile: AnimationProfile,
        identity: IndividualMapRevealIdentity,
        visibleIdentity: IndividualMapRevealIdentity? = null
    ): IndividualMapRevealPlan {
        val shouldRestart = identity != visibleIdentity
        if (!shouldRestart) {
            return IndividualMapRevealPlan(
                startAlpha = 1f,
                targetAlpha = 1f,
                durationMillis = 0,
                isImmediate = true,
                shouldRestart = false,
                keepPreviousVisible = true,
                fadeOut = false
            )
        }

        val resolved = profile.resolve(AnimationTokens.ContentFadeIn)
        return IndividualMapRevealPlan(
            startAlpha = if (resolved.isImmediate) 1f else 0f,
            targetAlpha = 1f,
            durationMillis = resolved.durationMillis,
            isImmediate = resolved.isImmediate,
            shouldRestart = true,
            keepPreviousVisible = true,
            fadeOut = false
        )
    }

    fun retarget(
        profile: AnimationProfile,
        identity: IndividualMapRevealIdentity,
        currentAlpha: Float
    ): IndividualMapRevealPlan {
        require(currentAlpha.isFinite()) { "Reveal alpha must be finite." }
        require(identity.resourceKey.isNotBlank()) {
            "A reveal retarget requires a resource identity."
        }
        val startAlpha = currentAlpha.coerceIn(0f, 1f)
        val resolved = profile.resolve(AnimationTokens.ContentFadeIn)
        val isImmediate = resolved.isImmediate || startAlpha >= 1f
        return IndividualMapRevealPlan(
            startAlpha = startAlpha,
            targetAlpha = 1f,
            durationMillis = if (isImmediate) 0 else resolved.durationMillis,
            isImmediate = isImmediate,
            shouldRestart = false,
            keepPreviousVisible = true,
            fadeOut = false
        )
    }
}
