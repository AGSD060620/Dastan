package com.ricardo.dastan.ui.library
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.data.Book
import java.io.File
/** 藏书：封面显示、搜索、排序（最近阅读/书名）、删除、网格/列表、导入。 */
@Composable
fun LibraryScreen(books: List<Book>, onImport: () -> Unit, onOpen: (Book) -> Unit, onDelete: (Book) -> Unit) {
    var query by remember { mutableStateOf("") }
    var grid by remember { mutableStateOf(true) }
    var sortByRecent by remember { mutableStateOf(true) }
    var toDelete by remember { mutableStateOf<Book?>(null) }
    val shown = books.filter { query.isBlank() || it.title.contains(query, true) || it.author.contains(query, true) }
        .let { if (sortByRecent) it.sortedByDescending { b -> b.lastReadAt } else it.sortedBy { b -> b.title } }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("藏书", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Row {
                TextButton(onClick = { sortByRecent = !sortByRecent }) { Text(if (sortByRecent) "最近阅读" else "书名排序") }
                TextButton(onClick = { grid = !grid }) { Text(if (grid) "列表" else "网格") }
                IconButton(onClick = onImport) { Icon(Icons.Filled.Add, "导入 TXT/EPUB") }
            }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
            placeholder = { Text("搜索书名或作者") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
        Spacer(Modifier.height(16.dp))
        if (grid) {
            LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                items(shown, key = { it.id }) { b -> BookCell(b, { onOpen(b) }, { toDelete = b }) }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.id }) { b ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(b) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Cover(b, Modifier.size(44.dp, 62.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.title, fontWeight = FontWeight.SemiBold)
                            Text(b.author + " · " + b.format + if (b.progress > 0) " · ${(b.progress*100).toInt()}%" else "", fontSize = 13.sp)
                        }
                        IconButton(onClick = { toDelete = b }) { Icon(Icons.Filled.Delete, "删除") }
                    }
                }
            }
        }
    }
    toDelete?.let { b ->
        AlertDialog(onDismissRequest = { toDelete = null }, title = { Text("删除《${b.title}》？") },
            text = { Text("会同时删除应用内的书籍文件、封面和书签。") },
            confirmButton = { TextButton(onClick = { onDelete(b); toDelete = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } })
    }
}
@Composable
fun Cover(b: Book, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(b.coverPath) {
        if (b.coverPath.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(File(context.filesDir, "covers/${b.coverPath}").absolutePath) }.getOrNull()
    }
    Box(modifier.clip(RoundedCornerShape(5.dp)).background(Color(b.coverColor)), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), b.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(b.title.take(6), color = Color(0xFFF7F0E1), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
@Composable
private fun BookCell(b: Book, onClick: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.clickable { onClick() }) {
        Cover(b, Modifier.fillMaxWidth().aspectRatio(0.70f))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.title, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
            IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.Delete, "删除", Modifier.size(16.dp)) }
        }
        Text(b.author, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
