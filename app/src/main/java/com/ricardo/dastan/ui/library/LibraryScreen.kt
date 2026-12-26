package com.ricardo.dastan.ui.library

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ricardo.dastan.data.Book
import com.ricardo.dastan.ui.components.FrostedGlass
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 藏书（第二页重设计）：暖白极简图书馆。
 * 标题藏书 / PERSONAL ARCHIVE、搜索与历史、COLLECTION / REGION 筛选排序，
 * 中部 Canvas 立体书架（真实封面、书脊厚度、透视错落、拖动惯性、点击选中），
 * 下方选中书信息与确认进入阅读（点书不误触打开）。
 * 注：book3d / Filament 仍是接口占位，未接入；此处为现有架构的 Canvas 立体实现，非真 3D 引擎。
 * 保留添加、删除、搜索、分类（格式/状态）、排序、详情状态与原有数据。
 */
@Composable
fun LibraryScreen(books: List<Book>, onImport: () -> Unit, onOpen: (Book) -> Unit, onDelete: (Book) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var listMode by remember { mutableStateOf(false) }
    var sortByRecent by remember { mutableStateOf(true) }
    var formatFilter by remember { mutableStateOf("全部") }   // 全部 / TXT / EPUB
    var statusFilter by remember { mutableStateOf("全部") }   // 全部 / 在读 / 读完
    var toDelete by remember { mutableStateOf<Book?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(loadHistory(context)) }

    val shown = books.filter { b ->
        (query.isBlank() || b.title.contains(query, true) || b.author.contains(query, true)) &&
            (formatFilter == "全部" || b.format.equals(formatFilter, true)) &&
            when (statusFilter) {
                "在读" -> !b.finished && b.progress > 0f
                "读完" -> b.finished
                else -> true
            }
    }.let { if (sortByRecent) it.sortedByDescending { b -> b.lastReadAt } else it.sortedBy { b -> b.title } }

    val dark = isSystemInDarkTheme() // 暖白/深色跟随系统，封面不变色
    val pageBg = if (dark) Color(0xFF161311) else Color(0xFFFAF6EE)
    val ink = if (dark) Color(0xFFEDE6DA) else Color(0xFF2B2620)
    val muted = ink.copy(alpha = 0.55f)

    // 书架连续位置（拖动/惯性），选中 = 最近整数
    val pos = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(shown.map { it.id }) {
        pos.snapTo(pos.value.coerceIn(0f, maxOf(0, shown.lastIndex).toFloat()))
    }
    val selectedIndex = pos.value.roundToInt().coerceIn(0, maxOf(0, shown.lastIndex))
    val selected = shown.getOrNull(selectedIndex)

    fun rememberSearch(q: String) {
        val s = q.trim()
        if (s.isEmpty()) return
        history = (listOf(s) + history.filter { it != s }).take(8)
        saveHistory(context, history)
    }
    fun goTo(index: Int) {
        if (shown.isEmpty()) return
        scope.launch {
            pos.animateTo(
                index.coerceIn(0, shown.lastIndex).toFloat(),
                tween(420, easing = CubicBezierEasing(0.22f, 0.61f, 0.21f, 1f)),
            )
        }
    }

    Column(Modifier.fillMaxSize().background(pageBg)) {
        // 标题区
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("藏书", fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Serif, color = ink)
                Text("PERSONAL ARCHIVE", fontSize = 10.sp, letterSpacing = 3.sp, color = muted)
            }
            IconButton(onClick = { showHistory = !showHistory }) {
                Icon(Icons.Outlined.History, "搜索历史", tint = muted, modifier = Modifier.size(21.dp))
            }
            IconButton(onClick = { listMode = !listMode }) {
                Icon(
                    if (listMode) Icons.Outlined.ViewModule else Icons.Outlined.ViewList,
                    contentDescription = if (listMode) "切换为书架" else "切换为列表",
                    tint = muted, modifier = Modifier.size(21.dp),
                )
            }
            IconButton(onClick = onImport) {
                Icon(Icons.Outlined.Add, "导入 TXT / EPUB", tint = ink, modifier = Modifier.size(24.dp))
            }
        }

        // 搜索
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(50))
                .background(if (dark) Color(0xFF221E1A) else Color(0xFFF1EADD))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(color = ink, fontSize = 14.sp),
                cursorBrush = SolidColor(FrostedGlass.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { rememberSearch(query); showHistory = false }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                        if (query.isEmpty()) Text("搜索书名或作者", color = muted.copy(alpha = 0.7f), fontSize = 14.sp)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Close, "清除搜索", tint = muted, modifier = Modifier.size(16.dp))
                }
            }
        }
        if (showHistory) {
            if (history.isEmpty()) {
                Text("暂无搜索历史", color = muted, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    history.take(4).forEach { h ->
                        FilterChip(
                            selected = query == h,
                            onClick = { query = h; showHistory = false },
                            label = { Text(h, fontSize = 12.sp, maxLines = 1) },
                        )
                    }
                }
            }
        }

        // COLLECTION / REGION：分类筛选与排序，真实影响书架
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("COLLECTION", fontSize = 10.sp, letterSpacing = 2.sp, color = muted)
                Text("${shown.size} / ${books.size} 册", fontSize = 12.sp, color = ink)
            }
            Spacer(Modifier.weight(1f))
            listOf("全部", "TXT", "EPUB").forEach { f ->
                FilterChip(
                    selected = formatFilter == f,
                    onClick = { formatFilter = f },
                    label = { Text(f, fontSize = 12.sp) },
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("REGION", fontSize = 10.sp, letterSpacing = 2.sp, color = muted)
            Spacer(Modifier.width(10.dp))
            listOf("全部", "在读", "读完").forEach { s ->
                FilterChip(
                    selected = statusFilter == s,
                    onClick = { statusFilter = s },
                    label = { Text(s, fontSize = 12.sp) },
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { sortByRecent = !sortByRecent },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                Icon(Icons.Outlined.Sort, null, tint = muted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (sortByRecent) "最近阅读" else "书名", fontSize = 12.sp, color = muted)
            }
        }

        when {
            books.isEmpty() -> EmptyLibrary("还没有藏书。\n点右上角 + 导入 TXT 或 EPUB。", muted)
            shown.isEmpty() -> EmptyLibrary("没有找到匹配的书。换个搜索或筛选试试。", muted)
            listMode -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            ) {
                items(shown, key = { it.id }) { b ->
                    LibraryListRow(b, ink, muted, { onOpen(b) }, { toDelete = b })
                }
            }
            else -> {
                // 立体书架
                Shelf3D(
                    books = shown,
                    pos = pos.value,
                    dark = dark,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onDrag = { deltaPx, slotPx ->
                        scope.launch {
                            pos.snapTo((pos.value - deltaPx / slotPx)
                                .coerceIn(0f, shown.lastIndex.toFloat()))
                        }
                    },
                    onDragEnd = { velocityPx, slotPx ->
                        val target = (pos.value - velocityPx / slotPx * 0.18f)
                            .roundToInt().coerceIn(0, shown.lastIndex)
                        goTo(target)
                    },
                    onSelect = { if (it == selectedIndex && abs(pos.value - it) < 0.05f) onOpen(shown[it]) else goTo(it) },
                )
                // 选中书信息 + 上下册 + 确认进入
                selected?.let { b ->
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "%02d / %02d".format(selectedIndex + 1, shown.size),
                            fontSize = 11.sp, letterSpacing = 2.sp, color = muted,
                        )
                        Text(
                            b.title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Serif, color = ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        val meta = listOfNotNull(
                            b.author.takeIf { it.isNotBlank() },
                            b.format.takeIf { it.isNotBlank() },
                            when {
                                b.finished -> "已读完"
                                b.progress > 0f -> "读到 ${(b.progress.coerceIn(0f, 1f) * 100).toInt()}%"
                                else -> "未开始"
                            },
                        ).joinToString(" · ")
                        Text(meta, fontSize = 12.sp, color = muted, modifier = Modifier.padding(top = 3.dp))
                        Row(
                            Modifier.padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            IconButton(
                                onClick = { goTo(selectedIndex - 1) },
                                enabled = selectedIndex > 0,
                                modifier = Modifier.size(40.dp).clip(CircleShape)
                                    .background(if (dark) Color(0xFF221E1A) else Color(0xFFF1EADD)),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "上一册", tint = ink,
                                    modifier = Modifier.size(18.dp))
                            }
                            Button(
                                onClick = { onOpen(b) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dark) Color(0xFFEDE6DA) else Color(0xFF2B2620),
                                    contentColor = if (dark) Color(0xFF2B2620) else Color(0xFFFAF6EE),
                                ),
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 30.dp, vertical = 12.dp),
                            ) { Text("进入阅读", fontSize = 14.sp) }
                            IconButton(
                                onClick = { goTo(selectedIndex + 1) },
                                enabled = selectedIndex < shown.lastIndex,
                                modifier = Modifier.size(40.dp).clip(CircleShape)
                                    .background(if (dark) Color(0xFF221E1A) else Color(0xFFF1EADD)),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, "下一册", tint = ink,
                                    modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { toDelete = b }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Outlined.Delete, "删除《${b.title}》",
                                    tint = muted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { b ->
        AlertDialog(
            containerColor = FrostedGlass.dialogContainer,
            titleContentColor = FrostedGlass.onGlass,
            textContentColor = FrostedGlass.onGlass,
            onDismissRequest = { toDelete = null },
            title = { Text("删除《${b.title}》？") },
            text = { Text("会同时删除应用内的书籍文件、封面和书签。") },
            confirmButton = { TextButton(onClick = { onDelete(b); toDelete = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } },
        )
    }
}

/**
 * Canvas 立体书架：封面 + 书脊厚度 + 透视旋转 + 高低错落，
 * 拖动浏览带惯性吸附，点击选中突出（不直接打开，防误触）。
 */
@Composable
private fun Shelf3D(
    books: List<Book>,
    pos: Float,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onDrag: (deltaPx: Float, slotPx: Float) -> Unit,
    onDragEnd: (velocityPx: Float, slotPx: Float) -> Unit,
    onSelect: (Int) -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val slotDp = 132.dp
        val slotPx = with(density) { slotDp.toPx() }
        val centerX = maxWidth / 2
        val tracker = remember { VelocityTracker() }
        Box(
            Modifier.fillMaxSize().pointerInput(books.size) {
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        onDragEnd(tracker.calculateVelocity().x, slotPx)
                    },
                    onDragCancel = { onDragEnd(0f, slotPx) },
                ) { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    onDrag(dragAmount, slotPx)
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            // 书架板 + 地面阴影
            Canvas(Modifier.fillMaxSize()) {
                val shelfY = size.height * 0.78f
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            if (dark) Color(0xFF3A332B) else Color(0xFFD9C9AE),
                            if (dark) Color(0xFF241F1A) else Color(0xFFBFA987),
                        )
                    ),
                    topLeft = Offset(size.width * 0.06f, shelfY),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.88f, 10.dp.toPx()),
                )
                drawOval(
                    color = Color.Black.copy(alpha = if (dark) 0.35f else 0.14f),
                    topLeft = Offset(size.width * 0.30f, shelfY + 14.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.40f, 16.dp.toPx()),
                )
            }
            books.forEachIndexed { index, b ->
                val delta = index - pos
                if (abs(delta) > 3.2f) return@forEachIndexed
                val ad = abs(delta)
                val scale = 1f - 0.15f * ad
                val thickness = 12f + (abs(b.title.hashCode()) % 14) // 书脊厚度错落
                Box(
                    Modifier
                        .zIndex(10f - ad)
                        .offset(
                            x = centerX - 66.dp + slotDp * delta,
                            y = (-22).dp + (ad * ad * 9).dp,
                        )
                        .graphicsLayer {
                            rotationY = (-30f * delta).coerceIn(-42f, 42f)
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - 0.18f * ad).coerceIn(0.35f, 1f)
                            cameraDistance = 14f * density.density
                        }
                        .clickable { onSelect(index) },
                ) {
                    Row(
                        Modifier.shadow(
                            elevation = if (ad < 0.5f) 18.dp else 8.dp,
                            shape = RoundedCornerShape(3.dp),
                            clip = false,
                        )
                    ) {
                        // 书脊（厚度面）
                        Box(
                            Modifier.width(thickness.dp).height(176.dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(b.coverColor).copy(alpha = 1f),
                                            Color.Black.copy(alpha = 0.28f),
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                b.title.take(8),
                                color = Color(0xFFF7F0E1).copy(alpha = 0.9f),
                                fontSize = 9.sp,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer { rotationZ = -90f }
                                    .width(150.dp),
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // 封面（真实封面图，无图用色块+书名，不变色）
                        Cover(b, Modifier.width(118.dp).height(176.dp))
                        // 纸边（厚度侧面，奶白带页纹）
                        Canvas(Modifier.width(6.dp).height(176.dp)) {
                            drawRect(Color(0xFFF3EBD8))
                            var yy = 4f
                            while (yy < size.height) {
                                drawLine(Color(0xFFD8CBB2), Offset(0f, yy), Offset(size.width, yy), 1f)
                                yy += 5f
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadHistory(context: Context): List<String> =
    context.getSharedPreferences("library", Context.MODE_PRIVATE)
        .getString("search_history", "").orEmpty()
        .split("\n").filter { it.isNotBlank() }

private fun saveHistory(context: Context, history: List<String>) {
    context.getSharedPreferences("library", Context.MODE_PRIVATE)
        .edit().putString("search_history", history.joinToString("\n")).apply()
}

@Composable
private fun EmptyLibrary(text: String, muted: Color) {
    Text(
        text,
        color = muted,
        fontSize = 14.sp,
        lineHeight = 24.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
    )
}

@Composable
private fun LibraryListRow(b: Book, ink: Color, muted: Color, onClick: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(b, Modifier.size(42.dp, 58.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                b.title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            val meta = listOfNotNull(
                b.author.takeIf { it.isNotBlank() },
                b.format.takeIf { it.isNotBlank() },
                if (b.progress > 0f) "${(b.progress.coerceIn(0f, 1f) * 100).toInt()}%" else null,
            ).joinToString(" · ")
            Text(meta, color = muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Outlined.Delete, "删除《${b.title}》",
                tint = muted.copy(alpha = 0.7f), modifier = Modifier.size(17.dp),
            )
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = muted.copy(alpha = 0.25f))
}

@Composable
fun Cover(b: Book, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(b.coverPath) {
        if (b.coverPath.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(File(context.filesDir, "covers/${b.coverPath}").absolutePath)
        }.getOrNull()
    }
    Box(
        modifier.clip(RoundedCornerShape(3.dp)).background(Color(b.coverColor)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), b.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(
                b.title.take(6), color = Color(0xFFF7F0E1),
                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}
