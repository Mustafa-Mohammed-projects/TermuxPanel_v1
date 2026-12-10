package com.termuxpanel.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.R
import com.termuxpanel.app.data.Cat
import com.termuxpanel.app.data.Catalog
import com.termuxpanel.app.data.Ready
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.ui.components.LocalMonoFamily
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.components.Pill
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.ui.theme.Warn
import com.termuxpanel.app.vm.MainViewModel

private data class Draft(val id: Long?, val name: String, val cmd: String)

@Composable
fun SnippetsScreen(vm: MainViewModel, onRun: (String) -> Unit, onInsert: (String) -> Unit) {
    var draft by remember { mutableStateOf<Draft?>(null) }
    var confirm by remember { mutableStateOf<Ready?>(null) }
    var section by rememberSaveable { mutableIntStateOf(0) }   // 0 = جاهزة، 1 = أوامري
    var catIndex by rememberSaveable { mutableIntStateOf(-1) } // -1 = الكل
    val ready = vm.link == LinkState.READY
    val lang = vm.settings.lang
    val ctx = LocalContext.current
    val savedMsg = stringResource(R.string.sn_saved)

    confirm?.let { r ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(r.title(lang), fontWeight = FontWeight.Bold) },
            text = { Text(r.note(lang) ?: "") },
            confirmButton = {
                TextButton(onClick = { confirm = null; onRun(r.cmd) }) { Text(stringResource(R.string.run)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Pill(stringResource(R.string.sn_ready), section == 0) { section = 0 }
            Pill(stringResource(R.string.sn_mine) + " (${vm.snippets.size})", section == 1) { section = 1 }
        }

        if (section == 0) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Pill(stringResource(R.string.sn_all), catIndex < 0) { catIndex = -1 }
                Cat.values().forEachIndexed { i, c ->
                    Pill(if (lang == "ar") c.ar else c.en, catIndex == i) { catIndex = i }
                }
            }
            val shown = Catalog.all.filter { catIndex < 0 || it.cat == Cat.values()[catIndex] }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.cmd }) { r ->
                    CommandCard(
                        title = r.title(lang),
                        cmd = r.cmd,
                        warn = r.editFirst,
                        actions = {
                            IconButton(onClick = {
                                vm.saveSnippet(null, r.title(lang), r.cmd)
                                Toast.makeText(ctx, savedMsg, Toast.LENGTH_SHORT).show()
                            }) { Icon(Icons.Filled.BookmarkAdd, stringResource(R.string.sn_save_mine)) }
                            IconButton(onClick = { onInsert(r.cmd) }) {
                                Icon(Icons.Filled.Keyboard, stringResource(R.string.sn_insert))
                            }
                            IconButton(onClick = { if (r.note(lang) != null) confirm = r else onRun(r.cmd) }, enabled = ready && !r.editFirst) {
                                Icon(
                                    Icons.Filled.PlayArrow, stringResource(R.string.run),
                                    tint = if (ready && !r.editFirst) Accent else MaterialTheme.colorScheme.outline,
                                )
                            }
                        },
                    )
                }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                if (vm.snippets.isEmpty()) {
                    Text(
                        stringResource(R.string.sn_empty_mine),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(vm.snippets, key = { it.id }) { s ->
                        CommandCard(
                            title = s.name,
                            cmd = s.cmd,
                            warn = false,
                            actions = {
                                IconButton(onClick = { draft = Draft(s.id, s.name, s.cmd) }) {
                                    Icon(Icons.Filled.Edit, stringResource(R.string.edit))
                                }
                                IconButton(onClick = { vm.deleteSnippet(s) }) {
                                    Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = Danger)
                                }
                                IconButton(onClick = { onInsert(s.cmd) }) {
                                    Icon(Icons.Filled.Keyboard, stringResource(R.string.sn_insert))
                                }
                                IconButton(onClick = { onRun(s.cmd) }, enabled = ready) {
                                    Icon(
                                        Icons.Filled.PlayArrow, stringResource(R.string.run),
                                        tint = if (ready) Accent else MaterialTheme.colorScheme.outline,
                                    )
                                }
                            },
                        )
                    }
                }
                FloatingActionButton(
                    onClick = { draft = Draft(null, "", "") },
                    modifier = Modifier.align(Alignment.BottomStart).padding(20.dp),
                    containerColor = Accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) { Icon(Icons.Filled.Add, stringResource(R.string.sn_new)) }
            }
        }
    }

    draft?.let { d ->
        AlertDialog(
            onDismissRequest = { draft = null },
            title = { Text(stringResource(if (d.id == null) R.string.sn_new else R.string.sn_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        d.name, { draft = d.copy(name = it) },
                        label = { Text(stringResource(R.string.name)) }, singleLine = true,
                    )
                    OutlinedTextField(
                        d.cmd, { draft = d.copy(cmd = it) },
                        label = { Text(stringResource(R.string.sn_cmd)) },
                        textStyle = TextStyle(fontFamily = LocalMonoFamily.current, fontSize = 13.sp),
                        minLines = 3, maxLines = 8,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.saveSnippet(d.id, d.name, d.cmd); draft = null },
                    enabled = d.name.isNotBlank() && d.cmd.isNotBlank(),
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { draft = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun CommandCard(
    title: String,
    cmd: String,
    warn: Boolean,
    actions: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 2.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Mono(
                cmd, size = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, end = 12.dp),
            )
            if (warn) Text(
                stringResource(R.string.sn_edit_first),
                color = Warn, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { actions() }
        }
    }
}
