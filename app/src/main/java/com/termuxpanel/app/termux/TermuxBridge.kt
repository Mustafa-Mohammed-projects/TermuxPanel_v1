package com.termuxpanel.app.termux

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.termuxpanel.app.Loc
import com.termuxpanel.app.R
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

    private fun buildIntent(script: String, workdir: String, args: List<String>, pi: PendingIntent?): Intent {
        // $0 = "_" ثم الوسائط تصبح $1 $2 …
        val argv = if (args.isEmpty()) arrayOf("-c", script) else arrayOf("-c", script, "_", *args.toTypedArray())
        return Intent("com.termux.RUN_COMMAND").apply {
            setClassName(TERMUX_PKG, "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", "$TERMUX_PREFIX/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", argv)
            putExtra("com.termux.RUN_COMMAND_WORKDIR", workdir)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            if (pi != null) putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pi)
        }
    }

    /** يتحقق من الجاهزية ويعيد رسالة خطأ إن وُجدت. */
    private fun precheck(app: Context): CmdResult? = when (linkState(app)) {
        LinkState.NOT_INSTALLED -> CmdResult(error = Loc.str(app, R.string.err_not_installed))
        LinkState.NO_PERMISSION -> CmdResult(error = Loc.str(app, R.string.err_no_permission))
        LinkState.READY -> null
    }

    private fun startService(app: Context, intent: Intent): CmdResult? = try {
        app.startForegroundService(intent)
        null
    } catch (e: SecurityException) {
        CmdResult(error = Loc.str(app, R.string.err_denied, e.message.orEmpty()))
    } catch (e: Exception) {
        CmdResult(error = e.message ?: e.javaClass.simpleName)
    }

    /**
     * ينفّذ سكربت bash داخل Termux في الخلفية ويعيد النتيجة عند انتهائه.
     * @param script نص الأمر/السكربت الذي يُمرَّر إلى ‎`bash -c`‎
     * @param args وسائط موضعية تصل السكربت كـ ‎$1 $2 …‎ (تتجنّب مشاكل الاقتباس)
     */
    suspend fun run(
        ctx: Context,
        script: String,
        workdir: String = TERMUX_HOME,
        timeoutMs: Long = 180_000,
        args: List<String> = emptyList(),
    ): CmdResult {
        val app = ctx.applicationContext
        precheck(app)?.let { return it }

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

        startService(app, buildIntent(script, workdir, args, pi))?.let {
            pending.remove(id)
            return it
        }

        val res = withTimeoutOrNull(timeoutMs) { deferred.await() }
        if (res == null) {
            pending.remove(id)
            return CmdResult(timedOut = true, error = Loc.str(app, R.string.err_timeout, timeoutMs / 1000))
        }
        return res
    }

    /**
     * يُطلق سكربتاً دون انتظار نتيجته (للمهام الطويلة التي تبث مخرجاتها عبر مقبس محلي).
     * يعيد null عند نجاح الإرسال، أو نتيجة تحمل رسالة الخطأ.
     */
    fun fire(
        ctx: Context,
        script: String,
        workdir: String = TERMUX_HOME,
        args: List<String> = emptyList(),
    ): CmdResult? {
        val app = ctx.applicationContext
        precheck(app)?.let { return it }
        return startService(app, buildIntent(script, workdir, args, null))
    }
}

/** يحمي نصاً ليُستعمل كوسيط واحد داخل bash. */
fun String.shq(): String = "'" + replace("'", "'\\''") + "'"

/** يهرّب الرموز الخاصة في اسم ملف ليُدرج في سطر أوامر (للإكمال التلقائي). */
fun String.shEscape(): String = replace(Regex("([^A-Za-z0-9_@%+=:,./~-])"), "\\\\$1")
