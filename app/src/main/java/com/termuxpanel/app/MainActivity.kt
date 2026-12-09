package com.termuxpanel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.termuxpanel.app.termux.TERMUX_PERMISSION
import com.termuxpanel.app.ui.App
import com.termuxpanel.app.ui.theme.TermuxPanelTheme
import com.termuxpanel.app.vm.MainViewModel

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshLink() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TermuxPanelTheme {
                // الواجهة عربية من اليمين لليسار؛ نصوص الطرفية فقط تُعرض LTR داخل Mono
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    App(vm, onRequestPermission = { permissionLauncher.launch(TERMUX_PERMISSION) })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshLink()
    }
}
