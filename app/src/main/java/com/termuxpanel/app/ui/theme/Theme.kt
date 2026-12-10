package com.termuxpanel.app.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.termuxpanel.app.data.AppSettings
import java.io.File

val Accent = Color(0xFF3DDC84)
val Info = Color(0xFF4FC3F7)
val Warn = Color(0xFFFFB74D)
val Danger = Color(0xFFEF5350)

/** ألوان الخط المتاحة للاختيار (0 = تلقائي تُعرض بشكل منفصل). */
val AppTextPalette = listOf(
    0xFFFFFFFFL, 0xFFE6EDF3L, 0xFF3DDC84L, 0xFF4FC3F7L,
    0xFFFFB74DL, 0xFFF48FB1L, 0xFFB39DDBL, 0xFF111111L,
)
val TermTextPalette = listOf(
    0xFFFFFFFFL, 0xFFD7E0EAL, 0xFF3DDC84L, 0xFF4FC3F7L,
    0xFFFFB74DL, 0xFFF48FB1L, 0xFFB39DDBL, 0xFFFFEB3BL,
)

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

/** يحمّل الخط المخصص المحفوظ في ذاكرة التطبيق، أو null إن لم يوجد/تعذّر. */
fun loadCustomFont(ctx: Context, enabled: Boolean): FontFamily? {
    if (!enabled) return null
    val f = File(ctx.filesDir, "custom_font.ttf")
    if (!f.exists()) return null
    return runCatching { FontFamily(Typeface.createFromFile(f)) }.getOrNull()
}

private fun Typography.withFont(f: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = f),
    displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f),
    headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)

@Composable
fun TermuxPanelTheme(
    settings: AppSettings,
    fontFamily: FontFamily?,
    content: @Composable () -> Unit,
) {
    val base = if (isSystemInDarkTheme()) Dark else Light
    val scheme = if (settings.textColor != 0L) {
        val c = Color(settings.textColor)
        base.copy(onBackground = c, onSurface = c)
    } else base
    val typography = if (fontFamily != null) Typography().withFont(fontFamily) else Typography()
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
