package com.termuxpanel.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.termuxpanel.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.ui.components.ErrorText
import com.termuxpanel.app.ui.components.JobProgressBar
import com.termuxpanel.app.ui.components.Loading
import com.termuxpanel.app.ui.components.rememberElapsed
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.vm.MainViewModel
import com.termuxpanel.app.vm.Pkg

@Composable
fun PackagesScreen(vm: MainViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmRemove by rememberSaveable { mutableStateOf<String?>(null) }
    val ready = vm.link == LinkState.READY

    LaunchedEffect(ready) { if (ready && vm.installed.isEmpty()) vm.loadInstalled() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; if (it.isBlank()) vm.clearSearch() },
                modifier = Modifier.weight(1f),
                enabled = ready,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.pk_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = ""; vm.clearSearch() }) {
                        Icon(Icons.Filled.Close, stringResource(R.string.clear))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrect = false),
                keyboardActions = KeyboardActions(onSearch = { vm.searchPkg(query) }),
                shape = RoundedCornerShape(14.dp),
            )
            IconButton(onClick = { vm.loadInstalled() }, enabled = ready) {
                Icon(Icons.Filled.Refresh, stringResource(R.string.pk_refresh))
            }
        }

        if (vm.pkgLoading) Row(Modifier.padding(16.dp)) { Loading() }
        vm.pkgError?.let { Column(Modifier.padding(16.dp)) { ErrorText(it) } }

        val results = vm.searchResults
        val installedNames = vm.installed.mapTo(HashSet()) { it.name }
        val list: List<Pkg> = results ?: vm.installed

        Text(
            if (results != null) stringResource(R.string.pk_results, results.size) else stringResource(R.string.pk_installed, vm.installed.size),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.name }) { p ->
                val isInstalled = p.name in installedNames
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Mono(p.name, size = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            val sub = p.desc.ifBlank { p.version }
                            if (sub.isNotBlank()) Text(
                                sub, maxLines = 2,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isInstalled) {
                            IconButton(onClick = { confirmRemove = p.name }) {
                                Icon(Icons.Filled.Delete, stringResource(R.string.remove), tint = Danger)
                            }
                        } else {
                            IconButton(onClick = { vm.installPkg(p.name) }) {
                                Icon(Icons.Filled.Download, stringResource(R.string.install), tint = Accent)
                            }
                        }
                    }
                }
            }
        }
    }

    confirmRemove?.let { name ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(stringResource(R.string.pk_remove_title)) },
            text = { Mono(name, size = 14.sp) },
            confirmButton = {
                TextButton(onClick = { vm.removePkg(name); confirmRemove = null }) {
                    Text(stringResource(R.string.remove), color = Danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    vm.opLog?.let { op ->
        val job = op.job
        val scroll = rememberScrollState()
        val elapsed = rememberElapsed(job)
        LaunchedEffect(job.text.length) { scroll.scrollTo(scroll.maxValue) }
        AlertDialog(
            onDismissRequest = { vm.dismissOp() },
            title = { Text(op.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobProgressBar(job)
                    Mono(
                        elapsed + if (!job.running) (if (job.exit == 0) "  ✓" else "  ✗ ${job.exit ?: ""}") else "",
                        size = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(scroll)) {
                        Mono(
                            job.text.ifBlank {
                                if (job.running) stringResource(R.string.op_running) else stringResource(R.string.op_no_output)
                            },
                            selectable = true, size = 11.sp,
                        )
                    }
                }
            },
            confirmButton = {
                if (job.running) {
                    TextButton(onClick = { vm.stopJob(job) }) {
                        Text(stringResource(R.string.cd_stop), color = Danger)
                    }
                } else {
                    TextButton(onClick = { vm.dismissOp() }) {
                        Text(stringResource(if (job.exit == 0) R.string.op_done else R.string.close))
                    }
                }
            },
        )
    }
}
