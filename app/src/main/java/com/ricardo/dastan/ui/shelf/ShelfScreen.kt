package com.ricardo.dastan.ui.shelf
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.ricardo.dastan.R
import com.ricardo.dastan.data.Book
/** 书架首页：视觉中心一本悬浮立体书（原型），默认上次阅读/示例书。 */
@Composable
fun ShelfScreen(book: Book, onOpen: (Book) -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Image(painterResource(R.drawable.dastan_logo), "达斯坦", Modifier.size(130.dp, 44.dp))
            Text("正在阅读", color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(36.dp))
        BookPrototype(book, onOpen = { onOpen(book) })
        Spacer(Modifier.height(28.dp))
        Text(book.title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(book.author, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Text("左右拨动旋转 · 点击打开", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
