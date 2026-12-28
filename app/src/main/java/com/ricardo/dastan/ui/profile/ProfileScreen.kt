package com.ricardo.dastan.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.R
import com.ricardo.dastan.data.Book
import com.ricardo.dastan.data.Bookmark
import com.ricardo.dastan.data.Excerpt
import com.ricardo.dastan.data.ReaderSettings
import com.ricardo.dastan.data.ImageFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.ricardo.dastan.ui.components.AmbientBackdrop
import com.ricardo.dastan.ui.components.AppleDialog
import com.ricardo.dastan.ui.components.AppleGroup
import com.ricardo.dastan.ui.components.AppleOption
import com.ricardo.dastan.ui.components.AppleSlider
import com.ricardo.dastan.ui.components.AppleSwitch

private enum class ProfilePage { Main, History, Bookmarks, Stats, Settings, Backup }

/**
 * 我的：纯黑底、头像 + 昵称的个人资料区 + 纵向线性图标列表。
 * 阅读记录：阅读历程 / 书签 / 摘抄 / 读过的书；
 * 个人与管理：个人资料 / 阅读统计 / 成就 / 同步与备份 / 设置。
 * 书评目前没有数据模型，不放假入口；原有功能全部保留。
 */
@Composable
fun ProfileScreen(
    settings: ReaderSettings,
    onSettings: (ReaderSettings) -> Unit,
    books: List<Book>,
    excerpts: List<Excerpt>,
    totalReadSeconds: Long,
    bookmarks: List<Bookmark>,
    onDeleteExcerpt: (Excerpt) -> Unit,
    onToggleFinished: (Book) -> Unit,
    onOpenBook: (Book) -> Unit,
    onOpenBookmark: (Bookmark) -> Unit,
    backupIncludeFiles: Boolean,
    onBackupIncludeFiles: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onPickAutoBackup: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(ProfilePage.Main) }
    var editProfile by remember { mutableStateOf(false) }
    var showMedals by remember { mutableStateOf(false) }
    var showExcerpts by remember { mutableStateOf(false) }
    var showFinished by remember { mutableStateOf(false) }
    var nameDraft by remember(settings.nickname) { mutableStateOf(settings.nickname) }

    BackHandler(enabled = page != ProfilePage.Main) { page = ProfilePage.Main }

    val finishedBooks = books.filter { it.finished || it.progress >= 0.999f }
    val historyBooks = books
        .filter { it.lastReadAt > 0L || it.progress > 0f }
        .sortedByDescending { it.lastReadAt }
    val unlockedMedals = hourMilestones.count { totalReadSeconds >= it * 3600L } +
        bookMilestones.count { finishedBooks.size >= it }
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()
    }

    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val ok = withContext(Dispatchers.IO) {
                ImageFiles.copy(context, uri, File(context.filesDir, "avatar/avatar.img"))
            }
            if (ok) onSettings(settings.copy(avatarPath = "avatar/avatar.img#${System.currentTimeMillis()}"))
        }
    }
    val avatarBitmap = remember(settings.avatarPath) {
        val rel = settings.avatarPath.substringBefore('#')
        if (rel.isBlank()) null else runCatching {
            ImageFiles.decode(File(context.filesDir, rel), 256, 256)
        }.getOrNull()?.asImageBitmap()
    }

    Box(Modifier.fillMaxSize()) {
        AmbientBackdrop()
        when (page) {
            ProfilePage.Main -> ProfileMainPage(
                settings = settings,
                avatarBitmap = avatarBitmap,
                bookmarksCount = bookmarks.size,
                excerptsCount = excerpts.size,
                finishedCount = finishedBooks.size,
                historyCount = historyBooks.size,
                totalReadSeconds = totalReadSeconds,
                unlockedMedals = unlockedMedals,
                totalMedals = hourMilestones.size + bookMilestones.size,
                autoBackupActive = settings.autoBackup && settings.autoBackupUri.isNotBlank(),
                onEditProfile = { nameDraft = settings.nickname; editProfile = true },
                onOpenSettings = { page = ProfilePage.Settings },
                onHistory = { page = ProfilePage.History },
                onBookmarks = { page = ProfilePage.Bookmarks },
                onExcerpts = { showExcerpts = true },
                onFinished = { showFinished = true },
                onStats = { page = ProfilePage.Stats },
                onMedals = { showMedals = true },
                onBackup = { page = ProfilePage.Backup },
            )
            ProfilePage.History -> HistoryPage(
                books = historyBooks,
                finishedBooks = finishedBooks,
                onOpenBook = { onOpenBook(it) },
                onBack = { page = ProfilePage.Main },
            )
            ProfilePage.Bookmarks -> BookmarksPage(
                bookmarks = bookmarks,
                books = books,
                onOpenBookmark = { onOpenBookmark(it) },
                onBack = { page = ProfilePage.Main },
            )
            ProfilePage.Stats -> StatsPage(
                totalReadSeconds = totalReadSeconds,
                finishedCount = finishedBooks.size,
                collectionCount = books.size,
                unlockedMedals = unlockedMedals,
                totalMedals = hourMilestones.size + bookMilestones.size,
                onBack = { page = ProfilePage.Main },
            )
            ProfilePage.Settings -> SettingsPage(
                settings = settings,
                collectionCount = books.size,
                versionName = versionName,
                onSettings = onSettings,
                onBack = { page = ProfilePage.Main },
            )
            ProfilePage.Backup -> BackupPage(
                settings = settings,
                backupIncludeFiles = backupIncludeFiles,
                onBackupIncludeFiles = onBackupIncludeFiles,
                onSettings = onSettings,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onPickAutoBackup = onPickAutoBackup,
                onBack = { page = ProfilePage.Main },
            )
        }
    }

    if (editProfile) {
        AppleDialog(
            onDismissRequest = { editProfile = false },
            title = { Text("个人资料", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(avatarBitmap, settings.nickname, 58.dp)
                        Spacer(Modifier.width(16.dp))
                        OutlinedButton(onClick = { pickAvatar.launch(arrayOf("image/*")) }) {
                            Text("更换头像")
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("昵称", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        singleLine = true,
                        placeholder = { Text("输入昵称") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nameDraft.isNotBlank()) onSettings(settings.copy(nickname = nameDraft.trim()))
                    editProfile = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editProfile = false }) { Text("取消") } },
        )
    }

    if (showMedals) {
        AppleDialog(onDismissRequest = { showMedals = false }, title = { Text("成就") }, text = {
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                item {
                    Text(
                        "阅读 ${formatDuration(totalReadSeconds)} · 读完 ${finishedBooks.size} 本",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                items(hourMilestones) { h ->
                    val done = totalReadSeconds >= h * 3600L
                    MedalRow(
                        "阅读 $h 小时",
                        done,
                        if (done) "已解锁" else "还差 ${formatDuration(h * 3600L - totalReadSeconds)}",
                    )
                }
                items(bookMilestones) { n ->
                    val done = finishedBooks.size >= n
                    MedalRow("读完 $n 本书", done, if (done) "已解锁" else "还差 ${n - finishedBooks.size} 本")
                }
            }
        }, confirmButton = { TextButton(onClick = { showMedals = false }) { Text("关闭") } })
    }

    if (showExcerpts) {
        AppleDialog(onDismissRequest = { showExcerpts = false }, title = { Text("摘抄") }, text = {
            if (excerpts.isEmpty()) Text("还没有摘抄。阅读时长按选中文字，点「摘抄」保存。")
            else LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(excerpts.sortedByDescending { it.createdAt }, key = { it.id }) { e ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(e.text, fontSize = 15.sp, lineHeight = 23.sp)
                        if (e.note.isNotBlank()) {
                            Spacer(Modifier.height(5.dp))
                            Text(e.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "《${e.bookTitle}》· ${e.chapterTitle}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onDeleteExcerpt(e) }) { Text("删") }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }, confirmButton = { TextButton(onClick = { showExcerpts = false }) { Text("关闭") } })
    }

    if (showFinished) {
        AppleDialog(onDismissRequest = { showFinished = false }, title = { Text("读过的书") }, text = {
            if (finishedBooks.isEmpty()) Text("还没有读完的书。读到 100% 或在阅读页“更多”里标记读完。")
            else LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(finishedBooks, key = { it.id }) { b ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.weight(1f).clickable { showFinished = false; onOpenBook(b) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(b.title, fontWeight = FontWeight.SemiBold)
                            Text(b.author, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onToggleFinished(b) }) { Text("取消读完") }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showFinished = false }) { Text("关闭") } })
    }
}

@Composable
private fun ProfileMainPage(
    settings: ReaderSettings,
    avatarBitmap: ImageBitmap?,
    bookmarksCount: Int,
    excerptsCount: Int,
    finishedCount: Int,
    historyCount: Int,
    totalReadSeconds: Long,
    unlockedMedals: Int,
    totalMedals: Int,
    autoBackupActive: Boolean,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onHistory: () -> Unit,
    onBookmarks: () -> Unit,
    onExcerpts: () -> Unit,
    onFinished: () -> Unit,
    onStats: () -> Unit,
    onMedals: () -> Unit,
    onBackup: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Text("阅读札记", color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(
                bitmap = avatarBitmap,
                nickname = settings.nickname,
                size = 72.dp,
                modifier = Modifier.clickable { onEditProfile() },
            )
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    settings.nickname,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Serif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Row(
                    Modifier.clickable { onEditProfile() }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("编辑个人资料", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = "设置",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        Spacer(Modifier.height(34.dp))
        SectionLabel("阅读记录")
        AppleGroup {
        ProfileRow(Icons.Outlined.History, "阅读历程", if (historyCount > 0) "$historyCount 本" else "暂无", onHistory)
        ProfileRow(Icons.Outlined.Bookmark, "书签", "$bookmarksCount 条", onBookmarks)
        ProfileRow(Icons.Outlined.FormatQuote, "摘抄", "$excerptsCount 条", onExcerpts)
        ProfileRow(Icons.Outlined.CheckCircle, "读过的书", "$finishedCount 本", onFinished)
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel("个人与管理")
        AppleGroup {
        ProfileRow(Icons.Outlined.Person, "个人资料", "头像 · 昵称", onEditProfile)
        ProfileRow(Icons.Outlined.BarChart, "阅读统计", formatDuration(totalReadSeconds), onStats)
        ProfileRow(Icons.Outlined.EmojiEvents, "成就", "已解锁 $unlockedMedals / $totalMedals", onMedals)
        ProfileRow(Icons.Outlined.Sync, "同步与备份", if (autoBackupActive) "自动备份" else "仅本地", onBackup)
        ProfileRow(Icons.Outlined.Settings, "设置", "外观 · 阅读", onOpenSettings)
        }

        Spacer(Modifier.height(34.dp))
        Text(
            "达斯坦 Dastan · 纯本地阅读",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f),
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(bottom = 104.dp),
        )
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.64f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(15.dp))
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f),
        )
        if (detail.isNotEmpty()) {
            Text(
                detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 142.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
            modifier = Modifier.size(16.dp),
        )
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 51.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        fontSize = 11.sp,
        letterSpacing = 1.6.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 1.dp, bottom = 5.dp),
    )
}

@Composable
private fun ProfileTopBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.76f),
            )
        }
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun HistoryPage(
    books: List<Book>,
    finishedBooks: List<Book>,
    onOpenBook: (Book) -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ProfileTopBar("阅读历程", onBack)
        if (books.isEmpty()) {
            EmptyHint("还没有阅读记录。\n从书架或藏书里翻开一本书吧。")
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 24.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
            ) {
                item {
                    Text(
                        "已读 ${finishedBooks.size} 本 · 读过 ${books.size} 本",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                items(books, key = { it.id }) { b ->
                    val done = b.finished || b.progress >= 0.999f
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenBook(b) }.padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                b.title.take(1).ifBlank { "书" },
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 18.sp,
                                fontFamily = FontFamily.Serif,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                b.title,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (done) "已读完 · ${b.author}"
                                else "第 ${b.chapterIndex + 1} 章 · ${(b.progress.coerceIn(0f, 1f) * 100).toInt()}% · ${b.author}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 54.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarksPage(
    bookmarks: List<Bookmark>,
    books: List<Book>,
    onOpenBookmark: (Bookmark) -> Unit,
    onBack: () -> Unit,
) {
    val rows = bookmarks.mapNotNull { bm ->
        books.firstOrNull { it.id == bm.bookId }?.let { it to bm }
    }.sortedByDescending { it.second.createdAt }
    Column(Modifier.fillMaxSize()) {
        ProfileTopBar("书签", onBack)
        if (rows.isEmpty()) {
            EmptyHint("还没有书签。\n阅读页下拉章首或从“更多 → 详情”里添加。")
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 24.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
            ) {
                item {
                    Text(
                        "共 ${rows.size} 条 · 点击回到书签位置",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                items(rows, key = { it.second.id }) { (book, bm) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenBookmark(bm) }.padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                bm.label.ifBlank { "书签" },
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "《${book.title}》 · 第 ${bm.chapterIndex + 1} 章",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 31.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsPage(
    totalReadSeconds: Long,
    finishedCount: Int,
    collectionCount: Int,
    unlockedMedals: Int,
    totalMedals: Int,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ProfileTopBar("阅读统计", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 104.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Text(
                formatDuration(totalReadSeconds),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 34.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Serif,
            )
            Spacer(Modifier.height(4.dp))
            Text("累计阅读时长", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(26.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatBlock("$finishedCount", "读完", Modifier.weight(1f))
                StatBlock("$collectionCount", "藏书", Modifier.weight(1f))
                StatBlock("$unlockedMedals / $totalMedals", "成就", Modifier.weight(1f))
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Spacer(Modifier.height(18.dp))
            Text(
                "阅读时长会在阅读页自动计时并累积；数据只保存在本机。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            value,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsPage(
    settings: ReaderSettings,
    collectionCount: Int,
    versionName: String,
    onSettings: (ReaderSettings) -> Unit,
    onBack: () -> Unit,
) {
    var showSliders by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ProfileTopBar("设置", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 104.dp)
        ) {
            SectionLabel("外观")
            AppleGroup {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("外观", fontSize = 15.sp)
                    Text("跟随系统时随手机深浅色自动切换", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("跟随系统", "浅色", "深色").forEach { m ->
                    FilterChip(settings.themeMode == m, { onSettings(settings.copy(themeMode = m)) }, label = { Text(m) })
                }
            }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("导入与显示")
            AppleGroup {
            SettingSwitch("自动解析书名作者", "导入时从文件名尝试解析书名和作者", settings.autoParseName) {
                onSettings(settings.copy(autoParseName = it))
            }
            SettingSwitch("自动匹配封面", "TXT 导入时自动生成封面", settings.txtAutoCover) {
                onSettings(settings.copy(txtAutoCover = it))
            }
            SettingSwitch("系统字体兼容优化", "阅读页使用系统字体", settings.systemFontCompat) {
                onSettings(settings.copy(systemFontCompat = it))
            }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("阅读设置")
            AppleGroup {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth().clickable { showSliders = !showSliders }.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("滑条设置（字号·行距）", fontSize = 15.sp)
                Text(if (showSliders) "收起 ‹" else "展开 ›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            if (showSliders) {
            Text(
                "字号 ${settings.fontSizeSp.toInt()} sp",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            AppleSlider(
                value = settings.fontSizeSp,
                onValueChange = { onSettings(settings.copy(fontSizeSp = it)) },
                valueRange = 14f..26f,
            )
            Text(
                "行距 ${"%.1f".format(settings.lineHeight)} 倍",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp,
            )
            AppleSlider(
                value = settings.lineHeight,
                onValueChange = { onSettings(settings.copy(lineHeight = it)) },
                valueRange = 1.3f..2.2f,
            )
            }
            Text(
                "阅读主题",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("纸色", "护眼", "夜间").forEach { t ->
                    AppleOption(settings.theme == t, { onSettings(settings.copy(theme = t)) }, label = { Text(t) })
                }
            }
            }
            }

            Spacer(Modifier.height(22.dp))
            SectionLabel("存储管理")
            Text(
                "藏书 $collectionCount 本 · 书籍文件存于应用私有目录",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )

            Spacer(Modifier.height(24.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f))
            Spacer(Modifier.height(24.dp))
            Text(
                "关于达斯坦",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            Icon(
                painter = painterResource(R.drawable.dastan_wordmark),
                contentDescription = "达斯坦",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.width(150.dp).height(95.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Dastan $versionName · 本地电子书阅读器",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun BackupPage(
    settings: ReaderSettings,
    backupIncludeFiles: Boolean,
    onBackupIncludeFiles: (Boolean) -> Unit,
    onSettings: (ReaderSettings) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onPickAutoBackup: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ProfileTopBar("同步与备份", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 104.dp)
        ) {
            Spacer(Modifier.height(6.dp))
            Text(
                "导出 zip 备份包（书架 + 书签 + 摘抄 + 阅历 + 设置），保存位置自选，可选网盘。纯本地，无网络权限。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(22.dp))
            SectionLabel("备份范围")
            SettingSwitch("备份含书籍原文件", "导出时一并打包 TXT / EPUB 与封面", backupIncludeFiles) {
                onBackupIncludeFiles(it)
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("自动备份")
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("网盘自动备份", color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (settings.autoBackupUri.isBlank()) "先选定备份文件位置，之后离开阅读 / 改设置时自动写入"
                        else "已选定位置，自动写入中",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
                AppleSwitch(settings.autoBackup, { on ->
                    if (on && settings.autoBackupUri.isBlank()) onPickAutoBackup()
                    onSettings(settings.copy(autoBackup = on))
                })
            }
            if (settings.autoBackupUri.isNotBlank()) {
                TextButton(onClick = onPickAutoBackup) { Text("重新选择自动备份位置") }
            }

            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onExportBackup, modifier = Modifier.weight(1f)) { Text("导出备份") }
                OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) { Text("恢复备份") }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "恢复备份会覆盖当前数据；备份文件保存在你选择的位置。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        AppleSwitch(checked, onChange)
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        lineHeight = 24.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
    )
}

@Composable
private fun ProfileAvatar(
    bitmap: ImageBitmap?,
    nickname: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(size).clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap,
                contentDescription = "头像",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                nickname.trim().take(1).ifBlank { "达" },
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontSize = (size.value * 0.40f).sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Serif,
            )
        }
    }
}

private val hourMilestones = listOf(10, 50, 100, 300, 500, 1000)
private val bookMilestones = listOf(1, 10, 50)

fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "$h 小时 $m 分钟"
        m > 0 -> "$m 分钟"
        else -> "$seconds 秒"
    }
}

@Composable
private fun MedalRow(title: String, done: Boolean, state: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.EmojiEvents,
            contentDescription = null,
            tint = if (done) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
        )
        Spacer(Modifier.width(10.dp))
        Text(title, Modifier.weight(1f), fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal)
        Text(state, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
