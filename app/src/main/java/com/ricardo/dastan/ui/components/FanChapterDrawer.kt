package com.ricardo.dastan.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.*

data class FanChapter(val title: String, val selected: Boolean = false)

/** 章节沿圆弧排列，文字与所在区域一起转动。 */
@Composable
fun FanChapterDrawer(
    bookTitle: String,
    chapters: List<FanChapter>,
    onChapterClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = chapters.indexOfFirst { it.selected }.coerceAtLeast(0)
    var center by remember(chapters.size) { mutableFloatStateOf(selected.toFloat()) }
    val entrance = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val density = LocalDensity.current
    val dragStep = with(density) { 40.dp.toPx() }
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val line = MaterialTheme.colorScheme.outlineVariant

    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(250, easing = FastOutSlowInEasing)) }
    LaunchedEffect(selected) {
        settleJob?.cancel()
        center = selected.toFloat()
    }
    fun settle() {
        settleJob?.cancel()
        val target = center.roundToInt().coerceIn(0, chapters.lastIndex.coerceAtLeast(0)).toFloat()
        settleJob = scope.launch {
            animate(center, target, animationSpec = tween(220, easing = FastOutSlowInEasing)) { value, _ ->
                center = value
            }
        }
    }

    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        BoxWithConstraints(
            Modifier.widthIn(max = 350.dp).fillMaxWidth().heightIn(max = 560.dp).fillMaxHeight()
                .graphicsLayer { alpha = entrance.value; translationX = (1f - entrance.value) * -24.dp.toPx() }
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .background(surface)
                .pointerInput(chapters.size, dragStep) {
                    detectVerticalDragGestures(
                        onDragStart = { settleJob?.cancel() },
                        onDragEnd = { settle() },
                        onDragCancel = { settle() },
                    ) { change, drag ->
                        change.consume()
                        center = (center - drag / dragStep).coerceIn(0f, chapters.lastIndex.coerceAtLeast(0).toFloat())
                    }
                },
        ) {
            val width = maxWidth
            val height = maxHeight
            val radius = minOf(width * 0.35f, height * 0.22f)
            val labelWidth = minOf(width * 0.50f, height * 0.24f)
            Canvas(Modifier.fillMaxSize()) {
                val r = radius.toPx()
                val origin = Offset(0f, size.height / 2f)
                // 扇面玻璃盘：淡紫径向光晕
                drawCircle(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.0f)),
                        center = origin, radius = r * 1.9f),
                    radius = r * 1.9f, center = origin)
                // 双轨道
                drawArc(line, -64f, 128f, false, Offset(-r, origin.y - r),
                    androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(1.dp.toPx()))
                val r2 = r * 0.82f
                drawArc(line.copy(alpha = 0.5f), -64f, 128f, false, Offset(-r2, origin.y - r2),
                    androidx.compose.ui.geometry.Size(r2 * 2, r2 * 2), style = Stroke(0.7.dp.toPx()))
                // 刻度
                for (i in -8..8) {
                    val a = Math.toRadians(i * 8.0)
                    val inner = if (i % 4 == 0) r - 9.dp.toPx() else r - 5.dp.toPx()
                    drawLine(line, Offset((inner * cos(a)).toFloat(), origin.y + (inner * sin(a)).toFloat()),
                        Offset((r * cos(a)).toFloat(), origin.y + (r * sin(a)).toFloat()),
                        strokeWidth = 1.dp.toPx())
                }
                // 阅读位置进度弧（鎏金）
                if (chapters.size > 1) {
                    val frac = center / chapters.lastIndex.toFloat()
                    drawArc(androidx.compose.ui.graphics.Color(0xFFD9B36A), -64f, 128f * frac, false,
                        Offset(-r, origin.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                // 中心枢轴：光晕 + 实心点
                drawCircle(accent.copy(alpha = 0.25f), 10.dp.toPx(), Offset(r, origin.y))
                drawCircle(accent, 4.dp.toPx(), Offset(r, origin.y))
                drawCircle(androidx.compose.ui.graphics.Color.White, 1.6.dp.toPx(), Offset(r, origin.y))
            }
            Column(Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp)) {
                Text("章节目录", color = ink, fontFamily = FontFamily.Serif,
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(bookTitle, color = muted, fontSize = 11.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
            }
            val first = (center.toInt() - 5).coerceAtLeast(0)
            val last = (center.toInt() + 5).coerceAtMost(chapters.lastIndex)
            if (first <= last) for (index in first..last) {
                val delta = index - center
                val angle = delta * 14f
                if (abs(angle) > 64f) continue
                val radians = Math.toRadians(angle.toDouble())
                val x = radius.value * cos(radians).toFloat()
                val y = height.value / 2f + radius.value * sin(radians).toFloat()
                val isCenter = abs(delta) < 0.5f
                Row(
                    Modifier.offset {
                        IntOffset(with(density) { x.dp.roundToPx() },
                            with(density) { (y - 18f).dp.roundToPx() })
                    }.width(labelWidth).height(36.dp)
                        .graphicsLayer {
                            rotationZ = angle
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            alpha = (1f - abs(delta) * 0.16f).coerceIn(0.25f, 1f)
                            val sc = 1f - abs(delta) * 0.03f
                            scaleX = sc; scaleY = sc
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isCenter) accent.copy(alpha = 0.18f) else surface.copy(alpha = 0f))
                        .clickable { onChapterClick(index) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${index + 1}", color = if (isCenter) accent else muted.copy(alpha = 0.7f),
                        fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp))
                    Text(chapters[index].title, color = if (isCenter || chapters[index].selected) accent else ink,
                        fontSize = if (isCenter) 14.sp else 12.sp,
                        fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text("上下滑动 · 点选章节", color = muted, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 18.dp))
        }
    }
}
