package com.ricardo.dastan.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.ui.theme.DastanMotion
import kotlinx.coroutines.launch
import kotlin.math.*

/**
 * 扇形目录重做（v0.5.1）：左侧半圆转盘，章节字沿弧散开。
 * 几何写死防裁切：盘 300×520dp，圆心在左边缘中点，章节锚点半径 132dp，
 * 每行宽 158dp、左端锚在弧上向右展开，旋转原点在行左端中点，
 * 当前章恒在正中（delta=0）高亮；可见 ±6 章，角度步进 12°，最外行
 * 右端 x = 132·cos72°+158·cos72° ≈ 90dp、y 偏移 132·sin72° ≈ 126dp，
 * 全在盘内不裁切。拖动带惯性吸附，点章跳转。玻璃跟随系统深浅。
 */
data class FanChapter(val title: String, val selected: Boolean = false)

@Composable
fun FanChapterDrawer(bookTitle: String, chapters: List<FanChapter>,
                     onChapterClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val selectedIndex = chapters.indexOfFirst { it.selected }.coerceAtLeast(0)
    val center = remember(chapters.size) { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) { center.snapTo(selectedIndex.toFloat()) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val wheelW = 300.dp
    val wheelH = 520.dp

    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.width(wheelW).height(wheelH)
            .pointerInput(chapters.size) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().y
                        val target = (center.value - v / 900f)
                            .roundToInt().coerceIn(0, max(0, chapters.lastIndex))
                        scope.launch { center.animateTo(target.toFloat(), DastanMotion.tactileSpring()) }
                    },
                    onDragCancel = {
                        val target = center.value.roundToInt().coerceIn(0, max(0, chapters.lastIndex))
                        scope.launch { center.animateTo(target.toFloat(), DastanMotion.tactileSpring()) }
                    },
                ) { change, drag ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    scope.launch {
                        center.snapTo((center.value - drag / 44f)
                            .coerceIn(0f, max(0, chapters.lastIndex).toFloat()))
                    }
                }
            }) {
            val disc = FrostedGlass.disc
            val discEdge = FrostedGlass.discEdge
            val discRing = FrostedGlass.discRing
            val accent = FrostedGlass.accent
            Canvas(Modifier.fillMaxSize()) {
                val r = size.height / 2f
                val c = Offset(0f, size.height / 2f)
                drawCircle(disc, radius = r, center = c)
                drawCircle(discEdge, radius = r - 1f, center = c, style = Stroke(2f))
                // 章节锚点所在的弧线
                drawArc(discRing, startAngle = -72f, sweepAngle = 144f, useCenter = false,
                    topLeft = Offset(c.x - 132.dp.toPx(), c.y - 132.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(264.dp.toPx(), 264.dp.toPx()),
                    style = Stroke(1.5f))
                drawCircle(accent, radius = 4f, center = Offset(132.dp.toPx(), c.y))
            }
            Column(Modifier.padding(start = 18.dp, top = 36.dp)) {
                Text("目录", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = FrostedGlass.onGlass)
                Text(bookTitle, fontSize = 12.sp, color = FrostedGlass.onGlassMuted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(110.dp))
            }
            val stepDeg = 12f
            chapters.forEachIndexed { index, chapter ->
                val delta = index - center.value
                if (abs(delta) > 6f) return@forEachIndexed
                val angleRad = Math.toRadians((delta * stepDeg).toDouble())
                val radiusDp = 132f
                val xDp = (radiusDp * cos(angleRad)).toFloat()
                val yDp = (260f + radiusDp * sin(angleRad)).toFloat()
                val isCenter = abs(delta) < 0.5f
                val alpha = (1f - abs(delta) / 9f).coerceIn(0.38f, 1f)
                Row(
                    Modifier
                        .offset { IntOffset(with(density) { xDp.dp.roundToPx() },
                                            with(density) { (yDp - 15f).dp.roundToPx() }) }
                        .width(158.dp)
                        .graphicsLayer {
                            rotationZ = delta * stepDeg
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            this.alpha = alpha
                        }
                        .clip(CircleShape)
                        .background(if (isCenter) FrostedGlass.selectedContainer else Color.Transparent)
                        .clickable { onChapterClick(index) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (chapter.selected) "●" else "○",
                        color = if (chapter.selected) FrostedGlass.selectedContent else FrostedGlass.onGlassMuted,
                        fontSize = 11.sp)
                    Spacer(Modifier.width(7.dp))
                    Text(chapter.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (chapter.selected || isCenter) FontWeight.Bold else FontWeight.Normal,
                        color = if (chapter.selected || isCenter) FrostedGlass.selectedContent else FrostedGlass.onGlass,
                        fontSize = if (isCenter) 15.sp else 13.sp)
                }
            }
            Text("上下拖动转盘 · 点章跳转", fontSize = 11.sp, color = FrostedGlass.onGlassMuted,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 36.dp))
        }
    }
}
