package com.termuxpanel.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.termuxpanel.app.Loc
import com.termuxpanel.app.ui.components.LocalMonoFamily
import com.termuxpanel.app.ui.components.LocalMonoScale
import com.termuxpanel.app.ui.components.LocalTermColor
import com.termuxpanel.app.ui.theme.TermuxPanelTheme
import com.termuxpanel.app.ui.theme.loadCustomFont
import com.termuxpanel.app.vm.MainViewModel

/** جذر الواجهة: يطبّق اللغة واتجاه الكتابة وحجم الخط ولون الخط والخط المخصص من الإعدادات. */
@Composable
fun Root(vm: MainViewModel, onRequestPermission: () -> Unit, onPickFont: () -> Unit) {
    val s = vm.settings
    val base = LocalContext.current
    val baseDensity = LocalDensity.current

    val localized = remember(s.lang) { Loc.wrapUi(base, s.lang) }
    val density = remember(baseDensity, s.uiScale) {
        Density(baseDensity.density, baseDensity.fontScale * s.uiScale)
    }
    val family = remember(s.customFont, s.fontRev) { loadCustomFont(base, s.customFont) }
    val monoFamily: FontFamily = if (family != null && s.fontOnMono) family else FontFamily.Monospace

    TermuxPanelTheme(settings = s, fontFamily = family) {
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalConfiguration provides localized.resources.configuration,
            LocalLayoutDirection provides (if (s.lang == Loc.AR) LayoutDirection.Rtl else LayoutDirection.Ltr),
            LocalDensity provides density,
            LocalMonoScale provides s.monoScale,
            LocalMonoFamily provides monoFamily,
            LocalTermColor provides (if (s.termColor != 0L) Color(s.termColor) else Color.Unspecified),
        ) {
            App(vm, onRequestPermission, onPickFont)
        }
    }
}
