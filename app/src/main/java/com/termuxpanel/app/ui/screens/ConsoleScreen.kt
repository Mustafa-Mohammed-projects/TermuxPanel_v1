package com.termuxpanel.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.termux.TERMUX_HOME
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.vm.ConsoleEntry
import com.termuxpanel.app.vm.MainViewModel

private val TermBg = Color(0xFF0A0E13)
private val TermFg = Color(0xFFD7E0EA)

private fun shortCwd(p: String) =
    if (p == TERMUX_HOME) "~" else if (p.startsWith("$TERMUX_HOME/")) "~" + p.removePrefix(TERMUX_HOME) else p

@Composable
fun ConsoleScreen(vm: MainViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    var histPos by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val ready = vm.link == LinkState.READY

    LaunchedEffect(vm.console.size, vm.console.lastOrNull()?.output) {
        if (vm.console.isNotEmpty()) listState.animateScrollToItem(vm.console.lastIndex)
    }

    fun submit() {
        if (input.isBlank()) return
        vm.runConsole(input)
        input = ""
        histPos = -1
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .padding(horizontal = 12.dp).clip(RoundedCornerShape(14.dp)).background(TermBg),
        ) {
            if (vm.console.isEmpty()) {
                Column(Modifier.padding(16.dp)) {
                    Mono(
                        if (ready) "جاهز. اكتب أمراً في الأسفل.\nمثال: ls -la  أو  pkg list-installed"
                        else "غير متصل بـ Termux — راجع تبويب «الرئيسية».",
                        color = Color(0xFF7D8DA0), size = 13.sp,
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(vm.console, key = { it.id }) { e -> EntryView(e) { clipboard.setText(AnnotatedString(it)) } }
            }
        }

        if (vm.consoleBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                enabled = ready,
                singleLine = false,
                maxLines = 4,
                prefix = { Mono(shortCwd(vm.cwd) + " $", color = Accent, size = 12.sp) },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrect = false,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                shape = RoundedCornerShape(14.dp),
            )
            IconButton(onClick = {
                val h = vm.history
                if (h.isNotEmpty()) {
                    histPos = if (histPos < 0) h.lastIndex else (histPos - 1).coerceAtLeast(0)
                    input = h[histPos]
                }
            }) { Icon(Icons.Filled.ArrowUpward, "السابق") }
            if (vm.consoleBusy) {
                IconButton(onClick = { vm.cancelConsole() }) {
                    Icon(Icons.Filled.Stop, "إيقاف", tint = Danger)
                }
            } else {
                IconButton(onClick = { submit() }, enabled = ready && input.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, "تنفيذ", tint = if (ready) Accent else Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun EntryView(e: ConsoleEntry, onCopy: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mono(shortCwd(e.cwd) + " $ ", color = Accent, size = 12.sp)
            Mono(e.cmd, color = Color.White, size = 13.sp, modifier = Modifier.weight(1f), selectable = true)
            if (!e.running && e.output.isNotEmpty()) {
                IconButton(onClick = { onCopy(e.output) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ContentCopy, "نسخ", Modifier.size(16.dp), tint = Color(0xFF7D8DA0))
                }
            }
        }
        if (e.running) {
            Mono("… قيد التنفيذ", color = Color(0xFF7D8DA0), size = 12.sp)
        } else {
            if (e.output.isNotEmpty()) Mono(e.output, color = TermFg, size = 12.sp, selectable = true)
            val ok = e.exit == 0
            val tail = when {
                e.exit == null -> null
                ok -> "✓ ${e.ms}ms"
                else -> "✗ رمز الخروج ${e.exit} · ${e.ms}ms"
            }
            if (tail != null) Mono(tail, color = if (ok) Color(0xFF5C8A6E) else Danger, size = 11.sp)
        }
    }
}
