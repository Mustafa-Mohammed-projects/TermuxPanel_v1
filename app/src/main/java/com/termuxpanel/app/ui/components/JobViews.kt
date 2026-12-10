package com.termuxpanel.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.termuxpanel.app.termux.JobUi
import kotlinx.coroutines.delay
import java.util.Locale

/** «12.4s» أو «3:25» أو «1:02:10». */
fun formatDuration(ms: Long): String {
    val t = maxOf(0L, ms)
    if (t < 60_000) return String.format(Locale.US, "%.1fs", t / 1000.0)
    val s = t / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%d:%02d", m, sec)
}

/** زمن تشغيل المهمة؛ يتحدّث لحظياً أثناء التشغيل ويثبت عند الانتهاء. */
@Composable
fun rememberElapsed(job: JobUi): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(job.running, job.startMs) {
        while (job.running) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val end = if (job.running || job.endMs == 0L) now else job.endMs
    return formatDuration(end - job.startMs)
}

/** شريط تقدّم: محدَّد بنسبة مئوية إن عُرفت، وإلا متحرّك غير محدَّد. */
@Composable
fun JobProgressBar(job: JobUi, modifier: Modifier = Modifier) {
    if (!job.running) return
    val p = job.progress
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (p != null) {
            LinearProgressIndicator(progress = { p }, modifier = Modifier.weight(1f))
            Text(
                "  ${(p * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.weight(1f))
        }
    }
}
