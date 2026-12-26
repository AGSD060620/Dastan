package com.ricardo.dastan.ui.library

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.ricardo.dastan.ui.components.ArchiveEyebrowHeader
import com.ricardo.dastan.ui.components.BookStatusBadge
import com.ricardo.dastan.ui.components.FrostedGlass
import com.ricardo.dastan.ui.theme.DastanMotion
import com.ricardo.dastan.ui.theme.DastanPalette
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 藏书（第二页，v0.4.5）：扇形转盘书架。
 * 依布拉音 2026-12-26：删掉 COLLECTION/REGION 筛选行和底部进入阅读/上下册/删除按钮，
 * 书沿扇面散开、拖动转动转盘选书，点击书直接进入阅读，长按书删除。
 * 颜色统一暖白 + 深灰 + 淡紫（DastanPalette），深色模式同色系暖深灰。
 * 保留搜索、搜索历史、添加、列表模式与原有数据；搜索真实影响转盘展示。
 */
@Composable
fun LibraryScreen(books: List<Book>, onImport: () -> Unit, onOpen: (Book) -> Unit, onDelete: (Book) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var listMode by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Book?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(loadHistory(context)) }

    val shown = books.filter { b ->
        query.isBlank() || b.title.contains(query, true) || b.author.contains(query, true)
    }.sortedByDescending { it.lastReadAt }

    val dark = isSystemInDarkTheme()
    val pageBg = if (dark) DastanPalette.DarkBg else DastanPalette.WarmWhite
    val ink = if (dark) DastanPalette.DarkInk else DastanPalette.Ink
    val muted = if (dark) DastanPalette.DarkMuted else DastanPalette.Muted
    val surface = if (dark) DastanPalette.DarkSurface else DastanPalette.WarmSurface

    // 转盘连续位置（拖动/惯性），选中 = 最近整数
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
                DastanMotion.tactileSpring(),
            )
        }
    }

    Column(Modifier.fillMaxSize().background(pageBg)) {
        // 标题区
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArchiveEyebrowHeader(
                title = "藏书",
                count = shown.size,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showHistory = !showHistory }) {
                Icon(Icons.Outlined.History, "搜索历史", tint = muted, modifier = Modifier.size(21.dp))
            }
            IconButton(onClick = { listMode = !listMode }) {
                Icon(
                    if (listMode) Icons.Outlined.ViewModule else Icons.Outlined.ViewList,
                    contentDescription = if (listMode) "切换为转盘书架" else "切换为列表",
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
                .background(surface)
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
                cursorBrush = SolidColor(DastanPalette.LavenderDeep),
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
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DastanPalette.Lavender.copy(alpha = 0.45f),
                                selectedLabelColor = DastanPalette.Ink,
                            ),
                        )
                    }
                }
            }
        }

        when {
            books.isEmpty() -> EmptyLibrary("还没有藏书。\n点右上角 + 导入 TXT 或 EPUB。", muted)
            shown.isEmpty() -> EmptyLibrary("没有找到匹配的书。换个搜索试试。", muted)
            listMode -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            ) {
                items(shown, key = { it.id }) { b ->
                    LibraryListRow(b, ink, muted, { onOpen(b) }, { toDelete = b })
                }
            }
            else -> {
                // 扇形转盘书架：书沿扇面散开，拖动转动，点击书直接进入阅读，长按删除
                FanBookshelf(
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
                    onTapBook = { onOpen(shown[it]) },
                    onLongPressBook = { toDelete = shown[it] },
                )
                // 选中书信息（无按钮：点书即读）
                selected?.let { b ->
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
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
                            when {
                                b.finished -> "已读完"
                                b.progress > 0f -> "读到 ${(b.progress.coerceIn(0f, 1f) * 100).toInt()}%"
                                else -> "未开始"
                            },
                        ).joinToString(" · ")
                        Text(meta, fontSize = 12.sp, color = muted, modifier = Modifier.padding(top = 3.dp))
                        BookStatusBadge(
                            format = b.format.ifBlank { "BOOK" },
                            isFinished = b.finished,
                            isReading = !b.finished && b.progress > 0f,
                            modifier = Modifier.padding(top = 7.dp),
                        )
                        Text(
                            "拖动转盘选书 · 点书进入阅读 · 长按删除",
                            fontSize = 11.sp, color = muted.copy(alpha = 0.75f),
                            modifier = Modifier.padding(top = 8.dp),
                        )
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
 * 扇形转盘书架：书沿扇面弧线散开（中心书正立最大，两侧按角度倾斜下沉），
 * 拖动转动转盘带惯性吸附；点击任意一本书直接进入阅读（拖动不误触）；长按删除。
 * 书体为 Canvas/Compose 立体实现（封面 + 书脊厚度 + 纸边），非 Filament 真 3D。
 */
@Composable
private fun FanBookshelf(
    books: List<Book>,
    pos: Float,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onDrag: (deltaPx: Float, slotPx: Float) -> Unit,
    onDragEnd: (velocityPx: Float, slotPx: Float) -> Unit,
    onTapBook: (Int) -> Unit,
    onLongPressBook: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val stepDeg = 15f
    val radiusDp = 380f
    BoxWithConstraints(modifier) {
        val slotPx = with(density) { 104.dp.toPx() }
        val centerX = maxWidth / 2
        val tracker = remember { VelocityTracker() }

        // 点按位置 -> 最近的书（按扇面横坐标匹配，太远不算点中）
        fun nearestBook(xPx: Float): Int? {
            val centerPx = with(density) { centerX.toPx() }
            var best: Int? = null
            var bestDist = Float.MAX_VALUE
            books.forEachIndexed { index, _ ->
                val delta = index - pos
                if (abs(delta) > 3.2f) return@forEachIndexed
                val bx = centerPx + with(density) {
                    (radiusDp * sin(Math.toRadians((delta * stepDeg).toDouble()))).toFloat().dp.toPx()
                }
                val d = abs(xPx - bx)
                if (d < bestDist) { bestDist = d; best = index }
            }
            return if (bestDist <= with(density) { 96.dp.toPx() }) best else null
        }

        Box(
            Modifier.fillMaxSize()
                .pointerInput(books.size) {
                    detectTapGestures(
                        onTap = { offset -> nearestBook(offset.x)?.let(onTapBook) },
                        onLongPress = { offset -> nearestBook(offset.x)?.let(onLongPressBook) },
                    )
                }
                .pointerInput(books.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onDragEnd = { onDragEnd(tracker.calculateVelocity().x, slotPx) },
                        onDragCancel = { onDragEnd(0f, slotPx) },
                    ) { change, dragAmount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        onDrag(dragAmount, slotPx)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // 扇面弧线轨迹 + 圆心标记（转盘感）
            Canvas(Modifier.fillMaxSize()) {
                val r = radiusDp.dp.toPx()
                val pivot = Offset(size.width / 2f, size.height * 0.30f + r)
                drawArc(
                    color = (if (dark) DastanPalette.DarkMuted else DastanPalette.Muted).copy(alpha = 0.35f),
                    startAngle = -125f, sweepAngle = 70f, useCenter = false,
                    topLeft = Offset(pivot.x - r, pivot.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 1.5f),
                )
                drawCircle(
                    color = DastanPalette.Lavender.copy(alpha = 0.8f),
                    radius = 4.dp.toPx(),
                    center = Offset(size.width / 2f, size.height * 0.30f),
                )
                // 地面阴影
                drawOval(
                    color = Color.Black.copy(alpha = if (dark) 0.35f else 0.12f),
                    topLeft = Offset(size.width * 0.32f, size.height * 0.86f),
                    size = Size(size.width * 0.36f, 14.dp.toPx()),
                )
            }
            books.forEachIndexed { index, b ->
                val delta = index - pos
                if (abs(delta) > 3.2f) return@forEachIndexed
                val ad = abs(delta)
                val angleRad = Math.toRadians((delta * stepDeg).toDouble())
                val xDp = (radiusDp * sin(angleRad)).toFloat()
                val yDp = (radiusDp * (1 - cos(angleRad))).toFloat()
                val scale = 1f - 0.09f * ad
                val thickness = 12f + (abs(b.title.hashCode()) % 14) // 书脊厚度错落
                Box(
                    Modifier
                        .zIndex(10f - ad)
                        .offset(
                            x = centerX - 76.dp + xDp.dp,
                            y = (-58).dp + yDp.dp,
                        )
                        .graphicsLayer {
                            rotationZ = delta * stepDeg * 0.85f
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - 0.16f * ad).coerceIn(0.35f, 1f)
                        },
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
                            Modifier.width(thickness.dp).height(196.dp)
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
                                color = DastanPalette.WarmWhite.copy(alpha = 0.9f),
                                fontSize = 9.sp,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer { rotationZ = -90f }
                                    .width(170.dp),
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // 封面（真实封面图，无图用色块+书名，不变色）
                        Cover(b, Modifier.width(132.dp).height(196.dp))
                        // 纸边（厚度侧面，奶白带页纹）
                        Canvas(Modifier.width(6.dp).height(196.dp)) {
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
                if (b.progress > 0f) "${(b.progress.coerceIn(0f, 1f) * 100).toInt()}%" else null,
            ).joinToString(" · ")
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (meta.isNotEmpty()) {
                    Text(meta, color = muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                }
                BookStatusBadge(
                    format = b.format.ifBlank { "BOOK" },
                    isFinished = b.finished,
                    isReading = !b.finished && b.progress > 0f,
                )
            }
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
                b.title.take(6), color = DastanPalette.WarmWhite,
                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}
