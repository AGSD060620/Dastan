package com.ricardo.dastan.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

/**
 * 目录转盘（依布拉音 2026-12-26）：缩小半圆从左侧弹出，章节沿半圆弧排列，
 * 上下拖动转动转盘选章，点击章节跳转，当前章淡紫高亮。背景为浅色半透明磨砂玻璃（与系统主题无关），扇形结构与放射旋转不变。
 */
data class FanChapter(val title: String, val selected: Boolean = false)

@Composable
fun FanChapterDrawer(bookTitle: String, chapters: List<FanChapter>,
                     onChapterClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val selectedIndex = chapters.indexOfFirst { it.selected }.coerceAtLeast(0)
    var center by remember(selectedIndex, chapters.size) { mutableFloatStateOf(selectedIndex.toFloat()) }
    val density = LocalDensity.current
    val wheelW = 300.dp
    val wheelH = 540.dp

    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.width(wheelW).height(wheelH)
            .pointerInput(chapters.size) {
                detectDragGestures(
                    onDragEnd = { center = center.roundToInt().coerceIn(0, max(0, chapters.lastIndex)).toFloat() },
                    onDragCancel = { center = center.roundToInt().coerceIn(0, max(0, chapters.lastIndex)).toFloat() }
                ) { change, drag ->
                    change.consume()
                    // 上下拖动转动转盘
                    center = (center - drag.y / 46f).coerceIn(0f, max(0, chapters.lastIndex).toFloat())
                }
            }) {
            // 半圆盘面：圆心在左边缘中点，向右鼓出
            Canvas(Modifier.fillMaxSize()) {
                val r = size.height / 2f
                val c = Offset(0f, size.height / 2f)
                drawCircle(Color(0xE8FBF7EE), radius = r, center = c)
                drawCircle(Color.White.copy(alpha = 0.9f), radius = r - 1f, center = c, style = Stroke(2f))
                drawCircle(Color(0xFFE3D9C6).copy(alpha = 0.8f), radius = r * 0.72f, center = c, style = Stroke(1.5f))
                drawCircle(FrostedGlass.accent, radius = 5f, center = Offset(r * 0.72f, c.y))
            }
            // 标题（不旋转）
            Column(Modifier.padding(start = 20.dp, top = 54.dp)) {
                Text("目录", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = FrostedGlass.onGlass)
                Text(bookTitle, fontSize = 13.sp, color = FrostedGlass.onGlassMuted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(150.dp))
            }
            // 章节沿半圆弧排列
            val stepDeg = 13.5f
            chapters.forEachIndexed { index, chapter ->
                val delta = index - center
                if (abs(delta) > 6.5f) return@forEachIndexed
                val angleRad = Math.toRadians((delta * stepDeg).toDouble())
                val radiusDp = 196f
                val xDp = (radiusDp * cos(angleRad)).toFloat()
                val yDp = (270f + radiusDp * sin(angleRad)).toFloat()
                val isCenter = abs(delta) < 0.5f
                val alpha = (1f - abs(delta) / 7.5f).coerceIn(0.25f, 1f)
                Row(
                    Modifier
                        .offset { IntOffset(with(density) { (xDp - 118f).dp.roundToPx() },
                                            with(density) { (yDp - 16f).dp.roundToPx() }) }
                        .width(190.dp)
                        .graphicsLayer { rotationZ = delta * stepDeg; this.alpha = alpha }
                        .clip(CircleShape)
                        .background(if (isCenter) FrostedGlass.selectedContainer else Color.Transparent)
                        .clickable { onChapterClick(index) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (chapter.selected) "●" else "○",
                        color = if (chapter.selected) FrostedGlass.selectedContent else FrostedGlass.onGlassMuted,
                        fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(chapter.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (chapter.selected || isCenter) FontWeight.Bold else FontWeight.Normal,
                        color = if (chapter.selected) FrostedGlass.selectedContent else FrostedGlass.onGlass,
                        fontSize = if (isCenter) 17.sp else 15.sp)
                }
            }
            Text("上下拖动转盘 · 点章跳转", fontSize = 11.sp, color = FrostedGlass.onGlassMuted,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 46.dp))
        }
    }
}
