package mx.tec.a01739511.aprendizajevial.ui.home

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.max
import mx.tec.a01739511.aprendizajevial.core.cup.CupRecapTiming
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowSnapshot

/** Native, mandatory recap surface for one completed cup round. */
@Composable
fun CupRecapScreen(
    snapshot: CupFlowSnapshot,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recapKey = "${snapshot.sessionId}:${snapshot.completedRounds}"
    val startedAtMillis = rememberSaveable(recapKey) { SystemClock.uptimeMillis() }
    val progress = remember(recapKey) { Animatable(0f) }
    var accelerated by rememberSaveable(recapKey) { mutableStateOf(false) }

    LaunchedEffect(recapKey, accelerated) {
        val elapsedMillis = (SystemClock.uptimeMillis() - startedAtMillis).coerceAtLeast(0L)
        val targetDuration = CupRecapTiming.targetDurationMillis(accelerated)
        val remainingMillis = max(0L, targetDuration - elapsedMillis)
        if (remainingMillis > 0L) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = remainingMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    easing = LinearEasing
                )
            )
        } else {
            progress.snapTo(1f)
        }
        onContinue()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("cup-recap-screen")
            .semantics {
                stateDescription =
                    "cup-recap:${snapshot.completedRounds}/${snapshot.roundGameIds.size}"
            }
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Ronda ${snapshot.completedRounds} completada")
        snapshot.lastResult?.let { result ->
            Text("Resultado: ${result.status}")
        }
        snapshot.points.toSortedMap().forEach { (targetId, points) ->
            Text("$targetId: $points")
        }
        LinearProgressIndicator(
            progress = { progress.value },
            modifier = Modifier.padding(vertical = 16.dp)
        )
        Button(
            onClick = interactiveButtonAction { accelerated = true },
            enabled = !accelerated,
            modifier = Modifier.testTag("cup-recap-continue")
        ) {
            Text(if (accelerated) "ACELERANDO" else "ACELERAR")
        }
    }
}
