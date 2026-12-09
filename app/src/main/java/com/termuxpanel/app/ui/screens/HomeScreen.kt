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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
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
fun HomeScreen(vm: MainViewModel, onRequestPermission: () -> Unit, onGoPackages: () -> Unit) {
    val ctx: Context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Panel(title = "حالة الاتصال بـ Termux") {
            when (vm.link) {
                LinkState.NOT_INSTALLED -> {
                    StatusPill("Termux غير مثبّت", Danger)
                    Text(
                        "ثبّت تطبيق Termux الأصلي (من F-Droid أو من GitHub) ثم ارجع هنا. " +
                            "إصدار Google Play قديم ولا يدعم RUN_COMMAND.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                LinkState.NO_PERMISSION -> {
                    StatusPill("إذن التشغيل غير ممنوح", Warn)
                    Text(
                        "يحتاج التطبيق إذن «تشغيل الأوامر في Termux» ليعمل كواجهة رسومية له.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = onRequestPermission) { Text("منح الإذن") }
                }
                LinkState.READY -> {
                    StatusPill("متصل وجاهز", Accent)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.link != LinkState.NOT_INSTALLED) {
                    OutlinedButton(onClick = { TermuxBridge.launchTermux(ctx) }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                        Text("  فتح Termux")
                    }
                }
                OutlinedButton(onClick = { vm.refreshLink(); vm.loadInfo() }) {
                    Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                    Text("  إعادة الفحص")
                }
            }
        }

        if (vm.link == LinkState.READY) {
            Panel(title = "معلومات النظام") {
                when {
                    vm.infoLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Loading(); Text("   جارٍ القراءة من Termux…")
                    }
                    vm.infoError != null -> {
                        ErrorText(vm.infoError!!)
                    }
                    else -> {
                        val labels = listOf(
                            "device" to "الجهاز", "android" to "أندرويد", "kernel" to "النواة",
                            "arch" to "المعمارية", "shell" to "الصدفة", "storage" to "التخزين",
                            "mem" to "الذاكرة", "uptime" to "مدة التشغيل", "packages" to "الحزم المثبّتة",
                        )
                        labels.forEach { (k, label) -> vm.info[k]?.let { KeyValue(label, it) } }
                        vm.info["home"]?.let { KeyValue("المجلد الرئيسي", it) }
                    }
                }
            }
            Panel(title = "إجراءات سريعة") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = { vm.upgradeAll(); onGoPackages() }) { Text("تحديث الحزم") }
                    FilledTonalButton(onClick = onGoPackages) { Text("إدارة الحزم") }
                }
            }
        }

        Panel(title = "الإعداد المطلوب (مرة واحدة)") {
            Text(
                "لكي يقبل Termux أوامر من تطبيق آخر يجب تفعيل الخيار التالي، ثم إغلاق Termux بالكامل " +
                    "وفتحه من جديد. افتح Termux والصق هذا الأمر:",
                style = MaterialTheme.typography.bodyMedium,
            )
            Mono(
                ENABLE_EXTERNAL_CMD,
                selectable = true,
                color = MaterialTheme.colorScheme.primary,
            )
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(ENABLE_EXTERNAL_CMD)) }) {
                Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp))
                Text("  نسخ الأمر")
            }
        }
    }
}
