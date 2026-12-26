package com.ricardo.dastan.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.ricardo.dastan.ui.theme.DastanPalette
import java.io.File

/**
 * 藏书（第二页，v0.5.1 改回清墨式）：正在阅读 + 右上加号/头像 + 3列封面网格。
 * 质感对齐梦浮桥：统一色板（暖白/暖深灰 + 深灰/暖白字 + 淡紫强调）、
 * 大圆角、柔和阴影、细高光描边、克制留白。点击进阅读，长按删除。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    books: List<Book>,
    settings: ReaderSettings,
    onImport: () -> Unit,
    onOpen: (Book) -> Unit,
    onDelete: (Book) -> Unit,
    onProfile: () -> Unit,
) {
    val context = LocalContext.current
    var toDelete by remember { mutableStateOf<Book?>(null) }
    val shown = books.sortedByDescending { it.lastReadAt }
    val dark = isSystemInDarkTheme()
    val pageBg = if (dark) DastanPalette.DarkBg else DastanPalette.WarmWhite
    val ink = if (dark) DastanPalette.DarkInk else DastanPalette.Ink
    val muted = if (dark) DastanPalette.DarkMuted else DastanPalette.Muted
    val avatar = remember(settings.avatarPath) {
        val rel = settings.avatarPath.substringBefore('#')
        if (rel.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(File(context.filesDir, rel).absolutePath)
        }.getOrNull()
    }

    Column(Modifier.fillMaxSize().background(pageBg)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 22.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("正在阅读", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ink,
                modifier = Modifier.weight(1f))
            IconButton(onClick = onImport) {
                Icon(Icons.Outlined.Add, "导入 TXT / EPUB", tint = ink, modifier = Modifier.size(28.dp))
            }
            IconButton(onClick = onProfile) {
                if (avatar != null) {
                    Image(avatar.asImageBitmap(), "我的", Modifier.size(30.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Outlined.PersonOutline, "我的", tint = ink, modifier = Modifier.size(28.dp))
                }
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有书，点右上角 + 导入", color = muted, fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(shown, key = { it.id }) { b ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.combinedClickable(
                            onClick = { onOpen(b) },
                            onLongClick = { toDelete = b },
                        ),
                    ) {
                        Cover(b, Modifier.fillMaxWidth().aspectRatio(0.72f)
                            .shadow(6.dp, RoundedCornerShape(6.dp),
                                ambientColor = DastanPalette.Ink.copy(alpha = 0.18f),
                                spotColor = DastanPalette.Ink.copy(alpha = 0.18f)))
                        Spacer(Modifier.height(8.dp))
                        Text(b.title, color = ink, fontSize = 13.sp, lineHeight = 17.sp,
                            textAlign = TextAlign.Center, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    toDelete?.let { b ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("删除《${b.title}》？") },
            text = { Text("书籍文件和阅读进度会一起删除。") },
            confirmButton = { TextButton(onClick = { onDelete(b); toDelete = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } },
        )
    }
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
        modifier.clip(RoundedCornerShape(6.dp)).background(Color(b.coverColor)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), b.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(b.title.take(6), color = DastanPalette.WarmWhite, fontSize = 15.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center, modifier = Modifier.padding(10.dp))
        }
    }
}
