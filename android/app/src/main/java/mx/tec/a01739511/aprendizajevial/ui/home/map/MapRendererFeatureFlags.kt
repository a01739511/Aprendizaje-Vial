package mx.tec.a01739511.aprendizajevial.ui.home.map

import android.content.Context
import android.content.pm.PackageManager
import java.util.Locale

/** Renderer choices used to diagnose the migration without changing map data. */
enum class MapRendererMode {
    VECTOR,
    REGIONAL,
    RASTER,
    ILLUSTRATED
}

data class MapRendererFeatureFlags(
    val rendererMode: MapRendererMode
) {
    val regionalRendererEnabled: Boolean
        get() = rendererMode == MapRendererMode.REGIONAL

    companion object {
        const val MAP_RENDERER_MODE_METADATA_KEY =
            "mx.tec.a01739511.aprendizajevial.MAP_RENDERER_MODE"
        private const val VECTOR_VALUE = "vector"
        private const val REGIONAL_VALUE = "regional"
        private const val RASTER_VALUE = "raster"
        private const val ILLUSTRATED_VALUE = "illustrated"

        fun from(context: Context): MapRendererFeatureFlags {
            val applicationInfo = context.packageManager.getApplicationInfo(
                context.packageName,
                PackageManager.GET_META_DATA
            )
            return fromManifestValue(
                applicationInfo.metaData?.getString(MAP_RENDERER_MODE_METADATA_KEY)
            )
        }

        fun fromManifestValue(value: String?): MapRendererFeatureFlags =
            MapRendererFeatureFlags(
                rendererMode = when (value?.trim()?.lowercase(Locale.US)) {
                    VECTOR_VALUE -> MapRendererMode.VECTOR
                    REGIONAL_VALUE -> MapRendererMode.REGIONAL
                    RASTER_VALUE -> MapRendererMode.RASTER
                    ILLUSTRATED_VALUE, "image" -> MapRendererMode.ILLUSTRATED
                    else -> MapRendererMode.REGIONAL
                }
            )
    }
}
