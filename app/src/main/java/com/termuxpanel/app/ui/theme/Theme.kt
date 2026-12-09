package com.termuxpanel.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFF3DDC84)
val Info = Color(0xFF4FC3F7)
val Warn = Color(0xFFFFB74D)
val Danger = Color(0xFFEF5350)

private val Dark = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF00210F),
    secondary = Info,
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF121820),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1B2430),
    onSurfaceVariant = Color(0xFF9FB0C0),
    outline = Color(0xFF2C3A4A),
    error = Danger,
)

private val Light = lightColorScheme(
    primary = Color(0xFF0B8A4A),
    onPrimary = Color.White,
    secondary = Color(0xFF0277BD),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0B0F14),
    surface = Color.White,
    onSurface = Color(0xFF0B0F14),
    surfaceVariant = Color(0xFFE6ECF2),
    onSurfaceVariant = Color(0xFF4A5B6C),
    outline = Color(0xFFC5D0DB),
    error = Color(0xFFC62828),
)

@Composable
fun TermuxPanelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content,
    )
}
