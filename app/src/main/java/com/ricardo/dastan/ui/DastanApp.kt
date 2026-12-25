package com.ricardo.dastan.ui
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ricardo.dastan.data.*
import com.ricardo.dastan.ui.library.LibraryScreen
import com.ricardo.dastan.ui.profile.ProfileScreen
import com.ricardo.dastan.ui.reader.ReaderScreen
import com.ricardo.dastan.ui.shelf.ShelfScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
/** 应用骨架：三页 + 阅读页。导入真解析登记、备份 zip、书签在此接线。 */
@Composable
fun DastanApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { JsonBookRepository(context) }
    var books by remember { mutableStateOf(repo.loadBooks()) }
    var bookmarks by remember { mutableStateOf(repo.loadBookmarks()) }
    var settings by remember { mutableStateOf(repo.loadSettings()) }
    var tab by remember { mutableIntStateOf(0) }
    var reading by remember { mutableStateOf<Book?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var backupIncludeFiles by remember { mutableStateOf(true) }
    fun persist() { repo.saveBooks(books) }
    fun openBook(b: Book) {
        val updated = b.copy(lastReadAt = System.currentTimeMillis())
        books = books.map { if (it.id == b.id) updated else it }; persist(); reading = updated
    }
    val importBook = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            var name = "未命名"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) { val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (i >= 0) name = c.getString(i) ?: name }
            }
            val fmt = if (name.endsWith(".epub", true)) "EPUB" else "TXT"
            val id = UUID.randomUUID().toString()
            val result = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("无法读取文件")
                val dir = File(context.filesDir, "books").apply { mkdirs() }
                val fileName = "$id.${fmt.lowercase()}"
                File(dir, fileName).writeBytes(bytes)
                var title = name.substringBeforeLast('.'); var author = "佚名"; var coverPath = ""
                if (fmt == "EPUB") {
                    val meta = BookParser.epubMeta(bytes)
                    meta.title?.let { title = it }; meta.author?.let { author = it }
                    meta.coverBytes?.let { cb ->
                        val cdir = File(context.filesDir, "covers").apply { mkdirs() }
                        coverPath = "$id.${meta.coverExt}"; File(cdir, coverPath).writeBytes(cb)
                    }
                }
                Book(id, title, author, fmt, uri.toString(),
                    coverColor = listOf(0xFF7A4A2BL,0xFF3E5C50L,0xFF5B4A68L,0xFF8A3324L).random(),
                    fileName = fileName, coverPath = coverPath)
            } }
            result.onSuccess { book -> books = books + book; persist(); notice = "已导入《${book.title}》" }
                .onFailure { notice = "导入失败：${it.message}" }
        }
    }
    val exportZip = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = BackupManager.exportZip(context, repo, backupIncludeFiles)
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入")
            }.isSuccess }
            notice = if (ok) "备份已导出" else "备份导出失败"
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取")
                BackupManager.importBackup(context, repo, bytes)
            }.getOrDefault(false) }
            if (ok) { books = repo.loadBooks(); bookmarks = repo.loadBookmarks(); settings = repo.loadSettings(); notice = "备份已恢复" }
            else notice = "备份文件无法识别"
        }
    }
    if (reading != null) {
        val current = books.firstOrNull { it.id == reading!!.id } ?: reading!!
        ReaderScreen(current, settings, bookmarks,
            onSaveProgress = { ch, scroll, prog ->
                books = books.map { if (it.id == current.id)
                    it.copy(chapterIndex = ch, scrollOffset = scroll, progress = prog,
                        lastReadAt = System.currentTimeMillis()) else it }; persist()
            },
            onAddBookmark = { bm -> bookmarks = bookmarks + bm; repo.saveBookmarks(bookmarks); notice = "书签已添加" },
            onDeleteBookmark = { bm -> bookmarks = bookmarks.filter { it.id != bm.id }; repo.saveBookmarks(bookmarks) },
            onBack = { reading = null })
        return
    }
    Scaffold(bottomBar = {
        NavigationBar {
            NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.Home, null) }, label = { Text("书架") })
            NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.MenuBook, null) }, label = { Text("藏书") })
            NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.Person, null) }, label = { Text("我的") })
        }
    }, snackbarHost = {
        notice?.let { msg -> Snackbar(action = { TextButton(onClick = { notice = null }) { Text("好") } }) { Text(msg) } }
    }) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> ShelfScreen(books.maxByOrNull { it.lastReadAt } ?: SAMPLE_BOOK) { openBook(it) }
                1 -> LibraryScreen(books,
                    onImport = { importBook.launch(arrayOf("text/plain", "application/epub+zip", "*/*")) },
                    onOpen = { openBook(it) },
                    onDelete = { b ->
                        books = books.filter { it.id != b.id }; persist()
                        bookmarks = bookmarks.filter { it.bookId != b.id }; repo.saveBookmarks(bookmarks)
                        scope.launch(Dispatchers.IO) {
                            if (b.fileName.isNotBlank()) File(context.filesDir, "books/${b.fileName}").delete()
                            if (b.coverPath.isNotBlank()) File(context.filesDir, "covers/${b.coverPath}").delete()
                        }
                        notice = "已删除《${b.title}》"
                    })
                else -> ProfileScreen(settings,
                    onSettings = { settings = it; repo.saveSettings(it) },
                    backupIncludeFiles = backupIncludeFiles,
                    onBackupIncludeFiles = { backupIncludeFiles = it },
                    onExportBackup = { exportZip.launch("dastan-backup.zip") },
                    onImportBackup = { importBackup.launch(arrayOf("application/zip", "application/json", "*/*")) },
                    bookCount = books.size)
            }
        }
    }
}
