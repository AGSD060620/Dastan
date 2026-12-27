package com.ricardo.dastan.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.pow

private val Paper = Color(0xFFF9F6F0)
private val LeafInk = Color(0xFF141311)
private val VeinInk = Color(0xFFD4C9B5)

/** 细线从屏幕边缘汇聚，随后显出叶面与叶脉。 */
@Composable
fun LeafIntro(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1900, easing = LinearEasing))
        finish()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = ((1f - progress.value) / 0.13f).coerceIn(0f, 1f)
        }.background(Paper).pointerInput(Unit) {
            detectTapGestures { finish() }
        },
    ) {
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp)
                .graphicsLayer { alpha = ((progress.value - 0.55f) / 0.3f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("达斯坦", color = LeafInk, fontFamily = FontFamily.Serif,
                fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 10.sp)
            Spacer(Modifier.height(6.dp))
            Text("D A S T A N", color = LeafInk.copy(alpha = 0.55f), fontSize = 11.sp, letterSpacing = 4.sp)
        }
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val center = Offset(size.width / 2f, size.height / 2f)
            val leafW = min(size.width * 0.44f, size.height * 0.27f)
            val leafH = leafW * 1.65f
            fun point(x: Float, y: Float) =
                Offset(center.x + x * leafW / 2f, center.y + y * leafH / 2f)
            fun mid(t: Float) = point(0.07f * sin(PI * t).toFloat(), 0.94f - 1.94f * t)
            fun portion(path: Path, fraction: Float): Path {
                val measure = PathMeasure()
                measure.setPath(path, false)
                return Path().also { measure.getSegment(0f, measure.length * fraction.coerceIn(0f, 1f), it) }
            }
            val incoming = (p / 0.58f).coerceIn(0f, 1f)
            val lineAlpha = (1f - (p - 0.52f) / 0.30f).coerceIn(0f, 1f)
            if (lineAlpha > 0f) for (i in 0 until 24) {
                val angle = 2.0 * PI * i / 24.0
                val start = Offset(
                    center.x + cos(angle).toFloat() * size.width * 0.78f,
                    center.y + sin(angle).toFloat() * size.height * 0.72f,
                )
                val end = mid(0.08f + (i % 12) * 0.076f)
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(center.x + (start.x - center.x) * 0.32f,
                        center.y + (start.y - center.y) * 0.60f, end.x, end.y)
                }
                drawPath(portion(path, incoming), LeafInk.copy(alpha = lineAlpha * 0.55f),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))
            }
            val leaf = Path().apply {
                val base = point(0f, 0.94f)
                val tip = point(0f, -1f)
                val a = point(-1.15f, 0.35f)
                val b = point(-0.95f, -0.52f)
                val c = point(0.98f, -0.55f)
                val d = point(1.02f, 0.35f)
                moveTo(base.x, base.y)
                cubicTo(a.x, a.y, b.x, b.y, tip.x, tip.y)
                cubicTo(c.x, c.y, d.x, d.y, base.x, base.y)
                close()
            }
            val fill = ((p - 0.32f) / 0.28f).coerceIn(0f, 1f)
            if (fill > 0f) {
                drawPath(leaf, LeafInk.copy(alpha = fill))
                val veinProgress = ((p - 0.50f) / 0.34f).coerceIn(0f, 1f)
                val base = mid(0f)
                val tip = mid(1f)
                val rib = Path().apply {
                    moveTo(base.x, base.y)
                    quadraticTo(center.x + leafW * 0.07f, center.y, tip.x, tip.y)
                }
                drawPath(portion(rib, veinProgress), VeinInk.copy(alpha = fill),
                    style = Stroke(width = 1.7f.dp.toPx(), cap = StrokeCap.Round))
                for (i in 0 until 7) for (side in listOf(-1f, 1f)) {
                    val t = 0.10f + i * 0.105f
                    val endT = (t + 0.16f).coerceAtMost(0.97f)
                    val start = mid(t)
                    val end = point(side * 0.68f * sin(PI * endT).toFloat().pow(0.85f),
                        0.94f - 1.94f * endT)
                    val branch = Path().apply {
                        moveTo(start.x, start.y)
                        quadraticTo(start.x + (end.x - start.x) * 0.62f,
                            start.y + (end.y - start.y) * 0.35f, end.x, end.y)
                    }
                    drawPath(portion(branch, veinProgress), VeinInk.copy(alpha = fill * 0.85f),
                        style = Stroke(width = 0.9f.dp.toPx(), cap = StrokeCap.Round))
                }
                val stem = Path().apply {
                    val start = point(-0.10f, 1.12f)
                    moveTo(start.x, start.y)
                    quadraticTo(base.x, base.y + leafH * 0.03f, base.x, base.y)
                }
                drawPath(stem, LeafInk.copy(alpha = fill), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}
