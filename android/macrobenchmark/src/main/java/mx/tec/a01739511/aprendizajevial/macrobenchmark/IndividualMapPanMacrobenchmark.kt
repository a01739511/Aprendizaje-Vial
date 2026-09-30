package mx.tec.a01739511.aprendizajevial.macrobenchmark

import android.os.Trace
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@LargeTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class IndividualMapPanMacrobenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartToIndividualMap() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = listOf(
            StartupTimingMetric(),
            FrameTimingMetric(),
            TraceSectionMetric(
                sectionName = MapEntryToShellTrace,
                mode = TraceSectionMetric.Mode.First,
                label = "mapEntryToShell",
                targetPackageOnly = false
            ),
            TraceSectionMetric(
                sectionName = MapShellToContentTrace,
                mode = TraceSectionMetric.Mode.First,
                label = "mapShellToContent",
                targetPackageOnly = false
            )
        ),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.COLD,
        iterations = MeasuredIterations,
        setupBlock = { pressHome() }
    ) {
        startActivityWithStaticObjects()
        measureMapEntryToFirstRepresentation()
    }

    @Test
    fun continuousPan() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = staticObjectsMetrics(),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.WARM,
        iterations = MeasuredIterations,
        setupBlock = {
            pressHome()
            startActivityWithStaticObjects()
            device.waitForTag(HomeIndividualTag).click()
            waitForMapShellAndContent()
        }
    ) {
        device.panHorizontally()
    }

    @Test
    fun continuousPanVertically() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.WARM,
        iterations = MeasuredIterations,
        setupBlock = { openIndividualMap() }
    ) {
        val viewport = device.waitForTag(MapViewportTag)
        val bounds = viewport.visibleBounds
        device.swipe(
            bounds.centerX(),
            bounds.centerY() + bounds.height() / 3,
            bounds.centerX(),
            bounds.centerY() - bounds.height() / 3,
            PanGestureSteps
        )
    }

    @Test
    fun zoomInAndOut() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.WARM,
        iterations = MeasuredIterations,
        setupBlock = { openIndividualMap() }
    ) {
        val viewport = device.waitForTag(MapViewportTag)
        viewport.pinchOpen(PinchPercent, PinchGestureSteps)
        viewport.pinchClose(PinchPercent, PinchGestureSteps)
    }

    @Test
    fun crossRegionBoundariesWithColdMapCache() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = staticObjectsMetrics(),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.COLD,
        iterations = MeasuredIterations,
        setupBlock = { pressHome() }
    ) {
        startActivityWithStaticObjects()
        device.waitForTag(HomeIndividualTag).click()
        waitForMapShellAndContent()
        device.panAcrossMultipleRegions()
    }

    @Test
    fun repeatedPanWithWarmMapCache() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = staticObjectsMetrics(),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.WARM,
        iterations = MeasuredIterations,
        setupBlock = { openIndividualMap() }
    ) {
        device.panHorizontally()
        device.panHorizontally()
    }

    @Test
    fun pinchZoomWithPan() = benchmarkRule.measureRepeated(
        packageName = TargetPackage,
        metrics = staticObjectsMetrics(),
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.WARM,
        iterations = MeasuredIterations,
        setupBlock = {
            pressHome()
            startActivityWithStaticObjects()
            device.waitForTag(HomeIndividualTag).click()
            waitForMapShellAndContent()
        }
    ) {
        val viewport = device.waitForTag(MapViewportTag)
        viewport.pinchOpen(PinchPercent, PinchGestureSteps)
        val bounds = viewport.visibleBounds
        device.swipe(
            bounds.centerX() + bounds.width() / 4,
            bounds.centerY(),
            bounds.centerX() - bounds.width() / 4,
            bounds.centerY(),
            PanGestureSteps
        )
    }

    private fun MacrobenchmarkScope.openIndividualMap() {
        pressHome()
        startActivityWithStaticObjects()
        device.waitForTag(HomeIndividualTag).click()
        waitForMapShellAndContent()
    }

    private fun MacrobenchmarkScope.startActivityWithStaticObjects() {
        startActivityAndWait { intent ->
            intent.putExtra(
                "diagnostic_static_objects_enabled",
                staticObjectsEnabled
            )
        }
    }

    private fun MacrobenchmarkScope.measureMapEntryToFirstRepresentation() {
        Trace.beginSection(MapEntryToShellTrace)
        try {
            device.waitForTag(HomeIndividualTag).click()
            device.waitForTag(MapShellTag)
        } finally {
            Trace.endSection()
        }

        Trace.beginSection(MapShellToContentTrace)
        try {
            device.waitForContentReady()
        } finally {
            Trace.endSection()
        }
    }

    private fun MacrobenchmarkScope.waitForMapShellAndContent() {
        device.waitForTag(MapShellTag)
        device.waitForContentReady()
    }

    private fun staticObjectsMetrics() = listOf(
        FrameTimingMetric(),
        TraceSectionMetric(
            sectionName = StaticObjectsDecodeTrace,
            mode = TraceSectionMetric.Mode.Count,
            label = "staticObjectsDecodeCount",
            targetPackageOnly = true
        ),
        TraceSectionMetric(
            sectionName = StaticObjectsLodSelectionTrace,
            mode = TraceSectionMetric.Mode.Count,
            label = "staticObjectsLodSelectionCount",
            targetPackageOnly = true
        ),
        TraceSectionMetric(
            sectionName = StaticObjectsPrefetchSelectionTrace,
            mode = TraceSectionMetric.Mode.Count,
            label = "staticObjectsPrefetchSelectionCount",
            targetPackageOnly = true
        ),
        TraceSectionMetric(
            sectionName = StaticObjectsRequestTrace,
            mode = TraceSectionMetric.Mode.Count,
            label = "staticObjectsRequestCount",
            targetPackageOnly = true
        ),
        TraceSectionMetric(
            sectionName = StaticObjectsPublicationTrace,
            mode = TraceSectionMetric.Mode.Count,
            label = "staticObjectsPublicationCount",
            targetPackageOnly = true
        )
    )

    private fun UiDevice.panHorizontally() {
        val viewport = waitForTag(MapViewportTag)
        val bounds = viewport.visibleBounds
        swipe(
            bounds.centerX() + bounds.width() / 3,
            bounds.centerY(),
            bounds.centerX() - bounds.width() / 3,
            bounds.centerY(),
            PanGestureSteps
        )
    }

    private fun UiDevice.panAcrossMultipleRegions() {
        val viewport = waitForTag(MapViewportTag)
        val bounds = viewport.visibleBounds
        repeat(RegionCrossingSwipes) {
            swipe(
                bounds.centerX() + bounds.width() / 3,
                bounds.centerY(),
                bounds.centerX() - bounds.width() / 3,
                bounds.centerY(),
                PanGestureSteps
            )
        }
    }

    private fun UiDevice.waitForTag(tag: String): UiObject2 =
        wait(Until.findObject(By.res(tag)), UiWaitTimeoutMillis)
            ?: error("No se encontró el test tag '$tag' en la aplicación objetivo.")

    private fun UiDevice.waitForContentReady(): UiObject2 =
        wait(Until.findObject(By.desc(MapContentReadyDescription)), UiContentWaitTimeoutMillis)
            ?: error("No se encontró el estado accesible '$MapContentReadyDescription'.")

    private companion object {
        const val TargetPackage = "mx.tec.a01739511.aprendizajevial"
        const val MapEntryToShellTrace = "AprendizajeVial.benchmark.map.entry-to-shell"
        const val MapShellToContentTrace = "AprendizajeVial.benchmark.map.shell-to-content"
        const val StaticObjectsDecodeTrace = "AprendizajeVial.map.static-objects-decode"
        const val StaticObjectsLodSelectionTrace = "AprendizajeVial.map.static-objects-lod-selection"
        const val StaticObjectsPrefetchSelectionTrace = "AprendizajeVial.map.static-objects-prefetch-selection"
        const val StaticObjectsRequestTrace = "AprendizajeVial.map.static-objects-request"
        const val StaticObjectsPublicationTrace = "AprendizajeVial.map.static-objects-publication"
        const val HomeIndividualTag = "home-individual"
        const val MapShellTag = "individual-map-shell"
        const val MapViewportTag = "individual-map-viewport"
        const val MapContentReadyDescription = "Mapa listo"
        const val MeasuredIterations = 10
        const val PanGestureSteps = 120
        const val PinchPercent = 0.6f
        const val PinchGestureSteps = 60
        const val RegionCrossingSwipes = 4
        const val UiWaitTimeoutMillis = 15_000L
        const val UiContentWaitTimeoutMillis = 30_000L
        val staticObjectsEnabled: Boolean
            get() = InstrumentationRegistry.getArguments()
                .getString("static_objects_enabled")
                ?.toBooleanStrictOrNull()
                ?: true
    }
}
