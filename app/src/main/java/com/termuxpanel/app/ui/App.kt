package com.termuxpanel.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.getBottom
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.ui.components.StatusPill
import com.termuxpanel.app.ui.screens.ConsoleScreen
import com.termuxpanel.app.ui.screens.FilesScreen
import com.termuxpanel.app.ui.screens.HomeScreen
import com.termuxpanel.app.ui.screens.PackagesScreen
import com.termuxpanel.app.ui.screens.SnippetsScreen
import com.termuxpanel.app.ui.theme.Accent
import com.termuxpanel.app.ui.theme.Danger
import com.termuxpanel.app.ui.theme.Warn
import com.termuxpanel.app.vm.MainViewModel

private data class TabDef(val title: String, val icon: ImageVector)

private val Tabs = listOf(
    TabDef("الرئيسية", Icons.Filled.Dashboard),
    TabDef("الطرفية", Icons.Filled.Terminal),
    TabDef("الحزم", Icons.Filled.Inventory2),
    TabDef("الملفات", Icons.Filled.Folder),
    TabDef("أوامري", Icons.Filled.Bolt),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: MainViewModel, onRequestPermission: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(Tabs[tab].title) },
                actions = {
                    when (vm.link) {
                        LinkState.READY -> StatusPill("متصل", Accent)
                        LinkState.NO_PERMISSION -> StatusPill("بلا إذن", Warn)
                        LinkState.NOT_INSTALLED -> StatusPill("Termux غير موجود", Danger)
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
                        label = { Text(t.title) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).imePadding().fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(vm, onRequestPermission, onGoPackages = { tab = 2 })
                1 -> ConsoleScreen(vm)
                2 -> PackagesScreen(vm)
                3 -> FilesScreen(vm)
                else -> SnippetsScreen(vm, onRun = { cmd -> vm.runConsole(cmd); tab = 1 })
            }
        }
    }
}
