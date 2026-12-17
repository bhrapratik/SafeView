package dev.pratik.safeview.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Operator palette: dark, high contrast. Zone colours are the main signal. */
object SafeViewColors {
    val Background = Color(0xFF0B0D10)
    val Panel = Color(0xFF12161C)
    val PanelRaised = Color(0xFF1B2129)
    val Border = Color(0xFF3A424D)
    val Text = Color(0xFFF2F4F7)
    val TextMuted = Color(0xFFA6AEBB)
    val OnAccent = Color(0xFF0B0D10)      // dark text on bright buttons

    val Green = Color(0xFF00E676)
    val Yellow = Color(0xFFFFD600)
    val Red = Color(0xFFFF1744)
    val Blue = Color(0xFF5B9DFF)
}

@Composable
fun SafeViewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = SafeViewColors.Background,
            surface = SafeViewColors.Panel,
            primary = SafeViewColors.Green,
            onPrimary = SafeViewColors.OnAccent,
            secondary = SafeViewColors.Blue,
            onBackground = SafeViewColors.Text,
            onSurface = SafeViewColors.Text
        ),
        content = content
    )
}