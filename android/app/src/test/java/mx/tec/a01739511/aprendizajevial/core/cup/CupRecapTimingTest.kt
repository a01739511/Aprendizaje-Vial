package mx.tec.a01739511.aprendizajevial.core.cup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CupRecapTimingTest {
    @Test
    fun accelerationCannotSkipTheMinimumRecapDuration() {
        assertFalse(CupRecapTiming.canAdvance(1_000L, accelerated = false))
        assertFalse(CupRecapTiming.canAdvance(1_000L, accelerated = true))
        assertTrue(CupRecapTiming.canAdvance(1_400L, accelerated = true))
        assertFalse(CupRecapTiming.canAdvance(3_199L, accelerated = false))
        assertTrue(CupRecapTiming.canAdvance(3_200L, accelerated = false))
    }
}
