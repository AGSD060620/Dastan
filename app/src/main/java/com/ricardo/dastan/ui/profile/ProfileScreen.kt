package com.ricardo.dastan.ui.profile
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.R
import com.ricardo.dastan.data.Book
import com.ricardo.dastan.data.Excerpt
import com.ricardo.dastan.data.ReaderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 我的：头像昵称、阅历、里程碑勋章、摘抄、读过、同步（网盘备份）、设置。纯本地无账号。 */
@Composable
fun ProfileScreen(settings: ReaderSettings, onSettings: (ReaderSettings) -> Unit,
                  books: List<Book>, excerpts: List<Excerpt>, totalReadSeconds: Long,
                  onDeleteExcerpt: (Excerpt) -> Unit, onToggleFinished: (Book) -> Unit,
                  onOpenBook: (Book) -> Unit,
                  backupIncludeFiles: Boolean, onBackupIncludeFiles: (Boolean) -> Unit,
                  onExportBackup: () -> Unit, onImportBackup: () -> Unit,
                  onPickAutoBackup: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMedals by remember { mutableStateOf(false) }
    var showExcerpts by remember { mutableStateOf(false) }
    var showFinished by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    var nameDraft by remember(settings.nickname) { mutableStateOf(settings.nickname) }
    val finishedBooks = books.filter { it.finished || it.progress >= 0.999f }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取")
                val dir = File(context.filesDir, "avatar").apply { mkdirs() }
                File(dir, "avatar.img").writeBytes(bytes)
            }.isSuccess }
            if (ok) onSettings(settings.copy(avatarPath = "avatar/avatar.img#${System.currentTimeMillis()}"))
        }
    }
    val avatarBitmap = remember(settings.avatarPath) {
        val rel = settings.avatarPath.substringBefore('#')
        if (rel.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(File(context.filesDir, rel).absolutePath) }.getOrNull()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(Color(0xFF5B4A68))
                .clickable { pickAvatar.launch(arrayOf("image/*")) }, contentAlignment = Alignment.Center) {
                if (avatarBitmap != null) Image(avatarBitmap.asImageBitmap(), "头像",
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(settings.nickname.take(1).uppercase(), color = Color.White,
                    fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(settings.nickname, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { nameDraft = settings.nickname; editName = true })
                Text("点头像换图 · 点昵称改名", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(22.dp))
        EntryRow("阅历", "阅读 ${formatDuration(totalReadSeconds)} · 藏书 ${books.size} 本") { showMedals = true }
        EntryRow("勋章", medalSummary(totalReadSeconds, finishedBooks.size)) { showMedals = true }
        EntryRow("摘抄", "${excerpts.size} 条") { showExcerpts = true }
        EntryRow("读过", "${finishedBooks.size} 本") { showFinished = true }
        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        Text("同步 · 网盘备份", fontWeight = FontWeight.SemiBold)
        Text("导出 zip 备份包（书架+书签+摘抄+阅历+设置），保存位置自选，可选网盘。纯本地，无网络权限。",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("备份含书籍原文件", Modifier.weight(1f))
            Switch(backupIncludeFiles, onBackupIncludeFiles)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("网盘自动备份")
                Text(if (settings.autoBackupUri.isBlank()) "先选定备份文件位置，之后离开阅读/改设置时自动写入"
                     else "已选定位置，自动写入中", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(settings.autoBackup, { on ->
                if (on && settings.autoBackupUri.isBlank()) onPickAutoBackup()
                onSettings(settings.copy(autoBackup = on))
            })
        }
        if (settings.autoBackupUri.isNotBlank())
            TextButton(onClick = onPickAutoBackup) { Text("重新选择自动备份位置") }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onExportBackup) { Text("导出备份") }
            OutlinedButton(onClick = onImportBackup) { Text("恢复备份") }
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        Text("设置", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ToggleRow("系统主题", "跟随系统切换深色主题", settings.systemTheme) {
            onSettings(settings.copy(systemTheme = it)) }
        ToggleRow("自动解析书名作者", "导入时从文件名尝试解析书名和作者", settings.autoParseName) {
            onSettings(settings.copy(autoParseName = it)) }
        ToggleRow("自动匹配封面", "TXT 导入时自动生成封面", settings.txtAutoCover) {
            onSettings(settings.copy(txtAutoCover = it)) }
        ToggleRow("系统字体兼容优化", "阅读页使用系统字体", settings.systemFontCompat) {
            onSettings(settings.copy(systemFontCompat = it)) }
        Spacer(Modifier.height(10.dp))
        Text("阅读设置", fontWeight = FontWeight.SemiBold)
        Text("字号 ${settings.fontSizeSp.toInt()} sp")
        Slider(settings.fontSizeSp, { onSettings(settings.copy(fontSizeSp = it)) }, valueRange = 14f..26f)
        Text("行距 ${"%.1f".format(settings.lineHeight)} 倍")
        Slider(settings.lineHeight, { onSettings(settings.copy(lineHeight = it)) }, valueRange = 1.3f..2.2f)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("纸色","护眼","夜间").forEach { t ->
                FilterChip(settings.theme == t, { onSettings(settings.copy(theme = t)) }, label = { Text(t) })
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        Text("存储管理", fontWeight = FontWeight.SemiBold)
        Text("藏书 ${books.size} 本 · 书籍文件存于应用私有目录", fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Text("关于达斯坦", fontWeight = FontWeight.SemiBold)
        Image(painterResource(R.drawable.dastan_logo), "达斯坦", Modifier.size(180.dp, 110.dp))
        Text("Dastan 0.3.0 · 本地电子书阅读器", fontSize = 13.sp)
    }
    if (editName) {
        AlertDialog(onDismissRequest = { editName = false }, title = { Text("昵称") }, text = {
            OutlinedTextField(nameDraft, { nameDraft = it }, singleLine = true)
        }, confirmButton = { TextButton(onClick = {
            if (nameDraft.isNotBlank()) onSettings(settings.copy(nickname = nameDraft.trim()))
            editName = false
        }) { Text("保存") } }, dismissButton = { TextButton(onClick = { editName = false }) { Text("取消") } })
    }
    if (showMedals) {
        AlertDialog(onDismissRequest = { showMedals = false }, title = { Text("里程碑勋章") }, text = {
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                item { Text("阅历：阅读 ${formatDuration(totalReadSeconds)} · 读完 ${finishedBooks.size} 本",
                    fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(10.dp)) }
                items(hourMilestones) { h ->
                    val done = totalReadSeconds >= h * 3600L
                    MedalRow("阅读 $h 小时", done,
                        if (done) "已解锁" else "还差 ${formatDuration(h * 3600L - totalReadSeconds)}")
                }
                items(bookMilestones) { n ->
                    val done = finishedBooks.size >= n
                    MedalRow("读完 $n 本书", done,
                        if (done) "已解锁" else "还差 ${n - finishedBooks.size} 本")
                }
            }
        }, confirmButton = { TextButton(onClick = { showMedals = false }) { Text("关闭") } })
    }
    if (showExcerpts) {
        AlertDialog(onDismissRequest = { showExcerpts = false }, title = { Text("摘抄") }, text = {
            if (excerpts.isEmpty()) Text("还没有摘抄。阅读时长按选中文字，点「摘抄」保存。")
            else LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(excerpts.sortedByDescending { it.createdAt }, key = { it.id }) { e ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(e.text, fontSize = 15.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("《${e.bookTitle}》· ${e.chapterTitle}", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onDeleteExcerpt(e) }) { Text("删") }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }, confirmButton = { TextButton(onClick = { showExcerpts = false }) { Text("关闭") } })
    }
    if (showFinished) {
        AlertDialog(onDismissRequest = { showFinished = false }, title = { Text("读过") }, text = {
            if (finishedBooks.isEmpty()) Text("还没有读完的书。读到100%或在阅读页点对勾标记读完。")
            else LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(finishedBooks, key = { it.id }) { b ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { showFinished = false; onOpenBook(b) }
                            .padding(vertical = 8.dp)) {
                            Text(b.title, fontWeight = FontWeight.SemiBold)
                            Text(b.author, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onToggleFinished(b) }) { Text("取消读完") }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showFinished = false }) { Text("关闭") } })
    }
}
private val hourMilestones = listOf(10, 50, 100, 300, 500, 1000)
private val bookMilestones = listOf(1, 10, 50)
private fun medalSummary(seconds: Long, finished: Int): String {
    val unlocked = hourMilestones.count { seconds >= it * 3600L } + bookMilestones.count { finished >= it }
    return "已解锁 $unlocked / ${hourMilestones.size + bookMilestones.size}"
}
fun formatDuration(seconds: Long): String {
    val h = seconds / 3600; val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "$h 小时 $m 分钟"
        m > 0 -> "$m 分钟"
        else -> "$seconds 秒"
    }
}
@Composable
private fun EntryRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}
@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}
@Composable
private fun MedalRow(title: String, done: Boolean, state: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.EmojiEvents, null,
            tint = if (done) Color(0xFFC99700) else Color(0xFFB8B2A6))
        Spacer(Modifier.width(10.dp))
        Text(title, Modifier.weight(1f), fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal)
        Text(state, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
