package com.termuxpanel.app.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.R
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.termux.TERMUX_HOME
import com.termuxpanel.app.ui.components.Ansi
import com.termuxpanel.app.ui.components.ExtraKeysBar
import com.termuxpanel.app.ui.components.JobProgressBar
import com.termuxpanel.app.ui.components.rememberElapsed
import com.termuxpanel.app.ui.components.KeyMods
import com.termuxpanel.app.ui.components.LineEdit
import com.termuxpanel.app.ui.components.LocalMonoFamily
import com.termuxpanel.app.ui.components.LocalMonoScale
import com.termuxpanel.app.ui.components.LocalTermColor
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.vm.Completion
import com.termuxpanel.app.vm.ConsoleEntry
import com.termuxpanel.app.vm.TermSession
import com.termuxpanel.app.vm.MainViewModel
import kotlinx.coroutines.launch

private val TermBg = Color(0xFF0A0E13)
private val TermFg = Color(0xFFD7E0EA)
private val Dim = Color(0xFF7D8DA0)

private fun shortCwd(p: String) =
    if (p == TERMUX_HOME) "~" else if (p.startsWith("$TERMUX_HOME/")) "~" + p.removePrefix(TERMUX_HOME) else p

private fun commonPrefix(items: List<String>): String {
    var p = items.first()
    for (s in items) {
        var i = 0
        while (i < p.length && i < s.length && p[i] == s[i]) i++
        p = p.substring(0, i)
    }
    return p
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConsoleScreen(vm: MainViewModel) {
    val holder = rememberSaveableStateHolder()
    var renaming by remember { mutableStateOf<TermSession?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                vm.sessions.toList().forEach { t ->
                    val selected = t.id == vm.activeSessionId
                    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Row(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(bg)
                            .combinedClickable(
                                onClick = { vm.selectSession(t.id) },
                                onLongClick = { renameText = t.name; renaming = t },
                            )
                            .padding(start = 12.dp, end = if (vm.sessions.size > 1) 4.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (t.busy) {
                            Box(Modifier.padding(end = 6.dp).size(7.dp).clip(CircleShape).background(if (selected) fg else Accent))
                        }
                        Text(t.name, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        if (vm.sessions.size > 1) {
                            IconButton(onClick = { vm.closeSession(t) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, stringResource(R.string.term_close), Modifier.size(16.dp), tint = fg)
                            }
                        } else {
                            Box(Modifier.size(32.dp, 36.dp))
                        }
                    }
                }
            }
            IconButton(onClick = { vm.newSession() }) {
                Icon(Icons.Filled.Add, stringResource(R.string.term_new), tint = Accent)
            }
        }

        val sess = vm.session
        Box(Modifier.weight(1f).fillMaxWidth()) {
            holder.SaveableStateProvider(sess.id) { TerminalPane(vm, sess) }
        }
    }

    renaming?.let { t ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.term_rename)) },
            text = {
                OutlinedTextField(renameText, { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { vm.renameSession(t, renameText); renaming = null }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun TerminalPane(vm: MainViewModel, sess: TermSession) {
    var tfv by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var histPos by remember { mutableIntStateOf(-1) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var sugStart by remember { mutableIntStateOf(0) }
    val mods = remember { KeyMods() }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val ready = vm.link == LinkState.READY
    val termFg = LocalTermColor.current.takeOrElse { TermFg }

    LaunchedEffect(sess.entries.size, sess.entries.lastOrNull()?.job?.text?.length) {
        if (sess.entries.isNotEmpty()) listState.scrollToItem(sess.entries.lastIndex, 1_000_000)
    }

    fun setText(t: String) {
        tfv = TextFieldValue(t, TextRange(t.length))
        suggestions = emptyList()
    }

    // أمر مُدرج من تبويب «الأوامر» دون تنفيذ
    LaunchedEffect(vm.draftTick) {
        vm.takeDraft()?.let { setText(it); histPos = -1 }
    }

    fun submit() {
        if (tfv.text.isBlank()) return
        vm.runConsole(tfv.text, sess)
        setText("")
        histPos = -1
    }

    fun histPrev() {
        val h = vm.history
        if (h.isEmpty()) return
        histPos = if (histPos < 0) h.lastIndex else (histPos - 1).coerceAtLeast(0)
        setText(h[histPos])
    }

    fun histNext() {
        val h = vm.history
        if (histPos < 0) return
        if (histPos >= h.lastIndex) { histPos = -1; setText("") } else { histPos++; setText(h[histPos]) }
    }

    fun applyCompletion(c: Completion, v: TextFieldValue) {
        val caret = v.selection.end
        val cur = v.text.substring(c.start, caret.coerceAtLeast(c.start))
        val cands = c.candidates
        if (cands.isEmpty()) { suggestions = emptyList(); return }
        val replacement = if (cands.size == 1) {
            cands[0] + (if (cands[0].endsWith("/")) "" else " ")
        } else {
            commonPrefix(cands).takeIf { it.length > cur.length } ?: cur
        }
        val newText = v.text.replaceRange(c.start, caret, replacement)
        tfv = TextFieldValue(newText, TextRange(c.start + replacement.length))
        sugStart = c.start
        suggestions = if (cands.size > 1) cands else emptyList()
    }

    fun doTab() {
        if (!ready) return
        val v = tfv
        scope.launch {
            val c = vm.complete(v.text, v.selection.end) ?: return@launch
            if (tfv.text == v.text) applyCompletion(c, v)
        }
    }

    fun pickSuggestion(s: String) {
        val caret = tfv.selection.end
        val start = sugStart.coerceIn(0, caret)
        val rep = s + (if (s.endsWith("/")) "" else " ")
        tfv = TextFieldValue(tfv.text.replaceRange(start, caret, rep), TextRange(start + rep.length))
        suggestions = emptyList()
    }

    /** حرف مع Ctrl أو Alt (من الشريط أو لوحة المفاتيح الفيزيائية). */
    fun letter(c: Char, ctrl: Boolean, alt: Boolean) {
        val ch = c.lowercaseChar()
        LineEdit.readline(tfv, ch, ctrl, alt)?.let { tfv = it; suggestions = emptyList(); return }
        if (ctrl) when (ch) {
            'c' -> if (sess.busy) vm.cancelConsole(sess) else setText("")
            'l' -> vm.clearConsole(sess)
            'p' -> histPrev()
            'n' -> histNext()
            'i' -> doTab()
            else -> Unit
        } else if (alt) when (ch) {
            '.' -> vm.history.lastOrNull()?.trim()?.split(Regex("\\s+"))?.lastOrNull()?.let {
                tfv = LineEdit.insert(tfv, it)
            }
            else -> tfv = LineEdit.insert(tfv, c.toString())
        }
    }

    fun runKey(name: String) {
        val ctrl = mods.ctrl
        val alt = mods.alt
        mods.clear()
        when (name) {
            "TAB" -> doTab()
            "ESC" -> suggestions = emptyList()
            "UP" -> histPrev()
            "DOWN" -> histNext()
            "LEFT", "RIGHT", "HOME", "END" -> tfv = LineEdit.nav(tfv, name, ctrl || alt)
            else -> if (name.length == 2 && name[0] == '^') letter(name[1], true, false)
        }
    }

    fun onChange(new: TextFieldValue) {
        val old = tfv
        if ((mods.ctrl || mods.alt) && new.text.length == old.text.length + 1) {
            // حرف جديد كُتب والمعدِّل مفعّل: نلغي الإدراج ونطبّق الاختصار
            val idx = new.selection.start - 1
            if (idx in new.text.indices) {
                val c = new.text[idx]
                val ctrl = mods.ctrl
                val alt = mods.alt
                mods.clear()
                letter(c, ctrl, alt)
                return
            }
        }
        tfv = new
        suggestions = emptyList()
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .padding(horizontal = 12.dp).clip(RoundedCornerShape(14.dp)).background(TermBg),
        ) {
            if (sess.entries.isEmpty()) {
                Column(Modifier.padding(16.dp)) {
                    Mono(
                        stringResource(if (ready) R.string.console_hint_ready else R.string.console_hint_off),
                        color = Dim, size = 13.sp,
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(sess.entries, key = { it.id }) { e ->
                    EntryView(e, termFg, onCopy = { clipboard.setText(AnnotatedString(it)) }, onStop = { vm.cancelConsole(sess) })
                }
            }
        }

        if (sess.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))

        if (suggestions.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.take(60).forEach { s ->
                    val shown = s.trimEnd('/').substringAfterLast('/') + (if (s.endsWith("/")) "/" else "")
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF1B2430))
                            .clickable { pickSuggestion(s) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) { Mono(shown, color = Color(0xFFD7E0EA), size = 12.sp) }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = tfv,
                onValueChange = { onChange(it) },
                modifier = Modifier.weight(1f).onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val code = ev.nativeKeyEvent.keyCode
                    val ctrl = ev.isCtrlPressed
                    val alt = ev.isAltPressed
                    when {
                        code == AndroidKeyEvent.KEYCODE_TAB && !ctrl -> { doTab(); true }
                        code == AndroidKeyEvent.KEYCODE_DPAD_UP -> { histPrev(); true }
                        code == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> { histNext(); true }
                        (ctrl || alt) && code in AndroidKeyEvent.KEYCODE_A..AndroidKeyEvent.KEYCODE_Z -> {
                            val isPaste = ctrl && (code == AndroidKeyEvent.KEYCODE_V || code == AndroidKeyEvent.KEYCODE_X)
                            val isCopy = ctrl && code == AndroidKeyEvent.KEYCODE_C && !tfv.selection.collapsed
                            if (isPaste || isCopy) false
                            else { letter('a' + (code - AndroidKeyEvent.KEYCODE_A), ctrl, !ctrl && alt); true }
                        }
                        else -> false
                    }
                },
                enabled = ready,
                singleLine = true,
                prefix = { Mono(shortCwd(sess.cwd) + " $", color = Accent, size = 12.sp) },
                textStyle = TextStyle(
                    fontFamily = LocalMonoFamily.current,
                    fontSize = (14f * LocalMonoScale.current).sp,
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrect = false,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                shape = RoundedCornerShape(14.dp),
            )
            }
            if (sess.busy) {
                IconButton(onClick = { vm.cancelConsole(sess) }) {
                    Icon(Icons.Filled.Stop, stringResource(R.string.cd_stop), tint = Danger)
                }
            } else {
                IconButton(onClick = { submit() }, enabled = ready && tfv.text.isNotBlank()) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send, stringResource(R.string.cd_send),
                        tint = if (ready) Accent else Color.Gray, modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        ExtraKeysBar(
            mods = mods,
            onKey = { runKey(it) },
            onText = { mods.clear(); tfv = LineEdit.insert(tfv, it); suggestions = emptyList() },
            ctrlShortcuts = listOf('C', 'L', 'A', 'E', 'U', 'K', 'W'),
        )
    }
}

/** يزيل سطر «@@CWD@@» الداخلي الذي يلتقط المجلد الحالي. */
private fun cleanOutput(t: String): String {
    val i = t.lastIndexOf("@@CWD@@")
    return (if (i >= 0) t.substring(0, i) else t).trimEnd('\n', ' ')
}

@Composable
private fun EntryView(e: ConsoleEntry, fg: Color, onCopy: (String) -> Unit, onStop: () -> Unit) {
    val job = e.job
    val out = cleanOutput(job.text)
    val elapsed = rememberElapsed(job)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mono(shortCwd(e.cwd) + " $ ", color = Accent, size = 12.sp)
            Mono(e.cmd, color = Color.White, size = 13.sp, modifier = Modifier.weight(1f), selectable = true)
            if (job.running) {
                Mono(elapsed, color = Dim, size = 11.sp)
                IconButton(onClick = onStop, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Stop, stringResource(R.string.cd_stop), Modifier.size(18.dp), tint = Danger)
                }
            } else if (out.isNotEmpty()) {
                IconButton(onClick = { onCopy(Ansi.strip(out)) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ContentCopy, stringResource(R.string.copy), Modifier.size(16.dp), tint = Dim)
                }
            }
        }
        if (job.running) {
            JobProgressBar(job)
            if (job.stopping) Mono(stringResource(R.string.console_stopping), color = Dim, size = 11.sp)
        }
        if (out.isNotEmpty()) {
            val shown = remember(out, fg) { if (Ansi.hasCodes(out)) Ansi.parse(out, fg, TermBg) else AnnotatedString(out) }
            Mono(shown, color = fg, size = 12.sp, selectable = true)
        } else if (job.running) Mono(stringResource(R.string.console_running), color = Dim, size = 12.sp)
        if (!job.running) {
            val code = job.exit
            val tail = when {
                code == null -> stringResource(R.string.console_ended, elapsed)
                code == 0 -> stringResource(R.string.console_ok, elapsed)
                else -> stringResource(R.string.console_fail, code, elapsed)
            }
            Mono(tail, color = if (code == 0) Color(0xFF5C8A6E) else Danger, size = 11.sp)
        }
    }
}
