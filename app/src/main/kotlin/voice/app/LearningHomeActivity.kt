package voice.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import voice.core.common.rootGraphAs
import voice.core.data.repo.BookRepository

@ContributesTo(AppScope::class)
interface LearningHomeGraph { fun inject(activity: LearningHomeActivity) }

class LearningHomeActivity : AppCompatActivity() {
    @Inject lateinit var books: BookRepository
    private val ui = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val vault by lazy { LearningVault(this, "intellectualhub", "IntellectualHub") }
    private val store by lazy { getSharedPreferences("intellectual_learning_v1", MODE_PRIVATE) }

    private var library by mutableStateOf<List<HubBook>>(emptyList())
    private var rows by mutableStateOf<List<HubRecord>>(emptyList())
    private var vaultStatus by mutableStateOf("")
    private var vaultConnected by mutableStateOf(false)
    private var syncing by mutableStateOf(false)
    private var loadingBooks by mutableStateOf(false)
    private var bookError by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)
    private var incoming by mutableStateOf<List<JSONObject>?>(null)
    private var themeMode by mutableStateOf("system")

    override fun onCreate(savedInstanceState: Bundle?) {
        rootGraphAs<LearningHomeGraph>().inject(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LearningSync.start(applicationContext, books)
        refreshRows()
        refreshVault()
        themeMode = store.getString("theme_mode", "system") ?: "system"
        setContent {
            IntellectualTheme(themeMode) {
                val dark = when (themeMode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                LearningDashboard(
                    library = library,
                    rows = rows,
                    loadingBooks = loadingBooks,
                    bookError = bookError,
                    vaultStatus = vaultStatus,
                    vaultConnected = vaultConnected,
                    syncing = syncing,
                    themeMode = themeMode,
                    changeTheme = { mode -> themeMode = mode; store.edit().putString("theme_mode", mode).apply() },
                    message = message,
                    clearMessage = { message = null },
                    importCount = incoming?.size,
                    cancelImport = { incoming = null },
                    confirmImport = ::mergePending,
                    refresh = ::reload,
                    openLibrary = ::openLibrary,
                    openBook = ::openBook,
                    openReader = ::openReader,
                    openUrl = ::openUrl,
                    save = ::save,
                    delete = ::delete,
                    review = ::review,
                    selectVault = { startActivityForResult(vault.picker(), 9301) },
                    sync = ::syncNow,
                    disconnect = { vault.disconnect(); refreshVault() },
                    exportBackup = ::exportBackup,
                    importBackup = ::importBackup,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshRows()
        refreshVault()
        reload()
    }

    override fun onDestroy() {
        ui.cancel()
        super.onDestroy()
    }

    private fun reload() {
        if (loadingBooks) return
        loadingBooks = true
        bookError = false
        ui.launch {
            try {
                library = withContext(Dispatchers.IO) {
                    books.all()
                        .filter { it.content.isActive && !it.custom.hidden }
                        .sortedByDescending { it.content.lastPlayedAt }
                        .map { b ->
                            HubBook(
                                id = b.id.value,
                                title = b.name,
                                author = b.author.orEmpty(),
                                cover = b.cover?.takeIf { it.isFile },
                                progress = if (b.content.status.name == "FINISHED") 100 else
                                    if (b.duration > 0) (100.0 * b.position / b.duration).toInt().coerceIn(0,100) else 0,
                                totalMinutes = (b.duration / 60000).coerceAtLeast(0),
                                positionMinutes = (b.position / 60000).coerceAtLeast(0),
                                finished = b.content.status.name == "FINISHED",
                                started = b.content.status.name == "CURRENT",
                            )
                        }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                bookError = true
            } finally {
                loadingBooks = false
            }
        }
    }

    private fun rawRows(): List<JSONObject> = LearningSync.local(this).let { array ->
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    private fun refreshRows() {
        rows = rawRows().map { HubRecord.fromJson(it) }
    }

    private fun persist(records: List<JSONObject>) {
        store.edit().putString("records", JSONArray(records).toString()).apply()
        refreshRows()
        LearningSync.syncNow()
    }

    private fun save(draft: HubDraft) {
        val existing = rawRows()
        val previous = existing.firstOrNull { it.optString("id") == draft.id }
        val record = previous?.let { JSONObject(it.toString()) } ?: JSONObject()
        val now = Instant.now().toString()
        val id = draft.id ?: UUID.randomUUID().toString()
        record.put("id", id)
        record.put("kind", draft.kind)
        record.put("title", draft.title.trim().take(200))
        record.put("notes", draft.notes.trim().take(2500))
        record.put("createdAt", previous?.optString("createdAt")?.takeIf { it.isNotBlank() }
            ?: previous?.optString("updatedAt")?.takeIf { it.isNotBlank() } ?: now)
        record.put("updatedAt", now)
        record.put("status", when {
            draft.kind == "flashcard" -> previous?.optString("status", "review") ?: "review"
            draft.progress == 100 -> "finished"
            else -> "active"
        })
        if (draft.progress != null) record.put("progress", draft.progress) else record.remove("progress")
        if (draft.minutes != null) record.put("minutes", draft.minutes) else record.remove("minutes")
        if (draft.url.isNotBlank()) record.put("url", draft.url.take(1000)) else record.remove("url")
        if (draft.dueDate.isNotBlank()) record.put("dueDate", draft.dueDate) else record.remove("dueDate")
        persist(listOf(record) + existing.filter { it.optString("id") != id })
        message = if (previous == null) "Added to your learning space" else "Changes saved"
    }

    private fun delete(id: String) {
        persist(rawRows().filter { it.optString("id") != id })
        message = "Record deleted"
    }

    private fun review(id: String, known: Boolean) {
        val records = rawRows()
        records.firstOrNull { it.optString("id") == id }?.apply {
            put("status", if (known) "known" else "review")
            put("updatedAt", Instant.now().toString())
        }
        persist(records)
        message = if (known) "Marked as known" else "Kept for another review"
    }

    private fun openLibrary() {
        startActivity(Intent(this, MainActivity::class.java))
    }

    private fun openBook(id: String) {
        startActivity(Intent(this, MainActivity::class.java).putExtra(HUB_BOOK_ID_EXTRA, id))
    }

    private fun openReader() {
        val launch = packageManager.getLaunchIntentForPackage("com.shaherferas.readerhub")
        if (launch == null) message = "Install ReaderHub to open your EPUB and PDF library."
        else startActivity(launch)
    }

    private fun openUrl(value: String) {
        try {
            val parsed = Uri.parse(value)
            require(parsed.scheme == "https" && !parsed.host.isNullOrBlank())
            startActivity(Intent(Intent.ACTION_VIEW, parsed))
        } catch (_: Exception) {
            message = "Unable to open the link"
        }
    }

    private fun refreshVault() {
        vaultConnected = vault.uri() != null
        vaultStatus = vault.status()
    }

    private fun syncNow() {
        if (syncing) return
        if (!vaultConnected) {
            message = "Choose your Obsidian vault first"
            return
        }
        syncing = true
        ui.launch {
            try {
                withContext(Dispatchers.IO) { LearningSync.publish(applicationContext, books, true) }
                message = "Vault sync finished"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = "Sync could not finish. Check your vault settings."
            } finally {
                syncing = false
                refreshVault()
            }
        }
    }

    private fun exportBackup() {
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/json").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE, "IntellectualHub-learning-backup.json"), 9304)
    }

    private fun importBackup() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("application/json").addCategory(Intent.CATEGORY_OPENABLE), 9305)
    }

    @Deprecated("Android activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            9301 -> {
                try {
                    vault.connect(data)
                    refreshVault()
                    syncNow()
                } catch (_: Exception) {
                    message = "Unable to grant vault access"
                    refreshVault()
                }
            }
            9304 -> ui.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val uri = requireNotNull(data.data)
                        val backup = JSONObject().put("format", "IntellectualHub.learning.backup")
                            .put("version", 1).put("records", LearningSync.local(this@LearningHomeActivity))
                        requireNotNull(contentResolver.openOutputStream(uri, "wt")).use {
                            it.write(backup.toString().toByteArray(Charsets.UTF_8))
                        }
                    }
                }
                message = if (result.isSuccess) "Learning backup exported" else "Backup export failed"
            }
            9305 -> ui.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = requireNotNull(contentResolver.openInputStream(requireNotNull(data.data))).use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                if (n > 0) out.write(buffer, 0, n)
                                require(out.size() <= 2_000_000)
                            }
                            out.toByteArray()
                        }
                        val json = JSONObject(bytes.toString(Charsets.UTF_8))
                        require(json.optString("format") == "IntellectualHub.learning.backup" && json.optInt("version") == 1)
                        val items = json.getJSONArray("records")
                        require(items.length() <= 10000)
                        (0 until items.length()).map { items.getJSONObject(it) }.also { records ->
                            require(records.all { r -> r.optString("id").matches(Regex("[a-zA-Z0-9_-]{1,80}")) &&
                                r.optString("kind") in setOf("course", "flashcard", "skill", "study") &&
                                r.optString("title").isNotBlank() })
                        }
                    }
                }
                incoming = result.getOrNull()
                if (incoming == null) message = "Invalid learning backup"
            }
        }
    }

    private fun mergePending() {
        val imported = incoming ?: return
        incoming = null
        val current = rawRows()
        val ids = current.map { it.optString("id") }.toSet()
        val fresh = imported.filter { it.optString("id") !in ids }.distinctBy { it.optString("id") }
        persist(current + fresh)
        message = "Imported " + fresh.size + " new records"
    }

    companion object {
        const val HUB_BOOK_ID_EXTRA = "com.shaherferas.intellectualhub.OPEN_BOOK_ID"
    }
}
