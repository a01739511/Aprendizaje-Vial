package mx.tec.a01739511.aprendizajevial.ui.home.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StaticMapDecorationRetainerTest {
    @Test
    fun transformationChanges_reuseTheSameFrameAndShadow_withoutPreparingShadowAgain() {
        val frame = FrameAsset("outer-frame")
        var shadowPreparations = 0
        val retainer = StaticMapDecorationRetainer(frame) { source ->
            shadowPreparations += 1
            ShadowAsset("shadow-for-${source.id}")
        }

        val initial = retainer.present(
            StaticMapTransform(scale = 1f, translationX = 0f, translationY = 0f)
        )
        val transformed = retainer.present(
            StaticMapTransform(scale = 3f, translationX = 28f, translationY = -14f)
        )

        assertSame(initial.decoration, transformed.decoration)
        assertSame(frame, transformed.decoration.frame)
        assertSame(initial.decoration.shadow, transformed.decoration.shadow)
        assertEquals(1, shadowPreparations)
        assertNotEquals(initial.transform, transformed.transform)
    }

    private data class FrameAsset(val id: String)

    private data class ShadowAsset(val id: String)
}
