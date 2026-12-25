package com.ricardo.dastan.ui.reader
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.BatteryManager
import android.util.TypedValue
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.hypot
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ricardo.dastan.VolumeKeyHandler
import com.ricardo.dastan.data.*
import com.ricardo.dastan.ui.profile.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
/**
 * 阅读页 v0.3：目录侧边扇形弹出、详情、更多（主题/字体/字号/行段/翻页/定位/搜索/
 * 音量键/常亮/时间电量/沉浸/点击动画/下拉书签/全屏下一页/背景遮罩跟随/状态栏导航栏/锁竖屏）。
 */
@Composable
fun ReaderScreen(book: Book, settings: ReaderSettings, bookmarks: List<Bookmark>,
                 excerpts: List<Excerpt>, totalReadSeconds: Long,
                 onSettings: (ReaderSettings) -> Unit,
                 onSaveProgress: (chapter: Int, scroll: Int, progress: Float) -> Unit,
                 onAddBookmark: (Bookmark) -> Unit, onDeleteBookmark: (Bookmark) -> Unit,
                 onSaveExcerpt: (Excerpt) -> Unit, onDeleteExcerpt: (Excerpt) -> Unit,
                 onReadSeconds: (Long) -> Unit,
                 onMarkFinished: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chapters by remember(book.id) { mutableStateOf<List<Chapter>?>(null) }
    var chapterIndex by remember(book.id) { mutableIntStateOf(book.chapterIndex) }
    var showToc by remember { mutableStateOf(false) }
    var showDetail by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var barsVisible by remember { mutableStateOf(true) }
    BackHandler(enabled = showToc || showDetail || showMore) {
        showToc = false; showDetail = false; showMore = false
    }
    var pendingScroll by remember(book.id) { mutableIntStateOf(book.scrollOffset) }
    var sessionSeconds by remember(book.id) { mutableLongStateOf(0L) }
    var clock by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    // 滑动阅读时隐藏上下栏，停下点击页面呼出
    LaunchedEffect(scroll.isScrollInProgress) {
        if (scroll.isScrollInProgress) barsVisible = false
    }
    LaunchedEffect(book.id) {
        chapters = withContext(Dispatchers.IO) { BookParser.parse(context, book) }
        chapterIndex = chapterIndex.coerceIn(0, (chapters!!.size - 1).coerceAtLeast(0))
    }
    LaunchedEffect(chapters, chapterIndex) {
        if (chapters != null) { scroll.scrollTo(pendingScroll.coerceAtLeast(0)); pendingScroll = 0 }
    }
    var unreported by remember(book.id) { mutableLongStateOf(0L) }
    LaunchedEffect(book.id) {
        while (true) {
            delay(1000); unreported += 1; sessionSeconds += 1
            clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            if (unreported >= 10) { onReadSeconds(unreported); unreported = 0 }
        }
    }
    fun currentProgress(): Float {
        val total = chapters?.size ?: return book.progress
        val frac = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
        return ((chapterIndex + frac) / total).coerceIn(0f, 1f)
    }
    fun save() = onSaveProgress(chapterIndex, scroll.value, currentProgress())
    fun pageBy(dir: Int) {
        scope.launch {
            val step = (scroll.maxValue.coerceAtLeast(600) / 3).coerceAtLeast(500)
            val target = (scroll.value + dir * step).coerceIn(0, scroll.maxValue)
            if (target == scroll.value && dir > 0 && chapters != null && chapterIndex < chapters!!.lastIndex) {
                save(); chapterIndex++; pendingScroll = 0
            } else if (settings.clickAnim) scroll.animateScrollTo(target)
            else scroll.scrollTo(target)
        }
    }
    // 系统级开关：常亮/沉浸/状态栏/导航栏/锁竖屏，离开恢复
    val activity = context as? Activity
    DisposableEffect(settings.keepScreenOn, settings.immersive, settings.showStatusBar,
        settings.showNavBar, settings.lockPortrait) {
        val window = activity?.window
        if (settings.keepScreenOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (settings.lockPortrait) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            val hideStatus = settings.immersive || !settings.showStatusBar
            val hideNav = settings.immersive || !settings.showNavBar
            if (hideStatus) controller.hide(WindowInsetsCompat.Type.statusBars())
            else controller.show(WindowInsetsCompat.Type.statusBars())
            if (hideNav) controller.hide(WindowInsetsCompat.Type.navigationBars())
            else controller.show(WindowInsetsCompat.Type.navigationBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (window != null) WindowInsetsControllerCompat(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }
    // 音量键翻页
    DisposableEffect(settings.volumeKeyPage) {
        if (settings.volumeKeyPage) VolumeKeyHandler.onVolume = { down -> pageBy(if (down) 1 else -1); true }
        onDispose { if (settings.volumeKeyPage) VolumeKeyHandler.onVolume = null }
    }
    DisposableEffect(book.id) { onDispose {
        save()
        if (unreported > 0) { onReadSeconds(unreported); unreported = 0 }
    } }
    val bg = when (settings.theme) { "夜间" -> Color(0xFF171512); "护眼" -> Color(0xFFE3EBD8); else -> Color(0xFFFAF3E6) }
    val fg = if (settings.theme == "夜间") Color(0xFFE8E0D0) else Color(0xFF2B2620)
    val bgBitmap = remember(settings.bgImagePath) {
        val rel = settings.bgImagePath.substringBefore('#')
        if (rel.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(File(context.filesDir, rel).absolutePath) }.getOrNull()
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取")
                val dir = File(context.filesDir, "bg").apply { mkdirs() }
                File(dir, "reader-bg.img").writeBytes(bytes)
            }.isSuccess }
            if (ok) onSettings(settings.copy(bgImagePath = "bg/reader-bg.img#${System.currentTimeMillis()}"))
        }
    }
    // 下拉书签：章首继续下拉超过阈值加书签
    var pullAccum by remember { mutableFloatStateOf(0f) }
    val pullConnection = remember(settings.pullBookmark) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (settings.pullBookmark && scroll.value == 0 && available.y > 0) {
                    pullAccum += available.y
                    if (pullAccum > 220f) {
                        pullAccum = 0f
                        val ch = chapters?.getOrNull(chapterIndex)
                        onAddBookmark(Bookmark(UUID.randomUUID().toString(), book.id, chapterIndex, 0,
                            (ch?.title ?: "书签") + " · 下拉书签", System.currentTimeMillis()))
                    }
                } else if (available.y < 0) pullAccum = 0f
                return Offset.Zero
            }
        }
    }
    Box(Modifier.fillMaxSize().background(bg)) {
        if (bgBitmap != null) {
            val frac = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
            Image(bgBitmap.asImageBitmap(), null,
                Modifier.fillMaxSize()
                    .offset(y = if (settings.bgFollow) (-40 * frac).dp else 0.dp),
                contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(bg.copy(alpha = settings.bgMask.coerceIn(0f, 0.9f))))
        }
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(barsVisible, enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()) {
            Row(Modifier.fillMaxWidth().background(bg.copy(alpha = 0.96f))
                .statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = { save(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = fg) }
                Text(book.title, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1,
                    modifier = Modifier.weight(1f))
                if (settings.showTimeBattery) Text("$clock · ${batteryPercent(context)}%",
                    color = fg.copy(alpha = 0.6f), fontSize = 12.sp)
                IconButton(onClick = { showDetail = true }) { Icon(Icons.Filled.Info, "详情", tint = fg) }
                IconButton(onClick = { showToc = true }) { Icon(Icons.AutoMirrored.Filled.List, "目录", tint = fg) }
                IconButton(onClick = { save(); onMarkFinished() }) {
                    Icon(Icons.Filled.CheckCircle, "标记读完", tint = if (book.finished) Color(0xFF3E7C4F) else fg) }
                IconButton(onClick = { showMore = true }) { Icon(Icons.Filled.MoreVert, "更多", tint = fg) }
            }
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
                Text(ZhConvert.convert(ch.title, settings.zhMode), color = fg, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                    modifier = Modifier.fillMaxWidth().clickable { barsVisible = !barsVisible }
                        .padding(horizontal = 26.dp, vertical = 8.dp))
                val displayText = remember(ch.text, settings.paragraphSpacing, settings.zhMode) {
                    val converted = ZhConvert.convert(ch.text, settings.zhMode)
                    val extra = "\n".repeat(settings.paragraphSpacing.toInt().coerceIn(0, 3))
                    if (extra.isEmpty()) converted else converted.replace("\n\n", "\n\n$extra")
                }
                // 单击观察器：正文是可选中 TextView(AndroidView)，会消费触摸，
                // 父层 detectTapGestures 永远收不到点击（v0.3.0 上下栏呼不出的根源）。
                // 改在 Initial 阶段只观察不消费：滑动/长按选字照常，短促小位移单击切换上下栏。
                val latestSettings by rememberUpdatedState(settings)
                val latestBars by rememberUpdatedState(barsVisible)
                Box(Modifier.weight(1f).nestedScroll(pullConnection)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                                val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                                val wasScrolling = scroll.isScrollInProgress
                                val startPos = down.position
                                val startTime = down.uptimeMillis
                                var maxDist = 0f
                                var upPos = startPos
                                var upTime = startTime
                                var cancelled = false
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    maxDist = maxOf(maxDist, hypot(
                                        ch.position.x - startPos.x, ch.position.y - startPos.y))
                                    if (!ch.pressed) { upPos = ch.position; upTime = ch.uptimeMillis; break }
                                    if (ev.changes.size > 1) cancelled = true
                                }
                                val isTap = !cancelled && !wasScrolling &&
                                    maxDist <= viewConfiguration.touchSlop &&
                                    upTime - startTime <= 350L
                                if (isTap) {
                                    val s = latestSettings
                                    when {
                                        s.fullscreenNext -> pageBy(1)
                                        s.pageMode == "点击翻页" && upPos.x < size.width / 3 -> pageBy(-1)
                                        s.pageMode == "点击翻页" && upPos.x > size.width * 2 / 3 -> pageBy(1)
                                        else -> barsVisible = !latestBars
                                    }
                                }
                            }
                        }
                    }) {
                    Box(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 26.dp, vertical = 8.dp)) {
                        AndroidView(factory = { ctx ->
                            TextView(ctx).apply { setTextIsSelectable(true); includeFontPadding = true }
                        }, update = { tv ->
                            if (tv.text?.toString() != displayText) tv.text = displayText
                            tv.setTextColor(fg.toArgb())
                            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.fontSizeSp)
                            tv.setLineSpacing(0f, settings.lineHeight)
                            tv.typeface = if (settings.systemFontCompat) Typeface.DEFAULT else Typeface.SERIF
                            tv.customSelectionActionModeCallback = object : ActionMode.Callback {
                                override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                                    menu.add(0, 1, 0, "摘抄"); return true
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
                }
                AnimatedVisibility(barsVisible, enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()) {
                Row(Modifier.fillMaxWidth().background(bg.copy(alpha = 0.96f))
                    .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(enabled = chapterIndex > 0, onClick = { save(); chapterIndex--; pendingScroll = 0 }) { Text("上一章", color = fg) }
                    Text("${chapterIndex + 1} / ${chs.size} · ${(currentProgress() * 100).toInt()}%", color = fg, fontSize = 13.sp)
                    TextButton(enabled = chapterIndex < chs.lastIndex,
                        onClick = { save(); chapterIndex++; pendingScroll = 0 }) { Text("下一章", color = fg) }
                }
                }
            }
        }
        // 目录：左侧扇形弧度弹出
        val tocProgress by animateFloatAsState(if (showToc) 1f else 0f, tween(280), label = "toc")
        if (tocProgress > 0f && chapters != null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f * tocProgress))
                .clickable { showToc = false })
            val fanShape = GenericShape { size, _ ->
                moveTo(0f, 0f)
                lineTo(size.width * 0.72f, 0f)
                quadraticBezierTo(size.width, size.height / 2, size.width * 0.72f, size.height)
                lineTo(0f, size.height)
                close()
            }
            Column(Modifier.fillMaxHeight().fillMaxWidth(0.82f)
                .offset(x = (-320 * (1 - tocProgress)).dp)
                .clip(fanShape).background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding().navigationBarsPadding().padding(start = 20.dp, end = 56.dp, top = 24.dp, bottom = 24.dp)) {
                Text("目录", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(book.title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                // 章节项沿扇形弧线散开：以当前章为扇心，离当前章越远角度越大、
                // 沿弧线向右推出，文字本身随角度倾斜，不是直列表套弧形背景。
                LazyColumn {
                    itemsIndexed(chapters!!) { i, c ->
                        val rel = (i - chapterIndex).coerceIn(-7, 7)
                        val angle = rel * 2.4f
                        val arcX = (kotlin.math.abs(rel) * kotlin.math.abs(rel) * 1.6f).dp
                        Row(Modifier.fillMaxWidth()
                            .offset(x = arcX)
                            .graphicsLayer {
                                rotationZ = angle
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                            .clickable {
                                save(); chapterIndex = i; pendingScroll = 0; showToc = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(if (i == chapterIndex) "●" else "○", fontSize = 9.sp,
                                color = if (i == chapterIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Text(c.title, maxLines = 1,
                                fontWeight = if (i == chapterIndex) FontWeight.Bold else FontWeight.Normal,
                                color = if (i == chapterIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
    if (showDetail && chapters != null) {
        val chs = chapters!!
        val totalChars = chs.sumOf { it.text.length }
        val mineBm = bookmarks.filter { it.bookId == book.id }.sortedByDescending { it.createdAt }
        val mineEx = excerpts.filter { it.bookId == book.id }.sortedByDescending { it.createdAt }
        AlertDialog(onDismissRequest = { showDetail = false }, title = { Text("详情") }, text = {
            LazyColumn(Modifier.heightIn(max = 560.dp)) {
                item {
                    Text("《${book.title}》· ${book.author} · ${book.format}", fontWeight = FontWeight.SemiBold)
                    Text("阅读进度 ${(currentProgress() * 100).toInt()}% · 第 ${chapterIndex + 1}/${chs.size} 章")
                    Text("全书约 $totalChars 字 · 本章 ${chs[chapterIndex.coerceIn(0, chs.lastIndex)].text.length} 字")
                    Text("本次阅读 ${formatDuration(sessionSeconds)} · 累计阅读 ${formatDuration(totalReadSeconds)}")
                    Spacer(Modifier.height(10.dp))
                    Row {
                        OutlinedButton(onClick = {
                            val ch = chs.getOrNull(chapterIndex)
                            onAddBookmark(Bookmark(UUID.randomUUID().toString(), book.id, chapterIndex, scroll.value,
                                (ch?.title ?: "书签") + " · " + (ch?.text?.take(18) ?: ""), System.currentTimeMillis()))
                        }) { Icon(Icons.Filled.BookmarkBorder, null); Text("加书签") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("书签 ${mineBm.size}", fontWeight = FontWeight.SemiBold)
                    if (mineBm.isEmpty()) Text("还没有书签", fontSize = 13.sp)
                }
                itemsIndexed(mineBm) { _, b ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(b.label, Modifier.weight(1f).clickable {
                            chapterIndex = b.chapterIndex; pendingScroll = b.scrollOffset; showDetail = false
                            scope.launch { scroll.scrollTo(b.scrollOffset) }
                        }.padding(vertical = 8.dp), maxLines = 2, fontSize = 14.sp)
                        TextButton(onClick = { onDeleteBookmark(b) }) { Text("删") }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("摘抄 ${mineEx.size}", fontWeight = FontWeight.SemiBold)
                    if (mineEx.isEmpty()) Text("长按选中文字点「摘抄」保存", fontSize = 13.sp)
                }
                itemsIndexed(mineEx) { _, e ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(e.text, fontSize = 14.sp, maxLines = 4)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(e.chapterTitle, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onDeleteExcerpt(e) }) { Text("删") }
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showDetail = false }) { Text("关闭") } })
    }
    if (showMore) {
        var searchQuery by remember { mutableStateOf("") }
        var locate by remember { mutableFloatStateOf(currentProgress()) }
        val results = remember(searchQuery, chapters) {
            if (searchQuery.isBlank() || chapters == null) emptyList()
            else chapters!!.mapIndexedNotNull { i, c ->
                val idx = c.text.indexOf(searchQuery)
                if (idx < 0) null else i to c.text.substring(maxOf(0, idx - 20),
                    minOf(c.text.length, idx + searchQuery.length + 30)).replace("\n", " ")
            }.take(30)
        }
        AlertDialog(onDismissRequest = { showMore = false }, title = { Text("更多") }, text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
                Text("主题", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("纸色","护眼","夜间").forEach { t ->
                        FilterChip(settings.theme == t, { onSettings(settings.copy(theme = t)) }, label = { Text(t) })
                    }
                }
                Text("繁简转换", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("原文","简体","繁体").forEach { m ->
                        FilterChip(settings.zhMode == m, { onSettings(settings.copy(zhMode = m)) }, label = { Text(m) })
                    }
                }
                Text("字体", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(settings.systemFontCompat, { onSettings(settings.copy(systemFontCompat = true)) },
                        label = { Text("系统字体") })
                    FilterChip(!settings.systemFontCompat, { onSettings(settings.copy(systemFontCompat = false)) },
                        label = { Text("宋体") })
                }
                Text("字号 ${settings.fontSizeSp.toInt()} sp")
                Slider(settings.fontSizeSp, { onSettings(settings.copy(fontSizeSp = it)) }, valueRange = 14f..26f)
                Text("行距 ${"%.1f".format(settings.lineHeight)} 倍")
                Slider(settings.lineHeight, { onSettings(settings.copy(lineHeight = it)) }, valueRange = 1.3f..2.2f)
                Text("段距 ${settings.paragraphSpacing.toInt()} 行")
                Slider(settings.paragraphSpacing, { onSettings(settings.copy(paragraphSpacing = it)) },
                    valueRange = 0f..3f, steps = 2)
                Text("翻页模式", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("滚动","点击翻页").forEach { m ->
                        FilterChip(settings.pageMode == m, { onSettings(settings.copy(pageMode = m)) }, label = { Text(m) })
                    }
                }
                Text("定位 ${(locate * 100).toInt()}%")
                Slider(locate, { locate = it }, valueRange = 0f..1f,
                    onValueChangeFinished = {
                        val total = chapters?.size ?: 1
                        save(); chapterIndex = (locate * total).toInt().coerceIn(0, total - 1)
                        pendingScroll = 0; showMore = false
                    })
                Text("全文搜索", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(searchQuery, { searchQuery = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("输入关键词") }, singleLine = true)
                results.forEach { (i, snippet) ->
                    Text("${chapters!![i].title}：…$snippet…", fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().clickable {
                            save(); chapterIndex = i; pendingScroll = 0; showMore = false
                        }.padding(vertical = 6.dp), maxLines = 2)
                }
                MoreToggle("音量键翻页", settings.volumeKeyPage) { onSettings(settings.copy(volumeKeyPage = it)) }
                MoreToggle("屏幕常亮", settings.keepScreenOn) { onSettings(settings.copy(keepScreenOn = it)) }
                MoreToggle("显示时间电量", settings.showTimeBattery) { onSettings(settings.copy(showTimeBattery = it)) }
                MoreToggle("沉浸式", settings.immersive) { onSettings(settings.copy(immersive = it)) }
                MoreToggle("点击翻页动画", settings.clickAnim) { onSettings(settings.copy(clickAnim = it)) }
                MoreToggle("下拉书签", settings.pullBookmark) { onSettings(settings.copy(pullBookmark = it)) }
                MoreToggle("全屏点击下一页", settings.fullscreenNext) { onSettings(settings.copy(fullscreenNext = it)) }
                MoreToggle("背景跟随滚动", settings.bgFollow) { onSettings(settings.copy(bgFollow = it)) }
                Text("背景图遮罩 ${"%.2f".format(settings.bgMask)}")
                Slider(settings.bgMask, { onSettings(settings.copy(bgMask = it)) }, valueRange = 0f..0.9f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickBg.launch(arrayOf("image/*")) }) { Text("选背景图") }
                    if (settings.bgImagePath.isNotBlank())
                        OutlinedButton(onClick = { onSettings(settings.copy(bgImagePath = "")) }) { Text("清除背景") }
                }
                MoreToggle("显示状态栏", settings.showStatusBar) { onSettings(settings.copy(showStatusBar = it)) }
                MoreToggle("显示导航栏", settings.showNavBar) { onSettings(settings.copy(showNavBar = it)) }
                MoreToggle("锁定竖屏", settings.lockPortrait) { onSettings(settings.copy(lockPortrait = it)) }
            }
        }, confirmButton = { TextButton(onClick = { showMore = false }) { Text("关闭") } })
    }
}
@Composable
private fun MoreToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}
private fun batteryPercent(context: Context): Int {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (level >= 0 && scale > 0) level * 100 / scale else 0
}
