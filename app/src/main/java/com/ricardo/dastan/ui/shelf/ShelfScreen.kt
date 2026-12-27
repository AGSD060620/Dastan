package com.ricardo.dastan.ui.shelf

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.R
import com.ricardo.dastan.data.Book
import com.ricardo.dastan.ui.components.AmbientBackdrop
import com.ricardo.dastan.ui.components.frostedGlass
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * 书架首页 v0.8「星尘墨夜」：星尘极光背景、封面取色光晕托住悬浮 3D 书、
 * 进度环 + 玻璃继续阅读。入场分层淡入上浮。
 */
@Composable
fun ShelfScreen(book: Book, onOpen: (Book) -> Unit) {
    val visual = rememberBookCoverVisual(book)
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hasProgress = book.progress > 0.0001f || book.chapterIndex > 0 || book.scrollOffset > 0
    val pct = (book.progress.coerceIn(0f, 1f) * 100f).roundToInt()
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..8 -> "清晨好"; in 9..11 -> "上午好"; in 12..13 -> "午间好"
        in 14..17 -> "下午好"; in 18..22 -> "晚上好"; else -> "夜深了"
    }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(book.id) { enter.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    fun layer(i: Int): Modifier {
        val p = ((enter.value - i * 0.12f) / 0.6f).coerceIn(0f, 1f)
        return Modifier.graphicsLayer { alpha = p; translationY = (1f - p) * 26f }
    }

    Box(Modifier.fillMaxSize()) {
        AmbientBackdrop(glow = visual.glowColor)
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(layer(0).fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.dastan_wordmark),
                    contentDescription = "达斯坦",
                    modifier = Modifier.height(38.dp).aspectRatio(925f / 588f),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(ink.copy(alpha = 0.92f)),
                )
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(6.dp))
                    Text(if (book.lastReadAt > 0L) "上次在读" else "今日书架",
                        color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp)
                }
            }
            Text("$greeting · 让文字陪你走过片刻时光",
                modifier = layer(0).fillMaxWidth().padding(top = 4.dp),
                color = muted, fontSize = 11.sp, letterSpacing = 0.6.sp)

            // 悬浮 3D 书 + 封面色光晕 + 地面倒影光
            Box(layer(1).fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height * 0.52f)
                    val r = size.minDimension * 0.62f
                    drawCircle(Brush.radialGradient(
                        listOf(visual.glowColor.copy(alpha = 0.42f), Color.Transparent),
                        center = c, radius = r), radius = r, center = c)
                    // 地面椭圆光斑
                    drawOval(Brush.radialGradient(
                        listOf(visual.glowColor.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(c.x, size.height * 0.90f), radius = size.width * 0.34f),
                        topLeft = Offset(c.x - size.width * 0.34f, size.height * 0.90f - 16.dp.toPx()),
                        size = Size(size.width * 0.68f, 32.dp.toPx()))
                }
                BookPrototype(book = book, visual = visual, onOpen = { onOpen(book) },
                    modifier = Modifier.fillMaxSize())
            }

            Text(if (hasProgress) "继 续 上 次 的 阅 读" else "从 第 一 本 书 开 始",
                modifier = layer(2), color = accent, fontSize = 11.sp,
                fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            Text(book.title, modifier = layer(2), fontSize = 27.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif, color = ink,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(book.author, modifier = layer(2), fontSize = 13.sp, color = ink.copy(alpha = 0.58f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))

            // 进度环 + 章节信息玻璃条
            Row(
                layer(3).fillMaxWidth().frostedGlass(RoundedCornerShape(22.dp), elevation = 6.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 4.dp.toPx()
                        drawArc(ink.copy(alpha = 0.10f), -90f, 360f, false,
                            Offset(stroke / 2, stroke / 2),
                            Size(size.width - stroke, size.height - stroke),
                            style = Stroke(stroke, cap = StrokeCap.Round))
                        if (book.progress > 0f) drawArc(
                            Brush.sweepGradient(listOf(accent, Color(0xFFD9B36A), accent)),
                            -90f, 360f * book.progress.coerceIn(0f, 1f), false,
                            Offset(stroke / 2, stroke / 2),
                            Size(size.width - stroke, size.height - stroke),
                            style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Text("$pct%", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (hasProgress) "读到第 ${book.chapterIndex + 1} 章" else "还没开始",
                        color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(if (hasProgress) "进度已自动保存" else "打开后会记住进度",
                        color = muted, fontSize = 11.sp)
                }
                Text(book.format, color = muted, fontSize = 10.sp, letterSpacing = 1.sp,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(ink.copy(alpha = 0.07f)).padding(horizontal = 7.dp, vertical = 3.dp))
            }
            Spacer(Modifier.height(14.dp))

            // 渐变玻璃 CTA
            Box(
                layer(4).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(
                        accent.copy(alpha = 0.92f), Color(0xFF9A7BC0), Color(0xFFD9B36A).copy(alpha = 0.85f))))
                    .clickable { onOpen(book) },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (hasProgress) "继续阅读" else "翻开这本书",
                    color = Color(0xFF1D1526), fontSize = 15.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            }
            Spacer(Modifier.height(9.dp))
            Text("左右拖动旋转 · 点击书封翻开", modifier = layer(4),
                fontSize = 11.sp, color = ink.copy(alpha = 0.34f), textAlign = TextAlign.Center)
        }
    }
}
