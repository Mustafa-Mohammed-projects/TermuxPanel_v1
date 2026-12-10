package com.termuxpanel.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** حالة مفتاحي Ctrl و Alt «اللاصقين» (يُطبَّقان على المفتاح التالي فقط). */
@Stable
class KeyMods {
    var ctrl by mutableStateOf(false)
    var alt by mutableStateOf(false)
    fun clear() { ctrl = false; alt = false }
}

private val SYMBOLS = listOf("/", "-", "|", "~", "_", "$", "&", ">", "<", "*", "\"", "'", "(", ")", "=", ";", "\\", ".", ":")

/**
 * شريط المفاتيح الإضافية فوق لوحة المفاتيح.
 * - [onKey] يستقبل: ESC TAB UP DOWN LEFT RIGHT HOME END، أو «^X» لاختصار Ctrl+X
 * - [onText] يستقبل رمزاً يُدرج كما هو
 * - [ctrlShortcuts] أحرف تظهر كأزرار ^X جاهزة
 */
@Composable
fun ExtraKeysBar(
    mods: KeyMods,
    onKey: (String) -> Unit,
    onText: (String) -> Unit,
    ctrlShortcuts: List<Char>,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyCap("ESC") { onKey("ESC") }
            KeyCap("TAB") { onKey("TAB") }
            KeyCap("CTRL", active = mods.ctrl) { mods.ctrl = !mods.ctrl }
            KeyCap("ALT", active = mods.alt) { mods.alt = !mods.alt }
            KeyCap("←") { onKey("LEFT") }
            KeyCap("→") { onKey("RIGHT") }
            KeyCap("↑") { onKey("UP") }
            KeyCap("↓") { onKey("DOWN") }
            KeyCap("HOME") { onKey("HOME") }
            KeyCap("END") { onKey("END") }
            ctrlShortcuts.forEach { c -> KeyCap("^$c") { onKey("^$c") } }
            SYMBOLS.forEach { sym -> KeyCap(sym) { onText(sym) } }
        }
    }
}

@Composable
private fun KeyCap(label: String, active: Boolean = false, onClick: () -> Unit) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .height(36.dp)
            .widthIn(min = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = fg, fontFamily = FontFamily.Monospace, fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** عمليات تحرير سطر على غرار readline، تعمل على TextFieldValue. */
object LineEdit {
    private fun isWord(c: Char) = c.isLetterOrDigit() || c == '_'

    fun lineStart(t: String, pos: Int): Int = t.lastIndexOf('\n', pos - 1) + 1
    fun lineEnd(t: String, pos: Int): Int {
        val i = t.indexOf('\n', pos)
        return if (i < 0) t.length else i
    }

    fun wordLeft(t: String, pos: Int): Int {
        var i = pos
        while (i > 0 && !isWord(t[i - 1])) i--
        while (i > 0 && isWord(t[i - 1])) i--
        return i
    }

    fun wordRight(t: String, pos: Int): Int {
        var i = pos
        while (i < t.length && !isWord(t[i])) i++
        while (i < t.length && isWord(t[i])) i++
        return i
    }

    private fun lineUp(t: String, pos: Int): Int {
        val ls = lineStart(t, pos)
        if (ls == 0) return 0
        val prevStart = lineStart(t, ls - 1)
        return prevStart + minOf(pos - ls, ls - 1 - prevStart)
    }

    private fun lineDown(t: String, pos: Int): Int {
        val le = lineEnd(t, pos)
        if (le >= t.length) return t.length
        val nextStart = le + 1
        return nextStart + minOf(pos - lineStart(t, pos), lineEnd(t, nextStart) - nextStart)
    }

    fun moveTo(v: TextFieldValue, pos: Int): TextFieldValue =
        v.copy(selection = TextRange(pos.coerceIn(0, v.text.length)), composition = null)

    fun insert(v: TextFieldValue, s: String): TextFieldValue {
        val sel = v.selection
        val t = v.text.replaceRange(sel.min, sel.max, s)
        return TextFieldValue(t, TextRange(sel.min + s.length))
    }

    private fun remove(v: TextFieldValue, a: Int, b: Int): TextFieldValue {
        val lo = minOf(a, b).coerceIn(0, v.text.length)
        val hi = maxOf(a, b).coerceIn(0, v.text.length)
        return TextFieldValue(v.text.removeRange(lo, hi), TextRange(lo))
    }

    /** مفاتيح التنقل: LEFT RIGHT HOME END UP DOWN (مع [word] = قفز بالكلمة). */
    fun nav(v: TextFieldValue, key: String, word: Boolean, multiline: Boolean = false): TextFieldValue {
        val t = v.text
        val p = v.selection.end
        return when (key) {
            "LEFT" -> moveTo(v, if (word) wordLeft(t, p) else p - 1)
            "RIGHT" -> moveTo(v, if (word) wordRight(t, p) else p + 1)
            "HOME" -> moveTo(v, if (multiline) lineStart(t, p) else 0)
            "END" -> moveTo(v, if (multiline) lineEnd(t, p) else t.length)
            "UP" -> if (multiline) moveTo(v, lineUp(t, p)) else v
            "DOWN" -> if (multiline) moveTo(v, lineDown(t, p)) else v
            else -> v
        }
    }

    /**
     * اختصارات readline المشتركة. تعيد null إن لم يكن الاختصار من نصيب هذا الكائن.
     * Ctrl: a e u k w d b f — Alt: b f d
     */
    fun readline(v: TextFieldValue, ch: Char, ctrl: Boolean, alt: Boolean): TextFieldValue? {
        val t = v.text
        val p = v.selection.end
        if (ctrl) return when (ch) {
            'a' -> moveTo(v, lineStart(t, p))
            'e' -> moveTo(v, lineEnd(t, p))
            'u' -> remove(v, lineStart(t, p), p)
            'k' -> remove(v, p, lineEnd(t, p))
            'w' -> remove(v, wordLeft(t, p), p)
            'd' -> if (p < t.length) remove(v, p, p + 1) else v
            'b' -> moveTo(v, p - 1)
            'f' -> moveTo(v, p + 1)
            else -> null
        }
        if (alt) return when (ch) {
            'b' -> moveTo(v, wordLeft(t, p))
            'f' -> moveTo(v, wordRight(t, p))
            'd' -> remove(v, p, wordRight(t, p))
            else -> null
        }
        return null
    }
}
