package com.termuxpanel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.termuxpanel.app.termux.TERMUX_PERMISSION
import com.termuxpanel.app.ui.Root
import com.termuxpanel.app.vm.MainViewModel

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshLink() }

    private val fontLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importFont(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Root(
                vm = vm,
                onRequestPermission = { permissionLauncher.launch(TERMUX_PERMISSION) },
                onPickFont = { fontLauncher.launch(arrayOf("*/*")) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshLink()
    }
}
