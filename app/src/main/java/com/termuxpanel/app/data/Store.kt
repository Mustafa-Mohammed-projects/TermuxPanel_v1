package com.termuxpanel.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Snippet(val id: Long, val name: String, val cmd: String)

/** تخزين محلي بسيط (SharedPreferences + JSON) للسجل والأوامر المحفوظة. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("termux_panel", Context.MODE_PRIVATE)

    fun loadSnippets(): List<Snippet> {
        val raw = p.getString("snippets", null)
            ?: return defaultSnippets().also { saveSnippets(it) }
        return runCatching {
            val a = JSONArray(raw)
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                Snippet(o.getLong("id"), o.getString("name"), o.getString("cmd"))
            }
        }.getOrDefault(emptyList())
    }

    fun saveSnippets(list: List<Snippet>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("cmd", it.cmd))
        }
        p.edit().putString("snippets", a.toString()).apply()
    }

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

    private fun defaultSnippets(): List<Snippet> {
        var n = 1L
        fun s(name: String, cmd: String) = Snippet(n++, name, cmd)
        return listOf(
            s("تحديث كل الحزم", "pkg update -y && pkg upgrade -y"),
            s("تثبيت Python", "pkg install -y python && python --version"),
            s("تثبيت Git و OpenSSH", "pkg install -y git openssh"),
            s("المساحة المتاحة", "df -h \$PREFIX \$HOME"),
            s("عنوان الشبكة", "ip -brief addr 2>/dev/null || ifconfig"),
            s("أكبر 15 عملية", "ps -ef | head -n 15"),
            s("تنظيف ذاكرة الحزم", "apt clean && echo تم التنظيف"),
        )
    }
}
