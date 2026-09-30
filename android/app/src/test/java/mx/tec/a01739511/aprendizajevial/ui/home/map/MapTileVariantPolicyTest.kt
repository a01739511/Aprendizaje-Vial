package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTileVariantPolicyTest {
    @Test
    fun lowRamMobileUsesTheSmallestTileAndAQualityFallback() {
        val variant = MapTileVariantCatalog.resolve(
            profile = MapTileDeviceProfile(
                formFactor = MapTileFormFactor.MOBILE,
                memoryClassMb = 128,
                isLowRamDevice = true,
                densityDpi = 420
            ),
            availableMinimumLod = -4,
            availableMaximumLod = 4
        )

        assertEquals(MapTileDeviceTier.LOW, variant.tier)
        assertEquals(256, variant.tilePixelSize)
        assertEquals(MapTileFallbackQuality.LOW, variant.fallbackQuality)
        assertEquals(2, variant.resolveMaximumLod(-4, 4))
        assertEquals(16L * 1024L * 1024L, variant.cacheByteBudget)
        assertEquals(32L * 1024L * 1024L, variant.maxInstalledBundleBytes)
        assertEquals(1, variant.maxInFlightLoads)
        assertEquals(0, variant.maxPrefetchTiles)
    }

    @Test
    fun mediumTabletKeepsOneFallbackLodAndAllowsBoundedPrefetch() {
        val variant = MapTileVariantCatalog.resolve(
            profile = MapTileDeviceProfile(
                formFactor = MapTileFormFactor.TABLET,
                memoryClassMb = 384,
                isLowRamDevice = false,
                densityDpi = 320
            ),
            availableMinimumLod = -4,
            availableMaximumLod = 4
        )

        assertEquals(MapTileDeviceTier.MEDIUM, variant.tier)
        assertEquals(768, variant.tilePixelSize)
        assertEquals(MapTileFallbackQuality.BALANCED, variant.fallbackQuality)
        assertEquals(3, variant.resolveMaximumLod(-4, 4))
        assertEquals(128L * 1024L * 1024L, variant.maxInstalledBundleBytes)
        assertEquals(4, variant.maxPrefetchTiles)
        assertTrue(variant.maxInFlightLoads < 4)
    }

    @Test
    fun highMemoryDeviceRetainsTheHighestAvailableLod() {
        val variant = MapTileVariantCatalog.resolve(
            profile = MapTileDeviceProfile(
                formFactor = MapTileFormFactor.MOBILE,
                memoryClassMb = 768,
                isLowRamDevice = false,
                densityDpi = 560
            ),
            availableMinimumLod = -4,
            availableMaximumLod = 4
        )

        assertEquals(MapTileDeviceTier.HIGH, variant.tier)
        assertEquals(1024, variant.tilePixelSize)
        assertEquals(MapTileFallbackQuality.MAXIMUM, variant.fallbackQuality)
        assertEquals(4, variant.resolveMaximumLod(-4, 4))
        assertTrue(variant.cacheByteBudget >= 64L * 1024L * 1024L)
        assertEquals(256L * 1024L * 1024L, variant.maxInstalledBundleBytes)
        assertTrue(variant.maxPrefetchTiles > 4)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aProfileCannotAdvertiseAnInvalidMemoryClass() {
        MapTileDeviceProfile(
            formFactor = MapTileFormFactor.MOBILE,
            memoryClassMb = 0,
            isLowRamDevice = false,
            densityDpi = 420
        )
    }
}
