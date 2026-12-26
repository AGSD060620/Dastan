package com.ricardo.dastan.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.data.Book
import java.io.File

/** 藏书：纯黑底、细搜索线、线性图标；保留封面、搜索、排序、删除、网格/列表、导入。 */
@Composable
fun LibraryScreen(books: List<Book>, onImport: () -> Unit, onOpen: (Book) -> Unit, onDelete: (Book) -> Unit) {
    var query by remember { mutableStateOf("") }
    var grid by remember { mutableStateOf(true) }
    var sortByRecent by remember { mutableStateOf(true) }
    var toDelete by remember { mutableStateOf<Book?>(null) }
    val shown = books.filter { query.isBlank() || it.title.contains(query, true) || it.author.contains(query, true) }
        .let { if (sortByRecent) it.sortedByDescending { b -> b.lastReadAt } else it.sortedBy { b -> b.title } }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "藏书",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { sortByRecent = !sortByRecent },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Icon(
                    Icons.Outlined.Sort, null,
                    tint = muted, modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (sortByRecent) "最近阅读" else "书名", fontSize = 12.sp, color = muted)
            }
            IconButton(onClick = { grid = !grid }) {
                Icon(
                    if (grid) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                    contentDescription = if (grid) "切换为列表" else "切换为网格",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(onClick = onImport) {
                Icon(
                    Icons.Outlined.Add, "导入 TXT / EPUB",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Search, null,
                tint = muted.copy(alpha = 0.78f), modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        if (query.isEmpty()) {
                            Text("搜索书名或作者", color = muted.copy(alpha = 0.58f), fontSize = 14.sp)
                        }
                        innerTextField()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.Close, "清除搜索",
                        tint = muted, modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
        )

        when {
            books.isEmpty() -> EmptyLibrary("还没有藏书。\n点右上角 + 导入 TXT 或 EPUB。")
            shown.isEmpty() -> EmptyLibrary("没有找到匹配的书。")
            grid -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(shown, key = { it.id }) { b ->
                    BookCell(b, { onOpen(b) }, { toDelete = b })
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            ) {
                items(shown, key = { it.id }) { b ->
                    LibraryListRow(b, { onOpen(b) }, { toDelete = b })
                }
            }
        }
    }

    toDelete?.let { b ->
        AlertDialog(
            containerColor = com.ricardo.dastan.ui.components.FrostedGlass.dialogContainer, titleContentColor = com.ricardo.dastan.ui.components.FrostedGlass.onGlass, textContentColor = com.ricardo.dastan.ui.components.FrostedGlass.onGlass, 
onDismissRequest = { toDelete = null },
            title = { Text("删除《${b.title}》？") },
            text = { Text("会同时删除应用内的书籍文件、封面和书签。") },
            confirmButton = { TextButton(onClick = { onDelete(b); toDelete = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun EmptyLibrary(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        lineHeight = 24.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
    )
}

@Composable
private fun LibraryListRow(b: Book, onClick: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(b, Modifier.size(42.dp, 58.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                b.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            val meta = listOfNotNull(
                b.author.takeIf { it.isNotBlank() },
                b.format.takeIf { it.isNotBlank() },
                if (b.progress > 0f) "${(b.progress.coerceIn(0f, 1f) * 100).toInt()}%" else null,
            ).joinToString(" · ")
            Text(
                meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Outlined.Delete, "删除《${b.title}》",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                modifier = Modifier.size(17.dp),
            )
        }
    }
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
    )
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
        modifier.clip(RoundedCornerShape(4.dp)).background(Color(b.coverColor)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), b.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(b.title.take(6), color = Color(0xFFF7F0E1), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BookCell(b: Book, onClick: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.clickable { onClick() }) {
        Cover(b, Modifier.fillMaxWidth().aspectRatio(0.70f))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                b.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                Icon(
                    Icons.Outlined.Delete, "删除《${b.title}》",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Text(
            b.author,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
