package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererFeatureFlags
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererMode

/** Returns the frame semantics tag published by the renderer selected in the app manifest. */
internal fun productionMapFrameTag(): String =
    when (
        MapRendererFeatureFlags.from(
            InstrumentationRegistry.getInstrumentation().targetContext
        ).rendererMode
    ) {
        MapRendererMode.ILLUSTRATED -> "individual-map-illustrated-frame"
        MapRendererMode.VECTOR,
        MapRendererMode.REGIONAL,
        MapRendererMode.RASTER -> "individual-map-frame-ready"
    }
