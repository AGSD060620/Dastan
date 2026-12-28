package com.ricardo.dastan.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private val Paper = Color(0xFFF9F6F0)
private val LeafBlack = Color(0xFF0D0C0B)
private val VeinLight = Color(0xFFF3EAD8)
private val GoldVein = Color(0xFFB9B2A4)

/**
 * 开屏 v0.8：48 条细线从四面八方汇聚，勾勒出一片线条明确的黑色树叶，
 * 随后叶片填黑、主脉与侧脉逐条显现（叶片分明），字标淡入，最后整体淡出。
 * 点击任意处跳过。
 */
@Composable
fun LeafIntro(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2600, easing = FastOutSlowInEasing))
        finish()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = ((1f - progress.value) / 0.10f).coerceIn(0f, 1f)
        }.background(Paper).pointerInput(Unit) {
            detectTapGestures { finish() }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val center = Offset(size.width / 2f, size.height * 0.46f)
            val leafW = min(size.width * 0.52f, size.height * 0.30f)
            val leafH = leafW * 1.72f
            fun pt(x: Float, y: Float) = Offset(center.x + x * leafW / 2f, center.y + y * leafH / 2f)
            // 叶形：尖端在上、叶基在下，左右不对称带自然弧度
            fun leafPath(): Path = Path().apply {
                val base = pt(0f, 0.96f); val tip = pt(0.04f, -1f)
                moveTo(base.x, base.y)
                cubicTo(pt(-1.18f, 0.38f).x, pt(-1.18f, 0.38f).y,
                        pt(-0.98f, -0.55f).x, pt(-0.98f, -0.55f).y, tip.x, tip.y)
                cubicTo(pt(1.02f, -0.58f).x, pt(1.02f, -0.58f).y,
                        pt(1.06f, 0.36f).x, pt(1.06f, 0.36f).y, base.x, base.y)
                close()
            }
            val leaf = leafPath()
            val measure = PathMeasure().apply { setPath(leaf, false) }
            fun portion(path: Path, fraction: Float): Path {
                val m = PathMeasure().apply { setPath(path, false) }
                return Path().also { m.getSegment(0f, m.length * fraction.coerceIn(0f, 1f), it) }
            }
            // 阶段一（0~0.45）：48 条线从四面八方汇聚到叶缘各点
            val converge = (p / 0.45f).coerceIn(0f, 1f)
            val lineFade = (1f - (p - 0.42f) / 0.18f).coerceIn(0f, 1f)
            if (lineFade > 0f) {
                for (i in 0 until 48) {
                    val angle = 2.0 * PI * i / 48.0
                    val start = Offset(
                        center.x + cos(angle).toFloat() * size.width * 0.85f,
                        center.y + sin(angle).toFloat() * size.height * 0.62f,
                    )
                    // 汇聚终点均匀落在叶缘轮廓上
                    val tt = i / 48f
                    val sideSign = if (tt < 0.5f) -1f else 1f
                    val along = if (tt < 0.5f) tt * 2f else (tt - 0.5f) * 2f
                    val end = pt(sideSign * 0.95f * kotlin.math.sin(3.14159f * along), 0.96f - 1.96f * along)
                    val ctrl = Offset(
                        center.x + (start.x - center.x) * 0.30f + (end.x - center.x) * 0.35f,
                        center.y + (start.y - center.y) * 0.55f + (end.y - center.y) * 0.30f,
                    )
                    val path = Path().apply {
                        moveTo(start.x, start.y); quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
                    }
                    val stagger = (converge * 1.25f - (i % 6) * 0.04f).coerceIn(0f, 1f)
                    drawPath(portion(path, stagger),
                        LeafBlack.copy(alpha = lineFade * 0.50f),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            // 阶段二（0.38~0.62）：叶缘轮廓描线成形，线条明确
            val outline = ((p - 0.38f) / 0.24f).coerceIn(0f, 1f)
            if (outline > 0f) {
                drawPath(portion(leaf, outline), LeafBlack,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
            }
            // 阶段三（0.55~0.78）：叶片填黑
            val fill = ((p - 0.55f) / 0.23f).coerceIn(0f, 1f)
            if (fill > 0f) drawPath(leaf, LeafBlack.copy(alpha = fill))
            // 阶段四（0.66~0.92）：主脉 + 侧脉逐条生长，叶片分明
            val veinP = ((p - 0.66f) / 0.26f).coerceIn(0f, 1f)
            if (veinP > 0f) {
                fun mid(t: Float) = pt(0.05f * sin(PI * t).toFloat() + 0.04f * t, 0.96f - 1.96f * t)
                val rib = Path().apply {
                    val b = mid(0f); moveTo(b.x, b.y)
                    quadraticTo(center.x + leafW * 0.06f, center.y, mid(1f).x, mid(1f).y)
                }
                drawPath(portion(rib, veinP), VeinLight.copy(alpha = fill),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                for (i in 0 until 8) for (side in listOf(-1f, 1f)) {
                    val t = 0.08f + i * 0.105f
                    val endT = (t + 0.17f).coerceAtMost(0.97f)
                    val start = mid(t)
                    val widthAt = 0.80f * sin(PI * endT).toFloat().pow(0.8f)
                    val end = pt(side * widthAt, 0.96f - 1.96f * endT)
                    val branch = Path().apply {
                        moveTo(start.x, start.y)
                        quadraticTo(start.x + (end.x - start.x) * 0.60f,
                            start.y + (end.y - start.y) * 0.30f, end.x, end.y)
                    }
                    val bp = (veinP * 1.3f - i * 0.045f).coerceIn(0f, 1f)
                    drawPath(portion(branch, bp),
                        (if (i % 3 == 2) GoldVein else VeinLight).copy(alpha = fill * 0.92f),
                        style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round))
                    // 二级细脉
                    val midB = Offset(start.x + (end.x - start.x) * 0.55f,
                        start.y + (end.y - start.y) * 0.48f)
                    val twig = Path().apply {
                        moveTo(midB.x, midB.y)
                        quadraticTo(midB.x + side * leafW * 0.10f, midB.y - leafH * 0.05f,
                            midB.x + side * leafW * 0.16f, midB.y - leafH * 0.10f)
                    }
                    drawPath(portion(twig, bp), VeinLight.copy(alpha = fill * 0.55f),
                        style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round))
                }
                // 叶柄
                val stem = Path().apply {
                    val s = pt(-0.14f, 1.18f); val b = pt(0f, 0.96f)
                    moveTo(s.x, s.y); quadraticTo(b.x - leafW * 0.05f, b.y + leafH * 0.06f, b.x, b.y)
                }
                drawPath(portion(stem, veinP), LeafBlack.copy(alpha = fill),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp)
                .graphicsLayer { alpha = ((progress.value - 0.72f) / 0.2f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("达斯坦", color = LeafBlack, fontFamily = FontFamily.Serif,
                fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 10.sp)
            Spacer(Modifier.height(6.dp))
            Text("S H I S H I", color = LeafBlack.copy(alpha = 0.55f), fontSize = 11.sp, letterSpacing = 4.sp)
        }
    }
}
