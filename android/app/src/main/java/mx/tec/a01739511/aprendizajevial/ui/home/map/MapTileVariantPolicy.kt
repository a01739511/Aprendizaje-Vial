package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.app.ActivityManager
import android.content.Context

enum class MapTileFormFactor {
    MOBILE,
    TABLET
}

enum class MapTileDeviceTier {
    LOW,
    MEDIUM,
    HIGH
}

enum class MapTileFallbackQuality {
    LOW,
    BALANCED,
    MAXIMUM
}

/** Runtime facts used to select a bounded map resource variant. */
data class MapTileDeviceProfile(
    val formFactor: MapTileFormFactor,
    val memoryClassMb: Int,
    val isLowRamDevice: Boolean,
    val densityDpi: Int
) {
    init {
        require(memoryClassMb > 0) { "The device memory class must be greater than zero." }
        require(densityDpi > 0) { "The device density must be greater than zero." }
    }

    companion object {
        private const val DEFAULT_MEMORY_CLASS_MB = 256
        private const val DEFAULT_DENSITY_DPI = 160

        fun from(context: Context): MapTileDeviceProfile {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE)
                as? ActivityManager
            val configuration = context.resources.configuration
            return MapTileDeviceProfile(
                formFactor = if (configuration.smallestScreenWidthDp >= 600) {
                    MapTileFormFactor.TABLET
                } else {
                    MapTileFormFactor.MOBILE
                },
                memoryClassMb = activityManager?.memoryClass ?: DEFAULT_MEMORY_CLASS_MB,
                isLowRamDevice = activityManager?.isLowRamDevice ?: false,
                densityDpi = context.resources.displayMetrics.densityDpi
                    .takeIf { it > 0 }
                    ?: DEFAULT_DENSITY_DPI
            )
        }
    }
}

/** Device-specific tile, cache, load, and fallback limits. */
data class MapTileVariant(
    val id: String,
    val formFactor: MapTileFormFactor,
    val tier: MapTileDeviceTier,
    val tilePixelSize: Int,
    val targetDensityDpi: Int,
    val cacheByteBudget: Long,
    val maxInstalledBundleBytes: Long,
    val maxVisibleTiles: Int,
    val maxInFlightLoads: Int,
    val maxPrefetchTiles: Int,
    val maximumLodReduction: Int,
    val fallbackQuality: MapTileFallbackQuality
) {
    init {
        require(id.isNotBlank()) { "The tile variant id cannot be blank." }
        require(tilePixelSize > 0) { "The tile pixel size must be greater than zero." }
        require(targetDensityDpi > 0) { "The target density must be greater than zero." }
        require(cacheByteBudget > 0) { "The tile cache budget must be greater than zero." }
        require(maxInstalledBundleBytes > 0) {
            "The installed bundle budget must be greater than zero."
        }
        require(maxVisibleTiles > 0) { "The visible tile limit must be greater than zero." }
        require(maxInFlightLoads > 0) { "The in-flight load limit must be greater than zero." }
        require(maxPrefetchTiles >= 0) { "The prefetch tile limit cannot be negative." }
        require(maximumLodReduction >= 0) { "The maximum LOD reduction cannot be negative." }
    }

    /** Keeps the highest LOD on capable devices and bounds it on constrained ones. */
    fun resolveMaximumLod(availableMinimumLod: Int, availableMaximumLod: Int): Int {
        require(availableMaximumLod >= availableMinimumLod) {
            "The available maximum LOD must be at least the minimum LOD."
        }
        return (availableMaximumLod - maximumLodReduction)
            .coerceAtLeast(availableMinimumLod)
            .coerceAtMost(availableMaximumLod)
    }
}

/** Deterministic matrix for the map resource variants shipped by the app. */
object MapTileVariantCatalog {
    private const val LOW_MEMORY_CLASS_MB = 192
    private const val HIGH_MEMORY_CLASS_MB = 512
    private const val MB = 1024L * 1024L

    fun resolve(
        profile: MapTileDeviceProfile,
        availableMinimumLod: Int,
        availableMaximumLod: Int
    ): MapTileVariant = variantFor(
        formFactor = profile.formFactor,
        tier = tierFor(profile)
    ).also {
        require(availableMaximumLod >= availableMinimumLod) {
            "The available maximum LOD must be at least the minimum LOD."
        }
    }

    fun resolve(
        context: Context,
        availableMinimumLod: Int,
        availableMaximumLod: Int
    ): MapTileVariant = resolve(
        profile = MapTileDeviceProfile.from(context),
        availableMinimumLod = availableMinimumLod,
        availableMaximumLod = availableMaximumLod
    )

    private fun tierFor(profile: MapTileDeviceProfile): MapTileDeviceTier = when {
        profile.isLowRamDevice || profile.memoryClassMb <= LOW_MEMORY_CLASS_MB ->
            MapTileDeviceTier.LOW
        profile.memoryClassMb >= HIGH_MEMORY_CLASS_MB -> MapTileDeviceTier.HIGH
        else -> MapTileDeviceTier.MEDIUM
    }

    private fun variantFor(
        formFactor: MapTileFormFactor,
        tier: MapTileDeviceTier
    ): MapTileVariant = when (formFactor to tier) {
        MapTileFormFactor.MOBILE to MapTileDeviceTier.LOW -> MapTileVariant(
            id = "mobile-low",
            formFactor = formFactor,
            tier = tier,
            tilePixelSize = 256,
            targetDensityDpi = 160,
            cacheByteBudget = 16L * MB,
            maxInstalledBundleBytes = 32L * MB,
            maxVisibleTiles = 12,
            maxInFlightLoads = 1,
            maxPrefetchTiles = 0,
            maximumLodReduction = 2,
            fallbackQuality = MapTileFallbackQuality.LOW
        )

        MapTileFormFactor.MOBILE to MapTileDeviceTier.MEDIUM -> MapTileVariant(
            id = "mobile-medium",
            formFactor = formFactor,
            tier = tier,
            tilePixelSize = 512,
            targetDensityDpi = 240,
            cacheByteBudget = 32L * MB,
            maxInstalledBundleBytes = 96L * MB,
            maxVisibleTiles = 20,
            maxInFlightLoads = 2,
            maxPrefetchTiles = 2,
            maximumLodReduction = 1,
            fallbackQuality = MapTileFallbackQuality.BALANCED
        )

        MapTileFormFactor.MOBILE to MapTileDeviceTier.HIGH -> MapTileVariant(
            id = "mobile-high",
            formFactor = formFactor,
            tier = tier,
            tilePixelSize = 1_024,
            targetDensityDpi = 320,
            cacheByteBudget = 64L * MB,
            maxInstalledBundleBytes = 256L * MB,
            maxVisibleTiles = 32,
            maxInFlightLoads = 4,
            maxPrefetchTiles = 6,
            maximumLodReduction = 0,
            fallbackQuality = MapTileFallbackQuality.MAXIMUM
        )

        MapTileFormFactor.TABLET to MapTileDeviceTier.LOW -> MapTileVariant(
            id = "tablet-low",
            formFactor = formFactor,
            tier = tier,
            tilePixelSize = 512,
            targetDensityDpi = 160,
            cacheByteBudget = 24L * MB,
            maxInstalledBundleBytes = 48L * MB,
            maxVisibleTiles = 16,
            maxInFlightLoads = 1,
            maxPrefetchTiles = 1,
            maximumLodReduction = 2,
            fallbackQuality = MapTileFallbackQuality.LOW
        )

        MapTileFormFactor.TABLET to MapTileDeviceTier.MEDIUM -> MapTileVariant(
            id = "tablet-medium",
            formFactor = formFactor,
            tier = tier,
            tilePixelSize = 768,
            targetDensityDpi = 240,
            cacheByteBudget = 48L * MB,
            maxInstalledBundleBytes = 128L * MB,
            maxVisibleTiles = 28,
            maxInFlightLoads = 3,
            maxPrefetchTiles = 4,
            maximumLodReduction = 1,
            fallbackQuality = MapTileFallbackQuality.BALANCED
        )

        MapTileFormFactor.TABLET to MapTileDeviceTier.HIGH -> MapTileVariant(
            id = "tablet-high",
            formFactor = formFactor,
            tier = tier,
            tilePixelSize = 1_024,
            targetDensityDpi = 320,
            cacheByteBudget = 96L * MB,
            maxInstalledBundleBytes = 384L * MB,
            maxVisibleTiles = 48,
            maxInFlightLoads = 5,
            maxPrefetchTiles = 8,
            maximumLodReduction = 0,
            fallbackQuality = MapTileFallbackQuality.MAXIMUM
        )

        else -> error("No tile variant exists for $formFactor/$tier.")
    }
}
