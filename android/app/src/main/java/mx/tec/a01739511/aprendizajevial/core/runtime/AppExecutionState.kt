package mx.tec.a01739511.aprendizajevial.core.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import java.util.UUID
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSessionController
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowController
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress

/**
 * Owns state whose lifetime is one app execution.
 *
 * The Activity-scoped ViewModel survives configuration recreation, but has no
 * SavedStateHandle or disk-backed dependency, so a new process gets new state.
 */
class AppExecutionState : ViewModel() {
    val namespace: String = UUID.randomUUID().toString()

    val individualPlaceProgression = IndividualPlaceProgression(
        manifest = IndividualPlaceManifest.default(),
        progress = IndividualProgress(InMemoryIndividualProgressStore())
    )
    val cupControllerState = mutableStateOf<CupFlowController?>(null)

    private var audioSessionController: AudioSessionController? = null

    fun audioControllerOrCreate(create: () -> AudioSessionController): AudioSessionController =
        audioSessionController ?: create().also { audioSessionController = it }

    override fun onCleared() {
        audioSessionController?.close()
        audioSessionController = null
        super.onCleared()
    }
}

/**
 * Groups saveable Compose state by one in-process execution.
 *
 * The namespace is retained by the Activity-scoped ViewModel across
 * configuration recreation and regenerated after process creation. Changing
 * it changes the saveable group
 * key, so a Bundle from an earlier process cannot restore a new execution.
 */
@Composable
fun AppExecutionStateBoundary(
    executionNamespace: String,
    content: @Composable () -> Unit
) {
    key(executionNamespace) {
        content()
    }
}
