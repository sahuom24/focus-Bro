package dev.breakmode.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB6D9FF),
    onPrimary = Color(0xFF10283E),
    primaryContainer = Color(0xFF29445D),
    onPrimaryContainer = Color(0xFFDBEDFF),
    secondaryContainer = Color(0xFF304254),
    onSecondaryContainer = Color(0xFFDDEBFA),
    secondary = Color(0xFF9FD6FF),
    onSecondary = Color(0xFF05202E),
    tertiary = Color(0xFFD9C2FF),
    background = Color(0xFF0A0C10),
    onBackground = Color(0xFFF0F0F0),
    surface = Color(0xFF151B23),
    onSurface = Color(0xFFF0F0F0),
    surfaceVariant = Color(0xFF232E3A),
    onSurfaceVariant = Color(0xFFB8C4D1),
    outline = Color(0xFF56677B),
    error = Color(0xFFFFB4AB),
)

@Composable
fun BreakModeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = {
            CompositionLocalProvider(
                LocalContentColor provides DarkColors.onBackground,
                content = content,
            )
        },
    )
}
