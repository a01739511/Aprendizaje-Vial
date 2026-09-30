package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapRendererFeatureFlagsTest {
    @Test
    fun acceptsExplicitVectorAndRegionalDiagnosticModes() {
        assertEquals(
            MapRendererMode.VECTOR,
            MapRendererFeatureFlags.fromManifestValue(" vector ").rendererMode
        )
        assertEquals(
            MapRendererMode.REGIONAL,
            MapRendererFeatureFlags.fromManifestValue("regional").rendererMode
        )
        assertEquals(
            MapRendererMode.RASTER,
            MapRendererFeatureFlags.fromManifestValue("raster").rendererMode
        )
    }

    @Test
    fun invalidOrMissingModeFailsOpenToRegionalRenderer() {
        val flags = MapRendererFeatureFlags.fromManifestValue("unsupported")

        assertEquals(MapRendererMode.REGIONAL, flags.rendererMode)
        assertTrue(flags.regionalRendererEnabled)
    }
}
