package mx.tec.a01739511.aprendizajevial.ui.home

import android.app.Activity
import android.util.Log
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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

/**
 * Reusable native gameplay surface. The engine and render surface are created
 * only when this GAMEPLAY destination is composed.
 */
@Composable
fun GodotGameplayHost(
    route: AppRoute,
    onResult: (GameResult) -> Unit,
    onFinish: () -> Unit = {},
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
    val host = remember(existingHost, bridge) {
        existingHost ?: bridge?.let {
            GodotGameHostProcess.obtain(
                registry = GodotGameRegistry.default(),
                engine = it,
                onResult = onResult,
                onDiagnostic = { message -> Log.d("GodotGameHost", message) }
            )
        }
    }
    var status by remember { mutableStateOf<GodotLaunchStatus?>(null) }

    SideEffect { host?.setResultListener(onResult) }

    LaunchedEffect(route, host) {
        status = if (route is AppRoute.Gameplay && host != null) {
            host.start(route.context).status
        } else if (route is AppRoute.Gameplay) {
            GodotLaunchStatus.ENGINE_UNAVAILABLE
        } else {
            null
        }
    }
    DisposableEffect(host) {
        onDispose { host?.releaseActiveSession() }
    }

    val state = when (status) {
        GodotLaunchStatus.STARTED -> "started"
        GodotLaunchStatus.UNKNOWN_GAME -> "unknown-game"
        GodotLaunchStatus.CONTRACT_MISMATCH -> "contract-mismatch"
        GodotLaunchStatus.ACTIVE_SESSION -> "active-session"
        GodotLaunchStatus.ENGINE_UNAVAILABLE -> "engine-unavailable"
        null -> "idle"
    }
    GameplayPlaceholder(
        renderView = host?.renderView,
        onFinish = {
            host?.releaseActiveSession()
            onFinish()
        },
        modifier = modifier
            .testTag("gameplay-route")
            .semantics { stateDescription = state }
    )
}

/**
 * Temporary gameplay surface. Replace the content inside this function with
 * the real host for the selected minigame while preserving the process-owned
 * [renderView] and the [onFinish] lifecycle callback.
 */
@Composable
fun GameplayPlaceholder(
    renderView: View?,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        renderView?.let { view ->
            AndroidView(
                factory = { view },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("gameplay-godot-surface")
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .testTag("gameplay-placeholder-overlay")
                .semantics { stateDescription = "white overlay over Godot surface" },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "Gameplay",
                    modifier = Modifier.testTag("gameplay-placeholder-text")
                )
                Button(
                    onClick = interactiveButtonAction(onFinish),
                    modifier = Modifier.testTag("gameplay-placeholder-finish")
                ) {
                    Text("Finalizar gameplay")
                }
            }
        }
    }
}
