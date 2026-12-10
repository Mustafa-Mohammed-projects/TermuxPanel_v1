package com.termuxpanel.app.termux

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

const val KIND_TASK = "task"
const val KIND_SERVICE = "service"
private const val EXIT_MARK = "@@TP_EXIT@@"
private const val MAX_CHARS = 120_000
private const val KEEP_CHARS = 80_000

/**
 * مهمة تعمل داخل Termux (أمر طرفية أو خدمة سيرفر). حالتها قابلة للملاحظة من Compose.
 * المخرجات الأصلية تُحفظ في ملف داخل Termux، وهذا الكائن يحمل آخر جزء منها فقط.
 */
class JobUi(
    val id: String,
    val kind: String,
    var name: String,
    val cmd: String,
    val wd: String,
    startMsInit: Long,
) {
    var startMs by mutableLongStateOf(startMsInit)
    var endMs by mutableLongStateOf(0L)
    var text by mutableStateOf("")
    var running by mutableStateOf(true)
    var exit by mutableStateOf<Int?>(null)
    var progress by mutableStateOf<Float?>(null)
    var port by mutableStateOf<Int?>(null)
    var portOpen by mutableStateOf(false)
    var rssKb by mutableLongStateOf(0L)
    var cpu by mutableFloatStateOf(0f)
    var autoRestart by mutableStateOf(false)
    var live by mutableStateOf(false)
    var stopping by mutableStateOf(false)
    var onFinished: ((JobUi) -> Unit)? = null

    internal var bytes = 0L
    internal var prevTicks = -1L
    internal var prevTickAt = 0L
    @Volatile internal var lastDataAt = 0L
    internal val sb = StringBuilder()
    @Volatile internal var dirty = false
    @Volatile internal var finishCode: Int? = null

    /** يضيف جزءاً من المخرجات؛ [consumed] = عدد البايتات المقابلة (لاستئناف البث لاحقاً). */
    internal fun append(chunk: String, consumed: Int) {
        synchronized(sb) {
            sb.append(chunk)
            bytes += consumed
            lastDataAt = System.currentTimeMillis()
            val i = sb.lastIndexOf(EXIT_MARK)
            if (i >= 0) {
                val rest = sb.substring(i + EXIT_MARK.length)
                val nl = rest.indexOf('\n')
                if (nl >= 0) {
                    finishCode = rest.substring(0, nl).trim().toIntOrNull() ?: -1
                    var cut = i
                    if (cut > 0 && sb[cut - 1] == '\n') cut--
                    sb.setLength(cut)
                }
            }
            if (sb.length > MAX_CHARS) sb.delete(0, sb.length - KEEP_CHARS)
            dirty = true
        }
    }

    /** ينقل المحتوى المتراكم إلى حالة Compose ويحدّث النسبة المئوية والمنفذ. */
    internal fun flush() {
        var snapshot = ""
        var code: Int? = null
        synchronized(sb) {
            if (!dirty && finishCode == null) return
            dirty = false
            snapshot = sb.toString()
            code = finishCode
        }
        text = snapshot
        if (running) progress = Progress.parse(snapshot)
        if (port == null && kind == KIND_SERVICE) port = Progress.findPort(snapshot)
        val c = code
        if (c != null && running) finish(c)
    }

    internal fun finish(code: Int?) {
        if (!running) return
        running = false
        stopping = false
        exit = code
        endMs = System.currentTimeMillis()
        cpu = 0f
        portOpen = false
        if (code == 0) progress = 1f
        val chunk = synchronized(sb) { dirty = false; sb.toString() }
        text = chunk
        onFinished?.invoke(this)
    }

    internal fun fail(message: String) {
        synchronized(sb) { sb.append("\n⚠ ").append(message); dirty = true }
        flush()
        finish(null)
    }

    internal fun resetForRestart() {
        synchronized(sb) { finishCode = null; dirty = true }
        startMs = System.currentTimeMillis()
        endMs = 0L
        exit = null
        running = true
        stopping = false
        live = false
        portOpen = false
        prevTicks = -1L
    }
}

/** تحليل نسبة التقدّم من المخرجات النصية. */
object Progress {
    private val pct = Regex("""(\d{1,3})(?:\.\d+)?\s?%""")
    private val apt = Regex("""(\d+) upgraded, (\d+) newly installed""")
    private val portRe = Regex("""(?:127\.0\.0\.1|0\.0\.0\.0|localhost|\[::]|\*):(\d{2,5})""")
    private val portWord = Regex("""[Pp]ort (\d{2,5})""")

    fun parse(text: String): Float? {
        val tail = if (text.length > 4000) text.takeLast(4000) else text
        var last: Float? = null
        for (m in pct.findAll(tail)) {
            val v = m.groupValues[1].toInt()
            if (v in 0..100) last = v / 100f
        }
        if (last != null) return last
        val a = apt.find(text) ?: return null
        val total = a.groupValues[1].toInt() + a.groupValues[2].toInt()
        if (total <= 0) return null
        val done = count(text, "Unpacking ") + count(text, "Setting up ")
        return (done / (2f * total)).coerceIn(0f, 0.99f)
    }

    private fun count(text: String, needle: String): Int {
        var n = 0
        var i = text.indexOf(needle)
        while (i >= 0) { n++; i = text.indexOf(needle, i + needle.length) }
        return n
    }

    fun findPort(text: String): Int? {
        val t = if (text.length > 20_000) text.take(20_000) else text
        val m = portRe.find(t) ?: portWord.find(t) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it in 1..65535 }
    }
}

/** خادم مقبس محلي (127.0.0.1) يستقبل بث مخرجات المهام من Termux بمفتاح سري. */
class LiveServer(
    private val onText: (id: String, text: String, consumed: Int) -> Unit,
    private val onClosed: (id: String) -> Unit,
) {
    val token: String = UUID.randomUUID().toString().replace("-", "").take(24)
    private var server: ServerSocket? = null
    val port: Int get() = server?.localPort ?: 0

    fun start(scope: CoroutineScope) {
        val s = try {
            ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        } catch (e: Exception) {
            return
        }
        server = s
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                val c = try { s.accept() } catch (e: Exception) { break }
                launch(Dispatchers.IO) { handle(c) }
            }
        }
    }

    private fun handle(sock: Socket) {
        var jobId: String? = null
        try {
            sock.use { so ->
                val inp = so.getInputStream()
                val header = StringBuilder()
                while (header.length < 200) {
                    val b = inp.read()
                    if (b < 0) return
                    if (b == '\n'.code) break
                    header.append(b.toChar())
                }
                val parts = header.toString().trim().split(' ')
                if (parts.size != 2 || parts[0] != token) return
                val id = parts[1]
                jobId = id
                val buf = ByteArray(8192)
                var carry = ByteArray(0)
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    val all = carry + buf.copyOf(n)
                    val cut = completeLen(all, all.size)
                    if (cut > 0) onText(id, String(all, 0, cut, Charsets.UTF_8), cut)
                    carry = all.copyOfRange(cut, all.size)
                }
            }
        } catch (_: Exception) {
        } finally {
            jobId?.let(onClosed)
        }
    }

    /** طول البايتات التي تنتهي عند حدّ حرف UTF-8 كامل (لا نقطع حرفاً عربياً في المنتصف). */
    private fun completeLen(b: ByteArray, n: Int): Int {
        var i = n - 1
        var back = 0
        while (i >= 0 && back < 4 && (b[i].toInt() and 0xC0) == 0x80) { i--; back++ }
        if (i < 0) return n
        val lead = b[i].toInt() and 0xFF
        val need = when {
            lead >= 0xF0 -> 4
            lead >= 0xE0 -> 3
            lead >= 0xC0 -> 2
            else -> 1
        }
        return if (n - i < need) i else n
    }
}

/** يدير كل المهام: التشغيل، البث الحي، الإيقاف، الاستعادة بعد إعادة فتح التطبيق، ومراقبة الحالة. */
class JobManager(private val ctx: Context, private val scope: CoroutineScope) {
    val jobs = mutableStateListOf<JobUi>()
    private val byId = ConcurrentHashMap<String, JobUi>()
    private val polling = ConcurrentHashMap.newKeySet<String>()
    private val scripts = HashMap<String, String>()
    private val server = LiveServer(this::onText, this::onClosed)

    init {
        server.start(scope)
        scope.launch(Dispatchers.Default) {
            while (true) {
                delay(150)
                for (j in jobs.toList()) if (j.running || j.dirty) j.flush()
            }
        }
    }

    private fun asset(name: String): String = synchronized(scripts) {
        scripts.getOrPut(name) { ctx.assets.open(name).bufferedReader().use { it.readText() } }
    }

    private fun onText(id: String, text: String, consumed: Int) {
        val j = byId[id] ?: return
        j.live = true
        j.append(text, consumed)
    }

    private fun onClosed(id: String) {
        val j = byId[id] ?: return
        scope.launch {
            delay(600)
            if (j.running && j.finishCode == null) startPolling(j)
        }
    }

    private fun register(job: JobUi) {
        jobs.add(job)
        byId[job.id] = job
    }

    fun forget(job: JobUi) {
        jobs.remove(job)
        byId.remove(job.id)
    }

    /** يبدأ مهمة جديدة. [kind] = KIND_TASK أو KIND_SERVICE. */
    fun startJob(
        cmd: String,
        wd: String,
        kind: String = KIND_TASK,
        name: String = "",
        port: Int? = null,
        autoRestart: Boolean = false,
    ): JobUi {
        val id = (if (kind == KIND_SERVICE) "svc-" else "t-") +
            java.lang.Long.toString(System.currentTimeMillis(), 36) + Random.nextInt(100, 999)
        val job = JobUi(id, kind, name, cmd, wd, System.currentTimeMillis())
        job.port = port
        job.autoRestart = autoRestart
        register(job)
        launchJob(job)
        return job
    }

    private fun launchJob(job: JobUi) {
        val script = asset("job_start.sh") + "\n" + asset("job_stream.sh")
        val err = TermuxBridge.fire(
            ctx, script, TERMUX_HOME,
            listOf(
                job.id, job.wd, job.cmd, server.port.toString(), server.token, job.kind,
                job.port?.toString().orEmpty(), if (job.autoRestart) "1" else "0", job.name,
                (job.bytes + 1).toString(),
            ),
        )
        if (err != null) {
            job.fail(err.error ?: "error")
            return
        }
        // لو لم يتصل المقبس خلال 5 ثوانٍ نتحوّل إلى الاستطلاع الدوري
        scope.launch {
            delay(5000)
            if (job.running && !job.live) startPolling(job)
        }
    }

    private fun attach(job: JobUi) {
        val script = asset("job_attach.sh") + "\n" + asset("job_stream.sh")
        val err = TermuxBridge.fire(
            ctx, script, TERMUX_HOME,
            listOf(job.id, "", "", server.port.toString(), server.token, job.kind, (job.bytes + 1).toString()),
        )
        if (err == null) {
            scope.launch {
                delay(5000)
                if (job.running && !job.live) startPolling(job)
            }
        }
    }

    /** وضع احتياطي: قراءة ملف السجل دورياً إن تعذّر المقبس المباشر. */
    private fun startPolling(job: JobUi) {
        if (!polling.add(job.id)) return
        scope.launch {
            try {
                while (job.running && !job.live) {
                    val r = TermuxBridge.run(
                        ctx, asset("job_poll.sh"), timeoutMs = 20_000,
                        args = listOf(job.id, (job.bytes + 1).toString()),
                    )
                    if (r.error == null) {
                        val out = r.stdout
                        val nl = out.indexOf('\n')
                        val head = if (nl >= 0) out.substring(0, nl) else out
                        val body = if (nl >= 0) out.substring(nl + 1) else ""
                        if (body.isNotEmpty()) job.append(body, body.toByteArray(Charsets.UTF_8).size)
                        if (head.startsWith("EXIT:")) {
                            job.append("\n$EXIT_MARK${head.removePrefix("EXIT:").trim()}\n", 0)
                            break
                        }
                    }
                    delay(1500)
                }
            } finally {
                polling.remove(job.id)
            }
        }
    }

    /** يقتل شجرة العمليات للمهمة داخل Termux. */
    suspend fun stop(job: JobUi) {
        job.stopping = true
        TermuxBridge.run(ctx, asset("job_stop.sh"), timeoutMs = 20_000, args = listOf(job.id))
    }

    suspend fun restart(job: JobUi) {
        if (job.running) {
            stop(job)
            delay(800)
        }
        job.resetForRestart()
        launchJob(job)
    }

    suspend fun remove(job: JobUi) {
        if (job.running) stop(job)
        TermuxBridge.run(ctx, asset("job_clean.sh"), timeoutMs = 20_000, args = listOf(job.id))
        forget(job)
    }

    suspend fun cleanOld() {
        TermuxBridge.run(ctx, asset("job_clean.sh"), timeoutMs = 20_000)
    }

    private fun decode(b64: String): String = try {
        String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
    } catch (e: Exception) {
        ""
    }

    /** يقرأ حالة كل المهام من Termux: حيّة؟ ذاكرة؟ معالج؟ المنفذ مفتوح؟ ويستعيد الخدمات بعد إعادة فتح التطبيق. */
    suspend fun refreshStatus() {
        val r = TermuxBridge.run(ctx, asset("job_status.sh"), timeoutMs = 20_000)
        if (r.error != null) return
        val now = System.currentTimeMillis()
        for (line in r.stdout.lineSequence()) {
            if (!line.startsWith("JOB|")) continue
            val f = line.split('|')
            if (f.size < 15) continue
            val id = f[1]
            val alive = f[2] == "1"
            val ex = f[3].toIntOrNull()
            val startS = f[4].toLongOrNull() ?: 0L
            val rss = f[5].toLongOrNull() ?: 0L
            val ticks = f[6].toLongOrNull() ?: 0L
            val size = f[7].toLongOrNull() ?: 0L
            val kind = f[8]
            val port = f[9].toIntOrNull()
            val open = f[10] == "1"
            val auto = f[11] == "1"

            var job = byId[id]
            if (job == null) {
                if (kind != KIND_SERVICE && !alive) continue
                job = JobUi(id, kind, decode(f[14]), decode(f[12]), decode(f[13]), startS * 1000)
                job.bytes = maxOf(0L, size - 60_000L)
                job.port = port
                job.autoRestart = auto
                register(job)
                if (alive || ex == null) {
                    if (alive) attach(job) else loadOnce(job, null)
                } else {
                    loadOnce(job, ex)
                }
            }

            job.rssKb = rss
            job.portOpen = open
            job.autoRestart = auto
            if (port != null && job.port == null) job.port = port
            if (job.prevTicks >= 0 && now > job.prevTickAt) {
                val secs = (now - job.prevTickAt) / 1000f
                job.cpu = ((ticks - job.prevTicks) / 100f / secs * 100f).coerceAtLeast(0f)
            }
            job.prevTicks = ticks
            job.prevTickAt = now

            if (job.running) {
                val age = now - job.startMs
                if (ex != null && (!job.live || now - job.lastDataAt > 2500)) {
                    job.finish(ex)
                } else if (!alive && ex == null && !job.autoRestart && age > 10_000) {
                    job.finish(null) // انتهت دون رمز خروج (قُتلت أو انهارت)
                }
            }
        }
    }

    /** مهمة منتهية/ميتة: نقرأ ذيل سجلها مرة واحدة ثم نُنهيها. */
    private fun loadOnce(job: JobUi, code: Int?) {
        scope.launch {
            val r = TermuxBridge.run(
                ctx, asset("job_poll.sh"), timeoutMs = 20_000,
                args = listOf(job.id, (job.bytes + 1).toString()),
            )
            if (r.error == null) {
                val nl = r.stdout.indexOf('\n')
                val body = if (nl >= 0) r.stdout.substring(nl + 1) else ""
                if (body.isNotEmpty()) job.append(body, body.toByteArray(Charsets.UTF_8).size)
            }
            job.flush()
            job.finish(code)
        }
    }
}

/** عنوان الجهاز على الشبكة المحلية (Wi‑Fi) إن وُجد، لعرض رابط يُفتح من جهاز آخر. */
fun lanAddress(): String? = try {
    NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is java.net.Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress
} catch (e: Exception) {
    null
}
