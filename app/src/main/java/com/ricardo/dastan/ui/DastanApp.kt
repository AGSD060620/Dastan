package com.ricardo.dastan.ui
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ricardo.dastan.data.*
import com.ricardo.dastan.ui.components.DastanBottomNav
import com.ricardo.dastan.ui.library.LibraryScreen
import com.ricardo.dastan.ui.profile.ProfileScreen
import com.ricardo.dastan.ui.reader.ReaderScreen
import com.ricardo.dastan.ui.shelf.ShelfScreen
import com.ricardo.dastan.ui.theme.DastanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
/** 应用骨架：三页 + 阅读页。导入解析、备份、书签/摘抄/阅历在此接线。 */
@Composable
fun DastanApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { JsonBookRepository(context) }
    var books by remember { mutableStateOf(repo.loadBooks()) }
    var bookmarks by remember { mutableStateOf(repo.loadBookmarks()) }
    var excerpts by remember { mutableStateOf(repo.loadExcerpts()) }
    var settings by remember { mutableStateOf(repo.loadSettings()) }
    var totalReadSeconds by remember { mutableLongStateOf(repo.loadReadSeconds()) }
    var tab by remember { mutableIntStateOf(0) }
    var reading by remember { mutableStateOf<Book?>(null) }
    var pendingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var backupIncludeFiles by remember { mutableStateOf(true) }
    LaunchedEffect(notice) {
        if (notice != null) { delay(3200); notice = null }
    }
    fun persist() { repo.saveBooks(books) }
    fun autoBackupNow(forceUri: String? = null) {
        val uriText = forceUri ?: settings.autoBackupUri
        if ((forceUri == null && !settings.autoBackup) || uriText.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = BackupManager.exportZip(context, repo, backupIncludeFiles)
                context.contentResolver.openOutputStream(Uri.parse(uriText), "wt")?.use { it.write(bytes) }
            }
        }
    }
    fun openBook(b: Book) {
        pendingBookmark = null
        val updated = b.copy(lastReadAt = System.currentTimeMillis())
        books = books.map { if (it.id == b.id) updated else it }; persist(); reading = updated
    }
    fun openBookmark(bm: Bookmark) {
        val b = books.firstOrNull { it.id == bm.bookId } ?: return
        pendingBookmark = bm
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
            val curSettings = settings
            val result = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("无法读取文件")
                val dir = File(context.filesDir, "books").apply { mkdirs() }
                val fileName = "$id.${fmt.lowercase()}"
                File(dir, fileName).writeBytes(bytes)
                var title = name.substringBeforeLast('.'); var author = "佚名"; var coverPath = ""
                if (curSettings.autoParseName) {
                    val parsed = parseNameAuthor(title)
                    title = parsed.first; author = parsed.second
                }
                val coverColor = listOf(0xFF7A4A2BL,0xFF3E5C50L,0xFF5B4A68L,0xFF8A3324L).random()
                if (fmt == "EPUB") {
                    val meta = BookParser.epubMeta(bytes)
                    meta.title?.let { title = it }; meta.author?.let { author = it }
                    meta.coverBytes?.let { cb ->
                        val cdir = File(context.filesDir, "covers").apply { mkdirs() }
                        coverPath = "$id.${meta.coverExt}"; File(cdir, coverPath).writeBytes(cb)
                    }
                } else if (curSettings.txtAutoCover) {
                    val cdir = File(context.filesDir, "covers").apply { mkdirs() }
                    coverPath = "$id.png"
                    generateTxtCover(File(cdir, coverPath), title, author, coverColor)
                }
                Book(id, title, author, fmt, uri.toString(),
                    coverColor = coverColor, fileName = fileName, coverPath = coverPath)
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
    val pickAutoBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            settings = settings.copy(autoBackup = true, autoBackupUri = uri.toString())
            repo.saveSettings(settings)
            autoBackupNow(uri.toString())
            notice = "自动备份位置已选定"
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取")
                BackupManager.importBackup(context, repo, bytes)
            }.getOrDefault(false) }
            if (ok) {
                books = repo.loadBooks(); bookmarks = repo.loadBookmarks()
                excerpts = repo.loadExcerpts(); settings = repo.loadSettings()
                totalReadSeconds = repo.loadReadSeconds(); notice = "备份已恢复"
            } else notice = "备份文件无法识别"
        }
    }
    DastanTheme(darkTheme = settings.systemTheme) {
        // 深色优先：系统是浅色时也要让状态栏/导航栏图标保持浅色。
        val view = LocalView.current
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !settings.systemTheme
                isAppearanceLightNavigationBars = !settings.systemTheme
            }
        }
        // 返回栈：阅读中按系统返回先回书架/藏书，不退出应用
        BackHandler(enabled = reading != null) { reading = null; pendingBookmark = null; autoBackupNow() }
        if (reading != null) {
            val current = books.firstOrNull { it.id == reading!!.id } ?: reading!!
            ReaderScreen(current, settings, bookmarks, excerpts, totalReadSeconds,
                initialBookmark = pendingBookmark,
                onSettings = { settings = it; repo.saveSettings(it) },
                onSaveProgress = { ch, scroll, prog ->
                    books = books.map { if (it.id == current.id) {
                        val done = it.finished || prog >= 0.999f
                        it.copy(chapterIndex = ch, scrollOffset = scroll, progress = prog,
                            lastReadAt = System.currentTimeMillis(),
                            finished = done,
                            finishedAt = if (done && !it.finished) System.currentTimeMillis() else it.finishedAt)
                    } else it }; persist()
                },
                onAddBookmark = { bm -> bookmarks = bookmarks + bm; repo.saveBookmarks(bookmarks); notice = "书签已添加" },
                onDeleteBookmark = { bm -> bookmarks = bookmarks.filter { it.id != bm.id }; repo.saveBookmarks(bookmarks) },
                onSaveExcerpt = { ex ->
                    excerpts = excerpts.filterNot { it.id == ex.id } + ex
                    repo.saveExcerpts(excerpts); notice = "摘抄已保存"
                },
                onDeleteExcerpt = { ex -> excerpts = excerpts.filter { it.id != ex.id }; repo.saveExcerpts(excerpts) },
                onReadSeconds = { delta -> totalReadSeconds = repo.addReadSeconds(delta) },
                onMarkFinished = {
                    books = books.map { if (it.id == current.id)
                        it.copy(finished = true, finishedAt = System.currentTimeMillis()) else it }
                    persist(); notice = "已标记读完《${current.title}》"
                },
                onBack = { reading = null; pendingBookmark = null; autoBackupNow() })
            return@DastanTheme
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                notice?.let { msg -> Snackbar(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionContentColor = MaterialTheme.colorScheme.primary,
                    action = { TextButton(onClick = { notice = null }) { Text("好") } }) { Text(msg) } }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    label = "mainPages",
                ) { page ->
                    when (page) {
                    0 -> ShelfScreen(books.maxByOrNull { it.lastReadAt } ?: SAMPLE_BOOK) { openBook(it) }
                    1 -> LibraryScreen(books, settings,
                        onImport = { importBook.launch(arrayOf("text/plain", "application/epub+zip", "*/*")) },
                        onOpen = { openBook(it) },
                        onDelete = { b ->
                            books = books.filter { it.id != b.id }; persist()
                            bookmarks = bookmarks.filter { it.bookId != b.id }; repo.saveBookmarks(bookmarks)
                            excerpts = excerpts.filter { it.bookId != b.id }; repo.saveExcerpts(excerpts)
                            scope.launch(Dispatchers.IO) {
                                if (b.fileName.isNotBlank()) File(context.filesDir, "books/${b.fileName}").delete()
                                if (b.coverPath.isNotBlank()) File(context.filesDir, "covers/${b.coverPath}").delete()
                            }
                            notice = "已删除《${b.title}》"
                        },
                        onProfile = { tab = 2 })
                    else -> ProfileScreen(settings,
                        onSettings = { settings = it; repo.saveSettings(it) },
                        books = books, excerpts = excerpts, totalReadSeconds = totalReadSeconds,
                        bookmarks = bookmarks,
                        onDeleteExcerpt = { ex -> excerpts = excerpts.filter { it.id != ex.id }; repo.saveExcerpts(excerpts) },
                        onToggleFinished = { b ->
                            books = books.map { if (it.id == b.id)
                                it.copy(finished = false, finishedAt = 0L,
                                    progress = if (it.progress >= 0.999f) 0.99f else it.progress) else it }
                            persist()
                        },
                        onOpenBook = { openBook(it) },
                        onOpenBookmark = { openBookmark(it) },
                        backupIncludeFiles = backupIncludeFiles,
                        onBackupIncludeFiles = { backupIncludeFiles = it },
                        onExportBackup = { exportZip.launch("dastan-backup.zip") },
                        onImportBackup = { importBackup.launch(arrayOf("application/zip", "application/json", "*/*")) },
                        onPickAutoBackup = { pickAutoBackup.launch("dastan-auto-backup.zip") })
                    }
                }
                DastanBottomNav(
                    current = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                )
            }
        }
    }
}
/** TXT 自动封面：纯色底 + 书名作者文字，生成 PNG 存 covers/。 */
fun generateTxtCover(file: File, title: String, author: String, color: Long) {
    val bmp = Bitmap.createBitmap(600, 840, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(color.toInt())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = 0xFFF7F0E1.toInt(); textAlign = Paint.Align.CENTER
    }
    paint.textSize = 64f; paint.isFakeBoldText = true
    val lines = title.chunked(6).take(4)
    lines.forEachIndexed { i, line -> canvas.drawText(line, 300f, 300f + i * 84f, paint) }
    paint.textSize = 36f; paint.isFakeBoldText = false
    canvas.drawText(author.take(12), 300f, 720f, paint)
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
}
