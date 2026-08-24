package mx.tec.a01739511.aprendizajevial.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = AdoRed,
    secondary = AdoPurpleLight,
    tertiary = AdoRedLight,
    background = AdoPurpleDeep,
    surface = AdoPurpleDark,
    onPrimary = AdoWhite,
    onSecondary = AdoWhite,
    onTertiary = AdoWhite,
    onBackground = AdoWhite,
    onSurface = AdoWhite
)

private val LightColorScheme = lightColorScheme(
    primary = AdoRed,
    secondary = AdoPurple,
    tertiary = AdoPurpleLight,
    background = AdoPurpleDeep,
    surface = AdoPurpleDark,
    onPrimary = AdoWhite,
    onSecondary = AdoWhite,
    onTertiary = AdoWhite,
    onBackground = AdoWhite,
    onSurface = AdoWhite
)

@Composable
fun AprendizajeVialTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
