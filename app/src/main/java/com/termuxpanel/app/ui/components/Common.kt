package com.termuxpanel.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** مقياس حجم خط الطرفية/المحرر/الأكواد (من الإعدادات). */
val LocalMonoScale = compositionLocalOf { 1f }

/** عائلة الخط الأحادي (قد تكون الخط المخصص إن فُعّل تطبيقه على الطرفية). */
val LocalMonoFamily = compositionLocalOf<FontFamily> { FontFamily.Monospace }

/** لون نص الطرفية والمحرر المختار؛ Unspecified = الافتراضي. */
val LocalTermColor = compositionLocalOf { Color.Unspecified }

/** نص أحادي المسافة يُعرض دائماً من اليسار لليمين (مخرجات الطرفية والأوامر). */
@Composable
fun Mono(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    size: TextUnit = 12.sp,
    selectable: Boolean = false,
) {
    val fontSize = (size.value * LocalMonoScale.current).sp
    val family = LocalMonoFamily.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val t: @Composable () -> Unit = {
            Text(
                text,
                modifier = modifier,
                color = color,
                fontFamily = family,
                fontSize = fontSize,
                lineHeight = (fontSize.value * 1.4f).sp,
                textAlign = TextAlign.Start,
            )
        }
        if (selectable) SelectionContainer { t() } else t()
    }
}

/** نسخة تعرض نصاً ملوّناً (ألوان ANSI) بنفس مظهر [Mono]. */
@Composable
fun Mono(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    size: TextUnit = 12.sp,
    selectable: Boolean = false,
) {
    val fontSize = (size.value * LocalMonoScale.current).sp
    val family = LocalMonoFamily.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val t: @Composable () -> Unit = {
            Text(
                text,
                modifier = modifier,
                color = color,
                fontFamily = family,
                fontSize = fontSize,
                lineHeight = (fontSize.value * 1.4f).sp,
                textAlign = TextAlign.Start,
            )
        }
        if (selectable) SelectionContainer { t() } else t()
    }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Surface(shape = CircleShape, color = color.copy(alpha = 0.15f)) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.size(8.dp))
            Text(text, color = color, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** زر اختيار على شكل حبة (للتصنيفات والتبديل بين الأقسام). */
@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
    ) {
        Text(
            text, color = fg, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier) {
    CircularProgressIndicator(modifier.size(22.dp), strokeWidth = 2.5.dp)
}

@Composable
fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

val ScreenPadding = PaddingValues(16.dp)

@Composable
fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(12.dp))
        Mono(value.ifBlank { "—" }, size = 13.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
