package com.ricardo.dastan.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.data.Book
import com.ricardo.dastan.data.ReaderSettings
import com.ricardo.dastan.ui.components.AmbientBackdrop
import com.ricardo.dastan.ui.components.AppleDialog
import com.ricardo.dastan.ui.shelf.BookCoverVisual
import com.ricardo.dastan.ui.shelf.rememberBookCoverVisual
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.launch

/** 藏书页以真实封面组成可滑动的弧形书架。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    books: List<Book>,
    importing: Boolean,
    settings: ReaderSettings,
    onImport: () -> Unit,
    onOpen: (Book) -> Unit,
    onDelete: (Book) -> Unit,
    onProfile: () -> Unit,
    onSettings: (ReaderSettings) -> Unit,
) {
    val context = LocalContext.current
    val shown = remember(books) { books.sortedByDescending { it.lastReadAt } }
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    var toDelete by remember { mutableStateOf<Book?>(null) }
    val gridMode = settings.libraryGridMode
    val avatar = remember(settings.avatarPath) {
        val rel = settings.avatarPath.substringBefore('#')
        if (rel.isBlank()) null else runCatching {
            val file = File(context.filesDir, rel)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 128 || bounds.outHeight / sample > 128) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    Box(Modifier.fillMaxSize()) {
    AmbientBackdrop()
    Column(
        Modifier.fillMaxSize().padding(bottom = 104.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("藏书", color = ink, fontFamily = FontFamily.Serif,
                    fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
                Text("共 ${books.size} 本", color = muted, fontSize = 11.sp,
                    lineHeight = 17.sp, letterSpacing = 0.5.sp)
            }
            IconButton(onClick = onImport, enabled = !importing) {
                if (importing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Outlined.Add, "导入 TXT / EPUB", tint = ink, modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = { onSettings(settings.copy(libraryGridMode = !gridMode)) }) {
                Icon(if (gridMode) Icons.Outlined.ViewCarousel else Icons.Outlined.GridView,
                    if (gridMode) "大封面式" else "网格式", tint = ink, modifier = Modifier.size(24.dp))
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✦", color = accent, fontSize = 34.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("书架还空着", color = ink, fontFamily = FontFamily.Serif,
                        fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Text("点右上角 ＋，把第一本书请进来", color = muted, fontSize = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = onImport) { Text("导入 TXT / EPUB", color = accent, fontSize = 14.sp) }
                }
            }
        } else {
          AnimatedContent(
            targetState = gridMode,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                (fadeIn(tween(380)) + scaleIn(tween(380), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 1.04f))
            },
            label = "libraryLayout",
          ) { grid ->
            if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    items(shown, key = { it.id }) { book ->
                        Column(Modifier.combinedClickable(
                            onClick = { onOpen(book) },
                            onLongClick = { toDelete = book },
                        )) {
                            ShelfCover(book, rememberBookCoverVisual(book),
                                Modifier.fillMaxWidth().aspectRatio(0.70f))
                            Spacer(Modifier.height(6.dp))
                            Text(book.title, color = ink, fontSize = 12.sp, lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (book.author.isNotBlank()) Text(book.author, color = muted, fontSize = 10.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
              Column(Modifier.fillMaxSize()) {
            val pager = rememberPagerState(pageCount = { shown.size })
            val scope = rememberCoroutineScope()
            val selected = shown[pager.currentPage.coerceIn(0, shown.lastIndex)]
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val bookWidth = minOf(maxWidth * 0.46f, maxHeight * 0.58f, 210.dp)
                    .coerceAtLeast(1.dp)
                val sidePadding = ((maxWidth - bookWidth) / 2).coerceAtLeast(0.dp)
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    pageSize = PageSize.Fixed(bookWidth),
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    pageSpacing = 12.dp,
                    beyondViewportPageCount = 2,
                    key = { shown.getOrNull(it)?.id ?: "page-$it" },
                ) { page ->
                    val book = shown.getOrNull(page) ?: return@HorizontalPager
                    val visual = rememberBookCoverVisual(book)
                    val distance = (page - pager.currentPage - pager.currentPageOffsetFraction)
                        .coerceIn(-2f, 2f)
                    val depth = abs(distance).coerceAtMost(1.5f)
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(0.70f)
                                .graphicsLayer {
                                    val scale = 1f - depth * 0.16f
                                    scaleX = scale
                                    scaleY = scale
                                    rotationY = -distance * 32f
                                    rotationZ = distance * 2f
                                    translationY = depth * depth * 14.dp.toPx()
                                    cameraDistance = 12f * density
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                }
                                .combinedClickable(
                                    onClick = {
                                        if (page == pager.currentPage) onOpen(book)
                                        else scope.launch { pager.animateScrollToPage(page) }
                                    },
                                    onLongClick = { toDelete = book },
                                ),
                        ) {
                            ShelfCover(book, visual, Modifier.fillMaxSize())
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(selected.title, color = ink, fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 29.sp,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(selected.author, color = muted, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                val percent = (selected.progress.coerceIn(0f, 1f) * 100).toInt()
                Text("$percent%  ·  ${pager.currentPage + 1} / ${shown.size}",
                    color = muted, fontSize = 11.sp, letterSpacing = 0.4.sp)
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    shown.indices.take(24).forEach { i ->
                        val on = i == pager.currentPage
                        Box(Modifier.height(5.dp).width(if (on) 18.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (on) accent else ink.copy(alpha = 0.18f)))
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { onOpen(selected) }) {
                    Text(if (percent > 0) "继续阅读" else "打开阅读", color = accent, fontSize = 14.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text("左右滑动翻阅藏书", color = muted, fontSize = 11.sp, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(12.dp))
            }
              }
            }
          }
        }
    }
    }
    toDelete?.let { book ->
        AppleDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("删除《${book.title}》？") },
            text = { Text("书籍文件和阅读进度会一起删除。") },
            confirmButton = { TextButton(onClick = { onDelete(book); toDelete = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun ShelfCover(book: Book, visual: BookCoverVisual, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(3.dp)
    Box(modifier.padding(end = 4.dp, bottom = 3.dp)) {
        Box(Modifier.fillMaxSize().offset(x = 4.dp, y = 3.dp)
            .background(visual.spineColor, shape))
        Box(Modifier.fillMaxSize().shadow(14.dp, shape).clip(shape).background(visual.spineColor)) {
            visual.bitmap?.let {
                Image(it.asImageBitmap(), book.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            // 书脊高光 + 底部渐暗，封面有厚度感
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(
                listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent))))
            val pct = (book.progress.coerceIn(0f, 1f) * 100).toInt()
            if (pct > 0) Text("$pct%", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 7.dp, vertical = 2.dp))
        }
    }
}

@Composable
fun Cover(b: Book, modifier: Modifier = Modifier) {
    ShelfCover(b, rememberBookCoverVisual(b), modifier)
}
