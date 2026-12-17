package et.hig.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import et.hig.app.data.Settings
import et.hig.app.data.ThemeChoice

val BarGreen = Color(0xFF0E4B36)

private val Light = lightColorScheme(
    primary = BarGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBCB),
    onPrimaryContainer = Color(0xFF06270A),
    secondaryContainer = Color(0xFFFFE08A),
    onSecondaryContainer = Color(0xFF2B2100),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFE6ECE3),
    surfaceContainerLow = Color(0xFFF4F6F3),
    surfaceContainer = Color(0xFFF4F6F3),
    surfaceContainerHigh = Color(0xFFEDF0EB),
    surfaceContainerHighest = Color(0xFFE6EAE3),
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

private val Dark = darkColorScheme(
    primary = Color(0xFF8FD694),
    onPrimary = Color(0xFF06270A),
    primaryContainer = Color(0xFF1D4A22),
    onPrimaryContainer = Color(0xFFCDEBCB),
    secondaryContainer = Color(0xFF4E4415),
    onSecondaryContainer = Color(0xFFFFE9A6),
    background = Color(0xFF0E140F),
    surface = Color(0xFF0E140F),
    onSurface = Color(0xFFE4E9E2),
    surfaceVariant = Color(0xFF29332A),
    surfaceContainerLow = Color(0xFF172018),
    surfaceContainer = Color(0xFF172018),
    surfaceContainerHigh = Color(0xFF1D271E),
    surfaceContainerHighest = Color(0xFF233025),
)

private val Black = Dark.copy(background = Color.Black, surface = Color.Black)

val HighlightColors = listOf(Color(0xFFFFC93C), Color(0xFF66BB6A), Color(0xFF42A5F5), Color(0xFFEC6A9C))
val HighlightNames = listOf("Yellow", "Green", "Blue", "Pink")

fun Settings.readingStyle() = TextStyle(
    fontFamily = if (serif) FontFamily.Serif else FontFamily.SansSerif,
    fontSize = textSize.sp,
    lineHeight = (textSize * lineSpacing).sp,
)

/** Law text itself: runs to both edges. No hyphens are added to the wording. */
fun Settings.bodyStyle() = readingStyle().copy(
    textAlign = if (justify) TextAlign.Justify else TextAlign.Start,
    lineBreak = LineBreak.Paragraph,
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
    MaterialTheme(
        shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp),
            small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(18.dp),
        ),
        colorScheme = colors,
        content = content,
    )
}
