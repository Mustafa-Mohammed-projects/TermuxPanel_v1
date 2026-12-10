package com.termuxpanel.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

/**
 * محلل تسلسلات ANSI (ألوان SGR) لمخرجات الطرفية.
 * يدعم: 16 لوناً، 256 لوناً، RGB، غامق/خافت/مائل/تسطير/عكس، ويحذف بقية تسلسلات التحكم (تحريك المؤشر، العنوان…).
 * الرجوع إلى بداية السطر (\r) يُعامل كإعادة كتابة للسطر (شريط التقدّم).
 */
object Ansi {
    private const val ESC = '\u001B'

    private val STRIP = Regex(
        "\u001B\\[[0-9;:?<=>]*[ -/]*[@-~]" +      // CSI
            "|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)?" + // OSC
            "|\u001B[()][0-9A-Za-z]" +            // اختيار مجموعة محارف
            "|\u001B[=>78cDEHMNOZ]",
    )

    private val PALETTE: List<Color> = listOf(
        Color(0xFF3B4252), Color(0xFFE06C75), Color(0xFF98C379), Color(0xFFE5C07B),
        Color(0xFF61AFEF), Color(0xFFC678DD), Color(0xFF56B6C2), Color(0xFFD7E0EA),
        Color(0xFF7D8DA0), Color(0xFFFF7B86), Color(0xFFB5E890), Color(0xFFF2D58C),
        Color(0xFF7FC4FF), Color(0xFFDA95F0), Color(0xFF7ADBE8), Color(0xFFFFFFFF),
    )

    private val CUBE = intArrayOf(0, 95, 135, 175, 215, 255)

    private fun xterm(n: Int): Color = when {
        n in 0..15 -> PALETTE[n]
        n in 16..231 -> {
            val i = n - 16
            Color(CUBE[i / 36], CUBE[(i / 6) % 6], CUBE[i % 6])
        }
        n in 232..255 -> {
            val v = 8 + (n - 232) * 10
            Color(v, v, v)
        }
        else -> PALETTE[7]
    }

    /** النص بلا أي تسلسلات تحكم (للنسخ). */
    fun strip(s: String): String {
        if (s.indexOf(ESC) < 0 && s.indexOf('\r') < 0) return s
        return STRIP.replace(collapseCr(s), "")
    }

    fun hasCodes(s: String): Boolean = s.indexOf(ESC) >= 0 || s.indexOf('\r') >= 0

    /** يبقي آخر جزء مكتوب في كل سطر يحتوي \r (إعادة كتابة السطر). */
    private fun collapseCr(raw: String): String {
        if (raw.indexOf('\r') < 0) return raw
        val t = raw.replace("\r\n", "\n")
        if (t.indexOf('\r') < 0) return t
        return t.split('\n').joinToString("\n") { line ->
            if (line.indexOf('\r') < 0) line
            else line.split('\r').lastOrNull { STRIP.replace(it, "").isNotEmpty() } ?: ""
        }
    }

    fun parse(raw: String, defFg: Color, defBg: Color): AnnotatedString {
        if (!hasCodes(raw)) return AnnotatedString(raw)
        val text = collapseCr(raw)
        val sb = StringBuilder(text.length)
        val spans = ArrayList<AnnotatedString.Range<SpanStyle>>()

        var fg: Color? = null
        var bg: Color? = null
        var bold = false
        var dim = false
        var italic = false
        var underline = false
        var reverse = false
        var runStart = 0
        var cur: SpanStyle? = null

        fun styleNow(): SpanStyle? {
            if (fg == null && bg == null && !bold && !dim && !italic && !underline && !reverse) return null
            var f: Color? = fg
            var b: Color? = bg
            if (reverse) {
                val nf = b ?: defBg
                val nb = f ?: defFg
                f = nf
                b = nb
            }
            var color = f ?: defFg
            if (dim) color = color.copy(alpha = 0.6f)
            return SpanStyle(
                color = color,
                background = b ?: Color.Unspecified,
                fontWeight = if (bold) FontWeight.Bold else null,
                fontStyle = if (italic) FontStyle.Italic else null,
                textDecoration = if (underline) TextDecoration.Underline else null,
            )
        }

        fun closeRun() {
            val c = cur
            if (c != null && sb.length > runStart) spans.add(AnnotatedString.Range(c, runStart, sb.length))
            runStart = sb.length
        }

        fun sgr(params: String) {
            val p: List<Int> = if (params.isEmpty()) listOf(0) else params.split(';', ':').map { it.toIntOrNull() ?: 0 }
            var k = 0
            while (k < p.size) {
                val v = p[k]
                when {
                    v == 0 -> { fg = null; bg = null; bold = false; dim = false; italic = false; underline = false; reverse = false }
                    v == 1 -> bold = true
                    v == 2 -> dim = true
                    v == 3 -> italic = true
                    v == 4 -> underline = true
                    v == 7 -> reverse = true
                    v == 22 -> { bold = false; dim = false }
                    v == 23 -> italic = false
                    v == 24 -> underline = false
                    v == 27 -> reverse = false
                    v in 30..37 -> fg = PALETTE[v - 30]
                    v == 39 -> fg = null
                    v in 40..47 -> bg = PALETTE[v - 40]
                    v == 49 -> bg = null
                    v in 90..97 -> fg = PALETTE[v - 90 + 8]
                    v in 100..107 -> bg = PALETTE[v - 100 + 8]
                    v == 38 || v == 48 -> {
                        var col: Color? = null
                        val mode = p.getOrNull(k + 1)
                        if (mode == 5) {
                            p.getOrNull(k + 2)?.let { col = xterm(it) }
                            k += 2
                        } else if (mode == 2) {
                            val r = p.getOrNull(k + 2)
                            val g = p.getOrNull(k + 3)
                            val b = p.getOrNull(k + 4)
                            if (r != null && g != null && b != null) {
                                col = Color(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
                            }
                            k += 4
                        }
                        if (col != null) { if (v == 38) fg = col else bg = col }
                    }
                }
                k++
            }
        }

        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (c == ESC) {
                if (i + 1 >= n) break
                when (text[i + 1]) {
                    '[' -> {
                        var j = i + 2
                        while (j < n && text[j] in ' '..'?') j++
                        if (j >= n) { i = n; continue }
                        if (text[j] == 'm') {
                            val params = text.substring(i + 2, j)
                            closeRun()
                            sgr(params)
                            cur = styleNow()
                        }
                        i = j + 1
                    }
                    ']' -> {
                        var j = i + 2
                        while (j < n && text[j] != '\u0007' && !(text[j] == ESC && j + 1 < n && text[j + 1] == '\\')) j++
                        i = if (j >= n) n else if (text[j] == '\u0007') j + 1 else j + 2
                    }
                    '(', ')' -> i += 3
                    else -> i += 2
                }
            } else {
                if (c == '\n' || c == '\t' || c >= ' ') sb.append(c)
                i++
            }
        }
        closeRun()
        return AnnotatedString(sb.toString(), spans)
    }
}
