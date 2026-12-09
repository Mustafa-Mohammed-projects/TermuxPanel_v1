package com.termuxpanel.app.termux

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** نتيجة تنفيذ أمر داخل Termux. */
data class CmdResult(
    val stdout: String = "",
    val stderr: String = "",
    val exitCode: Int = -1,
    val error: String? = null,
    val timedOut: Boolean = false,
) {
    val ok get() = error == null && !timedOut && exitCode == 0
    val combined get() = buildString {
        append(stdout)
        if (stderr.isNotBlank()) {
            if (isNotEmpty() && !endsWith("\n")) append('\n')
            append(stderr)
        }
    }.trimEnd()
}

/** حالة الاتصال بـ Termux. */
enum class LinkState { NOT_INSTALLED, NO_PERMISSION, READY }

const val TERMUX_PKG = "com.termux"
const val TERMUX_PERMISSION = "com.termux.permission.RUN_COMMAND"
const val TERMUX_PREFIX = "/data/data/com.termux/files/usr"
const val TERMUX_HOME = "/data/data/com.termux/files/home"
const val EXTRA_EXEC_ID = "tp_execution_id"

/**
 * الجسر إلى تطبيق Termux الأصلي المثبّت على الجهاز عبر Intent بالإجراء
 * `com.termux.RUN_COMMAND`. يتطلب في Termux:
 *   1) إذن RUN_COMMAND (يُمنح لهذا التطبيق من الجهاز)
 *   2) السطر `allow-external-apps=true` في ‎~/.termux/termux.properties
 */
object TermuxBridge {

    private val pending = ConcurrentHashMap<Int, CompletableDeferred<CmdResult>>()
    private val counter = AtomicInteger(1000)

    fun linkState(ctx: Context): LinkState {
        val installed = try {
            ctx.packageManager.getPackageInfo(TERMUX_PKG, 0); true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
        if (!installed) return LinkState.NOT_INSTALLED
        val granted = ctx.checkSelfPermission(TERMUX_PERMISSION) == PackageManager.PERMISSION_GRANTED
        return if (granted) LinkState.READY else LinkState.NO_PERMISSION
    }

    fun launchTermux(ctx: Context): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(TERMUX_PKG) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return true
    }

    /** يُستدعى من CommandResultReceiver عند وصول النتيجة. */
    internal fun deliver(id: Int, result: CmdResult) {
        pending.remove(id)?.complete(result)
    }

    /**
     * ينفّذ سكربت bash داخل Termux في الخلفية ويعيد النتيجة.
     * @param script نص الأمر/السكربت الذي يُمرَّر إلى ‎`bash -c`‎
     */
    suspend fun run(
        ctx: Context,
        script: String,
        workdir: String = TERMUX_HOME,
        timeoutMs: Long = 180_000,
    ): CmdResult {
        val app = ctx.applicationContext
        when (linkState(app)) {
            LinkState.NOT_INSTALLED -> return CmdResult(error = "Termux غير مثبّت")
            LinkState.NO_PERMISSION -> return CmdResult(error = "إذن RUN_COMMAND غير ممنوح")
            LinkState.READY -> Unit
        }

        val id = counter.incrementAndGet()
        val deferred = CompletableDeferred<CmdResult>()
        pending[id] = deferred

        val resultIntent = Intent(app, CommandResultReceiver::class.java).apply {
            putExtra(EXTRA_EXEC_ID, id)
        }
        // Termux يضيف نتيجة التنفيذ إلى هذا الـ Intent، لذا يجب أن يكون الـ PendingIntent قابلاً للتعديل
        val flags = PendingIntent.FLAG_ONE_SHOT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val pi = PendingIntent.getBroadcast(app, id, resultIntent, flags)

        val intent = Intent("com.termux.RUN_COMMAND").apply {
            setClassName(TERMUX_PKG, "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", "$TERMUX_PREFIX/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", script))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", workdir)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pi)
        }

        try {
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(intent) else app.startService(intent)
        } catch (e: SecurityException) {
            pending.remove(id)
            return CmdResult(
                error = "رفض Termux الطلب. فعّل allow-external-apps=true في ~/.termux/termux.properties " +
                    "ثم أعد تشغيل Termux.\n(${e.message})"
            )
        } catch (e: Exception) {
            pending.remove(id)
            return CmdResult(error = e.message ?: e.javaClass.simpleName)
        }

        val res = withTimeoutOrNull(timeoutMs) { deferred.await() }
        if (res == null) {
            pending.remove(id)
            return CmdResult(timedOut = true, error = "انتهت المهلة (${timeoutMs / 1000}ث)")
        }
        return res
    }

    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(TERMUX_PERMISSION) == PackageManager.PERMISSION_GRANTED
}

/** يحمي نصاً ليُستعمل كوسيط واحد داخل bash. */
fun String.shq(): String = "'" + replace("'", "'\\''") + "'"
