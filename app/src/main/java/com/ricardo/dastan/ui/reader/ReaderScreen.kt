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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.hypot
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ricardo.dastan.VolumeKeyHandler
import com.ricardo.dastan.data.*
import com.ricardo.dastan.ui.profile.formatDuration
import com.ricardo.dastan.ui.components.SideChapterDrawer
import com.ricardo.dastan.ui.components.FrostedGlass
import com.ricardo.dastan.ui.components.frostedGlass
import com.ricardo.dastan.ui.components.AppleDialog
import com.ricardo.dastan.ui.components.AppleSlider
import com.ricardo.dastan.ui.components.AppleSwitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
/**
 * 阅读页：目录侧边抽屉弹出、详情、更多（主题/字体/字号/行段/翻页/定位/搜索/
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
                 onMarkFinished: () -> Unit, onBack: () -> Unit,
                 initialBookmark: Bookmark? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chapters by remember(book.id) { mutableStateOf<List<Chapter>?>(null) }
    var chapterIndex by remember(book.id, initialBookmark?.id) {
        mutableIntStateOf(initialBookmark?.chapterIndex ?: book.chapterIndex)
    }
    var showToc by remember { mutableStateOf(false) }
    var showDetail by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var editingExcerpt by remember { mutableStateOf<Excerpt?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var viewportHeight by remember { mutableIntStateOf(0) }
    BackHandler(enabled = showToc || showDetail || showMore) {
        showToc = false; showDetail = false; showMore = false
    }
    var pendingScroll by remember(book.id, initialBookmark?.id) {
        mutableIntStateOf(initialBookmark?.scrollOffset ?: book.scrollOffset)
    }
    var restored by remember(book.id) { mutableStateOf(false) }
    var sessionSeconds by remember(book.id) { mutableLongStateOf(0L) }
    var readingActive by remember(book.id) { mutableStateOf(true) }
    var clock by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    val tocListState = rememberLazyListState()
    LaunchedEffect(showToc) {
        if (showToc) tocListState.scrollToItem((chapterIndex - 1).coerceAtLeast(0))
    }
    LaunchedEffect(book.id) {
        val parsed = withContext(Dispatchers.IO) {
            runCatching { BookParser.parse(context, book) }
                .getOrElse { listOf(Chapter("解析失败", "这本书解析失败：${it.message}")) }
        }.ifEmpty { listOf(Chapter("正文", "这本书没有可显示的正文。")) }
        chapters = parsed
        chapterIndex = chapterIndex.coerceIn(0, (parsed.size - 1).coerceAtLeast(0))
    }
    LaunchedEffect(chapters, chapterIndex) {
        val parsed = chapters
        if (parsed != null) {
            restored = false
            val target = pendingScroll.coerceAtLeast(0)
            // 章正文第一次布局完成前 maxValue 还是 0，直接 scrollTo 会把续读位置吞掉。
            // 等正文真正撑开滚动区域后再恢复上次读到的位置。
            if (target > 0) {
                withTimeoutOrNull(1600) {
                    snapshotFlow { scroll.maxValue }.first { it > 0 }
                }
            }
            scroll.scrollTo(target.coerceIn(0, scroll.maxValue))
            pendingScroll = 0
            restored = true
        }
    }
    var unreported by remember(book.id) { mutableLongStateOf(0L) }
    LaunchedEffect(book.id, readingActive) {
        if (!readingActive) return@LaunchedEffect
        while (true) {
            delay(1000); unreported += 1; sessionSeconds += 1
            clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            if (unreported >= 10) { onReadSeconds(unreported); unreported = 0 }
        }
    }
    fun currentProgress(): Float {
        val total = chapters?.size?.takeIf { it > 0 } ?: return book.progress
        val frac = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
        return ((chapterIndex + frac) / total).coerceIn(0f, 1f)
    }
    fun save() = onSaveProgress(chapterIndex, scroll.value, currentProgress())
    fun pageBy(dir: Int) {
        scope.launch {
            val step = (viewportHeight * 0.9f).toInt().coerceAtLeast(1)
            val target = (scroll.value + dir * step).coerceIn(0, scroll.maxValue)
            if (target == scroll.value && dir > 0 && chapters != null && chapterIndex < chapters!!.lastIndex) {
                save(); chapterIndex++; pendingScroll = 0
            } else if (settings.clickAnim) scroll.animateScrollTo(target)
            else scroll.scrollTo(target)
        }
    }
    // 读完一章自动接下一章（依布拉音 2026-12-26）：
    // 滚到章末并停留片刻、或在章末继续上滑（短章一屏读完也适用），自动进入下一章；
    // 最后一章读完自动标记读完。每章只触发一次，进新章后重置。
    var chapterAdvanced by remember(book.id) { mutableStateOf(false) }
    var scrolledThisChapter by remember(book.id) { mutableStateOf(false) }
    var endOverscroll by remember(book.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(chapterIndex) {
        chapterAdvanced = false; scrolledThisChapter = false; endOverscroll = 0f
    }
    fun advanceChapter() {
        val chs = chapters ?: return
        if (chapterAdvanced || showToc || showDetail || showMore) return
        chapterAdvanced = true
        save()
        if (chapterIndex < chs.lastIndex) {
            chapterIndex++; pendingScroll = 0
        } else if (!book.finished) {
            onMarkFinished()
        }
    }
    LaunchedEffect(restored, chapterIndex, chapters) {
        if (!restored || chapters == null) return@LaunchedEffect
        var firstValue: Int? = null
        snapshotFlow { scroll.value to scroll.maxValue }.collectLatest { (value, max) ->
            if (firstValue == null) firstValue = value
            if (scroll.isScrollInProgress || value != firstValue) scrolledThisChapter = true
            // 恢复位置恰在章末时不自动跳章，必须是本章内亲自滚到章末
            if (scrolledThisChapter && max > 0 && value >= max - 4) {
                delay(500)
                if (scroll.value >= scroll.maxValue - 4) advanceChapter()
            }
        }
    }
    // 阅读中滚动时做防抖自动保存，不用等到退出才记录；进程被系统回收也能续读。
    LaunchedEffect(restored, book.id) {
        if (!restored) return@LaunchedEffect
        snapshotFlow { scroll.value }.collectLatest {
            delay(650)
            if (chapters != null) save()
        }
    }
    // 系统级开关：常亮/导航栏/锁竖屏，离开恢复。
    // 状态栏写死：打开书就不显示，不受设置开关影响；只有用户从顶部边缘拉下时
    // 系统才临时显示（BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE），松手自动再隐藏。
    // 这与点击呼出底部栏、滑动藏底部栏互不干扰：底部栏只由 barsVisible 控制，
    // 这里从不因 barsVisible 变化去显示状态栏；顶部边缘滑动位移大，也不会被
    // 正文单击观察器误判为点击（超过 touchSlop）。
    val activity = context as? Activity
    fun hideReaderStatusBar() {
        val window = activity?.window ?: return
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }
    DisposableEffect(settings.keepScreenOn, settings.immersive,
        settings.showNavBar, settings.lockPortrait, settings.theme, settings.showStatusBar) {
        val window = activity?.window
        if (settings.keepScreenOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (settings.lockPortrait) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (window != null) {
            // 内容铺到状态栏区域下，状态栏临时拉下时是覆盖显示，书页不跳动
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (settings.showStatusBar && !settings.immersive)
                WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.statusBars())
            else hideReaderStatusBar()
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.isAppearanceLightStatusBars = settings.theme != "夜间"
            controller.isAppearanceLightNavigationBars = settings.theme != "夜间"
            val hideNav = settings.immersive || !settings.showNavBar
            if (hideNav) controller.hide(WindowInsetsCompat.Type.navigationBars())
            else controller.show(WindowInsetsCompat.Type.navigationBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    // 详情/更多弹窗关闭后重新隐藏状态栏（弹窗窗口可能把它带出来）
    LaunchedEffect(showDetail, showMore) {
        if (!showDetail && !showMore && !settings.showStatusBar) hideReaderStatusBar()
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
    // 退到后台/锁屏前再保存一次，覆盖“刚滚完就切走”的情况。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, book.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) readingActive = true
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                readingActive = false
                save()
                if (unreported > 0) { onReadSeconds(unreported); unreported = 0 }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 内置阅读主题（依布拉音截图）：名称 -> 背景 to 文字
    val readerThemes = mapOf(
        "日间" to (Color(0xFFFFFFFF) to Color(0xFF222222)),
        "夜间" to (Color(0xFF161210) to Color(0xFFF3EBDD)),
        "纸色" to (Color(0xFFF9F6F0) to Color(0xFF2B2620)),
        "漫绿" to (Color(0xFFDCE8D0) to Color(0xFF2E3B2A)),
        "书卷" to (Color(0xFFF3E9D2) to Color(0xFF3B2F23)),
        "绿峥" to (Color(0xFFC9D8BE) to Color(0xFF2A3826)),
        "护眼" to (Color(0xFFE3EBD8) to Color(0xFF2B2620)),
        "墨色" to (Color(0xFF1C1E22) to Color(0xFFE8E6DF)),
        "花开" to (Color(0xFFF7E3E0) to Color(0xFF4A2F33)),
        "羊皮纸" to (Color(0xFFEAD9B0) to Color(0xFF43331F)),
        "护眼之王" to (Color(0xFFC7DDB8) to Color(0xFF24351F)),
        "仿微信" to (Color(0xFFEDEDED) to Color(0xFF191919)),
        "竹" to (Color(0xFFD8E4C8) to Color(0xFF2F3D2A)),
    )
    val night = settings.theme in listOf("夜间", "墨色")
    val bg = readerThemes[settings.theme]?.first ?: Color(0xFFF9F6F0)
    val fg = readerThemes[settings.theme]?.second ?: Color(0xFF2B2620)
    val accent = if (night) com.ricardo.dastan.ui.theme.DastanPalette.Lavender
                 else com.ricardo.dastan.ui.theme.DastanPalette.LavenderDeep
    val panelBg = if (night) com.ricardo.dastan.ui.theme.DastanPalette.DarkSurface else bg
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
    val latestAdvance by rememberUpdatedState { advanceChapter() }
    val pullConnection = remember(settings.pullBookmark) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // 已在章末还继续上滑：累积超过阈值自动接下一章（短章 maxValue=0 也适用）
                if (available.y < 0 && scroll.value >= scroll.maxValue - 4) {
                    endOverscroll += -available.y
                    if (endOverscroll > 160f) { endOverscroll = 0f; latestAdvance() }
                } else if (available.y > 0) endOverscroll = 0f
                return Offset.Zero
            }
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
                // 顶部只保留章节标题；目录从左下角进度圆进入，侧边抽屉弹出。
                Text(
                    text = ZhConvert.convert(ch.title, settings.zhMode),
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                    lineHeight = 27.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.fillMaxWidth().padding(
                        start = settings.horizontalMarginDp.coerceIn(12f, 48f).dp,
                        end = settings.horizontalMarginDp.coerceIn(12f, 48f).dp, top = 32.dp, bottom = 6.dp),
                )
                val displayText = remember(ch.text, settings.paragraphSpacing, settings.zhMode) {
                    val converted = ZhConvert.convert(ch.text, settings.zhMode)
                    val extra = "\n".repeat(settings.paragraphSpacing.toInt().coerceIn(0, 3))
                    if (extra.isEmpty()) converted else converted.replace("\n\n", "\n\n$extra")
                }
                // 正文是可选中 TextView(AndroidView)，会消费触摸；
                // 在 Initial 阶段只观察、不消费，选字/滚动照常，短促小位移用于翻页。
                val latestSettings by rememberUpdatedState(settings)
                val latestShowToc by rememberUpdatedState(showToc)
                Box(Modifier.weight(1f).onSizeChanged { viewportHeight = it.height }.nestedScroll(pullConnection)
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
                                if (isTap && !latestShowToc) {
                                    val s = latestSettings
                                    when {
                                        s.fullscreenNext -> pageBy(1)
                                        s.pageMode == "点击翻页" && upPos.x < size.width / 3 -> pageBy(-1)
                                        s.pageMode == "点击翻页" && upPos.x > size.width * 2 / 3 -> pageBy(1)
                                    }
                                }
                            }
                        }
                    }) {
                    Box(Modifier.fillMaxSize().verticalScroll(scroll).padding(
                        horizontal = settings.horizontalMarginDp.coerceIn(12f, 48f).dp, vertical = 8.dp)) {
                        AndroidView(factory = { ctx ->
                            TextView(ctx).apply { setTextIsSelectable(true); includeFontPadding = true }
                        }, update = { tv ->
                            if (tv.text?.toString() != displayText) tv.text = displayText
                            val textStyle = ReaderTextStyle(fg.toArgb(), settings.fontSizeSp,
                                settings.lineHeight, settings.systemFontCompat)
                            if (tv.tag != textStyle) {
                                tv.setTextColor(textStyle.color)
                                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textStyle.size)
                                tv.setLineSpacing(0f, textStyle.lineHeight)
                                tv.typeface = if (textStyle.systemFont) Typeface.DEFAULT else Typeface.SERIF
                                tv.tag = textStyle
                            }
                            tv.customSelectionActionModeCallback = object : ActionMode.Callback {
                                override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                                    menu.add(0, 1, 0, "摘抄")
                                    menu.add(0, 2, 1, "写笔记")
                                    return true
                                }
                                override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = false
                                override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                                    if (item.itemId == 1 || item.itemId == 2) {
                                        val s = tv.selectionStart; val e = tv.selectionEnd
                                        if (s in 0 until e && e <= tv.text.length) {
                                            val sel = tv.text.substring(s, e).trim()
                                            if (sel.isNotBlank()) {
                                                val excerpt = Excerpt(UUID.randomUUID().toString(), book.id,
                                                    book.title, ch.title, sel, System.currentTimeMillis())
                                                if (item.itemId == 2) {
                                                    noteDraft = ""; editingExcerpt = excerpt
                                                } else onSaveExcerpt(excerpt)
                                            }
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
                ReaderControlBar(
                    chapterIndex = chapterIndex,
                    total = chs.size,
                    progress = currentProgress(),
                    accent = accent,
                    fg = fg,
                    bg = bg,
                    clock = clock,
                    battery = remember(clock) { batteryPercent(context) },
                    showTimeBattery = settings.showTimeBattery,
                    onBack = { save(); onBack() },
                    onMore = { showMore = true },
                    onToggleToc = { showToc = !showToc },
                )
            }
        }
        // 目录：正常目录式侧边抽屉，从左边缘滑入（替换扇形目录）。
        chapters?.let { chs ->
            SideChapterDrawer(
                visible = showToc,
                bookTitle = book.title,
                chapterTitles = chs.mapIndexed { i, c ->
                    ZhConvert.convert(c.title.ifBlank { "第 ${i + 1} 章" }, settings.zhMode)
                },
                currentIndex = chapterIndex.coerceIn(0, (chs.size - 1).coerceAtLeast(0)),
                listState = tocListState,
                onChapterClick = { i -> save(); chapterIndex = i; pendingScroll = 0; showToc = false },
                onClose = { showToc = false },
            )
        }
    }
    editingExcerpt?.let { excerpt ->
        AppleDialog(
            onDismissRequest = { editingExcerpt = null },
            title = { Text("阅读笔记", fontFamily = FontFamily.Serif) },
            text = {
                Column {
                    Text(excerpt.text.take(160), maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(noteDraft, { noteDraft = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("记下此刻的想法") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(enabled = noteDraft.isNotBlank(), onClick = {
                    onSaveExcerpt(excerpt.copy(note = noteDraft.trim()))
                    editingExcerpt = null
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editingExcerpt = null }) { Text("取消") } },
        )
    }
    if (showDetail && chapters != null) {
        val chs = chapters!!
        val totalChars = remember(chs) { chs.sumOf { it.text.length } }
        val mineBm = bookmarks.filter { it.bookId == book.id }.sortedByDescending { it.createdAt }
        val mineEx = excerpts.filter { it.bookId == book.id }.sortedByDescending { it.createdAt }
        AppleDialog(onDismissRequest = { showDetail = false }, title = { Text("详情") }, text = {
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
                        if (e.note.isNotBlank()) Text(e.note, fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(e.chapterTitle, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            TextButton(onClick = { noteDraft = e.note; editingExcerpt = e }) { Text("笔记") }
                            TextButton(onClick = { onDeleteExcerpt(e) }) { Text("删") }
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showDetail = false }) { Text("关闭") } })
    }
    run {
        var showSliderSettings by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var locate by remember { mutableFloatStateOf(currentProgress()) }
        LaunchedEffect(showMore) { if (showMore) locate = currentProgress() }
        val results = remember(searchQuery, chapters) {
            if (searchQuery.isBlank() || chapters == null) emptyList()
            else chapters!!.mapIndexedNotNull { i, c ->
                val idx = c.text.indexOf(searchQuery)
                if (idx < 0) null else i to c.text.substring(maxOf(0, idx - 20),
                    minOf(c.text.length, idx + searchQuery.length + 30)).replace("\n", " ")
            }.take(30)
        }
        AnimatedVisibility(visible = showMore,
            enter = fadeIn(tween(180)) + slideInHorizontally(tween(280)) { it },
            exit = fadeOut(tween(160)) + slideOutHorizontally(tween(240)) { it }) {
          Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable { showMore = false; showSliderSettings = false })
            Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.88f).widthIn(max = 360.dp)
                .frostedGlass(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp), elevation = 16.dp)
                .statusBarsPadding().navigationBarsPadding()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSliderSettings) TextButton(onClick = { showSliderSettings = false }) { Text("‹ 返回") }
                Text(if (showSliderSettings) "滑条设置" else "阅读设置", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif)
                IconButton(onClick = { showMore = false; showSliderSettings = false }) { Icon(Icons.Outlined.Close, contentDescription = "关闭阅读设置") }
              }
              Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
              if (showSliderSettings) {
                // 滑条单独成页，避免在设置列表滚动时误调（依布拉音 2026-12-28）
                Text("排版", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { showSliderSettings = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("滑条设置（字号·行距·段距·页边距·定位·遮罩）›")
                }
                Spacer(Modifier.height(10.dp))
                Text("定位 ${(locate * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                AppleSlider(locate, { locate = it }, valueRange = 0f..1f,
                    onValueChangeFinished = {
                        val total = chapters?.size ?: 1
                        save(); chapterIndex = (locate * total).toInt().coerceIn(0, total - 1)
                        pendingScroll = 0; showMore = false; showSliderSettings = false
                    })
                Spacer(Modifier.height(10.dp))
                Text("背景图遮罩 ${"%.2f".format(settings.bgMask)}", fontWeight = FontWeight.SemiBold)
                AppleSlider(settings.bgMask, { onSettings(settings.copy(bgMask = it)) }, valueRange = 0f..0.9f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickBg.launch(arrayOf("image/*")) }) { Text("选背景图") }
                    if (settings.bgImagePath.isNotBlank())
                        OutlinedButton(onClick = { onSettings(settings.copy(bgImagePath = "")) }) { Text("清除背景") }
                }
              } else {
                // 原先常驻在底栏的翻章/详情/读完入口收进“更多”，不删除功能。
                Text("阅读操作", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showMore = false; showDetail = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    ) { Text("详情") }
                    OutlinedButton(
                        onClick = { showMore = false; showToc = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    ) { Text("目录") }
                    OutlinedButton(
                        onClick = { save(); onMarkFinished(); showMore = false },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    ) { Text(if (book.finished) "已读完" else "标记读完") }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Text("主题", fontWeight = FontWeight.SemiBold)
                listOf("日间","夜间","纸色","漫绿","书卷","绿峥","护眼","墨色","花开","羊皮纸","护眼之王","仿微信","竹")
                    .chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { t ->
                                FilterChip(settings.theme == t, { onSettings(settings.copy(theme = t)) }, label = { Text(t) })
                            }
                        }
                    }
                Text("外观", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("跟随系统","浅色","深色").forEach { m ->
                        FilterChip(settings.themeMode == m, { onSettings(settings.copy(themeMode = m)) }, label = { Text(m) })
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
                AppleSlider(settings.fontSizeSp, { onSettings(settings.copy(fontSizeSp = it)) }, valueRange = 14f..26f)
                Text("行距 ${"%.1f".format(settings.lineHeight)} 倍")
                AppleSlider(settings.lineHeight, { onSettings(settings.copy(lineHeight = it)) }, valueRange = 1.3f..2.2f)
                Text("段距 ${settings.paragraphSpacing.toInt()} 行")
                AppleSlider(settings.paragraphSpacing, { onSettings(settings.copy(paragraphSpacing = it)) },
                    valueRange = 0f..3f, steps = 2)
                Text("页边距 ${settings.horizontalMarginDp.toInt()} dp")
                AppleSlider(settings.horizontalMarginDp, { onSettings(settings.copy(horizontalMarginDp = it)) },
                    valueRange = 12f..48f)
                Text("翻页模式", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("滚动","点击翻页").forEach { m ->
                        FilterChip(settings.pageMode == m, { onSettings(settings.copy(pageMode = m)) }, label = { Text(m) })
                    }
                }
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
                MoreToggle("点击动画", settings.clickAnim) { onSettings(settings.copy(clickAnim = it)) }
                MoreToggle("下拉书签", settings.pullBookmark) { onSettings(settings.copy(pullBookmark = it)) }
                MoreToggle("全屏下一页", settings.fullscreenNext) { onSettings(settings.copy(fullscreenNext = it)) }
                MoreToggle("背景跟随", settings.bgFollow) { onSettings(settings.copy(bgFollow = it)) }
                MoreToggle("状态栏", settings.showStatusBar) { onSettings(settings.copy(showStatusBar = it)) }
                MoreToggle("导航栏", settings.showNavBar) { onSettings(settings.copy(showNavBar = it)) }
                MoreToggle("锁定竖屏", settings.lockPortrait) { onSettings(settings.copy(lockPortrait = it)) }
              }
            }
            }
            }
          }
        }
    }
}

/** 阅读页底部（依布拉音 2026-12-27）：
 *  左下角进度圆（原长条进度改成圆，功能不变：点按打开目录，环上显示进度、圆心显示百分比）；
 *  右下角设置圆钮同尺寸同水平线；无返回按钮，用手机返回。黑白玻璃。 */
@Composable
private fun ReaderControlBar(
    chapterIndex: Int,
    total: Int,
    progress: Float,
    accent: Color,
    fg: Color,
    bg: Color,
    clock: String,
    battery: Int,
    showTimeBattery: Boolean,
    onBack: () -> Unit,
    onMore: () -> Unit,
    onToggleToc: () -> Unit,
) {
    val glassFg = FrostedGlass.onGlass
    val ringColor = FrostedGlass.accent // Canvas 绘制 lambda 非 @Composable，先在组合期取好
    val fraction = progress.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(fraction, tween(350), label = "progressRing")
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左下角：进度圆（点开目录），与右下设置同尺寸同水平线
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp)
                    .frostedGlass(CircleShape, elevation = 12.dp)
                    .clickable { onToggleToc() },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(52.dp)) {
                    val stroke = 3.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = glassFg.copy(alpha = 0.14f),
                        startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (animatedFraction > 0f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f, sweepAngle = 360f * animatedFraction, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${(fraction * 100).toInt()}%",
                        color = glassFg.copy(alpha = 0.92f),
                        fontSize = 14.sp, lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("${chapterIndex + 1} / $total", color = glassFg.copy(alpha = 0.6f),
                        fontSize = 9.sp, lineHeight = 11.sp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (showTimeBattery) {
            Text("$clock · $battery%", color = fg.copy(alpha = 0.55f), fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp))
            Spacer(Modifier.weight(1f))
        }
        // 右下角：设置
        Box(
            Modifier.size(64.dp)
                .frostedGlass(CircleShape, elevation = 12.dp)
                .clickable { onMore() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = "阅读设置",
                tint = glassFg.copy(alpha = 0.88f), modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun MoreToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        AppleSwitch(checked, onChange)
    }
}
private fun batteryPercent(context: Context): Int {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (level >= 0 && scale > 0) level * 100 / scale else 0
}

private data class ReaderTextStyle(
    val color: Int, val size: Float, val lineHeight: Float, val systemFont: Boolean,
)
