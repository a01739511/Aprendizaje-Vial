package mx.tec.a01739511.aprendizajevial.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveTest {
    @Test
    fun heightBreakpointIsStrictlyBelow460Dp() {
        assertTrue(appResponsiveMetrics(maxWidth = 1_000.dp, maxHeight = 459.dp).isCompact)
        assertFalse(appResponsiveMetrics(maxWidth = 1_000.dp, maxHeight = 460.dp).isCompact)
        assertFalse(appResponsiveMetrics(maxWidth = 1_000.dp, maxHeight = 461.dp).isCompact)
    }

    @Test
    fun widthBreakpointIsStrictlyBelow760Dp() {
        assertTrue(appResponsiveMetrics(maxWidth = 759.dp, maxHeight = 600.dp).isCompact)
        assertFalse(appResponsiveMetrics(maxWidth = 760.dp, maxHeight = 600.dp).isCompact)
        assertFalse(appResponsiveMetrics(maxWidth = 761.dp, maxHeight = 600.dp).isCompact)
    }

    @Test
    fun eitherCompactDimensionTakesPriorityOverTheOtherDimension() {
        assertTrue(appResponsiveMetrics(maxWidth = 1_000.dp, maxHeight = 459.dp).isCompact)
        assertTrue(appResponsiveMetrics(maxWidth = 759.dp, maxHeight = 600.dp).isCompact)
        assertFalse(appResponsiveMetrics(maxWidth = 760.dp, maxHeight = 460.dp).isCompact)
    }

    @Test
    fun compactAndRegularProfilesExposeStablePublicTokens() {
        val compact = appResponsiveMetrics(maxWidth = 759.dp, maxHeight = 600.dp)
        assertEquals(16.dp, compact.horizontalGutter)
        assertEquals(8.dp, compact.topGutter)
        assertEquals(8.dp, compact.bottomGutter)
        assertEquals(8.dp, compact.sectionGap)
        assertEquals(12.dp, compact.cardGap)
        assertEquals(52.dp, compact.controlHeight)
        assertEquals(58.dp, compact.utilityButtonSize)
        assertEquals(20.dp, compact.titleSize)
        assertEquals(13.dp, compact.bodySize)

        val regular = appResponsiveMetrics(maxWidth = 760.dp, maxHeight = 460.dp)
        assertEquals(42.dp, regular.horizontalGutter)
        assertEquals(18.dp, regular.topGutter)
        assertEquals(22.dp, regular.bottomGutter)
        assertEquals(18.dp, regular.sectionGap)
        assertEquals(36.dp, regular.cardGap)
        assertEquals(82.dp, regular.controlHeight)
        assertEquals(84.dp, regular.utilityButtonSize)
        assertEquals(28.dp, regular.titleSize)
        assertEquals(17.dp, regular.bodySize)
    }
}
