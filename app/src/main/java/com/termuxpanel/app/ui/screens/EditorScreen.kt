package com.termuxpanel.app.ui.screens

import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.R
import com.termuxpanel.app.ui.components.CodeColors
import com.termuxpanel.app.ui.components.CodeHighlighter
import com.termuxpanel.app.ui.components.CodeTransformation
import com.termuxpanel.app.ui.components.ErrorText
import com.termuxpanel.app.ui.components.ExtraKeysBar
import com.termuxpanel.app.ui.components.FindEngine
import com.termuxpanel.app.ui.components.KeyMods
import com.termuxpanel.app.ui.components.LineEdit
import com.termuxpanel.app.ui.components.Loading
import com.termuxpanel.app.ui.components.LocalMonoFamily
import com.termuxpanel.app.ui.components.LocalMonoScale
import com.termuxpanel.app.ui.components.LocalTermColor
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.components.Pill
import com.termuxpanel.app.ui.components.TokenCache
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Warn
import com.termuxpanel.app.vm.MainViewModel
import kotlin.math.abs

private const val TAB_SPACES = "    "

@Composable
fun EditorScreen(vm: MainViewModel) {
    val ed = vm.editor ?: return
    val ctx = LocalContext.current
    val savedMsg = stringResource(R.string.ed_saved)

    var tfv by remember(ed.path, ed.text, ed.loading) { mutableStateOf(TextFieldValue(ed.text)) }
    var saved by remember(ed.path, ed.text, ed.loading) { mutableStateOf(ed.text) }
    val undo = remember(ed.path, ed.loading) { mutableStateListOf<TextFieldValue>() }
    val redo = remember(ed.path, ed.loading) { mutableStateListOf<TextFieldValue>() }
    var lastPush by remember { mutableLongStateOf(0L) }
    var confirmClose by remember { mutableStateOf(false) }
    val mods = remember { KeyMods() }

    // بحث واستبدال + تلوين
    var showFind by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var repl by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }
    var cur by remember { mutableIntStateOf(0) }
    val findFocus = remember { FocusRequester() }
    val lang = remember(ed.name) { CodeHighlighter.langFor(ed.name) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = remember(dark) { CodeColors(dark) }
    val tokenCache = remember(ed.path) { TokenCache() }

    val dirty = tfv.text != saved
    val canEdit = !ed.loading && ed.error == null

    fun change(new: TextFieldValue, force: Boolean = false) {
        if (new.text != tfv.text) {
            val now = SystemClock.uptimeMillis()
            if (force || undo.isEmpty() || now - lastPush > 700 || abs(new.text.length - tfv.text.length) > 1) {
                undo.add(tfv)
                if (undo.size > 100) undo.removeAt(0)
            }
            lastPush = now
            redo.clear()
        }
        tfv = new
    }

    fun doUndo() {
        if (undo.isEmpty()) return
        redo.add(tfv)
        tfv = undo.removeAt(undo.lastIndex)
    }

    fun doRedo() {
        if (redo.isEmpty()) return
        undo.add(tfv)
        tfv = redo.removeAt(redo.lastIndex)
    }

    fun save(thenClose: Boolean = false) {
        if (!canEdit || vm.editorSaving) return
        val snapshot = tfv.text
        vm.saveEditor(snapshot) { err ->
            if (err == null) {
                saved = snapshot
                Toast.makeText(ctx, savedMsg, Toast.LENGTH_SHORT).show()
                if (thenClose) vm.closeEditor()
            } else {
                Toast.makeText(ctx, ctx.getString(R.string.ed_save_failed, err), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun requestClose() { if (dirty) confirmClose = true else vm.closeEditor() }

    val found = remember(tfv.text, query, matchCase, useRegex, showFind) {
        if (showFind) FindEngine.findAll(tfv.text, query, matchCase, useRegex) else FindEngine.NONE
    }
    val matches = found.ranges
    val curIdx = if (matches.isEmpty()) -1 else cur.coerceIn(0, matches.lastIndex)
    val transformation = remember(lang, colors, matches, curIdx) {
        CodeTransformation(lang, colors, matches, curIdx, tokenCache)
    }

    fun selectMatch(idx: Int) {
        if (matches.isEmpty()) return
        val i = ((idx % matches.size) + matches.size) % matches.size
        cur = i
        val m = matches[i]
        tfv = tfv.copy(selection = TextRange(m.first, m.last + 1))
    }

    // عند تغيّر نص البحث ننتقل لأول نتيجة بعد المؤشر
    LaunchedEffect(query, matchCase, useRegex, showFind) {
        if (showFind && matches.isNotEmpty()) {
            val from = tfv.selection.min
            val k = matches.indexOfFirst { it.first >= from }
            selectMatch(if (k >= 0) k else 0)
        } else cur = 0
    }

    fun replaceOne() {
        if (curIdx < 0) return
        val m = matches[curIdx]
        val t = tfv.text
        val rep = FindEngine.expand(t, m, query, matchCase, useRegex, repl) ?: return
        val nt = t.substring(0, m.first) + rep + t.substring(m.last + 1)
        val caret = m.first + rep.length
        change(TextFieldValue(nt, TextRange(caret)), force = true)
        val nm = FindEngine.findAll(nt, query, matchCase, useRegex).ranges
        if (nm.isNotEmpty()) {
            val k = nm.indexOfFirst { it.first >= caret }.let { if (it >= 0) it else 0 }
            cur = k
            tfv = tfv.copy(selection = TextRange(nm[k].first, nm[k].last + 1))
        }
    }

    fun replaceAll() {
        val res = FindEngine.replaceAll(tfv.text, query, matchCase, useRegex, repl) ?: return
        if (res.second == 0) return
        val caret = tfv.selection.end.coerceAtMost(res.first.length)
        change(TextFieldValue(res.first, TextRange(caret)), force = true)
        Toast.makeText(ctx, ctx.getString(R.string.ed_replaced, res.second), Toast.LENGTH_SHORT).show()
    }

    fun letter(c: Char, ctrl: Boolean, alt: Boolean) {
        val ch = c.lowercaseChar()
        LineEdit.readline(tfv, ch, ctrl, alt)?.let { change(it); return }
        if (ctrl) when (ch) {
            's' -> save()
            'z' -> doUndo()
            'y' -> doRedo()
            else -> Unit
        }
    }

    fun runKey(name: String) {
        val ctrl = mods.ctrl
        val alt = mods.alt
        mods.clear()
        when (name) {
            "TAB" -> change(LineEdit.insert(tfv, TAB_SPACES))
            "ESC" -> Unit
            "LEFT", "RIGHT", "UP", "DOWN", "HOME", "END" -> tfv = LineEdit.nav(tfv, name, ctrl || alt, multiline = true)
            else -> if (name.length == 2 && name[0] == '^') letter(name[1], true, false)
        }
    }

    fun onChange(new: TextFieldValue) {
        val old = tfv
        if ((mods.ctrl || mods.alt) && new.text.length == old.text.length + 1) {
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
        change(new)
    }

    BackHandler { if (showFind) showFind = false else requestClose() }

    val termFg = LocalTermColor.current.takeOrElse { MaterialTheme.colorScheme.onSurface }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            // الشريط العلوي
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { requestClose() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
                Column(Modifier.weight(1f)) {
                    Mono(ed.name, size = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    if (dirty) Text(
                        stringResource(R.string.ed_modified), color = Warn,
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = { showFind = !showFind }, enabled = canEdit) {
                    Icon(
                        Icons.Filled.Search, stringResource(R.string.ed_find),
                        tint = if (showFind) Accent else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = { doUndo() }, enabled = canEdit && undo.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.ed_undo))
                }
                IconButton(onClick = { doRedo() }, enabled = canEdit && redo.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.ed_redo))
                }
                IconButton(onClick = { save() }, enabled = canEdit && dirty && !vm.editorSaving) {
                    Icon(Icons.Filled.Save, stringResource(R.string.save), tint = if (dirty) Accent else Color.Gray)
                }
            }
            if (vm.editorSaving) LinearProgressIndicator(Modifier.fillMaxWidth())
            HorizontalDivider()

            if (showFind && canEdit) {
                val status = when {
                    found.invalid -> stringResource(R.string.ed_bad_regex)
                    query.isEmpty() -> ""
                    matches.isEmpty() -> stringResource(R.string.ed_no_match)
                    else -> stringResource(R.string.ed_match_count, curIdx + 1, matches.size)
                }
                FindBar(
                    query = query, onQuery = { query = it },
                    repl = repl, onRepl = { repl = it },
                    matchCase = matchCase, onCase = { matchCase = !matchCase },
                    useRegex = useRegex, onRegex = { useRegex = !useRegex },
                    status = status, invalid = found.invalid,
                    onPrev = { selectMatch(curIdx - 1) }, onNext = { selectMatch(curIdx + 1) },
                    onReplace = { replaceOne() }, onReplaceAll = { replaceAll() },
                    onClose = { showFind = false },
                    focus = findFocus,
                )
                LaunchedEffect(Unit) { findFocus.requestFocus() }
                HorizontalDivider()
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    ed.loading -> Row(Modifier.padding(16.dp)) {
                        Loading(); Text("   " + stringResource(R.string.ed_loading))
                    }
                    ed.error != null -> Column(Modifier.padding(16.dp)) { ErrorText(ed.error) }
                    else -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { BasicTextField(
                        value = tfv,
                        onValueChange = { onChange(it) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                val code = ev.nativeKeyEvent.keyCode
                                val ctrl = ev.isCtrlPressed
                                val alt = ev.isAltPressed
                                when {
                                    code == android.view.KeyEvent.KEYCODE_TAB -> {
                                        change(LineEdit.insert(tfv, TAB_SPACES)); true
                                    }
                                    ctrl && code == android.view.KeyEvent.KEYCODE_S -> { save(); true }
                                    ctrl && (code == android.view.KeyEvent.KEYCODE_F || code == android.view.KeyEvent.KEYCODE_H) -> {
                                        showFind = true; true
                                    }
                                    ctrl && code == android.view.KeyEvent.KEYCODE_Z -> { doUndo(); true }
                                    ctrl && code == android.view.KeyEvent.KEYCODE_Y -> { doRedo(); true }
                                    (ctrl || alt) && code in android.view.KeyEvent.KEYCODE_A..android.view.KeyEvent.KEYCODE_Z -> {
                                        val isClip = ctrl && (code == android.view.KeyEvent.KEYCODE_C ||
                                            code == android.view.KeyEvent.KEYCODE_V || code == android.view.KeyEvent.KEYCODE_X ||
                                            code == android.view.KeyEvent.KEYCODE_A)
                                        if (isClip) false
                                        else {
                                            val l = LineEdit.readline(
                                                tfv, 'a' + (code - android.view.KeyEvent.KEYCODE_A), ctrl, !ctrl && alt,
                                            )
                                            if (l != null) { change(l); true } else false
                                        }
                                    }
                                    else -> false
                                }
                            },
                        textStyle = TextStyle(
                            color = termFg,
                            fontFamily = LocalMonoFamily.current,
                            fontSize = (14f * LocalMonoScale.current).sp,
                            lineHeight = (14f * 1.45f * LocalMonoScale.current).sp,
                        ),
                        cursorBrush = SolidColor(Accent),
                        visualTransformation = transformation,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false,
                        ),
                    ) }
                }
            }

            if (canEdit) {
                HorizontalDivider()
                val before = tfv.text.substring(0, tfv.selection.end.coerceIn(0, tfv.text.length))
                val line = before.count { it == '\n' } + 1
                val col = before.length - (before.lastIndexOf('\n') + 1) + 1
                Mono(
                    stringResource(R.string.ed_pos, line, col, tfv.text.length),
                    size = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                )
                ExtraKeysBar(
                    mods = mods,
                    onKey = { runKey(it) },
                    onText = { mods.clear(); change(LineEdit.insert(tfv, it)) },
                    ctrlShortcuts = listOf('S', 'Z', 'Y', 'A', 'E', 'K', 'U'),
                )
            }
        }
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text(stringResource(R.string.ed_unsaved)) },
            text = { Text(stringResource(R.string.ed_unsaved_msg)) },
            confirmButton = {
                TextButton(onClick = { confirmClose = false; save(thenClose = true) }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { confirmClose = false }) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { confirmClose = false; vm.closeEditor() }) {
                        Text(stringResource(R.string.ed_discard), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
    }
}

@Composable
private fun FindField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    ime: ImeAction = ImeAction.Next,
    onAction: () -> Unit = {},
    error: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        modifier = modifier,
        textStyle = TextStyle(
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            fontFamily = LocalMonoFamily.current,
            fontSize = 14.sp,
        ),
        cursorBrush = SolidColor(Accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false, imeAction = ime),
        keyboardActions = KeyboardActions(onNext = { onAction() }, onSearch = { onAction() }, onDone = { onAction() }),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                inner()
            }
        },
    )
}

@Composable
private fun FindBar(
    query: String, onQuery: (String) -> Unit,
    repl: String, onRepl: (String) -> Unit,
    matchCase: Boolean, onCase: () -> Unit,
    useRegex: Boolean, onRegex: () -> Unit,
    status: String, invalid: Boolean,
    onPrev: () -> Unit, onNext: () -> Unit,
    onReplace: () -> Unit, onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    focus: FocusRequester,
) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FindField(
                query, onQuery, stringResource(R.string.ed_find_hint),
                modifier = Modifier.weight(1f).focusRequester(focus),
                ime = ImeAction.Search, onAction = onNext, error = invalid,
            )
            if (status.isNotEmpty()) {
                Text(
                    status, modifier = Modifier.padding(horizontal = 6.dp),
                    color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.ed_prev))
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.ed_next))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, stringResource(R.string.close))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FindField(repl, onRepl, stringResource(R.string.ed_replace_hint), modifier = Modifier.weight(1f), ime = ImeAction.Done)
            TextButton(onClick = onReplace) { Text(stringResource(R.string.ed_replace_one)) }
            TextButton(onClick = onReplaceAll) { Text(stringResource(R.string.ed_replace_all)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Aa", matchCase, onCase)
            Pill(".*", useRegex, onRegex)
        }
    }
}
