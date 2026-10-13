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
    private val onResult: (Map<String, Any?>) -> Unit
) : GodotPlugin(godot) {
    companion object {
        const val PLUGIN_NAME = "AprendizajeVialProtocol"
        const val START_SIGNAL = "start_game"
        const val CANCEL_SIGNAL = "cancel_game"
        const val HOST_READY_METHOD = "hostReady"
        const val PUBLISH_RESULT_METHOD = "publishResult"

        val START_GAME = SignalInfo(START_SIGNAL, Dictionary::class.java)
        val CANCEL_GAME = SignalInfo(CANCEL_SIGNAL, String::class.java)
    }

    override fun getPluginName(): String = PLUGIN_NAME

    override fun getPluginSignals(): Set<SignalInfo> = setOf(START_GAME, CANCEL_GAME)

    override fun getPluginMethods(): List<String> = listOf(
        HOST_READY_METHOD,
        PUBLISH_RESULT_METHOD
    )

    fun sendStart(payload: Map<String, Any?>) {
        emitSignal(START_SIGNAL, payload.toGodotDictionary())
    }

    fun sendCancel(sessionId: String) {
        emitSignal(CANCEL_SIGNAL, sessionId)
    }

    @UsedByGodot
    fun hostReady() {
        onReady()
    }

    @UsedByGodot
    fun publishResult(message: Dictionary) {
        onResult(message.toAndroidMap())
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
