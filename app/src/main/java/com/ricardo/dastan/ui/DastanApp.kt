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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import kotlinx.coroutines.CoroutineExceptionHandler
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
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope {
        CoroutineExceptionHandler { _, e ->
            notice = "出错了：${e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName}"
        }
    }
    val repo = remember { JsonBookRepository(context) }
    var books by remember { mutableStateOf(repo.loadBooks()) }
    var bookmarks by remember { mutableStateOf(repo.loadBookmarks()) }
    var excerpts by remember { mutableStateOf(repo.loadExcerpts()) }
    var settings by remember { mutableStateOf(repo.loadSettings()) }
    var totalReadSeconds by remember { mutableLongStateOf(repo.loadReadSeconds()) }
    var tab by remember { mutableIntStateOf(0) }
    var reading by remember { mutableStateOf<Book?>(null) }
    var pendingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var backupIncludeFiles by remember { mutableStateOf(true) }
    var importing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        CrashLog.consume(context)?.let { notice = "上次闪退原因：$it" }
    }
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
    // 多本书导入（依布拉音 2026-12-27）：文件选择器可多选，逐本导入、汇总结果。
    // 单本逻辑抽成 importOne：全程兜底，任何一步出错只返回失败，绝不闪退。
    suspend fun importOne(uri: Uri, existing: List<Book>): Result<Book> {
            try {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                var name = "未命名"; var sizeBytes = -1L
                runCatching {
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (i >= 0) name = c.getString(i)?.takeIf { it.isNotBlank() } ?: name
                            val si = c.getColumnIndex(OpenableColumns.SIZE)
                            if (si >= 0 && !c.isNull(si)) sizeBytes = c.getLong(si)
                        }
                    }
                }
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                val lower = name.lowercase()
                val fmt = when {
                    lower.endsWith(".epub") || mime == "application/epub+zip" -> "EPUB"
                    lower.endsWith(".txt") || mime.startsWith("text/") -> "TXT"
                    else -> null
                }
                if (fmt == null) {
                    return Result.failure(IllegalArgumentException("只支持 TXT / EPUB"))
                }
                if (sizeBytes == 0L) { return Result.failure(IllegalArgumentException("文件是空的")) }
                if (sizeBytes > 300L * 1024 * 1024) {
                    return Result.failure(IllegalArgumentException("文件太大了（超过 300MB）"))
                }
                // 重复导入比对（依布拉音 2026-12-27）：同格式 + 书名/作者相同 + 大小相同（或旧记录无大小）
                // 即判重复，提示并导入失败，不重复入库。先用文件名粗比，元数据提取后再精比一次。
                fun norm(t: String) = t.trim().lowercase()
                    .replace(Regex("[\\s《》〈〉【】\\[\\]（）()·・_-]"), "")
                fun isDuplicate(title: String, author: String, size: Long): Book? =
                    existing.firstOrNull { b ->
                        b.format == fmt && norm(b.title) == norm(title) &&
                            (author.isBlank() || norm(b.author) == norm(author)) &&
                            (b.fileSize <= 0L || size <= 0L || b.fileSize == size)
                    }
                isDuplicate(name.substringBeforeLast('.'), "", sizeBytes)?.let { dup ->
                    return Result.failure(IllegalStateException(
                        "《${dup.title}》已在藏书中，重复导入失败"))
                }
                val id = UUID.randomUUID().toString()
                val curSettings = settings
                val result = withContext(Dispatchers.IO) { runCatching {
                    val dir = File(context.filesDir, "books").apply { mkdirs() }
                    val fileName = "$id.${fmt.lowercase()}"
                    val dest = File(dir, fileName)
                    try {
                        // 流式复制，不把整本书读进内存；超限/中断自动清理残文件
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("无法读取文件")
                        input.use { ins ->
                            dest.outputStream().use { out ->
                                val buf = ByteArray(64 * 1024); var total = 0L
                                while (true) {
                                    val n = ins.read(buf); if (n < 0) break
                                    total += n
                                    if (total > 300L * 1024 * 1024) error("文件太大了（超过 300MB）")
                                    out.write(buf, 0, n)
                                }
                                if (total == 0L) error("这份文件是空的")
                            }
                        }
                        if (fmt == "EPUB") {
                            val head = ByteArray(2)
                            val ok = runCatching { dest.inputStream().use { it.read(head) == 2 } }.getOrDefault(false)
                            if (!ok || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte())
                                error("这份文件不是有效的 EPUB")
                        }
                        var title = name.substringBeforeLast('.').ifBlank { "未命名" }
                        var author = "佚名"; var coverPath = ""
                        runCatching {
                            if (curSettings.autoParseName) {
                                val parsed = parseNameAuthor(title)
                                title = parsed.first.ifBlank { title }; author = parsed.second
                            }
                        }
                        val coverColor = listOf(0xFF7A4A2BL, 0xFF3E5C50L, 0xFF5B4A68L, 0xFF8A3324L).random()
                        // 封面失败不影响导入本身
                        runCatching {
                            if (fmt == "EPUB") {
                                val meta = BookParser.epubMetaFromFile(dest)
                                meta.title?.takeIf { it.isNotBlank() }?.let { title = it }
                                meta.author?.takeIf { it.isNotBlank() }?.let { author = it }
                                meta.coverBytes?.let { cb ->
                                    val cdir = File(context.filesDir, "covers").apply { mkdirs() }
                                    coverPath = "$id.${meta.coverExt}"
                                    File(cdir, coverPath).writeBytes(cb)
                                }
                            } else if (curSettings.txtAutoCover) {
                                val cdir = File(context.filesDir, "covers").apply { mkdirs() }
                                coverPath = "$id.png"
                                generateTxtCover(File(cdir, coverPath), title, author, coverColor)
                            }
                        }.onFailure { coverPath = "" }
                        val actualSize = dest.length()
                        isDuplicate(title, author, actualSize)?.let { dup ->
                            runCatching { dest.delete() }
                            if (coverPath.isNotBlank()) runCatching {
                                File(File(context.filesDir, "covers"), coverPath).delete() }
                            error("《${dup.title}》已在藏书中，重复导入失败")
                        }
                        Book(id, title, author, fmt, uri.toString(),
                            coverColor = coverColor, fileName = fileName, coverPath = coverPath,
                            fileSize = actualSize)
                    } catch (t: Throwable) {
                        runCatching { dest.delete() }
                        throw t
                    }
                } }
                return result
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                return Result.failure(t)
            }
    }
    val importBook = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            importing = true
            try {
            val imported = mutableListOf<Book>()
            var failed = 0
            var firstError: String? = null
            uris.forEachIndexed { index, uri ->
                notice = if (uris.size > 1) "正在导入 ${index + 1}/${uris.size}…" else "正在导入…"
                importOne(uri, books + imported).onSuccess { imported += it }.onFailure { e ->
                    failed++
                    if (firstError == null) {
                        firstError = e.message?.takeIf { it.isNotBlank() } ?: "文件读不了"
                    }
                }
            }
            if (imported.isNotEmpty()) {
                books = books + imported
                runCatching { persist() }
            }
            notice = when {
                failed == 0 && imported.size == 1 -> "已导入《${imported.first().title}》"
                failed == 0 -> "已导入 ${imported.size} 本书"
                imported.isEmpty() -> "导入失败：${firstError ?: "文件读不了，换一份试试"}"
                else -> "已导入 ${imported.size} 本，${failed} 本失败（${firstError ?: "文件读不了"}）"
            }
            } finally { importing = false }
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
    val dark = when (settings.themeMode) { "深色" -> true; "浅色" -> false; else -> isSystemInDarkTheme() }
    DastanTheme(darkTheme = dark) {
        // 深色优先：系统是浅色时也要让状态栏/导航栏图标保持浅色。
        val view = LocalView.current
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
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
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(pad)) {
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 380f)) { it / 6 * dir } togetherWith
                            slideOutHorizontally(tween(240)) { -it / 6 * dir }
                    },
                    label = "mainPages",
                ) { page ->
                    when (page) {
                    0 -> ShelfScreen(books.maxByOrNull { it.lastReadAt } ?: SAMPLE_BOOK) { openBook(it) }
                    1 -> LibraryScreen(books, importing, settings,
                        onImport = { runCatching { importBook.launch(arrayOf("*/*")) }.onFailure { notice = "文件选择器打不开：${it.message ?: it.javaClass.simpleName}" } },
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
                        onProfile = { tab = 2 },
                        onSettings = { settings = it; repo.saveSettings(it) })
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
