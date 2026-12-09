package com.termuxpanel.app.termux

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يستقبل حزمة النتيجة التي يعيدها Termux بعد انتهاء الأمر. */
class CommandResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_EXEC_ID, -1)
        if (id < 0) return
        val b = intent.getBundleExtra("result")
        val result = if (b == null) {
            CmdResult(error = "لم تصل نتيجة من Termux")
        } else {
            val errCode = b.getInt("err", -1)
            val errMsg = b.getString("errmsg")
            CmdResult(
                stdout = b.getString("stdout").orEmpty(),
                stderr = b.getString("stderr").orEmpty(),
                exitCode = b.getInt("exitCode", -1),
                // err == -1 يعني عدم وجود خطأ في Termux نفسه (الافتراضي في الواجهة)
                error = if (errCode != -1 && errCode != 0 && !errMsg.isNullOrBlank()) errMsg else null,
            )
        }
        TermuxBridge.deliver(id, result)
    }
}
