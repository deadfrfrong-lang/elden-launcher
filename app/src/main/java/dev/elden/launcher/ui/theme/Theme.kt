package dev.elden.launcher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val Gold = Color(0xFFC8A44D)
private val Ember = Color(0xFF9A4A1F)
private val DeepBg = Color(0xFF0E0B08)
private val Surface = Color(0xFF1A140E)

private val DarkColors = darkColorScheme(
    primary = Gold,
    secondary = Ember,
    background = DeepBg,
    surface = Surface,
    surfaceVariant = Color(0xFF292117),
    onSurface = Color(0xFFF2EDE4),
    onSurfaceVariant = Color(0xFFC0B6A6),
    primaryContainer = Color(0xFF3B2E18),
    onPrimaryContainer = Color(0xFFF1D99C),
    outline = Color(0xFF665A45),
)

private val LightColors = lightColorScheme(
    primary = Ember,
    secondary = Gold,
    background = Color(0xFFF6F1E8),
    surface = Color(0xFFFFFBF4),
    surfaceVariant = Color(0xFFEDE4D5),
    onSurface = Color(0xFF241E16),
    onSurfaceVariant = Color(0xFF5F5548),
    primaryContainer = Color(0xFFF0DFC0),
    onPrimaryContainer = Color(0xFF352715),
)

private val LauncherShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun EldenLauncherTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = LauncherShapes,
        content = content,
    )
}
