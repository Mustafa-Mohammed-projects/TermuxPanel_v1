package com.termuxpanel.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.R
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.ui.components.ErrorText
import com.termuxpanel.app.ui.components.Loading
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.ui.theme.Info
import com.termuxpanel.app.vm.FileItem
import com.termuxpanel.app.vm.MainViewModel

@Composable
fun FilesScreen(vm: MainViewModel) {
    val ready = vm.link == LinkState.READY
    var newFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var newFile by rememberSaveable { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<FileItem?>(null) }

    LaunchedEffect(ready) { if (ready && vm.files.isEmpty()) vm.openDir() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.up() }, enabled = ready && vm.filesPath != "/") {
                Icon(Icons.Filled.ArrowUpward, stringResource(R.string.fl_up))
            }
            Mono(
                vm.filesPath, modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                size = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = { newFile = "" }, enabled = ready) {
                Icon(Icons.Filled.NoteAdd, stringResource(R.string.fl_new_file))
            }
            IconButton(onClick = { newFolder = "" }, enabled = ready) {
                Icon(Icons.Filled.CreateNewFolder, stringResource(R.string.fl_new_folder))
            }
            IconButton(onClick = { vm.openDir() }, enabled = ready) {
                Icon(Icons.Filled.Refresh, stringResource(R.string.fl_refresh))
            }
        }
        HorizontalDivider()

        if (vm.filesLoading) Row(Modifier.padding(16.dp)) { Loading() }
        vm.filesError?.let { Column(Modifier.padding(16.dp)) { ErrorText(it) } }

        LazyColumn(Modifier.fillMaxSize()) {
            items(vm.files, key = { it.name + it.isDir }) { f ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.openItem(f) }.padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        if (f.isDir) Icons.Filled.Folder else Icons.Filled.InsertDriveFile, null,
                        tint = if (f.isDir) Info else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Mono(
                        f.name, modifier = Modifier.weight(1f).padding(vertical = 14.dp), size = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { toDelete = f }) {
                        Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    newFolder?.let { name ->
        NameDialog(
            title = stringResource(R.string.fl_new_folder),
            value = name,
            onValue = { newFolder = it },
            onDismiss = { newFolder = null },
            onConfirm = { vm.mkdir(name); newFolder = null },
        )
    }

    newFile?.let { name ->
        NameDialog(
            title = stringResource(R.string.fl_new_file),
            value = name,
            onValue = { newFile = it },
            onDismiss = { newFile = null },
            onConfirm = { vm.newFile(name); newFile = null },
        )
    }

    toDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(if (f.isDir) R.string.fl_delete_dir else R.string.fl_delete_file)) },
            text = { Mono(f.name, size = 14.sp) },
            confirmButton = {
                TextButton(onClick = { vm.deleteItem(f); toDelete = null }) {
                    Text(stringResource(R.string.delete), color = Danger)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun NameDialog(
    title: String,
    value: String,
    onValue: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value, onValue, singleLine = true,
                label = { Text(stringResource(R.string.name)) },
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = value.isNotBlank()) { Text(stringResource(R.string.create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
