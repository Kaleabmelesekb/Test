package et.hig.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import et.hig.app.data.Settings
import et.hig.app.data.ThemeChoice

/** Deep green and gold on paper: a law book, not a settings menu. */
private val Light = lightColorScheme(
    primary = Color(0xFF0F5C3D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCBE9D9),
    onPrimaryContainer = Color(0xFF06301F),
    secondary = Color(0xFF7A5700),
    secondaryContainer = Color(0xFFF6E3B4),
    onSecondaryContainer = Color(0xFF2A1D00),
    tertiary = Color(0xFF8C3B1E),
    tertiaryContainer = Color(0xFFFBE0D4),
    onTertiaryContainer = Color(0xFF3A1206),
    background = Color(0xFFFBF8F1),
    onBackground = Color(0xFF1B1C19),
    surface = Color(0xFFFBF8F1),
    onSurface = Color(0xFF1B1C19),
    surfaceVariant = Color(0xFFEAE6DA),
    onSurfaceVariant = Color(0xFF4A4A42),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2E8),
    surfaceContainer = Color(0xFFF2EDE1),
    surfaceContainerHigh = Color(0xFFECE7DA),
    surfaceContainerHighest = Color(0xFFE6E1D3),
)

private val Sepia = Light.copy(
    primary = Color(0xFF6B4A12),
    primaryContainer = Color(0xFFEBD7A8),
    onPrimaryContainer = Color(0xFF2B1C00),
    background = Color(0xFFF3E9D2),
    onBackground = Color(0xFF3A2E1C),
    surface = Color(0xFFF3E9D2),
    onSurface = Color(0xFF3A2E1C),
    surfaceVariant = Color(0xFFE5D8BA),
    onSurfaceVariant = Color(0xFF5B4C33),
    surfaceContainerLowest = Color(0xFFF8F0DC),
    surfaceContainerLow = Color(0xFFEEE3C9),
    surfaceContainer = Color(0xFFEADEC2),
    surfaceContainerHigh = Color(0xFFE5D8BA),
    surfaceContainerHighest = Color(0xFFDFD1B1),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF86D4AD),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF17503A),
    onPrimaryContainer = Color(0xFFC3F1D8),
    secondary = Color(0xFFE9C46A),
    secondaryContainer = Color(0xFF574100),
    onSecondaryContainer = Color(0xFFFFDF99),
    tertiary = Color(0xFFFFB59A),
    tertiaryContainer = Color(0xFF5E2B17),
    onTertiaryContainer = Color(0xFFFFDBCF),
    background = Color(0xFF101411),
    onBackground = Color(0xFFE2E3DD),
    surface = Color(0xFF101411),
    onSurface = Color(0xFFE2E3DD),
    surfaceVariant = Color(0xFF333A35),
    onSurfaceVariant = Color(0xFFC0C9C1),
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF171C19),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF262B27),
    surfaceContainerHighest = Color(0xFF303632),
)

private val Black = Dark.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0E0C),
    surfaceContainer = Color(0xFF111411),
    surfaceContainerHigh = Color(0xFF1A1E1B),
    surfaceContainerHighest = Color(0xFF242925),
)

val HighlightColors = listOf(Color(0xFFFFC93C), Color(0xFF66BB6A), Color(0xFF42A5F5), Color(0xFFEC6A9C))
val HighlightNames = listOf("Yellow", "Green", "Blue", "Pink")

fun Settings.readingStyle(): TextStyle = TextStyle(
    fontFamily = if (serif) FontFamily.Serif else FontFamily.SansSerif,
    fontSize = textSize.sp,
    lineHeight = (textSize * lineSpacing).sp,
)

@Composable
fun HigTheme(settings: Settings, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val colors: ColorScheme = when (settings.theme) {
        ThemeChoice.SYSTEM -> if (systemDark) Dark else Light
        ThemeChoice.LIGHT -> Light
        ThemeChoice.SEPIA -> Sepia
        ThemeChoice.DARK -> Dark
        ThemeChoice.BLACK -> Black
    }
    val dark = colors.background.luminance() < 0.5f
    val view = LocalView.current
    SideEffect {
        // Status bar icons follow the app's theme, not only the phone's.
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
