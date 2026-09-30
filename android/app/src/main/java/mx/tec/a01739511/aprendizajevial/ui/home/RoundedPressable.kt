package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class RoundedPressableAction {
    CLOSE,
    RANDOM,
    PLAY,
    EXTERNAL_LINK
}

enum class RoundedPressableShape {
    ROUNDED,
    CIRCLE
}

data class RoundedPressableContract(
    val action: RoundedPressableAction,
    val rippleEnabled: Boolean,
    val shape: RoundedPressableShape
) {
    companion object {
        fun forAction(action: RoundedPressableAction): RoundedPressableContract =
            RoundedPressableContract(
                action = action,
                rippleEnabled = true,
                shape = when (action) {
                    RoundedPressableAction.CLOSE,
                    RoundedPressableAction.RANDOM -> RoundedPressableShape.CIRCLE
                    RoundedPressableAction.PLAY,
                    RoundedPressableAction.EXTERNAL_LINK -> RoundedPressableShape.ROUNDED
                }
            )
    }
}

/** Shared rounded action surface; clickable supplies the Material ripple indication. */
@Composable
fun RoundedPressable(
    action: RoundedPressableAction,
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(22.dp),
    border: BorderStroke? = null,
    contentDescription: String? = null,
    content: @Composable () -> Unit
) {
    RoundedPressableContract.forAction(action)
    Surface(
        modifier = modifier
            .clip(shape)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .interactiveClickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        shape = shape,
        color = color,
        border = border
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
