package com.ricardo.dastan.ui.shelf

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.data.Book
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 首页的 3D 悬浮书。
 *
 * 和旧版的区别：
 * - 现在有完整的六个面（前封、后封、书脊、书口、书顶、书底），用透视投影画出来，
 *   不再只是把一张平面卡片斜切一下；
 * - 前封、后封都画真实封面图；书脊用从封面上取出的颜色 + 竖排书名；
 * - 书本带轻微的上下悬浮，拖动可以旋转到书脊和封底，松手有惯性。
 *
 * 这里仍然是 Compose Canvas 的实时 3D 投影（没有引入 Filament），
 * 对阅读器的首页来说足够轻，也不增加原生库体积。
 */

private data class P3(val x: Float, val y: Float, val z: Float)
private data class P2(val x: Float, val y: Float, val z: Float = 0f)

private enum class FaceKind { FRONT, BACK, SPINE, PAGES, TOP, BOTTOM }

private data class Face(
    val kind: FaceKind,
    val corners: List<P3>,
    val normal: P3,
)

@Composable
fun BookPrototype(
    book: Book,
    visual: BookCoverVisual,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var rotY by remember(book.id) { mutableFloatStateOf(24f) }
    var rotX by remember(book.id) { mutableFloatStateOf(-8f) }
    val roll = -2.5f
    var velY by remember(book.id) { mutableFloatStateOf(0f) }
    var velX by remember(book.id) { mutableFloatStateOf(0f) }
    var dragging by remember(book.id) { mutableStateOf(false) }

    LaunchedEffect(dragging, book.id) {
        while (!dragging && (abs(velY) > 0.05f || abs(velX) > 0.05f)) {
            rotY += velY
            rotX = (rotX + velX).coerceIn(-32f, 32f)
            velY *= 0.94f
            velX *= 0.92f
            delay(16)
        }
    }

    val floatTransition = rememberInfiniteTransition(label = "book-float")
    val bob by floatTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bob",
    )
    val glow by floatTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow",
    )

    val textMeasurer = rememberTextMeasurer()
    val spineChars = remember(book.id, book.title, visual.onSpineColor) {
        val raw = book.title.trim().filterNot { it.isWhitespace() }.ifEmpty { "未命名" }
        val chars = if (raw.length > 10) raw.take(9) + "…" else raw
        val sizeSp = when {
            chars.length <= 5 -> 15f
            chars.length <= 8 -> 13f
            else -> 11.5f
        }
        val style = TextStyle(
            color = visual.onSpineColor,
            fontSize = sizeSp.sp,
            fontWeight = FontWeight.SemiBold,
        )
        chars.map { ch -> textMeasurer.measure(ch.toString(), style) }
    }

    val texturePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
    val textureMatrix = remember { Matrix() }
    val latestOnOpen by rememberUpdatedState(onOpen)

    Box(
        modifier
            .pointerInput(book.id) {
                detectTapGestures(onTap = { latestOnOpen() })
            }
            .pointerInput(book.id) {
                detectDragGestures(
                    onDragStart = {
                        dragging = true
                        velY = 0f
                        velX = 0f
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, drag ->
                    change.consume()
                    val dx = drag.x
                    val dy = drag.y
                    velY = dx * 0.30f
                    velX = -dy * 0.24f
                    rotY += velY
                    rotX = (rotX + velX).coerceIn(-32f, 32f)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawFloatingBook(
                book = book,
                visual = visual,
                rotY = rotY,
                rotX = rotX,
                rotZ = roll,
                bobPx = bob.dp.toPx(),
                glowPulse = glow,
                spineChars = spineChars,
                texturePaint = texturePaint,
                textureMatrix = textureMatrix,
            )
        }
    }
}

private fun DrawScope.drawFloatingBook(
    book: Book,
    visual: BookCoverVisual,
    rotY: Float,
    rotX: Float,
    rotZ: Float,
    bobPx: Float,
    glowPulse: Float,
    spineChars: List<TextLayoutResult>,
    texturePaint: Paint,
    textureMatrix: Matrix,
) {
    val cx = size.width / 2f
    val cy = size.height * 0.475f + bobPx
    val aspect = visual.aspect.coerceIn(0.58f, 0.82f)
    // 同时受宽度与高度约束，保证旋转后仍不会碰到屏幕边缘。
    val bookH = minOf(size.height * 0.79f, size.width * 0.88f / aspect)
    val bookW = bookH * aspect
    val thick = bookW * 0.21f
    val hw = bookW / 2f
    val hh = bookH / 2f
    val ht = thick / 2f
    val cameraDist = bookW * 3.5f + 40f

    // 光晕：颜色来自封面，跟着悬浮轻微呼吸。
    val glowCenter = Offset(cx, cy + bookH * 0.02f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                visual.glowColor.copy(alpha = 0.30f * glowPulse),
                visual.glowColor.copy(alpha = 0.10f * glowPulse),
                Color.Transparent,
            ),
            center = glowCenter,
            radius = maxOf(bookW * 1.0f, bookH * 0.68f),
        ),
        topLeft = Offset(cx - bookW * 1.32f, cy - bookH * 0.66f),
        size = Size(bookW * 2.64f, bookH * 1.36f),
    )

    // 水中倒影：封面镜像压扁 + 渐隐 + 横向涟漪（深浅色都成立，不用转盘/光斑）
    val waterY = cy + bookH * 0.565f
    visual.bitmap?.takeIf { !it.isRecycled }?.let { bmp ->
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val rw = bookW * 0.94f; val rh = bookH * 0.46f
            val left = cx - rw / 2f
            val layer = native.saveLayer(left, waterY, left + rw, waterY + rh, null)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 105 }
            // 纵向镜像并压扁，模拟水面反射
            native.save()
            native.translate(0f, waterY * 2f)
            native.scale(1f, -0.46f)
            native.drawBitmap(bmp, null,
                android.graphics.RectF(left, waterY - bookH, left + rw, waterY), paint)
            native.restore()
            // 向下渐隐
            val mask = Paint().apply {
                shader = android.graphics.LinearGradient(0f, waterY, 0f, waterY + rh,
                    android.graphics.Color.argb(200, 0, 0, 0),
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Shader.TileMode.CLAMP)
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            }
            native.drawRect(left, waterY, left + rw, waterY + rh, mask)
            native.restoreToCount(layer)
        }
    }
    // 涟漪：几道错开的细弧线，随悬浮呼吸
    for (i in 0 until 4) {
        val ry = waterY + (6 + i * 13).dp.toPx()
        val rw = bookW * (0.62f + i * 0.16f)
        drawArc(
            color = visual.glowColor.copy(alpha = (0.30f - i * 0.06f) * glowPulse),
            startAngle = 12f, sweepAngle = 156f, useCenter = false,
            topLeft = Offset(cx - rw / 2f, ry - 7.dp.toPx()),
            size = Size(rw, 14.dp.toPx()),
            style = Stroke(width = 1.4f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }

    val faces = buildBookFaces(hw, hh, ht)
    val projected = faces.map { f ->
        val ppts = f.corners.map { project(rotatePoint(it, rotX, rotY, rotZ), cx, cy, cameraDist) }
        val n = rotatePoint(f.normal, rotX, rotY, rotZ)
        Triple(f, ppts, n)
    }
    // 背面剔除；剩下的面按平均深度由远到近排序。
    val visible = projected
        .filter { (_, _, n) -> n.z > 0.01f }
        .sortedBy { (_, pts, _) -> pts.sumOf { it.z.toDouble() } / pts.size }

    var spinePoints: List<P2>? = null
    for ((face, pts, n) in visible) {
        val path = pts.toComposePath()
        when (face.kind) {
            FaceKind.FRONT, FaceKind.BACK -> {
                drawCoverFace(path, pts, n, face.kind, visual, texturePaint, textureMatrix)
            }
            FaceKind.SPINE -> {
                drawSpineFace(path, pts, n, visual)
                spinePoints = pts
            }
            FaceKind.PAGES, FaceKind.TOP, FaceKind.BOTTOM -> {
                drawPaperFace(path, pts, n, face.kind)
            }
        }
        // 极细的边框让各个面在边缘处更清晰。
        drawPath(path, Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.2f))
    }
    spinePoints?.let { drawSpineTitle(it, spineChars, visual.onSpineColor) }
}

private fun buildBookFaces(hw: Float, hh: Float, ht: Float): List<Face> {
    // 世界坐标：x 向右、y 向下、z 朝向观看者。
    // front/back 的角点按“从该面看过去的左上、右上、右下、左下”排列。
    val front = Face(
        FaceKind.FRONT,
        listOf(P3(-hw, -hh, ht), P3(hw, -hh, ht), P3(hw, hh, ht), P3(-hw, hh, ht)),
        P3(0f, 0f, 1f),
    )
    val back = Face(
        FaceKind.BACK,
        listOf(P3(hw, -hh, -ht), P3(-hw, -hh, -ht), P3(-hw, hh, -ht), P3(hw, hh, -ht)),
        P3(0f, 0f, -1f),
    )
    val right = Face(
        FaceKind.PAGES,
        listOf(P3(hw, -hh, ht), P3(hw, -hh, -ht), P3(hw, hh, -ht), P3(hw, hh, ht)),
        P3(1f, 0f, 0f),
    )
    val spine = Face(
        FaceKind.SPINE,
        listOf(P3(-hw, -hh, ht), P3(-hw, -hh, -ht), P3(-hw, hh, -ht), P3(-hw, hh, ht)),
        P3(-1f, 0f, 0f),
    )
    val top = Face(
        FaceKind.TOP,
        listOf(P3(-hw, -hh, -ht), P3(hw, -hh, -ht), P3(hw, -hh, ht), P3(-hw, -hh, ht)),
        P3(0f, -1f, 0f),
    )
    val bottom = Face(
        FaceKind.BOTTOM,
        listOf(P3(-hw, hh, -ht), P3(hw, hh, -ht), P3(hw, hh, ht), P3(-hw, hh, ht)),
        P3(0f, 1f, 0f),
    )
    return listOf(front, back, spine, right, top, bottom)
}

private fun rotatePoint(p: P3, rx: Float, ry: Float, rz: Float): P3 {
    val radY = Math.toRadians(ry.toDouble())
    val radX = Math.toRadians(rx.toDouble())
    val radZ = Math.toRadians(rz.toDouble())
    val cy = cos(radY).toFloat(); val sy = sin(radY).toFloat()
    val cx = cos(radX).toFloat(); val sx = sin(radX).toFloat()
    val cz = cos(radZ).toFloat(); val sz = sin(radZ).toFloat()

    val x1 = p.x * cy + p.z * sy
    val z1 = -p.x * sy + p.z * cy
    val y2 = p.y * cx - z1 * sx
    val z2 = p.y * sx + z1 * cx
    val x3 = x1 * cz - y2 * sz
    val y3 = x1 * sz + y2 * cz
    return P3(x3, y3, z2)
}

private fun project(p: P3, cx: Float, cy: Float, cameraDist: Float): P2 {
    val f = cameraDist / (cameraDist - p.z)
    return P2(cx + p.x * f, cy + p.y * f, p.z)
}

private fun List<P2>.toComposePath(): Path = Path().apply {
    moveTo(first().x, first().y)
    for (i in 1 until size) lineTo(this@toComposePath[i].x, this@toComposePath[i].y)
    close()
}

private fun List<P2>.toAndroidPath(): AndroidPath = AndroidPath().apply {
    moveTo(first().x, first().y)
    for (i in 1 until size) lineTo(this@toAndroidPath[i].x, this@toAndroidPath[i].y)
    close()
}

private fun DrawScope.drawCoverFace(
    path: Path,
    pts: List<P2>,
    normal: P3,
    kind: FaceKind,
    visual: BookCoverVisual,
    texturePaint: Paint,
    textureMatrix: Matrix,
) {
    val base = if (kind == FaceKind.BACK) visual.spineColor else Color(0xFF4A3A52)
    drawPath(
        path,
        Brush.linearGradient(
            colors = listOf(base.copy(alpha = 0.86f), base.copy(alpha = 0.96f)),
            start = Offset(pts[0].x, pts[0].y),
            end = Offset(pts[2].x, pts[2].y),
        ),
    )
    val bmp: Bitmap? = visual.bitmap
    if (bmp != null && !bmp.isRecycled) {
        val quad = pts.toAndroidPath()
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val save = native.save()
            native.clipPath(quad)
            if (textureMatrix.setPolyToPoly(
                    floatArrayOf(0f, 0f, bmp.width.toFloat(), 0f,
                        bmp.width.toFloat(), bmp.height.toFloat(), 0f, bmp.height.toFloat()),
                    0,
                    floatArrayOf(pts[0].x, pts[0].y, pts[1].x, pts[1].y,
                        pts[2].x, pts[2].y, pts[3].x, pts[3].y),
                    0, 4,
                )
            ) {
                native.drawBitmap(bmp, textureMatrix, texturePaint)
            }
            native.restoreToCount(save)
        }
    }

    // 随朝向变化的明暗：正面亮，转到侧面自然变暗；封底稍暗。
    val light = normalized(P3(-0.38f, -0.52f, 1f))
    val dot = (normal.x * light.x + normal.y * light.y + normal.z * light.z).coerceIn(0f, 1f)
    val shade = ((1f - (0.58f + 0.42f * dot)) * 0.65f + if (kind == FaceKind.BACK) 0.10f else 0f)
        .coerceIn(0f, 0.48f)
    drawPath(path, Color.Black.copy(alpha = shade))

    // 左上高光 + 右下阴影，模拟一层薄薄的环境光。
    drawPath(
        path,
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.13f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.16f),
            ),
            start = Offset(pts[0].x, pts[0].y),
            end = Offset(pts[2].x, pts[2].y),
        ),
    )
}

private fun DrawScope.drawSpineFace(
    path: Path,
    pts: List<P2>,
    normal: P3,
    visual: BookCoverVisual,
) {
    val base = visual.spineColor
    val light = blendColor(base, Color.White, 0.22f)
    val dark = blendColor(base, Color.Black, 0.34f)
    drawPath(
        path,
        Brush.linearGradient(
            colors = listOf(light, base, dark),
            start = Offset(pts[0].x, pts[0].y),
            end = Offset(pts[2].x, pts[2].y),
        ),
    )
    // 书脊靠近封面的一侧有一条高光压线。
    drawLine(
        color = Color.White.copy(alpha = 0.26f),
        start = Offset(pts[0].x, pts[0].y),
        end = Offset(pts[3].x, pts[3].y),
        strokeWidth = 1.6f,
    )
    val lightDir = normalized(P3(-0.38f, -0.52f, 1f))
    val dot = (normal.x * lightDir.x + normal.y * lightDir.y + normal.z * lightDir.z).coerceIn(0f, 1f)
    val shade = (1f - (0.50f + 0.50f * dot)).coerceIn(0f, 0.45f)
    drawPath(path, Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.06f), Color.Black.copy(alpha = shade)),
        start = Offset(pts[0].x, pts[0].y), end = Offset(pts[2].x, pts[2].y),
    ))
    drawPath(path, Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.2f))
}

private fun DrawScope.drawSpineTitle(
    pts: List<P2>,
    layouts: List<TextLayoutResult>,
    color: Color,
) {
    if (layouts.isEmpty()) return
    // 书脊四个角顺序：top-front, top-back, bottom-back, bottom-front
    val topCenter = P2((pts[0].x + pts[1].x) / 2f, (pts[0].y + pts[1].y) / 2f)
    val bottomCenter = P2((pts[3].x + pts[2].x) / 2f, (pts[3].y + pts[2].y) / 2f)
    val length = hypot(bottomCenter.x - topCenter.x, bottomCenter.y - topCenter.y)
    if (length < 10f) return
    val gap = 3f
    val total = layouts.sumOf { it.size.height.toDouble() }.toFloat() + gap * (layouts.size - 1)
    // 书脊宽度有限：竖排书名既不能超出上下两端，也不能压到封面上。
    val spineWidth = minOf(abs(pts[1].x - pts[0].x), abs(pts[2].x - pts[3].x))
    val maxGlyphWidth = layouts.maxOfOrNull { it.size.width }?.toFloat() ?: 0f
    val widthFit = if (maxGlyphWidth > spineWidth * 0.82f && maxGlyphWidth > 0f) {
        spineWidth * 0.82f / maxGlyphWidth
    } else 1f
    val heightFit = if (total > length * 0.72f) (length * 0.72f) / total else 1f
    val fit = minOf(1f, widthFit, heightFit)
    var cursor = (length - total * fit) / 2f
    val startOffset = Offset(
        topCenter.x + (bottomCenter.x - topCenter.x) * (cursor / length),
        topCenter.y + (bottomCenter.y - topCenter.y) * (cursor / length),
    )
    for (layout in layouts) {
        val h = layout.size.height * fit
        val t = (cursor + h / 2f) / length
        val centerX = topCenter.x + (bottomCenter.x - topCenter.x) * t
        val centerY = topCenter.y + (bottomCenter.y - topCenter.y) * t
        if (fit < 0.98f) {
            withTransform({
                scale(fit, fit, pivot = Offset(centerX, centerY))
            }) {
                drawText(
                    layout,
                    topLeft = Offset(centerX - layout.size.width / 2f, centerY - h / fit / 2f),
                    color = color,
                )
            }
        } else {
            drawText(
                layout,
                topLeft = Offset(centerX - layout.size.width / 2f, centerY - h / 2f),
                color = color,
            )
        }
        cursor += h + gap * fit
    }
}

private fun DrawScope.drawPaperFace(
    path: Path,
    pts: List<P2>,
    normal: P3,
    kind: FaceKind,
) {
    val topColor = Color(0xFFF8F0DF)
    val bottomColor = Color(0xFFD9C7A6)
    drawPath(
        path,
        Brush.linearGradient(
            colors = listOf(topColor, Color(0xFFEAD9BC), bottomColor),
            start = Offset(pts[0].x, pts[0].y),
            end = Offset(pts[2].x, pts[2].y),
        ),
    )
    // 书页的细线：书口是竖向纸页线，书顶/书底是横向纸页层。
    val lines = if (kind == FaceKind.PAGES) 11 else 6
    for (i in 1 until lines) {
        val t = i.toFloat() / lines
        val a: P2
        val b: P2
        if (kind == FaceKind.PAGES) {
            a = lerp(pts[0], pts[1], t)
            b = lerp(pts[3], pts[2], t)
        } else {
            a = lerp(pts[0], pts[3], t)
            b = lerp(pts[1], pts[2], t)
        }
        drawLine(
            color = Color(0xFF8A7250).copy(alpha = 0.20f),
            start = Offset(a.x, a.y),
            end = Offset(b.x, b.y),
            strokeWidth = 1.0f,
        )
    }
    val light = normalized(P3(-0.38f, -0.52f, 1f))
    val dot = (normal.x * light.x + normal.y * light.y + normal.z * light.z).coerceIn(0f, 1f)
    val shade = (1f - (0.62f + 0.38f * dot)).coerceIn(0f, 0.45f)
    drawPath(path, Color.Black.copy(alpha = shade))
}

private fun lerp(a: P2, b: P2, t: Float): P2 =
    P2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t)

private fun normalized(v: P3): P3 {
    val len = kotlin.math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(0.0001f)
    return P3(v.x / len, v.y / len, v.z / len)
}

private fun blendColor(a: Color, b: Color, amount: Float): Color = Color(
    red = a.red + (b.red - a.red) * amount,
    green = a.green + (b.green - a.green) * amount,
    blue = a.blue + (b.blue - a.blue) * amount,
    alpha = 1f,
)
