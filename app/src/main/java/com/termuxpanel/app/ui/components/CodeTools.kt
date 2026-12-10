package com.termuxpanel.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

// ─────────────────────────── تلوين الشيفرة ───────────────────────────

enum class Tok { KEYWORD, TYPE, BUILTIN, STRING, COMMENT, NUMBER, FUNCTION, VARIABLE, ANNOTATION, TAG, ATTR, KEY, HEADING }

class TokenSpan(val start: Int, val end: Int, val kind: Tok)

/** وصف لغة: كلماتها المفتاحية وتعليقاتها ونصوصها. */
class Lang(
    val keywords: Set<String> = emptySet(),
    val builtins: Set<String> = emptySet(),
    val lineComments: List<String> = emptyList(),
    val blockStart: String? = null,
    val blockEnd: String? = null,
    val quotes: String = "\"'",
    val triple: Boolean = false,
    val shellVars: Boolean = false,
    val annotations: Boolean = false,
    val capsTypes: Boolean = false,
    val funcCalls: Boolean = true,
    val jsonKeys: Boolean = false,
    val keyColon: Boolean = false,
    val dashIdent: Boolean = false,
    val hexColor: Boolean = false,
    val heading: Boolean = false,
    val markup: Boolean = false,
    val ignoreCase: Boolean = false,
)

private fun words(s: String): Set<String> = s.split(' ', '\n').filter { it.isNotEmpty() }.toHashSet()

private val PY = Lang(
    keywords = words("and as assert async await break class continue def del elif else except finally for from global if import in is lambda nonlocal not or pass raise return try while with yield match case"),
    builtins = words("True False None self cls print len range int str float list dict set tuple bool open super isinstance type input enumerate zip map filter sorted min max sum abs any all"),
    lineComments = listOf("#"), triple = true, annotations = true, capsTypes = true,
)
private val JS = Lang(
    keywords = words("break case catch class const continue debugger default delete do else export extends finally for function if import in instanceof let new of return super switch this throw try typeof var void while with yield async await static get set interface type enum implements public private protected readonly as from namespace declare abstract"),
    builtins = words("true false null undefined NaN Infinity console document window require module process Promise Array Object String Number Math JSON"),
    lineComments = listOf("//"), blockStart = "/*", blockEnd = "*/", quotes = "\"'`", capsTypes = true,
)
private val KOTLIN = Lang(
    keywords = words("as break class continue do else for fun if in interface is object package return super this throw try typealias val var when while by catch constructor finally get import init set where abstract annotation companion const crossinline data enum external final infix inline inner internal lateinit noinline open operator out override private protected public reified sealed suspend tailrec vararg"),
    builtins = words("true false null it"),
    lineComments = listOf("//"), blockStart = "/*", blockEnd = "*/", annotations = true, capsTypes = true,
)
private val JAVA = Lang(
    keywords = words("abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public return short static strictfp super switch synchronized this throw throws transient try void volatile while var record"),
    builtins = words("true false null String Integer Object List Map"),
    lineComments = listOf("//"), blockStart = "/*", blockEnd = "*/", annotations = true, capsTypes = true,
)
private val C = Lang(
    keywords = words("auto break case char const continue default do double else enum extern float for goto if inline int long register return short signed sizeof static struct switch typedef union unsigned void volatile while class namespace template typename public private protected virtual new delete using bool try catch throw operator"),
    builtins = words("true false NULL nullptr"),
    lineComments = listOf("//"), blockStart = "/*", blockEnd = "*/", capsTypes = false,
)
private val GO = Lang(
    keywords = words("break case chan const continue default defer else fallthrough for func go goto if import interface map package range return select struct switch type var"),
    builtins = words("true false nil iota make len cap append new panic recover string int bool error"),
    lineComments = listOf("//"), blockStart = "/*", blockEnd = "*/", quotes = "\"`", capsTypes = true,
)
private val RUST = Lang(
    keywords = words("as async await break const continue crate dyn else enum extern fn for if impl in let loop match mod move mut pub ref return self Self static struct super trait type unsafe use where while"),
    builtins = words("true false None Some Ok Err Vec String Option Result Box"),
    lineComments = listOf("//"), blockStart = "/*", blockEnd = "*/", quotes = "\"", capsTypes = true,
)
private val SH = Lang(
    keywords = words("if then else elif fi for while until do done case esac in function select time return exit break continue local export readonly declare unset source alias"),
    builtins = words("echo cd ls cat grep sed awk pkg apt git python python3 pip node npm mkdir rm cp mv chmod chown curl wget tar sudo kill ps true false test"),
    lineComments = listOf("#"), quotes = "\"'`", shellVars = true, funcCalls = false,
)
private val JSON = Lang(
    keywords = words("true false null"), quotes = "\"", jsonKeys = true, funcCalls = false,
)
private val YAML = Lang(
    keywords = words("true false yes no null on off True False"),
    lineComments = listOf("#"), keyColon = true, dashIdent = true, funcCalls = false,
)
private val INI = Lang(
    keywords = words("true false yes no null on off"),
    lineComments = listOf("#", ";"), keyColon = true, dashIdent = true, funcCalls = false,
)
private val SQL = Lang(
    keywords = words("select from where insert into values update set delete create table drop alter add index join left right inner outer on group by order having limit offset as and or not null is in like between distinct union all primary key foreign references default unique case when then else end"),
    lineComments = listOf("--"), blockStart = "/*", blockEnd = "*/", quotes = "\"'`", ignoreCase = true,
)
private val CSS = Lang(
    lineComments = emptyList(), blockStart = "/*", blockEnd = "*/", annotations = true,
    keyColon = true, dashIdent = true, hexColor = true, funcCalls = true,
)
private val LUA = Lang(
    keywords = words("and break do else elseif end false for function goto if in local nil not or repeat return then true until while"),
    lineComments = listOf("--"), blockStart = "--[[", blockEnd = "]]",
)
private val MARKUP = Lang(markup = true)
private val MD = Lang(quotes = "`", heading = true, funcCalls = false)

object CodeHighlighter {
    /** لغة الملف من اسمه، أو null إن لم يكن نص شيفرة معروفاً. */
    fun langFor(fileName: String): Lang? {
        val n = fileName.lowercase()
        if (n in setOf(".bashrc", ".profile", ".zshrc", ".bash_profile", ".bash_aliases")) return SH
        val ext = n.substringAfterLast('.', "")
        return when (ext) {
            "py", "pyw" -> PY
            "js", "mjs", "cjs", "jsx", "ts", "tsx" -> JS
            "kt", "kts", "gradle" -> KOTLIN
            "java" -> JAVA
            "c", "h", "cc", "cpp", "hpp", "cs" -> C
            "go" -> GO
            "rs" -> RUST
            "sh", "bash", "zsh", "env" -> SH
            "json" -> JSON
            "yml", "yaml" -> YAML
            "toml", "ini", "conf", "cfg", "properties" -> INI
            "sql" -> SQL
            "css", "scss" -> CSS
            "html", "htm", "xml", "svg" -> MARKUP
            "md", "markdown" -> MD
            "lua" -> LUA
            else -> null
        }
    }

    fun tokenize(text: String, lang: Lang): List<TokenSpan> =
        if (lang.markup) markup(text) else code(text, lang)

    private fun isIdStart(c: Char) = c.isLetter() || c == '_'
    private fun isIdPart(c: Char, dash: Boolean) = c.isLetterOrDigit() || c == '_' || (dash && c == '-')

    private fun eol(text: String, from: Int): Int {
        val e = text.indexOf('\n', from)
        return if (e < 0) text.length else e
    }

    private fun code(text: String, lang: Lang): List<TokenSpan> {
        val out = ArrayList<TokenSpan>()
        val n = text.length
        val bs = lang.blockStart
        val be = lang.blockEnd
        var i = 0
        var lineStart = true
        while (i < n) {
            val c = text[i]
            if (c == '\n') { lineStart = true; i++; continue }
            if (c == ' ' || c == '\t' || c == '\r') { i++; continue }
            val wasLineStart = lineStart
            lineStart = false

            if (lang.heading && wasLineStart) {
                if (c == '#') {
                    val e = eol(text, i)
                    out.add(TokenSpan(i, e, Tok.HEADING)); i = e; continue
                }
                if (text.startsWith("```", i)) {
                    val close = text.indexOf("\n```", i + 3)
                    val e = if (close < 0) n else eol(text, close + 1)
                    out.add(TokenSpan(i, e, Tok.STRING)); i = e; continue
                }
            }
            if (bs != null && be != null && text.startsWith(bs, i)) {
                val close = text.indexOf(be, i + bs.length)
                val e = if (close < 0) n else close + be.length
                out.add(TokenSpan(i, e, Tok.COMMENT)); i = e; continue
            }
            var isLine = false
            for (m in lang.lineComments) if (text.startsWith(m, i)) { isLine = true; break }
            if (isLine) {
                // «#» لا تبدأ تعليقاً داخل كلمة (مثل $# في الصدفة)
                val okPrev = c != '#' || i == 0 || text[i - 1].isWhitespace()
                if (okPrev) {
                    val e = eol(text, i)
                    out.add(TokenSpan(i, e, Tok.COMMENT)); i = e; continue
                }
            }
            if (lang.triple && (c == '"' || c == '\'') && text.startsWith("$c$c$c", i)) {
                val q3 = "$c$c$c"
                val close = text.indexOf(q3, i + 3)
                val e = if (close < 0) n else close + 3
                out.add(TokenSpan(i, e, Tok.STRING)); i = e; continue
            }
            if (lang.quotes.indexOf(c) >= 0) {
                var j = i + 1
                val multi = c == '`'
                while (j < n) {
                    val d = text[j]
                    if (d == '\\' && j + 1 < n) { j += 2; continue }
                    if (d == c) { j++; break }
                    if (d == '\n' && !multi) break
                    j++
                }
                val e = if (j > n) n else j
                var kind = Tok.STRING
                if (lang.jsonKeys) {
                    var k = e
                    while (k < n && (text[k] == ' ' || text[k] == '\t')) k++
                    if (k < n && text[k] == ':') kind = Tok.KEY
                }
                out.add(TokenSpan(i, e, kind)); i = e; continue
            }
            if (c.isDigit()) {
                var j = i + 1
                while (j < n) {
                    val d = text[j]
                    if (d.isLetterOrDigit() || d == '_' || (d == '.' && j + 1 < n && text[j + 1].isDigit())) j++ else break
                }
                out.add(TokenSpan(i, j, Tok.NUMBER)); i = j; continue
            }
            if (lang.hexColor && c == '#') {
                var j = i + 1
                while (j < n && (text[j].isDigit() || text[j] in 'a'..'f' || text[j] in 'A'..'F')) j++
                if (j - i >= 4) { out.add(TokenSpan(i, j, Tok.NUMBER)); i = j; continue }
            }
            if (lang.shellVars && c == '$') {
                var j = i + 1
                if (j < n && text[j] == '{') {
                    val e = text.indexOf('}', j)
                    j = if (e < 0) n else e + 1
                } else {
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                    if (j == i + 1 && j < n && text[j] in "?!#@*$-") j++
                }
                if (j > i + 1) out.add(TokenSpan(i, j, Tok.VARIABLE))
                i = if (j > i + 1) j else i + 1
                continue
            }
            if (lang.annotations && c == '@') {
                var j = i + 1
                while (j < n && (text[j].isLetterOrDigit() || text[j] == '_' || text[j] == '-' || text[j] == '.')) j++
                if (j > i + 1) { out.add(TokenSpan(i, j, Tok.ANNOTATION)); i = j; continue }
            }
            if (lang.keyColon && wasLineStart && c == '[') {
                val e = text.indexOf(']', i)
                val eo = eol(text, i)
                if (e in 0 until eo) { out.add(TokenSpan(i, e + 1, Tok.TYPE)); i = e + 1; continue }
            }
            if (isIdStart(c)) {
                var j = i + 1
                while (j < n && isIdPart(text[j], lang.dashIdent)) j++
                val word = text.substring(i, j)
                val w = if (lang.ignoreCase) word.lowercase() else word
                var kind: Tok? = null
                if (w in lang.keywords) kind = Tok.KEYWORD
                else if (w in lang.builtins) kind = Tok.BUILTIN
                else {
                    var k = j
                    while (k < n && (text[k] == ' ' || text[k] == '\t')) k++
                    val nx = if (k < n) text[k] else '\u0000'
                    if (lang.keyColon && wasLineStart && (nx == ':' || nx == '=')) kind = Tok.KEY
                    else if (lang.funcCalls && j < n && text[j] == '(') kind = Tok.FUNCTION
                    else if (lang.capsTypes && word[0].isUpperCase()) kind = Tok.TYPE
                }
                if (kind != null) out.add(TokenSpan(i, j, kind))
                i = j
                continue
            }
            // رمز قائمة YAML «-» يبقي بداية السطر مفعّلة للمفتاح التالي
            if (lang.keyColon && c == '-' && wasLineStart) lineStart = true
            i++
        }
        return out
    }

    private fun markup(text: String): List<TokenSpan> {
        val out = ArrayList<TokenSpan>()
        val n = text.length
        var i = 0
        while (i < n) {
            if (text.startsWith("<!--", i)) {
                val close = text.indexOf("-->", i + 4)
                val e = if (close < 0) n else close + 3
                out.add(TokenSpan(i, e, Tok.COMMENT)); i = e; continue
            }
            val c = text[i]
            if (c == '<' && i + 1 < n && (text[i + 1].isLetter() || text[i + 1] == '/' || text[i + 1] == '!' || text[i + 1] == '?')) {
                var j = i + 1
                if (text[j] == '/' || text[j] == '!' || text[j] == '?') j++
                while (j < n && (text[j].isLetterOrDigit() || text[j] in ":-_.")) j++
                out.add(TokenSpan(i, j, Tok.TAG))
                while (j < n && text[j] != '>') {
                    val ch = text[j]
                    if (ch == '"' || ch == '\'') {
                        var k = j + 1
                        while (k < n && text[k] != ch) k++
                        k = minOf(k + 1, n)
                        out.add(TokenSpan(j, k, Tok.STRING)); j = k
                    } else if (ch.isLetter() || ch == '_' || ch == ':') {
                        var k = j + 1
                        while (k < n && (text[k].isLetterOrDigit() || text[k] in ":-_.")) k++
                        out.add(TokenSpan(j, k, Tok.ATTR)); j = k
                    } else j++
                }
                if (j < n) { out.add(TokenSpan(j, j + 1, Tok.TAG)); j++ }
                i = j
            } else i++
        }
        return out
    }
}

/** ألوان التلوين (غامقة/فاتحة). */
class CodeColors(dark: Boolean) {
    private val map: Map<Tok, SpanStyle> = if (dark) mapOf(
        Tok.KEYWORD to SpanStyle(color = Color(0xFFC678DD)),
        Tok.TYPE to SpanStyle(color = Color(0xFFE5C07B)),
        Tok.BUILTIN to SpanStyle(color = Color(0xFF56B6C2)),
        Tok.STRING to SpanStyle(color = Color(0xFF98C379)),
        Tok.COMMENT to SpanStyle(color = Color(0xFF7D8DA0), fontStyle = FontStyle.Italic),
        Tok.NUMBER to SpanStyle(color = Color(0xFFD19A66)),
        Tok.FUNCTION to SpanStyle(color = Color(0xFF61AFEF)),
        Tok.VARIABLE to SpanStyle(color = Color(0xFFE06C75)),
        Tok.ANNOTATION to SpanStyle(color = Color(0xFFE5C07B)),
        Tok.TAG to SpanStyle(color = Color(0xFFE06C75)),
        Tok.ATTR to SpanStyle(color = Color(0xFFD19A66)),
        Tok.KEY to SpanStyle(color = Color(0xFF61AFEF)),
        Tok.HEADING to SpanStyle(color = Color(0xFF61AFEF), fontWeight = FontWeight.Bold),
    ) else mapOf(
        Tok.KEYWORD to SpanStyle(color = Color(0xFFA626A4)),
        Tok.TYPE to SpanStyle(color = Color(0xFF986801)),
        Tok.BUILTIN to SpanStyle(color = Color(0xFF0184BC)),
        Tok.STRING to SpanStyle(color = Color(0xFF2E7D32)),
        Tok.COMMENT to SpanStyle(color = Color(0xFF7A8794), fontStyle = FontStyle.Italic),
        Tok.NUMBER to SpanStyle(color = Color(0xFFB35900)),
        Tok.FUNCTION to SpanStyle(color = Color(0xFF2D6CDF)),
        Tok.VARIABLE to SpanStyle(color = Color(0xFFC62828)),
        Tok.ANNOTATION to SpanStyle(color = Color(0xFF986801)),
        Tok.TAG to SpanStyle(color = Color(0xFFC62828)),
        Tok.ATTR to SpanStyle(color = Color(0xFFB35900)),
        Tok.KEY to SpanStyle(color = Color(0xFF2D6CDF)),
        Tok.HEADING to SpanStyle(color = Color(0xFF2D6CDF), fontWeight = FontWeight.Bold),
    )

    fun style(t: Tok): SpanStyle = map.getValue(t)
}

/** ذاكرة مؤقتة لنتيجة التلوين كي لا نعيد التحليل عند تغيّر البحث فقط. */
class TokenCache {
    private var text: String? = null
    private var lang: Lang? = null
    private var colors: CodeColors? = null
    private var spans: List<AnnotatedString.Range<SpanStyle>> = emptyList()

    fun get(s: String, l: Lang, c: CodeColors): List<AnnotatedString.Range<SpanStyle>> {
        if (text == s && lang === l && colors === c) return spans
        val r = CodeHighlighter.tokenize(s, l).map { AnnotatedString.Range(c.style(it.kind), it.start, it.end) }
        text = s; lang = l; colors = c; spans = r
        return r
    }
}

/** تلوين الشيفرة + إبراز نتائج البحث، بلا تغيير في مواضع المؤشر. */
class CodeTransformation(
    private val lang: Lang?,
    private val colors: CodeColors,
    private val matches: List<IntRange>,
    private val current: Int,
    private val cache: TokenCache,
) : VisualTransformation {
    private val matchStyle = SpanStyle(background = Color(0x66FFD54F))
    private val currentStyle = SpanStyle(background = Color(0xCCFF9800), color = Color.Black)

    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        if (lang == null && matches.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val spans = ArrayList<AnnotatedString.Range<SpanStyle>>()
        if (lang != null) spans.addAll(cache.get(s, lang, colors))
        for ((idx, m) in matches.withIndex()) {
            val end = minOf(m.last + 1, s.length)
            if (m.first < end) spans.add(AnnotatedString.Range(if (idx == current) currentStyle else matchStyle, m.first, end))
        }
        return TransformedText(AnnotatedString(s, spans), OffsetMapping.Identity)
    }
}

// ─────────────────────────── بحث واستبدال ───────────────────────────

class FindResult(val ranges: List<IntRange>, val invalid: Boolean)

object FindEngine {
    val NONE = FindResult(emptyList(), false)

    private fun regexOf(q: String, cs: Boolean): Regex? = try {
        Regex(q, if (cs) setOf(RegexOption.MULTILINE) else setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
    } catch (e: Exception) {
        null
    }

    fun findAll(text: String, q: String, cs: Boolean, rx: Boolean, limit: Int = 5000): FindResult {
        if (q.isEmpty()) return NONE
        val out = ArrayList<IntRange>()
        if (rx) {
            val r = regexOf(q, cs) ?: return FindResult(emptyList(), true)
            for (m in r.findAll(text)) {
                if (m.value.isEmpty()) continue
                out.add(m.range)
                if (out.size >= limit) break
            }
        } else {
            var i = text.indexOf(q, 0, ignoreCase = !cs)
            while (i >= 0 && out.size < limit) {
                out.add(i until i + q.length)
                i = text.indexOf(q, i + q.length, ignoreCase = !cs)
            }
        }
        return FindResult(out, false)
    }

    /** يوسّع قالب الاستبدال: $0..$9 مجموعات، و\n \t \\ \$ . */
    private fun expandMatch(m: MatchResult, repl: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < repl.length) {
            val c = repl[i]
            if (c == '\\' && i + 1 < repl.length) {
                when (val d = repl[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    else -> sb.append(d)
                }
                i += 2
            } else if (c == '$' && i + 1 < repl.length && repl[i + 1].isDigit()) {
                val g = repl[i + 1] - '0'
                if (g < m.groups.size) sb.append(m.groups[g]?.value ?: "")
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    /** نص الاستبدال لمطابقة واحدة (null عند خطأ في التعبير النمطي). */
    fun expand(text: String, range: IntRange, q: String, cs: Boolean, rx: Boolean, repl: String): String? {
        if (!rx) return repl
        val r = regexOf(q, cs) ?: return null
        val m = r.find(text, range.first) ?: return null
        if (m.range.first != range.first) return null
        return expandMatch(m, repl)
    }

    /** يستبدل كل المطابقات؛ يعيد (النص الجديد، العدد) أو null عند خطأ. */
    fun replaceAll(text: String, q: String, cs: Boolean, rx: Boolean, repl: String): Pair<String, Int>? {
        if (q.isEmpty()) return null
        if (!rx) {
            val count = findAll(text, q, cs, false, Int.MAX_VALUE).ranges.size
            if (count == 0) return text to 0
            return text.replace(q, repl, ignoreCase = !cs) to count
        }
        val r = regexOf(q, cs) ?: return null
        val sb = StringBuilder()
        var last = 0
        var count = 0
        for (m in r.findAll(text)) {
            if (m.value.isEmpty()) continue
            sb.append(text, last, m.range.first)
            sb.append(expandMatch(m, repl))
            last = m.range.last + 1
            count++
        }
        sb.append(text, last, text.length)
        return sb.toString() to count
    }
}
