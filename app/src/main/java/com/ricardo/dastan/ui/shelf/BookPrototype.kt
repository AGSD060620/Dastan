package com.ricardo.dastan.ui.shelf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.data.Book
import kotlinx.coroutines.delay
import kotlin.math.*
/**
 * 首页立体书【交互原型】：Compose Canvas 绘制带厚度/书脊/书页侧边/光影的书，
 * 手势旋转+松手惯性。明确标注：这是 Filament 真 3D 接入前的原型，不是真 3D，
 * 也不是图片旋转。真实现见 book3d 模块 FilamentBookRenderer。
 */
@Composable
fun BookPrototype(book: Book, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    var rotY by remember { mutableFloatStateOf(-18f) }
    var rotX by remember { mutableFloatStateOf(6f) }
    var velY by remember { mutableFloatStateOf(0f) }
    var velX by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        while (!dragging && (abs(velY) > 0.05f || abs(velX) > 0.05f)) {
            rotY = (rotY + velY).coerceIn(-55f, 55f); rotX = (rotX + velX).coerceIn(-25f, 25f)
            velY *= 0.94f; velX *= 0.94f; delay(16)
        }
    }
    val textMeasurer = rememberTextMeasurer()
    Box(modifier.size(width = 250.dp, height = 360.dp)
        .pointerInput(Unit) { detectTapGestures(onTap = { onOpen() }) }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { dragging = true; velY = 0f; velX = 0f },
                onDragEnd = { dragging = false },
                onDragCancel = { dragging = false },
            ) { change, drag ->
                change.consume()
                velY = drag.x * 0.12f; velX = -drag.y * 0.06f
                rotY = (rotY + velY).coerceIn(-55f, 55f)
                rotX = (rotX + velX).coerceIn(-25f, 25f)
            }
        }) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width * 0.62f; val h = size.height * 0.82f
            val cx = size.width / 2f; val cy = size.height / 2f
            val sy = sin(Math.toRadians(rotY.toDouble())).toFloat()
            val cyv = cos(Math.toRadians(rotY.toDouble())).toFloat()
            val sx = sin(Math.toRadians(rotX.toDouble())).toFloat()
            val thick = 26f
            val coverW = w * (0.35f + 0.65f * abs(cyv))
            val skew = sy * 18f; val lift = sx * 14f
            val left = cx - coverW / 2f; val top = cy - h / 2f + lift
            // 地面阴影
            drawOval(Color.Black.copy(alpha = 0.18f),
                topLeft = Offset(cx - w * 0.55f, cy + h / 2f + 18f),
                size = androidx.compose.ui.geometry.Size(w * 1.1f, 34f))
            val base = Color(book.coverColor)
            // 书页侧边（右侧厚度）
            val pagePath = Path().apply {
                moveTo(left + coverW, top + skew); lineTo(left + coverW + thick * abs(sy) + 6f, top + skew - 8f)
                lineTo(left + coverW + thick * abs(sy) + 6f, top + h - skew - 8f); lineTo(left + coverW, top + h - skew); close()
            }
            drawPath(pagePath, Color(0xFFF3EAD8))
            // 书脊（左侧厚度）
            val spinePath = Path().apply {
                moveTo(left, top - skew); lineTo(left - thick * abs(sy) - 4f, top - skew + 6f)
                lineTo(left - thick * abs(sy) - 4f, top + h + skew + 6f); lineTo(left, top + h + skew); close()
            }
            drawPath(spinePath, base.copy(alpha = 0.75f))
            // 封面（平行四边形透视）
            val coverPath = Path().apply {
                moveTo(left, top - skew); lineTo(left + coverW, top + skew)
                lineTo(left + coverW, top + h - skew); lineTo(left, top + h + skew); close()
            }
            val shade = 0.82f + 0.18f * cyv
            drawPath(coverPath, Brush.linearGradient(
                listOf(base.copy(alpha = shade), base.copy(alpha = 0.92f)),
                start = Offset(left, top), end = Offset(left + coverW, top + h)))
            // 封面内框与书名
            drawPath(coverPath, Color.White.copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            val title = textMeasurer.measure(book.title, TextStyle(color = Color(0xFFF7F0E1), fontSize = 26.sp))
            drawText(title, topLeft = Offset(cx - title.size.width / 2f, top + h * 0.30f))
            val author = textMeasurer.measure(book.author, TextStyle(color = Color(0xFFE8DCC4), fontSize = 15.sp))
            drawText(author, topLeft = Offset(cx - author.size.width / 2f, top + h * 0.30f + 52f))
        }
    }
}
