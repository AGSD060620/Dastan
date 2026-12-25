package com.ricardo.dastan.ui.reader
import android.graphics.Typeface
import android.util.TypedValue
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.widget.TextView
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ricardo.dastan.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
/** 阅读页：真解析、目录、书签、进度续读；v0.3 加阅读计时、选字摘抄、标记读完。 */
@Composable
fun ReaderScreen(book: Book, settings: ReaderSettings, bookmarks: List<Bookmark>,
                 onSaveProgress: (chapter: Int, scroll: Int, progress: Float) -> Unit,
                 onAddBookmark: (Bookmark) -> Unit, onDeleteBookmark: (Bookmark) -> Unit,
                 onSaveExcerpt: (Excerpt) -> Unit, onReadSeconds: (Long) -> Unit,
                 onMarkFinished: () -> Unit, onBack: () -> Unit) {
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
    // 阅读计时：每 10 秒上报一次增量，离开时补报尾数。
    var unreported by remember(book.id) { mutableLongStateOf(0L) }
    LaunchedEffect(book.id) {
        while (true) {
            delay(1000)
            unreported += 1
            if (unreported >= 10) { onReadSeconds(unreported); unreported = 0 }
        }
    }
    fun currentProgress(): Float {
        val total = chapters?.size ?: return book.progress
        val frac = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
        return ((chapterIndex + frac) / total).coerceIn(0f, 1f)
    }
    fun save() = onSaveProgress(chapterIndex, scroll.value, currentProgress())
    DisposableEffect(book.id) { onDispose {
        save()
        if (unreported > 0) { onReadSeconds(unreported); unreported = 0 }
    } }
    val bg = when (settings.theme) { "夜间" -> Color(0xFF171512); "护眼" -> Color(0xFFE3EBD8); else -> Color(0xFFFAF3E6) }
    val fg = if (settings.theme == "夜间") Color(0xFFE8E0D0) else Color(0xFF2B2620)
    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            IconButton(onClick = { save(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = fg) }
            Text(book.title, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1,
                modifier = Modifier.weight(1f))
            IconButton(onClick = { save(); onMarkFinished() }) {
                Icon(Icons.Filled.CheckCircle, "标记读完", tint = if (book.finished) Color(0xFF3E7C4F) else fg) }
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
            Text("长按选中文字，点「摘抄」保存", color = fg.copy(alpha = 0.55f), fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 26.dp))
            Box(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 26.dp, vertical = 8.dp)) {
                AndroidView(factory = { ctx ->
                    TextView(ctx).apply {
                        setTextIsSelectable(true)
                        includeFontPadding = true
                    }
                }, update = { tv ->
                    if (tv.text?.toString() != ch.text) tv.text = ch.text
                    tv.setTextColor(fg.toArgb())
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.fontSizeSp)
                    tv.setLineSpacing(0f, settings.lineHeight)
                    tv.typeface = if (settings.systemFontCompat) Typeface.DEFAULT else Typeface.SERIF
                    tv.customSelectionActionModeCallback = object : ActionMode.Callback {
                        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                            menu.add(0, 1, 0, "摘抄")
                            return true
                        }
                        override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = false
                        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                            if (item.itemId == 1) {
                                val s = tv.selectionStart; val e = tv.selectionEnd
                                if (s in 0 until e && e <= tv.text.length) {
                                    val sel = tv.text.substring(s, e).trim()
                                    if (sel.isNotBlank()) onSaveExcerpt(Excerpt(
                                        UUID.randomUUID().toString(), book.id, book.title,
                                        ch.title, sel, System.currentTimeMillis()))
                                }
                                mode.finish(); return true
                            }
                            return false
                        }
                        override fun onDestroyActionMode(mode: ActionMode) {}
                    }
                })
            }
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
