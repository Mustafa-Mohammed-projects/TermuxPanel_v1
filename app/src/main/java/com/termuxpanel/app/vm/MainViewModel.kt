package com.termuxpanel.app.vm

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.termuxpanel.app.data.Snippet
import com.termuxpanel.app.data.Store
import com.termuxpanel.app.termux.LinkState
import com.termuxpanel.app.termux.TERMUX_HOME
import com.termuxpanel.app.termux.TermuxBridge
import com.termuxpanel.app.termux.shq
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class ConsoleEntry(
    val id: Long,
    val cmd: String,
    val cwd: String,
    val output: String = "",
    val exit: Int? = null,
    val running: Boolean = true,
    val ms: Long = 0,
)

data class Pkg(val name: String, val version: String = "", val desc: String = "")
data class FileItem(val name: String, val isDir: Boolean)
data class FilePreview(val name: String, val text: String)
data class OpLog(val title: String, val text: String = "", val running: Boolean = true, val ok: Boolean = true)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = Store(app)

    // ───────── الاتصال ─────────
    var link by mutableStateOf(TermuxBridge.linkState(app)); private set
    var info by mutableStateOf<Map<String, String>>(emptyMap()); private set
    var infoLoading by mutableStateOf(false); private set
    var infoError by mutableStateOf<String?>(null); private set

    fun refreshLink() {
        link = TermuxBridge.linkState(ctx)
        if (link == LinkState.READY && info.isEmpty() && !infoLoading) loadInfo()
    }

    fun loadInfo() {
        if (link != LinkState.READY) return
        infoLoading = true
        infoError = null
        viewModelScope.launch {
            val script = ctx.assets.open("info.sh").bufferedReader().use { it.readText() }
            val r = TermuxBridge.run(ctx, script, timeoutMs = 30_000)
            if (r.error != null) {
                infoError = r.error
            } else {
                info = r.stdout.lineSequence()
                    .mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 } }
                    .associate { it[0].trim() to it[1].trim() }
                if (info.isEmpty()) infoError = r.combined.ifBlank { "لا توجد بيانات (رمز الخروج ${r.exitCode})" }
            }
            infoLoading = false
        }
    }

    // ───────── الطرفية ─────────
    val console = mutableStateListOf<ConsoleEntry>()
    var cwd by mutableStateOf(TERMUX_HOME); private set
    var consoleBusy by mutableStateOf(false); private set
    private var consoleJob: Job? = null
    val history = store.loadHistory().toMutableList()

    private fun updateEntry(id: Long, f: (ConsoleEntry) -> ConsoleEntry) {
        val i = console.indexOfFirst { it.id == id }
        if (i >= 0) console[i] = f(console[i])
    }

    fun runConsole(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || consoleBusy) return
        if (cmd == "clear") { console.clear(); return }
        if (history.lastOrNull() != cmd) history.add(cmd)
        store.saveHistory(history)

        val id = System.nanoTime()
        val startCwd = cwd
        console.add(ConsoleEntry(id, cmd, startCwd))
        consoleBusy = true
        consoleJob = viewModelScope.launch {
            val t0 = SystemClock.elapsedRealtime()
            try {
                // نلتقط الدليل الحالي بعد الأمر ليعمل cd بين الأوامر
                val script = cmd + "\n__rc=\$?\necho \"@@CWD@@\$(pwd)\"\nexit \$__rc"
                val r = TermuxBridge.run(ctx, script, startCwd, 600_000)
                val marker = "@@CWD@@"
                var so = r.stdout
                val idx = so.lastIndexOf(marker)
                if (idx >= 0) {
                    val newCwd = so.substring(idx + marker.length).lineSequence().firstOrNull()?.trim().orEmpty()
                    if (newCwd.isNotEmpty()) cwd = newCwd
                    so = so.substring(0, idx)
                }
                val out = buildString {
                    append(so)
                    if (r.stderr.isNotBlank()) { if (isNotEmpty() && !endsWith("\n")) append('\n'); append(r.stderr) }
                    r.error?.let { if (isNotEmpty() && !endsWith("\n")) append('\n'); append("⚠ ").append(it) }
                }.trimEnd().takeLast(60_000)
                updateEntry(id) {
                    it.copy(output = out, exit = if (r.error != null) null else r.exitCode,
                        running = false, ms = SystemClock.elapsedRealtime() - t0)
                }
            } catch (e: CancellationException) {
                updateEntry(id) { it.copy(output = "⚠ أُوقف الانتظار (قد يستمر الأمر داخل Termux)", running = false) }
                throw e
            } finally {
                consoleBusy = false
            }
        }
    }

    fun cancelConsole() { consoleJob?.cancel() }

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
        opLog = OpLog(title)
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, "export DEBIAN_FRONTEND=noninteractive\n$script 2>&1", timeoutMs = 900_000)
            val text = (r.stdout + (r.error?.let { "\n⚠ $it" } ?: "")).trim().takeLast(40_000)
            opLog = OpLog(title, text.ifBlank { "(لا يوجد خرج)" }, running = false, ok = r.ok)
            loadInstalled()
            info = emptyMap()
        }
    }

    fun installPkg(name: String) =
        pkgOp("تثبيت $name", "pkg install -y ${name.shq()}")

    fun removePkg(name: String) =
        pkgOp("إزالة $name", "pkg uninstall -y ${name.shq()}")

    fun upgradeAll() =
        pkgOp("تحديث كل الحزم", "pkg update -y && pkg upgrade -y -o Dpkg::Options::=--force-confnew")

    fun dismissOp() { if (opLog?.running != true) opLog = null }

    // ───────── الملفات ─────────
    var filesPath by mutableStateOf(TERMUX_HOME); private set
    var files by mutableStateOf<List<FileItem>>(emptyList()); private set
    var filesLoading by mutableStateOf(false); private set
    var filesError by mutableStateOf<String?>(null); private set
    var preview by mutableStateOf<FilePreview?>(null); private set

    fun openDir(path: String = filesPath) {
        if (link != LinkState.READY) return
        filesLoading = true
        filesError = null
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, "cd ${path.shq()} && pwd && ls -1Ap --group-directories-first", timeoutMs = 30_000)
            if (r.error != null || !r.ok) {
                filesError = r.error ?: r.combined.ifBlank { "تعذّر فتح المجلد" }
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
        if (item.isDir) { openDir(child(item.name)); return }
        viewModelScope.launch {
            val r = TermuxBridge.run(ctx, "head -c 30000 -- ${child(item.name).shq()}", timeoutMs = 30_000)
            preview = FilePreview(item.name, r.error ?: r.combined.ifEmpty { "(ملف فارغ)" })
        }
    }

    fun closePreview() { preview = null }

    fun mkdir(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            TermuxBridge.run(ctx, "mkdir -p -- ${child(name.trim()).shq()}", timeoutMs = 30_000)
            openDir()
        }
    }

    fun deleteItem(item: FileItem) {
        viewModelScope.launch {
            TermuxBridge.run(ctx, "rm -rf -- ${child(item.name).shq()}", timeoutMs = 60_000)
            openDir()
        }
    }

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
