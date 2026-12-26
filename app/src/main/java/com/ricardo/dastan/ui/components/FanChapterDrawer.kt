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
 * 目录转盘（依布拉音 2026-12-26）：缩小半圆从左侧弹出（240×432dp），章节沿半圆弧排列，
 * 上下拖动转动转盘选章，点击章节跳转，当前章淡紫高亮。背景为液态磨砂玻璃，跟随系统深浅色，扇形结构与放射旋转不变。
 */
data class FanChapter(val title: String, val selected: Boolean = false)

@Composable
fun FanChapterDrawer(bookTitle: String, chapters: List<FanChapter>,
                     onChapterClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val selectedIndex = chapters.indexOfFirst { it.selected }.coerceAtLeast(0)
    var center by remember(selectedIndex, chapters.size) { mutableFloatStateOf(selectedIndex.toFloat()) }
    val density = LocalDensity.current
    val wheelW = 240.dp
    val wheelH = 432.dp

    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.width(wheelW).height(wheelH)
            .pointerInput(chapters.size) {
                detectDragGestures(
                    onDragEnd = { center = center.roundToInt().coerceIn(0, max(0, chapters.lastIndex)).toFloat() },
                    onDragCancel = { center = center.roundToInt().coerceIn(0, max(0, chapters.lastIndex)).toFloat() }
                ) { change, drag ->
                    change.consume()
                    // 上下拖动转动转盘
                    center = (center - drag.y / 38f).coerceIn(0f, max(0, chapters.lastIndex).toFloat())
                }
            }) {
            // 半圆盘面：圆心在左边缘中点，向右鼓出（颜色跟随系统深浅色，先捕获再进 Canvas）
            val disc = FrostedGlass.disc
            val discEdge = FrostedGlass.discEdge
            val discRing = FrostedGlass.discRing
            val accent = FrostedGlass.accent
            Canvas(Modifier.fillMaxSize()) {
                val r = size.height / 2f
                val c = Offset(0f, size.height / 2f)
                drawCircle(disc, radius = r, center = c)
                drawCircle(discEdge, radius = r - 1f, center = c, style = Stroke(2f))
                drawCircle(discRing, radius = r * 0.72f, center = c, style = Stroke(1.5f))
                drawCircle(accent, radius = 4f, center = Offset(r * 0.72f, c.y))
            }
            // 标题（不旋转）
            Column(Modifier.padding(start = 16.dp, top = 40.dp)) {
                Text("目录", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = FrostedGlass.onGlass)
                Text(bookTitle, fontSize = 12.sp, color = FrostedGlass.onGlassMuted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp))
            }
            // 章节沿半圆弧排列
            val stepDeg = 13.5f
            chapters.forEachIndexed { index, chapter ->
                val delta = index - center
                if (abs(delta) > 6.5f) return@forEachIndexed
                val angleRad = Math.toRadians((delta * stepDeg).toDouble())
                val radiusDp = 157f
                val xDp = (radiusDp * cos(angleRad)).toFloat()
                val yDp = (216f + radiusDp * sin(angleRad)).toFloat()
                val isCenter = abs(delta) < 0.5f
                val alpha = (1f - abs(delta) / 7.5f).coerceIn(0.25f, 1f)
                Row(
                    Modifier
                        .offset { IntOffset(with(density) { (xDp - 94f).dp.roundToPx() },
                                            with(density) { (yDp - 14f).dp.roundToPx() }) }
                        .width(152.dp)
                        .graphicsLayer { rotationZ = delta * stepDeg; this.alpha = alpha }
                        .clip(CircleShape)
                        .background(if (isCenter) FrostedGlass.selectedContainer else Color.Transparent)
                        .clickable { onChapterClick(index) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (chapter.selected) "●" else "○",
                        color = if (chapter.selected) FrostedGlass.selectedContent else FrostedGlass.onGlassMuted,
                        fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(chapter.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (chapter.selected || isCenter) FontWeight.Bold else FontWeight.Normal,
                        color = if (chapter.selected) FrostedGlass.selectedContent else FrostedGlass.onGlass,
                        fontSize = if (isCenter) 15.sp else 13.sp)
                }
            }
            Text("上下拖动转盘 · 点章跳转", fontSize = 11.sp, color = FrostedGlass.onGlassMuted,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 34.dp))
        }
    }
}
