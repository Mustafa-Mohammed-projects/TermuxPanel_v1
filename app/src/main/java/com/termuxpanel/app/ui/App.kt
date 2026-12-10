package com.termuxpanel.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.termuxpanel.app.R
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.ui.components.StatusPill
import com.termuxpanel.app.ui.screens.ConsoleScreen
import com.termuxpanel.app.ui.screens.EditorScreen
import com.termuxpanel.app.ui.screens.FilesScreen
import com.termuxpanel.app.ui.screens.HomeScreen
import com.termuxpanel.app.ui.screens.PackagesScreen
import com.termuxpanel.app.ui.screens.ServiceDetailScreen
import com.termuxpanel.app.ui.screens.ServicesScreen
import com.termuxpanel.app.ui.screens.SettingsScreen
import com.termuxpanel.app.ui.screens.WebScreen
import com.termuxpanel.app.ui.screens.SnippetsScreen
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.ui.theme.Warn
import com.termuxpanel.app.vm.MainViewModel

private data class TabDef(@StringRes val title: Int, val icon: ImageVector)

private val Tabs = listOf(
    TabDef(R.string.tab_home, Icons.Filled.Dashboard),
    TabDef(R.string.tab_console, Icons.Filled.Terminal),
    TabDef(R.string.tab_services, Icons.Filled.Dns),
    TabDef(R.string.tab_packages, Icons.Filled.Inventory2),
    TabDef(R.string.tab_files, Icons.Filled.Folder),
    TabDef(R.string.tab_snippets, Icons.Filled.Bolt),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: MainViewModel, onRequestPermission: () -> Unit, onPickFont: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(Tabs[tab].title)) },
                    actions = {
                        when (vm.link) {
                            LinkState.READY -> StatusPill(stringResource(R.string.pill_connected), Accent)
                            LinkState.NO_PERMISSION -> StatusPill(stringResource(R.string.pill_no_perm), Warn)
                            LinkState.NOT_INSTALLED -> StatusPill(stringResource(R.string.pill_no_termux), Danger)
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Filled.Settings, stringResource(R.string.settings))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
            bottomBar = {
                if (!imeVisible) NavigationBar {
                    Tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, null) },
                            label = { Text(stringResource(t.title)) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).imePadding().fillMaxSize()) {
                when (tab) {
                    0 -> HomeScreen(
                        vm, onRequestPermission,
                        onGoPackages = { tab = 3 },
                        onOpenSettings = { showSettings = true },
                    )
                    1 -> ConsoleScreen(vm)
                    2 -> ServicesScreen(vm)
                    3 -> PackagesScreen(vm)
                    4 -> FilesScreen(vm)
                    else -> SnippetsScreen(
                        vm,
                        onRun = { cmd -> vm.runConsole(cmd); tab = 1 },
                        onInsert = { cmd -> vm.setDraft(cmd); tab = 1 },
                    )
                }
            }
        }

        if (showSettings && vm.editor == null) {
            SettingsScreen(vm, onBack = { showSettings = false }, onPickFont = onPickFont)
        }
        if (vm.editor != null) {
            EditorScreen(vm)
        }
        if (vm.serviceDetail != null && vm.web == null) ServiceDetailScreen(vm)
        if (vm.web != null) WebScreen(vm)
    }
}
