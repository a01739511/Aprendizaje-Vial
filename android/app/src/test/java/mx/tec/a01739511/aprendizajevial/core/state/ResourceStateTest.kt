package mx.tec.a01739511.aprendizajevial.core.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ResourceStateTest {
    @Test
    fun idleResourceHasNoContent() {
        val state = ResourceState.Idle

        assertNull(state.content)
    }

    @Test
    fun loadingResourceRetainsPreviousContent() {
        val state = ResourceState.Loading("previous")

        assertEquals("previous", state.content)
    }

    @Test
    fun failedResourceExposesErrorAndRetainsPreviousContent() {
        val failure = IllegalStateException("unavailable")
        val state = ResourceState.Failed(failure, "previous")

        assertSame(failure, state.error)
        assertEquals("previous", state.content)
    }

    @Test
    fun readyResourceExposesItsContent() {
        val state = ResourceState.Ready("loaded")

        assertEquals("loaded", state.content)
    }
}
