package com.termuxpanel.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.TextStyle
import com.termuxpanel.app.data.Snippet
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.vm.MainViewModel

private data class Draft(val id: Long?, val name: String, val cmd: String)

@Composable
fun SnippetsScreen(vm: MainViewModel, onRun: (String) -> Unit) {
    var draft by remember { mutableStateOf<Draft?>(null) }
    val ready = vm.link == LinkState.READY

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.snippets, key = { it.id }) { s ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(s.name, fontWeight = FontWeight.Bold)
                            Mono(s.cmd, size = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { draft = Draft(s.id, s.name, s.cmd) }) { Icon(Icons.Filled.Edit, "تعديل") }
                        IconButton(onClick = { vm.deleteSnippet(s) }) { Icon(Icons.Filled.Delete, "حذف", tint = Danger) }
                        IconButton(onClick = { onRun(s.cmd) }, enabled = ready) {
                            Icon(Icons.Filled.PlayArrow, "تشغيل", tint = if (ready) Accent else MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { draft = Draft(null, "", "") },
            modifier = Modifier.align(Alignment.BottomStart).padding(20.dp),
            containerColor = Accent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) { Icon(Icons.Filled.Add, "جديد") }
    }

    draft?.let { d ->
        AlertDialog(
            onDismissRequest = { draft = null },
            title = { Text(if (d.id == null) "أمر جديد" else "تعديل الأمر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(d.name, { draft = d.copy(name = it) }, label = { Text("الاسم") }, singleLine = true)
                    OutlinedTextField(
                        d.cmd, { draft = d.copy(cmd = it) }, label = { Text("الأمر / السكربت") },
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                        minLines = 3, maxLines = 8,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.saveSnippet(d.id, d.name, d.cmd); draft = null },
                    enabled = d.name.isNotBlank() && d.cmd.isNotBlank(),
                ) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { draft = null }) { Text("إلغاء") } },
        )
    }
}
