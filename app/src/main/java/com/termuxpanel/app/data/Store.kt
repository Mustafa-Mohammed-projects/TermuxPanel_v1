package com.termuxpanel.app.data

import android.content.Context
import com.termuxpanel.app.Loc
import org.json.JSONArray
import org.json.JSONObject

data class Snippet(val id: Long, val name: String, val cmd: String)

/** إعدادات التطبيق التي يغيّرها المستخدم. اللون 0 يعني «تلقائي». */
data class AppSettings(
    val lang: String = Loc.AR,
    val uiScale: Float = 1f,
    val monoScale: Float = 1f,
    val textColor: Long = 0L,
    val termColor: Long = 0L,
    val customFont: Boolean = false,
    val fontRev: Int = 0,
    val fontOnMono: Boolean = true,
    val setupDone: Boolean = false,
    val colorOutput: Boolean = true,
)

/** تخزين محلي بسيط (SharedPreferences + JSON) للإعدادات والسجل والأوامر المحفوظة. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("termux_panel", Context.MODE_PRIVATE)

    // ───────── الإعدادات ─────────
    fun loadSettings() = AppSettings(
        lang = p.getString("lang", Loc.AR) ?: Loc.AR,
        uiScale = p.getFloat("uiScale", 1f),
        monoScale = p.getFloat("monoScale", 1f),
        textColor = p.getLong("textColor", 0L),
        termColor = p.getLong("termColor", 0L),
        customFont = p.getBoolean("customFont", false),
        fontRev = p.getInt("fontRev", 0),
        fontOnMono = p.getBoolean("fontOnMono", true),
        setupDone = p.getBoolean("setupDone", false),
        colorOutput = p.getBoolean("colorOutput", true),
    )

    fun saveSettings(s: AppSettings) {
        p.edit()
            .putString("lang", s.lang)
            .putFloat("uiScale", s.uiScale)
            .putFloat("monoScale", s.monoScale)
            .putLong("textColor", s.textColor)
            .putLong("termColor", s.termColor)
            .putBoolean("customFont", s.customFont)
            .putInt("fontRev", s.fontRev)
            .putBoolean("fontOnMono", s.fontOnMono)
            .putBoolean("setupDone", s.setupDone)
            .putBoolean("colorOutput", s.colorOutput)
            .apply()
    }

    // ───────── أوامر المستخدم ─────────
    fun loadSnippets(): List<Snippet> {
        p.getString("snippets2", null)?.let { return parse(it) }
        // ترحيل من الإصدار الأول: نتجاهل الأوامر الافتراضية القديمة (صارت في الكتالوج الجاهز)
        val old = p.getString("snippets", null)?.let(::parse).orEmpty().filter { it.cmd !in OLD_DEFAULTS }
        saveSnippets(old)
        return old
    }

    private fun parse(raw: String): List<Snippet> = runCatching {
        val a = JSONArray(raw)
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Snippet(o.getLong("id"), o.getString("name"), o.getString("cmd"))
        }
    }.getOrDefault(emptyList())

    fun saveSnippets(list: List<Snippet>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("cmd", it.cmd))
        }
        p.edit().putString("snippets2", a.toString()).apply()
    }

    // ───────── سجل الطرفية ─────────
    fun loadHistory(): List<String> {
        val raw = p.getString("history", null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            List(a.length()) { a.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(list: List<String>) {
        val a = JSONArray()
        list.takeLast(100).forEach { a.put(it) }
        p.edit().putString("history", a.toString()).apply()
    }

    private companion object {
        val OLD_DEFAULTS = setOf(
            "pkg update -y && pkg upgrade -y",
            "pkg install -y python && python --version",
            "pkg install -y git openssh",
            "df -h \$PREFIX \$HOME",
            "ip -brief addr 2>/dev/null || ifconfig",
            "ps -ef | head -n 15",
            "apt clean && echo تم التنظيف",
        )
    }
}
