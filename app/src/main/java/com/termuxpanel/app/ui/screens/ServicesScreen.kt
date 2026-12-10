package com.termuxpanel.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.termuxpanel.app.R
import com.termuxpanel.app.termux.JobUi
import com.termuxpanel.app.termux.KIND_SERVICE
import com.termuxpanel.app.termux.lanAddress
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.components.Panel
import com.termuxpanel.app.ui.components.rememberElapsed
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.ui.theme.Warn
import com.termuxpanel.app.vm.MainViewModel
import kotlinx.coroutines.delay

private enum class SvcState { RUNNING, STARTING, STOPPED, CRASHED }

private fun stateOf(j: JobUi): SvcState = when {
    j.running && (j.portOpen || j.port == null) -> SvcState.RUNNING
    j.running -> SvcState.STARTING
    j.stopping || j.exit == 143 || j.exit == 137 -> SvcState.STOPPED
    j.exit == 0 -> SvcState.STOPPED
    else -> SvcState.CRASHED
}

@Composable
private fun stateLabel(s: SvcState): String = stringResource(
    when (s) {
        SvcState.RUNNING -> R.string.svc_running
        SvcState.STARTING -> R.string.svc_starting
        SvcState.STOPPED -> R.string.svc_stopped
        SvcState.CRASHED -> R.string.svc_crashed
    }
)

private fun stateColor(s: SvcState): Color = when (s) {
    SvcState.RUNNING -> Accent
    SvcState.STARTING -> Warn
    SvcState.STOPPED -> Color(0xFF7D8DA0)
    SvcState.CRASHED -> Danger
}

private data class Template(val name: String, val cmd: String, val port: Int)

private val Templates = listOf(
    Template("Django", "python manage.py runserver 0.0.0.0:{PORT}", 8000),
    Template("Flask", "python -m flask --app app run --host 0.0.0.0 --port {PORT}", 5000),
    Template("FastAPI", "uvicorn main:app --host 0.0.0.0 --port {PORT}", 8001),
    Template("Node.js", "PORT={PORT} node server.js", 3000),
    Template("PHP", "php -S 0.0.0.0:{PORT}", 8080),
    Template("HTTP static", "python -m http.server {PORT}", 8088),
)

private fun urlOf(j: JobUi, host: String): String? = j.port?.let { "http://$host:$it" }

@Composable
fun ServicesScreen(vm: MainViewModel) {
    var showNew by remember { mutableStateOf(false) }
    val services = vm.jobs.jobs.filter { it.kind == KIND_SERVICE }

    LaunchedEffect(Unit) {
        while (true) {
            vm.refreshJobs()
            delay(3000)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (services.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.svc_empty_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.svc_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(services, key = { it.id }) { j -> ServiceCard(vm, j) }
            }
        }
        FloatingActionButton(
            onClick = { showNew = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Icon(Icons.Filled.Add, stringResource(R.string.svc_new)) }
    }

    if (showNew) NewServiceDialog(
        onDismiss = { showNew = false },
        onStart = { n, wd, c, p, ar -> showNew = false; vm.startService(n, wd, c, p, ar) },
    )
}

@Composable
private fun StatusDot(s: SvcState) {
    Box(Modifier.size(10.dp).background(stateColor(s), CircleShape))
}

@Composable
private fun ServiceCard(vm: MainViewModel, j: JobUi) {
    val st = stateOf(j)
    val elapsed = rememberElapsed(j)
    Panel(Modifier.clickable { vm.serviceDetail = j.id }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(st)
            Text(j.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
            Text(stateLabel(st), color = stateColor(st), style = MaterialTheme.typography.labelLarge)
        }
        Mono(j.cmd, size = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            j.port?.let { Mono(":$it", size = 12.sp) }
            Mono(elapsed, size = 12.sp)
            if (j.running && j.rssKb > 0) {
                Mono("${j.rssKb / 1024} MB", size = 12.sp)
                Mono(String.format(java.util.Locale.US, "%.0f%%", j.cpu), size = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (j.running) {
                IconButton(onClick = { vm.stopService(j) }) { Icon(Icons.Filled.Stop, stringResource(R.string.cd_stop), tint = Danger) }
            } else {
                IconButton(onClick = { vm.restartService(j) }) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.svc_start), tint = Accent) }
            }
            if (j.running) IconButton(onClick = { vm.restartService(j) }) { Icon(Icons.Filled.Refresh, stringResource(R.string.svc_restart)) }
            val url = urlOf(j, "127.0.0.1")
            if (url != null && j.running) IconButton(onClick = { vm.openWeb(url) }) { Icon(Icons.Filled.OpenInBrowser, stringResource(R.string.svc_open)) }
            Spacer(Modifier.weight(1f))
            if (!j.running) IconButton(onClick = { vm.removeService(j) }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
        }
    }
}

@Composable
private fun NewServiceDialog(
    onDismiss: () -> Unit,
    onStart: (String, String, String, Int?, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var wd by remember { mutableStateOf("") }
    var cmd by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var auto by remember { mutableStateOf(true) }

    fun finalCmd(): String = cmd.replace("{PORT}", port.ifBlank { "8000" })

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.svc_new), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.svc_templates), style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Templates.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { t ->
                                OutlinedButton(
                                    onClick = { cmd = t.cmd; port = t.port.toString(); if (name.isBlank()) name = t.name },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                                ) { Text(t.name, fontSize = 12.sp, maxLines = 1) }
                            }
                        }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.svc_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(wd, { wd = it }, label = { Text(stringResource(R.string.svc_dir)) }, placeholder = { Text("~/myapp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(cmd, { cmd = it }, label = { Text(stringResource(R.string.svc_cmd)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    port, { port = it.filter(Char::isDigit).take(5) },
                    label = { Text(stringResource(R.string.svc_port)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(auto, { auto = it })
                    Text(stringResource(R.string.svc_autorestart))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = cmd.isNotBlank(),
                onClick = { onStart(name, wd, finalCmd(), port.toIntOrNull(), auto) },
            ) { Text(stringResource(R.string.svc_start)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** شاشة تفاصيل الخدمة: حالة، موارد، روابط، وسجل مباشر. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceDetailScreen(vm: MainViewModel) {
    val id = vm.serviceDetail ?: return
    val j = vm.jobs.jobs.firstOrNull { it.id == id }
    if (j == null) { vm.serviceDetail = null; return }
    BackHandler { vm.serviceDetail = null }
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val st = stateOf(j)
    val elapsed = rememberElapsed(j)
    val lan = remember { lanAddress() }
    val scroll = rememberScrollState()
    LaunchedEffect(j.text.length) { scroll.scrollTo(scroll.maxValue) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(j.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { vm.serviceDetail = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusDot(st)
                    Text(stateLabel(st), color = stateColor(st), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Mono(elapsed, size = 13.sp)
                }
                Mono(j.cmd, size = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, selectable = true)
                if (j.running) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Mono("RAM ${j.rssKb / 1024} MB", size = 12.sp)
                    Mono("CPU " + String.format(java.util.Locale.US, "%.0f%%", j.cpu), size = 12.sp)
                }
                j.port?.let { p ->
                    val local = "http://127.0.0.1:$p"
                    UrlRow(local, onCopy = { clip.setText(AnnotatedString(local)) })
                    if (lan != null) {
                        val l = "http://$lan:$p"
                        UrlRow(l, onCopy = { clip.setText(AnnotatedString(l)) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.openWeb(local) }, enabled = j.running) { Text(stringResource(R.string.svc_open_in_app)) }
                        OutlinedButton(onClick = {
                            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(local)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                        }, enabled = j.running) { Text(stringResource(R.string.svc_open_external)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (j.running) OutlinedButton(onClick = { vm.stopService(j) }) { Text(stringResource(R.string.cd_stop), color = Danger) }
                    else Button(onClick = { vm.restartService(j) }) { Text(stringResource(R.string.svc_start)) }
                    if (j.running) OutlinedButton(onClick = { vm.restartService(j) }) { Text(stringResource(R.string.svc_restart)) }
                    if (!j.running) OutlinedButton(onClick = { vm.removeService(j) }) { Text(stringResource(R.string.delete)) }
                }
            }
            Text(stringResource(R.string.svc_logs), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp)
                    .background(Color(0xFF0B0F14), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Column(Modifier.verticalScroll(scroll)) {
                    Mono(
                        j.text.trimEnd().ifBlank { stringResource(R.string.console_running) },
                        size = 11.sp, color = Color(0xFFCBD5E1), selectable = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun UrlRow(url: String, onCopy: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Mono(url, size = 13.sp, color = Accent, modifier = Modifier.weight(1f), selectable = true)
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.ContentCopy, stringResource(R.string.copy), Modifier.size(16.dp))
        }
    }
}
