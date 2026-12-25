package com.ricardo.dastan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

data class FanChapter(val title: String, val selected: Boolean = false)

/** 右侧向外鼓起的扇形面板（依布拉音提供，包名适配 com.ricardo.dastan）。 */
class FanPanelShape : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size,
                               layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width * 0.87f, 0f)
            cubicTo(size.width * 0.96f, size.height * 0.25f,
                    size.width * 1.02f, size.height * 0.72f,
                    size.width * 0.87f, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
fun FanChapterDrawer(bookTitle: String, chapters: List<FanChapter>,
                     onChapterClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val selectedIndex = chapters.indexOfFirst { it.selected }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex > 2) listState.scrollToItem(selectedIndex - 2)
    }
    BoxWithConstraints(modifier.fillMaxHeight().fillMaxWidth(0.78f)
        .clip(FanPanelShape()).background(Color(0xFF211D1B))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(start = 24.dp, end = 48.dp, top = 42.dp, bottom = 28.dp)) {
            // 深底上标题用浅色（原代码黑字不可读，已修正）
            Text("目录", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE9E2D9),
                modifier = Modifier.padding(bottom = 4.dp))
            Text(bookTitle, fontSize = 16.sp, color = Color(0xFFD7D0CB),
                modifier = Modifier.padding(bottom = 30.dp))
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(19.dp),
                contentPadding = PaddingValues(bottom = 30.dp)) {
                itemsIndexed(chapters) { index, chapter ->
                    val progress = if (chapters.size <= 1) 0.5f
                        else index.toFloat() / (chapters.size - 1)
                    val rotation = (progress - 0.5f) * 16f
                    val horizontalShift = (sin(progress * PI).toFloat() * 20f).dp
                    Row(Modifier.offset(x = horizontalShift)
                        .graphicsLayer { rotationZ = rotation; transformOrigin = TransformOrigin(0f, 0.5f) }
                        .clickable { onChapterClick(index) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(if (chapter.selected) "●" else "○",
                            color = if (chapter.selected) Color(0xFFD8B9E8) else Color(0xFFD8D0C8),
                            fontSize = 15.sp)
                        Spacer(Modifier.width(13.dp))
                        Text(chapter.title,
                            fontWeight = if (chapter.selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (chapter.selected) Color(0xFFD8B9E8) else Color(0xFFE9E2D9),
                            fontSize = 20.sp, lineHeight = 28.sp)
                    }
                }
            }
        }
    }
}
