package com.ricardo.dastan.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class Dust(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float, val gold: Boolean)

/**
 * 星尘墨夜背景 v0.8：深底渐变 + 淡紫/鎏金双极光缓慢漂移 + 上升的墨尘微粒 + 细弧线。
 * 纯 Canvas 绘制，跟随主题深浅；浅色模式自动收敛为暖纸上的淡光晕。
 */
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier, glow: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val transition = rememberInfiniteTransition(label = "ambient")
    val drift by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift",
    )
    val dust = remember {
        val rnd = Random(20261227)
        List(84) {
            Dust(rnd.nextFloat(), rnd.nextFloat(), 0.8f + rnd.nextFloat() * 2.2f,
                rnd.nextFloat() * (2f * PI).toFloat(), 0.25f + rnd.nextFloat() * 0.8f,
                rnd.nextFloat() < 0.28f)
        }
    }
    val base = scheme.background
    val lavender = glow ?: scheme.primary
    val gold = Color(0xFFD9B36A)
    Canvas(modifier.fillMaxSize()) {
        // 底色纵深渐变
        drawRect(Brush.verticalGradient(listOf(
            base,
            if (dark) Color(0xFF1B1512) else Color(0xFFF4ECDC),
            base,
        )))
        val w = size.width; val h = size.height
        // 双极光光晕（缓慢漂移）
        val ax = w * (0.22f + 0.14f * drift); val ay = h * (0.16f + 0.05f * sin(drift * PI).toFloat())
        drawCircle(
            Brush.radialGradient(listOf(lavender.copy(alpha = if (dark) 0.30f else 0.20f), Color.Transparent),
                center = Offset(ax, ay), radius = w * 0.85f),
            radius = w * 0.85f, center = Offset(ax, ay),
        )
        val bx = w * (0.86f - 0.12f * drift); val by = h * (0.72f - 0.06f * drift)
        drawCircle(
            Brush.radialGradient(listOf(gold.copy(alpha = if (dark) 0.16f else 0.13f), Color.Transparent),
                center = Offset(bx, by), radius = w * 0.75f),
            radius = w * 0.75f, center = Offset(bx, by),
        )
        // 细弧线（扇形目录的呼应，像远处的轨道）
        val ringColor = scheme.onBackground.copy(alpha = if (dark) 0.05f else 0.06f)
        for (i in 0 until 3) {
            val r = w * (0.55f + i * 0.28f)
            drawArc(ringColor, startAngle = -38f, sweepAngle = 150f, useCenter = false,
                topLeft = Offset(w * 0.5f - r, h * 1.08f - r),
                size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f))
        }
        // 上升墨尘
        val t = drift
        for (d in dust) {
            val yy = ((d.y - t * 0.06f * d.speed) % 1f + 1f) % 1f
            val xx = d.x + 0.012f * sin(d.phase + t * 6.28f * d.speed)
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(d.phase * 3f + t * 12.56f * d.speed))
            val c = if (d.gold) gold else lavender
            drawCircle(c.copy(alpha = (if (dark) 0.55f else 0.38f) * twinkle),
                radius = d.r, center = Offset(xx * w, yy * h))
        }
        // 底部收暗，托住胶囊导航
        drawRect(Brush.verticalGradient(
            listOf(Color.Transparent, base.copy(alpha = if (dark) 0.55f else 0.35f)),
            startY = h * 0.82f, endY = h,
        ))
    }
}
