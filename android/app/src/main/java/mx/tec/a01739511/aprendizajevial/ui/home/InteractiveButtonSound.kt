package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

val LocalInteractiveButtonSound = compositionLocalOf<(() -> Unit)?> { null }

@Composable
fun Modifier.interactiveClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit
): Modifier {
    val playSound = LocalInteractiveButtonSound.current
    return clickable(enabled = enabled, role = role) {
        playSound?.invoke()
        onClick()
    }
}

@Composable
fun interactiveButtonAction(onClick: () -> Unit): () -> Unit {
    val playSound = LocalInteractiveButtonSound.current
    return { playSound?.invoke(); onClick() }
}
