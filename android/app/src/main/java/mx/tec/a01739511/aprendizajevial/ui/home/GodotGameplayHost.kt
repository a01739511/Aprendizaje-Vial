package mx.tec.a01739511.aprendizajevial.ui.home

import android.app.Activity
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotAndroidEngineBridge
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotGameHostProcess
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotGameRegistry
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotLaunchStatus
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import kotlinx.coroutines.flow.flowOf

/**
 * Reusable native gameplay surface. It reuses the process engine warmed during
 * the native intro and displays a native status until the Godot host is ready.
 */
@Composable
fun GodotGameplayHost(
    route: AppRoute?,
    onResult: (GameResult) -> Unit,
    registry: GodotGameRegistry = GodotGameRegistry.default(),
    prepareForGameplay: Boolean = false,
    onFinish: () -> Unit = {},
    onLaunchFailure: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activity = LocalContext.current as? Activity
    val existingHost = remember {
        GodotGameHostProcess.current()
    }
    val bridge = remember(activity, existingHost) {
        if (existingHost != null) {
            null
        } else activity?.let {
            GodotAndroidEngineBridge(
                activity = it,
                onDiagnostic = { message -> Log.d("GodotGameHost", message) }
            )
        }
    }
    val host = remember(existingHost, bridge, registry) {
        existingHost ?: bridge?.let {
            GodotGameHostProcess.obtain(
                registry = registry,
                engine = it,
                onResult = onResult,
                onDiagnostic = { message -> Log.d("GodotGameHost", message) }
            )
        }
    }
    val gameplayReadiness = remember(host) { host?.gameplayReadiness ?: flowOf(false) }
    val gameplayReady by gameplayReadiness.collectAsState(initial = host?.isGameplayReady ?: false)
    val initializationError by remember(host) {
        host?.initializationError ?: flowOf(null)
    }.collectAsState(initial = null)
    var status by remember { mutableStateOf<GodotLaunchStatus?>(null) }

    SideEffect { host?.setResultListener(onResult) }

    LaunchedEffect(route, host) {
        status = if (route is AppRoute.Gameplay && host != null) {
            host.start(route.context).status.also { launchStatus ->
                if (launchStatus != GodotLaunchStatus.STARTED &&
                    launchStatus != GodotLaunchStatus.ACTIVE_SESSION
                ) onLaunchFailure()
            }
        } else if (route is AppRoute.Gameplay) {
            GodotLaunchStatus.ENGINE_UNAVAILABLE.also { onLaunchFailure() }
        } else {
            host?.releaseActiveSession()
            null
        }
    }

    val state = if (route is AppRoute.Gameplay && initializationError != null) {
        "engine-unavailable"
    } else when (status) {
        GodotLaunchStatus.STARTED -> if (gameplayReady) "started" else "preparing"
        GodotLaunchStatus.UNKNOWN_GAME -> "unknown-game"
        GodotLaunchStatus.UNSUPPORTED_CONFIGURATION -> "unsupported-configuration"
        GodotLaunchStatus.CONTRACT_MISMATCH -> "contract-mismatch"
        GodotLaunchStatus.ACTIVE_SESSION -> "active-session"
        GodotLaunchStatus.ENGINE_UNAVAILABLE -> "engine-unavailable"
        null -> "idle"
    }
    val surfaceModifier = if (route is AppRoute.Gameplay || prepareForGameplay) {
        modifier.fillMaxSize()
    } else {
        // Keep Godot's SurfaceView attached so its main loop and threaded
        // scene preloads can finish during the native intro and app screens.
        // This 1dp surface sits entirely outside the display and receives no
        // app input until the same view expands into the gameplay route.
        modifier.size(1.dp).absoluteOffset(x = (-2).dp, y = (-2).dp)
    }
    GodotGameplaySurface(
        renderView = host?.renderView,
        state = state,
        modifier = surfaceModifier
            .testTag("gameplay-route")
            .semantics { stateDescription = state }
    )
}

/**
 * Shows the process-owned Godot render surface directly.
 */
@Composable
fun GodotGameplaySurface(
    renderView: View?,
    state: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101827))
    ) {
        renderView?.let { view ->
            AndroidView(
                factory = {
                    // A process-owned Godot view can outlive its Activity. Compose
                    // may still hold it in the previous AndroidViewHolder while a
                    // replacement Activity is being attached.
                    (view.parent as? ViewGroup)?.removeView(view)
                    view
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("gameplay-godot-surface")
            )
        }
        if (state in setOf("unknown-game", "unsupported-configuration", "contract-mismatch", "engine-unavailable")) {
            val message = when (state) {
                "unknown-game" -> "Este minijuego no está disponible."
                "unsupported-configuration" -> "Este minijuego no admite esta configuración."
                "contract-mismatch" -> "La versión del minijuego no es compatible."
                "engine-unavailable" -> "No se pudo iniciar Godot."
                else -> "No se pudo iniciar el minijuego."
            }
            Text(
                text = message,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).testTag("gameplay-status")
            )
        }
    }
}
