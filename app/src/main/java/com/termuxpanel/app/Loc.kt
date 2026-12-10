package com.termuxpanel.app

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.content.res.Configuration
import androidx.annotation.StringRes
import java.util.Locale

/** إدارة لغة التطبيق (عربي/إنجليزي) بشكل مستقل عن لغة النظام. */
object Loc {
    const val AR = "ar"
    const val EN = "en"

    fun lang(ctx: Context): String =
        ctx.applicationContext.getSharedPreferences("termux_panel", Context.MODE_PRIVATE)
            .getString("lang", AR) ?: AR

    fun wrap(base: Context, lang: String): Context {
        val cfg = Configuration(base.resources.configuration)
        val l = Locale.forLanguageTag(lang)
        cfg.setLocale(l)
        cfg.setLayoutDirection(l)
        return base.createConfigurationContext(cfg)
    }

    /**
     * سياق للواجهة يغيّر الموارد (اللغة) لكنه يبقى ContextWrapper حول الـ Activity،
     * كي تجد مكوّنات مثل BackHandler الـ Activity عبر سلسلة baseContext.
     */
    fun wrapUi(base: Context, lang: String): Context {
        val res = wrap(base, lang).resources
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = res
        }
    }

    /** نص مترجم حسب لغة التطبيق المحفوظة (للاستخدام خارج Compose). */
    fun str(ctx: Context, @StringRes id: Int, vararg args: Any): String =
        wrap(ctx.applicationContext, lang(ctx)).getString(id, *args)
}
