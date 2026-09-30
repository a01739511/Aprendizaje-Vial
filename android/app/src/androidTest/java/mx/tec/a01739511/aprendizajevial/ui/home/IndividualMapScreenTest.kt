package mx.tec.a01739511.aprendizajevial.ui.home

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapConfiguration
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapFrameShadow
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayer
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapLayerLoader
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererFeatureFlags
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererMode
import mx.tec.a01739511.aprendizajevial.ui.home.map.PreparedIndividualMapFrame
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IndividualMapScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun mapShellIsDisplayedWithoutWaitingForRegionalContent() {
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.REGIONAL,
                    layerLoader = ImmediateIndividualMapLayerLoader()
                )
            }

            composeTestRule.onNodeWithText("RUTA INDIVIDUAL").assertIsDisplayed()
        } finally {
            runtime.close()
        }
    }

    @Test
    fun regionalFallbackStaysVisibleButIsNotMarkedReadyBeforeRegionalLoadsComplete() {
        val runtime = AppRuntime(taskScheduler = NoRunTaskScheduler())

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.REGIONAL,
                    layerLoader = ImmediateIndividualMapLayerLoader()
                )
            }

            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithTag("individual-map-content-loading")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("individual-map-content-loading").assertIsDisplayed()
            composeTestRule.onNodeWithTag("individual-map-roads-ready").assertIsDisplayed()
            assertTrue(
                composeTestRule.onAllNodesWithTag("individual-map-content-ready")
                    .fetchSemanticsNodes()
                    .isEmpty()
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun vectorDiagnosticModeKeepsTheMapUsableWithoutRegionalLoads() {
        val runtime = AppRuntime(taskScheduler = NoRunTaskScheduler())

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.VECTOR,
                    layerLoader = ImmediateIndividualMapLayerLoader()
                )
            }

            composeTestRule.onNodeWithTag("individual-map-content-ready")
                .assertIsDisplayed()
        } finally {
            runtime.close()
        }
    }

    @Test
    fun rasterDiagnosticRendererPublishesACompleteVisibleFrame() {
        val runtime = AppRuntime(taskScheduler = NoRunTaskScheduler())

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.RASTER,
                    layerLoader = ImmediateIndividualMapLayerLoader()
                )
            }

            composeTestRule.waitUntil(30_000) {
                composeTestRule.onAllNodesWithTag("individual-map-content-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("individual-map-content-ready").assertIsDisplayed()
        } finally {
            runtime.close()
        }
    }

    @Test
    fun diagnosticStaticObjectsSwitchCanDisableOnlyTheStaticObjectsLayer() {
        val runtime = AppRuntime()
        composeTestRule.activity.intent.putExtra(
            "diagnostic_static_objects_enabled",
            false
        )

        try {
            composeTestRule.setContent {
                IndividualMapScreen(
                    onBack = {},
                    runtime = runtime,
                    rendererModeOverride = MapRendererMode.VECTOR,
                    layerLoader = ImmediateIndividualMapLayerLoader()
                )
            }

            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithTag("individual-map-content-ready")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            Thread.sleep(1_000)
            assertTrue(
                composeTestRule.onAllNodesWithTag("individual-map-static-objects-ready")
                    .fetchSemanticsNodes()
                    .isEmpty()
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun manifestDeclaresAValidDiagnosticRendererMode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val applicationInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_META_DATA
        )
        val value = applicationInfo.metaData?.getString(
            MapRendererFeatureFlags.MAP_RENDERER_MODE_METADATA_KEY
        )

        assertTrue(
            "Manifest renderer mode must be vector, regional or raster, was: $value",
            value == "vector" || value == "regional" || value == "raster"
        )
        assertEquals("Current baseline must keep the production road renderer regional", "regional", value)
    }
}

private class ImmediateIndividualMapLayerLoader : IndividualMapLayerLoader {
    override fun start(
        onFrameReady: (PreparedIndividualMapFrame) -> Unit,
        onRoadsReady: (RoadMap) -> Unit,
        onFailure: (IndividualMapLayer, Throwable) -> Unit
    ) {
        val frame = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        onFrameReady(
            PreparedIndividualMapFrame(
                frame = frame,
                shadow = IndividualMapFrameShadow(
                    bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ALPHA_8),
                    sourceWidth = frame.width,
                    sourceHeight = frame.height,
                    offsetX = 0,
                    offsetY = 0
                )
            )
        )
        onRoadsReady(IndividualMapConfiguration.fallbackMap())
    }

    override fun close() = Unit
}

private class NoRunTaskScheduler : AppTaskScheduler {
    override fun createScope(): TaskScope = NoRunTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = NoRunTask(key, priority)

    override fun cancel(key: TaskKey): Boolean = false

    override fun close() = Unit
}

private class NoRunTaskScope : TaskScope {
    override val isCancelled: Boolean = false

    override fun cancel(): Boolean = false
}

private class NoRunTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority
) : TaskHandle<T> {
    override val isDone: Boolean = true

    override fun cancel(): Boolean = false

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        listener(TaskResult.Cancelled)
    }
}
