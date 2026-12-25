package com.ricardo.dastan.ui.reader
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
/** 阅读页：真解析正文、目录跳转、书签、进度保存续读，字号/行距/主题生效。 */
@Composable
fun ReaderScreen(book: Book, settings: ReaderSettings, bookmarks: List<Bookmark>,
                 onSaveProgress: (chapter: Int, scroll: Int, progress: Float) -> Unit,
                 onAddBookmark: (Bookmark) -> Unit, onDeleteBookmark: (Bookmark) -> Unit,
                 onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chapters by remember(book.id) { mutableStateOf<List<Chapter>?>(null) }
    var chapterIndex by remember(book.id) { mutableIntStateOf(book.chapterIndex) }
    var showToc by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var pendingScroll by remember(book.id) { mutableIntStateOf(book.scrollOffset) }
    val scroll = rememberScrollState()
    LaunchedEffect(book.id) {
        chapters = withContext(Dispatchers.IO) { BookParser.parse(context, book) }
        chapterIndex = chapterIndex.coerceIn(0, (chapters!!.size - 1).coerceAtLeast(0))
    }
    LaunchedEffect(chapters, chapterIndex) {
        if (chapters != null) { scroll.scrollTo(pendingScroll.coerceAtLeast(0)); pendingScroll = 0 }
    }
    fun currentProgress(): Float {
        val total = chapters?.size ?: return book.progress
        val frac = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
        return ((chapterIndex + frac) / total).coerceIn(0f, 1f)
    }
    fun save() = onSaveProgress(chapterIndex, scroll.value, currentProgress())
    DisposableEffect(book.id) { onDispose { save() } }
    val bg = when (settings.theme) { "夜间" -> Color(0xFF171512); "护眼" -> Color(0xFFE3EBD8); else -> Color(0xFFFAF3E6) }
    val fg = if (settings.theme == "夜间") Color(0xFFE8E0D0) else Color(0xFF2B2620)
    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            IconButton(onClick = { save(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = fg) }
            Text(book.title, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1,
                modifier = Modifier.weight(1f))
            IconButton(onClick = { showToc = true }) { Icon(Icons.AutoMirrored.Filled.List, "目录", tint = fg) }
            IconButton(onClick = {
                val ch = chapters?.getOrNull(chapterIndex)
                onAddBookmark(Bookmark(UUID.randomUUID().toString(), book.id, chapterIndex, scroll.value,
                    (ch?.title ?: "书签") + " · " + (ch?.text?.take(18) ?: ""), System.currentTimeMillis()))
            }) { Icon(Icons.Filled.BookmarkBorder, "加书签", tint = fg) }
            IconButton(onClick = { showBookmarks = true }) { Icon(Icons.Filled.Bookmark, "书签列表", tint = fg) }
        }
        val chs = chapters
        if (chs == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = fg); Spacer(Modifier.height(12.dp))
                    Text("正在解析《${book.title}》…", color = fg)
                }
            }
        } else {
            val ch = chs[chapterIndex.coerceIn(0, chs.lastIndex)]
            Text(ch.title, color = fg, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 8.dp))
            Text(ch.text, color = fg, fontSize = settings.fontSizeSp.sp,
                lineHeight = (settings.fontSizeSp * settings.lineHeight).sp,
                modifier = Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 26.dp))
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(enabled = chapterIndex > 0, onClick = { save(); chapterIndex--; pendingScroll = 0 }) { Text("上一章", color = fg) }
                Text("${chapterIndex + 1} / ${chs.size} · ${(currentProgress() * 100).toInt()}%", color = fg, fontSize = 13.sp)
                TextButton(enabled = chapterIndex < chs.lastIndex,
                    onClick = { save(); chapterIndex++; pendingScroll = 0 }) { Text("下一章", color = fg) }
            }
        }
    }
    if (showToc && chapters != null) {
        AlertDialog(onDismissRequest = { showToc = false }, title = { Text("目录") }, text = {
            LazyColumn(Modifier.heightIn(max = 480.dp)) {
                itemsIndexed(chapters!!) { i, c ->
                    Text(c.title, Modifier.fillMaxWidth().clickable {
                        save(); chapterIndex = i; pendingScroll = 0; showToc = false
                    }.padding(vertical = 10.dp),
                        fontWeight = if (i == chapterIndex) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }, confirmButton = { TextButton(onClick = { showToc = false }) { Text("关闭") } })
    }
    if (showBookmarks) {
        val mine = bookmarks.filter { it.bookId == book.id }.sortedByDescending { it.createdAt }
        AlertDialog(onDismissRequest = { showBookmarks = false }, title = { Text("书签") }, text = {
            if (mine.isEmpty()) Text("还没有书签，点右上角书签图标添加。")
            else LazyColumn(Modifier.heightIn(max = 480.dp)) {
                itemsIndexed(mine) { _, b ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(b.label, Modifier.weight(1f).clickable {
                            chapterIndex = b.chapterIndex; pendingScroll = b.scrollOffset; showBookmarks = false
                            scope.launch { scroll.scrollTo(b.scrollOffset) }
                        }.padding(vertical = 10.dp), maxLines = 2)
                        TextButton(onClick = { onDeleteBookmark(b) }) { Text("删") }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showBookmarks = false }) { Text("关闭") } })
    }
}
