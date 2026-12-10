package com.termuxpanel.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.termuxpanel.app.R
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.termux.TermuxBridge
import com.termuxpanel.app.ui.components.ErrorText
import com.termuxpanel.app.ui.components.KeyValue
import com.termuxpanel.app.ui.components.Loading
import com.termuxpanel.app.ui.components.Mono
import com.termuxpanel.app.ui.components.Panel
import com.termuxpanel.app.ui.components.StatusPill
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.ui.theme.Warn
import com.termuxpanel.app.vm.MainViewModel

private const val ENABLE_EXTERNAL_CMD =
    "mkdir -p ~/.termux && grep -q '^allow-external-apps' ~/.termux/termux.properties 2>/dev/null " +
        "|| echo 'allow-external-apps=true' >> ~/.termux/termux.properties"

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onRequestPermission: () -> Unit,
    onGoPackages: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ctx: Context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Panel(title = stringResource(R.string.home_status_title)) {
            when (vm.link) {
                LinkState.NOT_INSTALLED -> {
                    StatusPill(stringResource(R.string.home_not_installed), Danger)
                    Text(stringResource(R.string.home_not_installed_hint), style = MaterialTheme.typography.bodyMedium)
                }
                LinkState.NO_PERMISSION -> {
                    StatusPill(stringResource(R.string.home_no_perm), Warn)
                    Text(stringResource(R.string.home_no_perm_hint), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onRequestPermission) { Text(stringResource(R.string.home_grant)) }
                }
                LinkState.READY -> StatusPill(stringResource(R.string.home_ready), Accent)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.link != LinkState.NOT_INSTALLED) {
                    OutlinedButton(onClick = { TermuxBridge.launchTermux(ctx) }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                        Text("  " + stringResource(R.string.home_open_termux))
                    }
                }
                OutlinedButton(onClick = { vm.refreshLink(); vm.loadInfo() }) {
                    Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                    Text("  " + stringResource(R.string.home_rescan))
                }
            }
        }

        if (vm.link == LinkState.READY) {
            Panel(title = stringResource(R.string.home_info_title)) {
                when {
                    vm.infoLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Loading(); Text("   " + stringResource(R.string.home_info_loading))
                    }
                    vm.infoError != null -> ErrorText(vm.infoError!!)
                    else -> {
                        val labels = listOf(
                            "device" to R.string.info_device, "android" to R.string.info_android,
                            "kernel" to R.string.info_kernel, "arch" to R.string.info_arch,
                            "shell" to R.string.info_shell, "storage" to R.string.info_storage,
                            "mem" to R.string.info_mem, "uptime" to R.string.info_uptime,
                            "packages" to R.string.info_packages, "home" to R.string.info_home,
                        )
                        labels.forEach { (k, res) -> vm.info[k]?.let { KeyValue(stringResource(res), it) } }
                    }
                }
            }
            Panel(title = stringResource(R.string.home_quick_title)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = { vm.upgradeAll(); onGoPackages() }) {
                        Text(stringResource(R.string.home_update_pkgs))
                    }
                    FilledTonalButton(onClick = onGoPackages) { Text(stringResource(R.string.home_manage_pkgs)) }
                }
            }
        }

        Panel(title = stringResource(R.string.settings)) {
            Text(
                stringResource(R.string.home_settings_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, null, Modifier.size(18.dp))
                Text("  " + stringResource(R.string.home_open_settings))
            }
        }

        // خطوات الإعداد تختفي تلقائياً بعد التحقق من نجاح أول أمر عبر RUN_COMMAND
        if (!vm.settings.setupDone) {
            Panel(title = stringResource(R.string.home_setup_title)) {
                Text(stringResource(R.string.home_setup_text), style = MaterialTheme.typography.bodyMedium)
                Mono(ENABLE_EXTERNAL_CMD, selectable = true, color = MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(ENABLE_EXTERNAL_CMD)) }) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp))
                    Text("  " + stringResource(R.string.home_copy_cmd))
                }
            }
        }
    }
}
