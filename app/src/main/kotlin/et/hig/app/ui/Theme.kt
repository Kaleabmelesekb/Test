package et.hig.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import et.hig.app.data.Settings
import et.hig.app.data.ThemeChoice

val BarGreen = Color(0xFF083D0E)

private val Light = lightColorScheme(
    primary = BarGreen,
    background = Color(0xFFF1F1F1),
    surface = Color(0xFFF1F1F1),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
)

private val Sepia = Light.copy(
    background = Color(0xFFF3E9D2),
    surface = Color(0xFFF3E9D2),
    onSurface = Color(0xFF3A2E1C),
    surfaceContainerLow = Color(0xFFF9F2E0),
    surfaceContainer = Color(0xFFF9F2E0),
    surfaceContainerHigh = Color(0xFFF9F2E0),
    surfaceContainerHighest = Color(0xFFF9F2E0),
)

private val Dark = darkColorScheme(primary = Color(0xFF8FD694))

private val Black = Dark.copy(background = Color.Black, surface = Color.Black)

val HighlightColors = listOf(Color(0xFFFFC93C), Color(0xFF66BB6A), Color(0xFF42A5F5), Color(0xFFEC6A9C))
val HighlightNames = listOf("Yellow", "Green", "Blue", "Pink")

fun Settings.readingStyle() = TextStyle(
    fontFamily = if (serif) FontFamily.Serif else FontFamily.SansSerif,
    fontSize = textSize.sp,
    lineHeight = (textSize * lineSpacing).sp,
)

@Composable
fun HigTheme(settings: Settings, content: @Composable () -> Unit) {
    val colors = when (settings.theme) {
        ThemeChoice.SYSTEM -> if (isSystemInDarkTheme()) Dark else Light
        ThemeChoice.LIGHT -> Light
        ThemeChoice.SEPIA -> Sepia
        ThemeChoice.DARK -> Dark
        ThemeChoice.BLACK -> Black
    }
    val view = LocalView.current
    SideEffect {
        // The top bar is dark green in every theme, so the status bar icons stay light.
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
    }
    MaterialTheme(colorScheme = colors, content = content)
}
