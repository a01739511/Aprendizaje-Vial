package mx.tec.a01739511.aprendizajevial.core.gameplay

import org.godotengine.godot.Dictionary
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.SignalInfo
import org.godotengine.godot.plugin.UsedByGodot

/**
 * The only runtime plugin registered with the single embedded engine.
 * Signals enter the Godot scene; annotated methods return terminal messages.
 */
class GodotProtocolPlugin(
    godot: Godot,
    private val onReady: () -> Unit,
    private val onGameplayReady: (String) -> Unit,
    private val onResult: (Map<String, Any?>) -> Unit,
    private val audioEnabledState: () -> Boolean,
    private val onAudioEnabledRequested: (Boolean) -> Unit,
    private val onRenderedFrame: () -> Unit
) : GodotPlugin(godot) {
    companion object {
        const val PLUGIN_NAME = "AprendizajeVialProtocol"
        const val START_SIGNAL = "start_game"
        const val CANCEL_SIGNAL = "cancel_game"
        const val HOST_READY_METHOD = "hostReady"
        const val GAMEPLAY_READY_METHOD = "gameplayReady"
        const val PUBLISH_RESULT_METHOD = "publishResult"
        const val GET_AUDIO_ENABLED_METHOD = "getAudioEnabled"
        const val REQUEST_AUDIO_ENABLED_METHOD = "requestAudioEnabled"
        const val REPORT_RENDERED_FRAME_METHOD = "reportRenderedFrame"

        val START_GAME = SignalInfo(START_SIGNAL, Dictionary::class.java)
        val CANCEL_GAME = SignalInfo(CANCEL_SIGNAL, String::class.java)
        val AUDIO_ENABLED_CHANGED = SignalInfo("audio_enabled_changed", Boolean::class.javaObjectType)
    }

    override fun getPluginName(): String = PLUGIN_NAME

    override fun getPluginSignals(): Set<SignalInfo> = setOf(
        START_GAME,
        CANCEL_GAME,
        AUDIO_ENABLED_CHANGED
    )

    override fun getPluginMethods(): List<String> = listOf(
        HOST_READY_METHOD,
        GAMEPLAY_READY_METHOD,
        PUBLISH_RESULT_METHOD,
        GET_AUDIO_ENABLED_METHOD,
        REQUEST_AUDIO_ENABLED_METHOD,
        REPORT_RENDERED_FRAME_METHOD
    )

    fun sendStart(payload: Map<String, Any?>) {
        emitSignal(START_SIGNAL, payload.toGodotDictionary())
    }

    fun sendCancel(sessionId: String) {
        emitSignal(CANCEL_SIGNAL, sessionId)
    }

    fun sendAudioEnabled(enabled: Boolean) {
        emitSignal(AUDIO_ENABLED_CHANGED.name, enabled)
    }

    @UsedByGodot
    fun hostReady() {
        onReady()
    }

    @UsedByGodot
    fun gameplayReady(sessionId: String) {
        onGameplayReady(sessionId)
    }

    @UsedByGodot
    fun publishResult(message: Dictionary) {
        onResult(message.toAndroidMap())
    }

    @UsedByGodot
    fun getAudioEnabled(): Boolean = audioEnabledState()

    @UsedByGodot
    fun requestAudioEnabled(enabled: Boolean) {
        onAudioEnabledRequested(enabled)
    }

    @UsedByGodot
    fun reportRenderedFrame() {
        onRenderedFrame()
    }
}

private fun Map<String, Any?>.toGodotDictionary(): Dictionary = Dictionary().also { target ->
    forEach { (key, value) -> target[key] = value.toGodotValue() }
}

private fun Any?.toGodotValue(): Any? = when (this) {
    is Map<*, *> -> Dictionary().also { target ->
        forEach { (key, value) ->
            if (key is String) target[key] = value.toGodotValue()
        }
    }
    is List<*> -> map { value -> value.toGodotValue() }.toTypedArray()
    else -> this
}

private fun Dictionary.toAndroidMap(): Map<String, Any?> = entries.associate { (key, value) ->
    key to value
}
