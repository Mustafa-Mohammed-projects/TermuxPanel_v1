package com.termuxpanel.app.vm

import android.app.Application
import android.graphics.Typeface
import android.net.Uri
import android.util.Base64
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.termuxpanel.app.Loc
import com.termuxpanel.app.R
import com.termuxpanel.app.data.AppSettings
import com.termuxpanel.app.data.Snippet
import com.termuxpanel.app.data.Store
import com.termuxpanel.app.termux.JobManager
import com.termuxpanel.app.termux.JobUi
import com.termuxpanel.app.termux.KIND_SERVICE
import com.termuxpanel.app.termux.KIND_TASK
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.termux.TERMUX_HOME
import com.termuxpanel.app.termux.TermuxBridge
import com.termuxpanel.app.termux.shEscape
import com.termuxpanel.app.termux.shq
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** سطر في الطرفية: الأمر والمهمة الحية التي تنفّذه. */
data class ConsoleEntry(
    val id: Long,
    val cmd: String,
    val cwd: String,
    val job: JobUi,
)

/** تبويب طرفية مستقل: سجله ومجلده الحالي وأمره الجاري. */
class TermSession(val id: Long, name: String, startCwd: String) {
    var name by mutableStateOf(name)
    var cwd by mutableStateOf(startCwd)
    var busy by mutableStateOf(false)
    val entries = mutableStateListOf<ConsoleEntry>()
    internal var currentJob: JobUi? = null
}

data class Pkg(val name: String, val version: String = "", val desc: String = "")
data class FileItem(val name: String, val isDir: Boolean)
/** عملية حزم جارية/منتهية تعرضها نافذة السجل الحي. */
data class OpLog(val title: String, val job: JobUi)

/** حالة المحرر: [text] هو محتوى الملف عند فتحه. */
data class EditorState(
    val path: String,
    val name: String,
    val loading: Boolean = true,
    val text: String = "",
    val error: String? = null,
)

/** نتيجة الإكمال التلقائي: تستبدل النص من [start] حتى المؤشر بأحد [candidates]. */
data class Completion(val start: Int, val candidates: List<String>)

const val EDITOR_MAX_BYTES = 200_000

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = Store(app)
    val jobs = JobManager(app, viewModelScope)

    private fun s(@StringRes id: Int, vararg a: Any): String = Loc.str(ctx, id, *a)
    private fun asset(name: String): String = ctx.assets.open(name).bufferedReader().use { it.readText() }

    // ───────── الإعدادات ─────────
    var settings by mutableStateOf(store.loadSettings()); private set

    fun update(f: (AppSettings) -> AppSettings) {
        settings = f(settings)
        store.saveSettings(settings)
    }

    /** 0 = لا شيء، 1 = تم تطبيق الخط، 2 = ملف غير صالح */
    var fontStatus by mutableStateOf(0); private set

    fun fontFile() = File(ctx.filesDir, "custom_font.ttf")

    fun importFont(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val tmp = File(ctx.filesDir, "custom_font.tmp")
                try {
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    } ?: return@withContext false
                    val valid = runCatching { Typeface.Builder(tmp).build() != null }.getOrDefault(false)
                    if (valid) {
                        fontFile().delete()
                        tmp.renameTo(fontFile())
                    } else tmp.delete()
                    valid
                } catch (e: Exception) {
                    tmp.delete()
                    false
                }
            }
            if (ok) update { it.copy(customFont = true, fontRev = it.fontRev + 1) }
            fontStatus = if (ok) 1 else 2
        }
    }

    fun removeFont() {
        fontFile().delete()
        fontStatus = 0
        update { it.copy(customFont = false, fontRev = it.fontRev + 1) }
    }

    // ───────── الاتصال ─────────
    var link by mutableStateOf(TermuxBridge.linkState(app)); private set
    var info by mutableStateOf<Map<String, String>>(emptyMap()); private set
    var infoLoading by mutableStateOf(false); private set
    var infoError by mutableStateOf<String?>(null); private set

    private var jobsRestored = false

    fun refreshLink() {
        link = TermuxBridge.linkState(ctx)
        if (link == LinkState.READY && info.isEmpty() && !infoLoading) loadInfo()
        if (link == LinkState.READY && !jobsRestored) {
            jobsRestored = true
            viewModelScope.launch {
                jobs.cleanOld()
                jobs.refreshStatus()
            }
        }
    }

    fun loadInfo() {
        if (link != LinkState.READY) return
        infoLoading = true
        infoError = null
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, asset("info.sh"), timeoutMs = 30_000)
            if (r.error != null) {
                infoError = r.error
            } else {
                info = r.stdout.lineSequence()
                    .mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 } }
                    .associate { it[0].trim() to it[1].trim() }
                if (info.isEmpty()) {
                    infoError = r.combined.ifBlank { s(R.string.info_no_data, r.exitCode) }
                } else if (!settings.setupDone) {
                    // نجح تنفيذ أمر عبر RUN_COMMAND = Termux يقبل الأوامر الخارجية = الإعداد مكتمل
                    update { it.copy(setupDone = true) }
                }
            }
            infoLoading = false
        }
    }

    // ───────── الطرفية (تبويبات متعددة) ─────────
    val sessions = mutableStateListOf<TermSession>()
    var activeSessionId by mutableLongStateOf(0L); private set
    private var sessionCounter = 0
    val history = store.loadHistory().toMutableList()

    /** التبويب الحالي. */
    val session: TermSession
        get() = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.first()

    val console get() = session.entries
    val cwd get() = session.cwd
    val consoleBusy get() = session.busy

    init { newSession(TERMUX_HOME) }

    fun newSession(startCwd: String = session.cwd) {
        val sess = TermSession(System.nanoTime(), s(R.string.term_name, ++sessionCounter), startCwd)
        sessions.add(sess)
        activeSessionId = sess.id
    }

    fun selectSession(id: Long) {
        if (sessions.any { it.id == id }) activeSessionId = id
    }

    fun renameSession(sess: TermSession, name: String) {
        if (name.isNotBlank()) sess.name = name.trim().take(24)
    }

    fun closeSession(sess: TermSession) {
        val idx = sessions.indexOf(sess)
        if (idx < 0) return
        sess.currentJob?.let { j -> if (j.running) viewModelScope.launch { jobs.stop(j) } }
        sess.entries.forEach { e -> jobs.forget(e.job) }
        sessions.removeAt(idx)
        if (sessions.isEmpty()) {
            newSession(TERMUX_HOME)
        } else if (activeSessionId == sess.id) {
            activeSessionId = sessions[idx.coerceAtMost(sessions.lastIndex)].id
        }
    }

    private var draft: String? = null
    var draftTick by mutableStateOf(0); private set

    /** يضع نصاً في خانة إدخال الطرفية دون تنفيذه. */
    fun setDraft(text: String) { draft = text; draftTick++ }
    fun takeDraft(): String? = draft.also { draft = null }

    fun clearConsole(sess: TermSession = session) {
        sess.entries.forEach { if (!it.job.running) jobs.forget(it.job) }
        sess.entries.removeAll { !it.job.running }
    }

    /** تهيئة ألوان ANSI: تُطبَّق على الأوامر البسيطة فقط (بلا أنابيب أو إعادة توجيه) كي لا تفسد النتائج. */
    private fun colorPrelude(cmd: String): String {
        if (!settings.colorOutput) return ""
        if (cmd.any { it == '|' || it == '>' || it == '<' || it == '`' } || cmd.contains("\$(")) return ""
        return "export CLICOLOR_FORCE=1 FORCE_COLOR=1 TERM=xterm-256color\n" +
            "shopt -s expand_aliases 2>/dev/null\n" +
            "alias ls='ls --color=always' grep='grep --color=always' egrep='grep -E --color=always' " +
            "fgrep='grep -F --color=always' diff='diff --color=always' git='git -c color.ui=always'\n"
    }

    fun runConsole(raw: String, sess: TermSession = session) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || sess.busy) return
        if (cmd == "clear") { clearConsole(sess); return }
        if (history.lastOrNull() != cmd) history.add(cmd)
        store.saveHistory(history)

        val startCwd = sess.cwd
        // نلتقط الدليل الحالي بعد الأمر ليعمل cd بين الأوامر
        val script = colorPrelude(cmd) + cmd + "\n__rc=\$?\necho \"@@CWD@@\$(pwd)\"\nexit \$__rc"
        val job = jobs.startJob(script, startCwd, KIND_TASK)
        sess.currentJob = job
        sess.busy = true
        job.onFinished = { j ->
            val t = j.text
            val i = t.lastIndexOf("@@CWD@@")
            if (i >= 0) {
                val newCwd = t.substring(i + 7).lineSequence().firstOrNull()?.trim().orEmpty()
                if (newCwd.isNotEmpty()) sess.cwd = newCwd
            }
            if (sess.currentJob === j) { sess.busy = false; sess.currentJob = null }
        }
        sess.entries.add(ConsoleEntry(System.nanoTime(), cmd, startCwd, job))
    }

    /** يوقف الأمر الجاري فعلياً (يقتل عملياته داخل Termux). */
    fun cancelConsole(sess: TermSession = session) {
        val j = sess.currentJob ?: return
        viewModelScope.launch { jobs.stop(j) }
    }

    /** إكمال تلقائي (Tab) للأوامر وأسماء الملفات عبر compgen داخل Termux. */
    suspend fun complete(text: String, caret: Int): Completion? {
        if (link != LinkState.READY) return null
        val before = text.substring(0, caret.coerceIn(0, text.length))
        var start = before.length
        while (start > 0 && !before[start - 1].isWhitespace() && before[start - 1] !in ";|&(") start--
        val raw = before.substring(start)
        if (raw.startsWith("\"") || raw.startsWith("'")) return null
        val token = raw.replace(Regex("\\\\(.)"), "\$1")
        val head = before.substring(0, start).trimEnd()
        val cmdPos = head.isEmpty() || head.last() in ";|&("
        val mode = if (cmdPos && !token.contains('/')) "c" else "f"
        if (mode == "c" && token.isEmpty()) return null

        val r = TermuxBridge.run(ctx, asset("complete.sh"), cwd, 15_000, listOf(mode, token))
        if (r.error != null) return null
        val list = r.stdout.lines().filter { it.isNotBlank() }.map { p ->
            val shown = if (mode == "f" && token.startsWith("~") && p.startsWith(TERMUX_HOME))
                "~" + p.removePrefix(TERMUX_HOME) else p
            shown.shEscape()
        }
        return Completion(start, list)
    }

    // ───────── الحزم ─────────
    var installed by mutableStateOf<List<Pkg>>(emptyList()); private set
    var pkgLoading by mutableStateOf(false); private set
    var searchResults by mutableStateOf<List<Pkg>?>(null); private set
    var pkgError by mutableStateOf<String?>(null); private set
    var opLog by mutableStateOf<OpLog?>(null); private set

    fun loadInstalled() {
        if (link != LinkState.READY) return
        pkgLoading = true
        pkgError = null
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, "dpkg-query -W -f='\${Package}\\t\${Version}\\n'", timeoutMs = 60_000)
            if (r.error != null) pkgError = r.error
            else installed = r.stdout.lineSequence().mapNotNull { l ->
                val p = l.split('\t')
                if (p.size >= 2 && p[0].isNotBlank()) Pkg(p[0], p[1]) else null
            }.sortedBy { it.name }.toList()
            pkgLoading = false
        }
    }

    fun searchPkg(q: String) {
        val query = q.trim()
        if (query.isEmpty()) { searchResults = null; return }
        pkgLoading = true
        pkgError = null
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, "apt-cache search -- ${query.shq()} | head -n 80", timeoutMs = 60_000)
            if (r.error != null) pkgError = r.error
            else searchResults = r.stdout.lineSequence().mapNotNull { l ->
                val i = l.indexOf(" - ")
                if (i > 0) Pkg(l.substring(0, i).trim(), desc = l.substring(i + 3).trim()) else null
            }.toList()
            pkgLoading = false
        }
    }

    fun clearSearch() { searchResults = null }

    private fun pkgOp(title: String, script: String) {
        val job = jobs.startJob("export DEBIAN_FRONTEND=noninteractive\n$script 2>&1", TERMUX_HOME, KIND_TASK)
        job.onFinished = { loadInstalled(); info = emptyMap() }
        opLog = OpLog(title, job)
    }

    fun installPkg(name: String) =
        pkgOp(s(R.string.op_install, name), "pkg install -y ${name.shq()}")

    fun removePkg(name: String) =
        pkgOp(s(R.string.op_remove, name), "pkg uninstall -y ${name.shq()}")

    fun upgradeAll() =
        pkgOp(s(R.string.op_upgrade_all), "pkg update -y && pkg upgrade -y -o Dpkg::Options::=--force-confnew")

    fun dismissOp() {
        val op = opLog ?: return
        if (!op.job.running) { jobs.forget(op.job); opLog = null }
    }

    // ───────── الملفات ─────────
    var filesPath by mutableStateOf(TERMUX_HOME); private set
    var files by mutableStateOf<List<FileItem>>(emptyList()); private set
    var filesLoading by mutableStateOf(false); private set
    var filesError by mutableStateOf<String?>(null); private set

    fun openDir(path: String = filesPath) {
        if (link != LinkState.READY) return
        filesLoading = true
        filesError = null
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, "cd ${path.shq()} && pwd && ls -1Ap --group-directories-first", timeoutMs = 30_000)
            if (r.error != null || !r.ok) {
                filesError = r.error ?: r.combined.ifBlank { s(R.string.fl_open_failed) }
            } else {
                val lines = r.stdout.lines().filter { it.isNotBlank() }
                filesPath = lines.firstOrNull() ?: path
                files = lines.drop(1).map {
                    if (it.endsWith("/")) FileItem(it.dropLast(1), true) else FileItem(it, false)
                }
            }
            filesLoading = false
        }
    }

    private fun child(name: String) = if (filesPath == "/") "/$name" else "$filesPath/$name"

    fun up() = openDir(filesPath.substringBeforeLast('/').ifEmpty { "/" })

    fun openItem(item: FileItem) {
        if (item.isDir) openDir(child(item.name)) else openEditor(child(item.name), item.name)
    }

    fun mkdir(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            TermuxBridge.run(ctx, "mkdir -p -- ${child(name.trim()).shq()}", timeoutMs = 30_000)
            openDir()
        }
    }

    fun newFile(name: String) {
        val n = name.trim()
        if (n.isEmpty() || '/' in n) return
        viewModelScope.launch {
            val path = child(n)
            val r = TermuxBridge.run(ctx, "[ -e ${path.shq()} ] || : > ${path.shq()}", timeoutMs = 30_000)
            openDir()
            if (r.error == null) openEditor(path, n)
        }
    }

    fun deleteItem(item: FileItem) {
        viewModelScope.launch {
            TermuxBridge.run(ctx, "rm -rf -- ${child(item.name).shq()}", timeoutMs = 60_000)
            openDir()
        }
    }

    // ───────── المحرر ─────────
    var editor by mutableStateOf<EditorState?>(null); private set
    var editorSaving by mutableStateOf(false); private set

    fun openEditor(path: String, name: String) {
        editor = EditorState(path, name)
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, asset("open_file.sh"), timeoutMs = 30_000, args = listOf(path))
            val out = r.stdout
            val st = when {
                r.error != null -> EditorState(path, name, loading = false, error = r.error)
                out.startsWith("@@BIG@@") -> {
                    val kb = (out.removePrefix("@@BIG@@").trim().toLongOrNull() ?: 0L) / 1000
                    EditorState(path, name, loading = false, error = s(R.string.ed_too_big, kb, EDITOR_MAX_BYTES / 1000))
                }
                out.startsWith("@@BINARY@@") -> EditorState(path, name, loading = false, error = s(R.string.ed_binary))
                out.startsWith("@@ERR@@") -> EditorState(path, name, loading = false, error = s(R.string.ed_missing))
                !r.ok -> EditorState(path, name, loading = false, error = r.combined.ifBlank { s(R.string.ed_missing) })
                else -> EditorState(path, name, loading = false, text = out)
            }
            // المستخدم قد يكون أغلق المحرر أثناء التحميل
            if (editor?.path == path) editor = st
        }
    }

    fun closeEditor() { editor = null; editorSaving = false }

    /** يحفظ [text] في ملف المحرر (على دفعات base64 لتفادي حد طول الوسائط). */
    fun saveEditor(text: String, onDone: (String?) -> Unit) {
        val ed = editor ?: return
        if (editorSaving) return
        editorSaving = true
        viewModelScope.launch {
            val bytes = text.toByteArray(Charsets.UTF_8)
            if (bytes.size > EDITOR_MAX_BYTES) {
                editorSaving = false
                onDone(s(R.string.ed_too_big, bytes.size / 1000, EDITOR_MAX_BYTES / 1000))
                return@launch
            }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val script = asset("save_file.sh")
            val chunks = b64.chunked(100_000).ifEmpty { listOf("") }
            var err: String? = null
            for ((i, chunk) in chunks.withIndex()) {
                val last = i == chunks.lastIndex
                val r = TermuxBridge.run(
                    ctx, script, timeoutMs = 60_000,
                    args = listOf(chunk, ed.path, if (i == 0) "w" else "a", if (last) "1" else "0"),
                )
                if (r.error != null || !r.ok || (last && !r.stdout.contains("saved"))) {
                    err = r.error ?: r.combined.ifBlank { "exit ${r.exitCode}" }
                    break
                }
            }
            editorSaving = false
            onDone(err)
        }
    }

    // ───────── الخدمات (Django / Flask / أي سيرفر) ─────────
    var serviceDetail by mutableStateOf<String?>(null)
    var web by mutableStateOf<String?>(null); private set

    fun openWeb(url: String) { web = url }
    fun closeWeb() { web = null }

    fun startService(name: String, wd: String, cmd: String, port: Int?, autoRestart: Boolean) {
        if (cmd.isBlank()) return
        val job = jobs.startJob(cmd, wd.ifBlank { TERMUX_HOME }, KIND_SERVICE, name.ifBlank { cmd.take(24) }, port, autoRestart)
        serviceDetail = job.id
    }

    fun stopJob(job: JobUi) { viewModelScope.launch { jobs.stop(job) } }
    fun stopService(job: JobUi) { viewModelScope.launch { jobs.stop(job) } }
    fun restartService(job: JobUi) { viewModelScope.launch { jobs.restart(job) } }
    fun removeService(job: JobUi) {
        if (serviceDetail == job.id) serviceDetail = null
        viewModelScope.launch { jobs.remove(job) }
    }
    suspend fun refreshJobs() { if (link == LinkState.READY) jobs.refreshStatus() }

    // ───────── الأوامر المحفوظة ─────────
    val snippets = mutableStateListOf<Snippet>().also { it.addAll(store.loadSnippets()) }

    fun saveSnippet(id: Long?, name: String, cmd: String) {
        if (name.isBlank() || cmd.isBlank()) return
        val i = snippets.indexOfFirst { it.id == id }
        if (i >= 0) snippets[i] = Snippet(snippets[i].id, name.trim(), cmd)
        else snippets.add(Snippet(System.currentTimeMillis(), name.trim(), cmd))
        store.saveSnippets(snippets.toList())
    }

    fun deleteSnippet(s: Snippet) {
        snippets.remove(s)
        store.saveSnippets(snippets.toList())
    }
}
