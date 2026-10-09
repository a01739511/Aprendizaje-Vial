package mx.tec.a01739511.aprendizajevial.ui.home

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class MiniGameArtworkWarmupTest {
    @Test
    fun warmupDecodesAllDistinctMiniGameArtworkBeforeTheFirstVisit() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = MiniGameArtworkWarmupRepository(
            resources = context.resources,
            cache = LruResourceCache(capacity = 8)
        )
        val scheduler = DefaultAppTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec()
            assertEquals(true, coordinator.submit(spec))
            coordinator.enable()

            for (attempt in 0 until 250) {
                if (coordinator.state(spec.key) == WarmupState.READY) break
                SystemClock.sleep(20)
            }

            assertEquals(WarmupState.READY, coordinator.state(spec.key))
            assertNotNull(repository.imageFor("minigame_memorama"))
            assertNotNull(repository.imageFor("minigame_carrera_reacciones"))
            assertNull(repository.imageFor("minigame_cruza_calle"))
            assertNull(repository.imageFor("minigame_puntos_calma"))
            assertNull(repository.imageFor("minigame_frena_tiempo"))
        } finally {
            coordinator.close()
            scheduler.close()
        }
    }
}
