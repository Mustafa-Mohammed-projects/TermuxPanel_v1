package com.termuxpanel.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.Loc
import com.termuxpanel.app.R
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.components.Panel
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.AppTextPalette
import com.termuxpanel.app.ui.theme.TermTextPalette
import com.termuxpanel.app.vm.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onPickFont: () -> Unit) {
    BackHandler { onBack() }
    val s = vm.settings

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.settings)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
        ) { pad ->
            Column(
                Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // ───── اللغة ─────
                Panel(title = stringResource(R.string.st_language)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LangChoice("العربية", s.lang == Loc.AR, Modifier.weight(1f)) { vm.update { it.copy(lang = Loc.AR) } }
                        LangChoice("English", s.lang == Loc.EN, Modifier.weight(1f)) { vm.update { it.copy(lang = Loc.EN) } }
                    }
                }

                // ───── الحجم ─────
                Panel(title = stringResource(R.string.st_sizes)) {
                    ScaleSlider(
                        label = stringResource(R.string.st_ui_size),
                        value = s.uiScale,
                        onDone = { v -> vm.update { it.copy(uiScale = v) } },
                    )
                    ScaleSlider(
                        label = stringResource(R.string.st_mono_size),
                        value = s.monoScale,
                        onDone = { v -> vm.update { it.copy(monoScale = v) } },
                    )
                    Mono(
                        "ls -la ~/storage  # Hello 123",
                        color = MaterialTheme.colorScheme.primary, size = 13.sp,
                    )
                }

                // ───── الألوان ─────
                Panel(title = stringResource(R.string.st_colors)) {
                    ColorRow(
                        label = stringResource(R.string.st_text_color),
                        palette = AppTextPalette,
                        selected = s.textColor,
                    ) { c -> vm.update { it.copy(textColor = c) } }
                    ColorRow(
                        label = stringResource(R.string.st_term_color),
                        palette = TermTextPalette,
                        selected = s.termColor,
                    ) { c -> vm.update { it.copy(termColor = c) } }
                }

                // ───── الخط المخصص ─────
                Panel(title = stringResource(R.string.st_font)) {
                    Text(
                        stringResource(if (s.customFont) R.string.st_font_active else R.string.st_font_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (s.customFont) Accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    when (vm.fontStatus) {
                        1 -> Text(stringResource(R.string.st_font_ok), color = Accent, style = MaterialTheme.typography.bodySmall)
                        2 -> Text(stringResource(R.string.st_font_error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        stringResource(R.string.st_preview),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onPickFont) {
                            Icon(Icons.Filled.FontDownload, null, Modifier.size(18.dp))
                            Text("  " + stringResource(R.string.st_font_pick))
                        }
                        if (s.customFont) OutlinedButton(onClick = { vm.removeFont() }) {
                            Icon(Icons.Filled.Delete, null, Modifier.size(18.dp))
                            Text("  " + stringResource(R.string.st_font_remove))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.st_font_on_mono),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = s.fontOnMono,
                            onCheckedChange = { v -> vm.update { it.copy(fontOnMono = v) } },
                            enabled = s.customFont,
                        )
                    }
                }

                // ───── الإعداد والإرجاع ─────
                Panel(title = stringResource(R.string.st_more)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.st_color_output),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = s.colorOutput,
                            onCheckedChange = { v -> vm.update { it.copy(colorOutput = v) } },
                        )
                    }
                    if (s.setupDone) {
                        OutlinedButton(onClick = { vm.update { it.copy(setupDone = false) } }) {
                            Text(stringResource(R.string.st_setup_show))
                        }
                    }
                    OutlinedButton(onClick = {
                        vm.update { it.copy(uiScale = 1f, monoScale = 1f, textColor = 0L, termColor = 0L) }
                    }) { Text(stringResource(R.string.st_reset)) }
                    Text(
                        stringResource(R.string.st_about_text, "1.1.0"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LangChoice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .clip(shape)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Accent else MaterialTheme.colorScheme.outline), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) Icon(Icons.Filled.Check, null, tint = Accent, modifier = Modifier.size(18.dp))
            Text(" $label", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun ScaleSlider(label: String, value: Float, onDone: (Float) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${(v * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = Accent)
        }
        Slider(
            value = v,
            onValueChange = { v = it },
            onValueChangeFinished = { onDone((v * 20).toInt() / 20f) },
            valueRange = 0.8f..1.8f,
        )
    }
}

@Composable
private fun ColorRow(label: String, palette: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // «تلقائي»
            val auto = selected == 0L
            Box(
                Modifier.size(38.dp).clip(CircleShape)
                    .border(2.dp, if (auto) Accent else MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { onPick(0L) },
                contentAlignment = Alignment.Center,
            ) { Text("A", style = MaterialTheme.typography.labelLarge, color = if (auto) Accent else MaterialTheme.colorScheme.onSurfaceVariant) }
            palette.forEach { c ->
                val on = selected == c
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color(c))
                        .border(if (on) 3.dp else 1.dp, if (on) Accent else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { onPick(c) },
                )
            }
        }
    }
}
