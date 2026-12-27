package com.ricardo.dastan.ui.shelf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.ricardo.dastan.data.Book
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * 首页立体书需要的视觉数据：
 * 封面纹理（前、后封面共用）+ 从封面取出的书脊颜色。
 */
data class BookCoverVisual(
    val bitmap: Bitmap? = null,
    val spineColor: Color = Color(0xFF5B4A68),
    val glowColor: Color = Color(0xFF9480A8),
    val onSpineColor: Color = Color(0xFFFFF8EA),
    val aspect: Float = 0.70f,
)

private data class CoverPalette(val spine: Color, val glow: Color, val onSpine: Color)

@Composable
fun rememberBookCoverVisual(book: Book): BookCoverVisual {
    val context = LocalContext.current.applicationContext
    val fallback = rememberFallbackVisual(book)
    val visual by produceState(
        fallback,
        book.id, book.coverPath, book.coverColor, book.title, book.author,
    ) {
        value = withContext(Dispatchers.IO) { runCatching { loadBookCoverVisual(context, book, fallback) }.getOrDefault(fallback) }
    }
    return visual
}

private fun rememberFallbackVisual(book: Book): BookCoverVisual {
    val palette = paletteFromBase(Color(book.coverColor))
    return BookCoverVisual(spineColor = palette.spine, glowColor = palette.glow, onSpineColor = palette.onSpine)
}

private fun loadBookCoverVisual(context: Context, book: Book, fallback: BookCoverVisual): BookCoverVisual {
    val raw = when {
        book.format == "SAMPLE" -> runCatching {
            val resId = context.resources.getIdentifier("sample_cover", "drawable", context.packageName)
            if (resId == 0) null else BitmapFactory.decodeResource(context.resources, resId)
        }.getOrNull()
        book.coverPath.isBlank() -> null
        else -> runCatching {
            decodeCover(File(File(context.filesDir, "covers"), book.coverPath))
        }.getOrNull()
    }
    val bitmap = raw ?: buildFallbackCover(book)
    val palette = if (raw != null) extractPalette(raw, fallback.spineColor) else paletteFromBase(Color(book.coverColor))
    val aspect = (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.58f, 0.82f)
    return BookCoverVisual(bitmap, palette.spine, palette.glow, palette.onSpine, aspect)
}

private fun decodeCover(file: File): Bitmap? {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 900 || bounds.outHeight / sample > 1200) sample *= 2
    val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }) ?: return null
    if (decoded.width > 900 || decoded.height > 1200) {
        val scale = min(900f / decoded.width, 1200f / decoded.height)
        val scaled = Bitmap.createScaledBitmap(decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1), true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
    return decoded
}

/**
 * 从封面里挑一块「有存在感」的颜色：
 * 忽略纯白/纯黑背景，按色块占比与饱和度打分，再压暗成书脊色。
 */
private fun extractPalette(bitmap: Bitmap, fallback: Color): CoverPalette {
    val w = 44
    val h = max(1, (w * bitmap.height / bitmap.width.toFloat()).toInt().coerceIn(24, 60))
    val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    if (small !== bitmap) small.recycle()

    // bucket -> [count, sumR, sumG, sumB, sumSat]
    val buckets = HashMap<Int, FloatArray>()
    for (p in pixels) {
        val a = (p ushr 24) and 0xFF
        if (a < 160) continue
        val r = (p ushr 16) and 0xFF
        val g = (p ushr 8) and 0xFF
        val b = p and 0xFF
        val mx = maxOf(r, g, b)
        val mn = minOf(r, g, b)
        val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        val sat = if (mx == 0) 0f else (mx - mn).toFloat() / mx
        if (lum > 0.94f || lum < 0.045f || sat < 0.06f) continue
        val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
        val v = buckets.getOrPut(key) { FloatArray(5) }
        v[0] += 1f; v[1] += r; v[2] += g; v[3] += b; v[4] += sat
    }
    var best: FloatArray? = null
    var bestScore = 0f
    for (v in buckets.values) {
        if (v[0] < 2f) continue
        val avgSat = v[4] / v[0]
        val score = v[0] * (0.28f + avgSat * 1.65f)
        if (score > bestScore) { bestScore = score; best = v }
    }
    if (best == null || bestScore <= 0f) return paletteFromBase(fallback)
    val avgRgb = AndroidColor.rgb(
        (best[1] / best[0]).toInt().coerceIn(0, 255),
        (best[2] / best[0]).toInt().coerceIn(0, 255),
        (best[3] / best[0]).toInt().coerceIn(0, 255),
    )
    return paletteFromArgb(avgRgb)
}

private fun paletteFromBase(base: Color): CoverPalette = paletteFromArgb(base.toArgb())

private fun paletteFromArgb(argb: Int): CoverPalette {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    val spineHsv = hsv.copyOf()
    spineHsv[1] = spineHsv[1].coerceIn(0.34f, 0.78f)
    spineHsv[2] = spineHsv[2].coerceIn(0.26f, 0.52f)
    val spine = Color(AndroidColor.HSVToColor(spineHsv))

    val glowHsv = hsv.copyOf()
    glowHsv[1] = (glowHsv[1] * 0.72f).coerceIn(0.16f, 0.55f)
    glowHsv[2] = 0.86f
    val glow = Color(AndroidColor.HSVToColor(glowHsv))
    val onSpine = if (luminance(spine) > 0.56f) Color(0xFF271C18) else Color(0xFFFFF7E8)
    return CoverPalette(spine, glow, onSpine)
}

private fun luminance(c: Color): Float = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

private fun blend(a: Color, b: Color, amount: Float): Color = Color(
    red = a.red + (b.red - a.red) * amount,
    green = a.green + (b.green - a.green) * amount,
    blue = a.blue + (b.blue - a.blue) * amount,
    alpha = 1f,
)

/** 无封面时的兜底封面：根据封面色生成，保证被导入的纯文字书也有完整的前后封面。 */
private fun buildFallbackCover(book: Book): Bitmap {
    val base = Color(book.coverColor)
    val w = 600
    val h = 840
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val start = blend(base, Color(0xFFF6EDDB), 0.16f).toArgb()
    val mid = blend(base, Color(0xFF000000), 0.08f).toArgb()
    val end = blend(base, Color(0xFF000000), 0.48f).toArgb()
    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, w * 0.40f, h.toFloat(), intArrayOf(start, mid, end),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

    // 装饰：细边框 + 顶部光晕 + 底部弧线
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0x55FFF3D8
    }
    canvas.drawRoundRect(RectF(38f, 38f, w - 38f, h - 38f), 14f, 14f, line)
    canvas.drawLine(86f, 155f, 200f, 155f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCE6C587.toInt(); strokeWidth = 5f
    })
    val sparkle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFF6DF; style = Paint.Style.STROKE; strokeWidth = 1.5f }
    canvas.drawCircle(w * 0.82f, 190f, 74f, sparkle)
    canvas.drawCircle(w * 0.82f, 190f, 102f, sparkle)

    // 小字
    val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFF3D8.toInt(); textSize = 23f; letterSpacing = 0.18f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    canvas.drawText("D A S T A N", 86f, 228f, small)

    // 书名：自动换行，最多四行，字号自适应
    val title = book.title.trim().ifEmpty { "未命名" }
    val titleLines = wrapTitle(title, 6, 4)
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFF8EA.toInt(); isFakeBoldText = true
        typeface = Typeface.create("serif", Typeface.BOLD)
    }
    var titleSize = if (titleLines.size <= 2) 68f else 58f
    titlePaint.textSize = titleSize
    var maxWidth = titleLines.maxOfOrNull { titlePaint.measureText(it) } ?: 0f
    if (maxWidth > w - 150f) {
        titleSize *= (w - 150f) / maxWidth
        titlePaint.textSize = titleSize
    }
    val lineHeight = titleSize * 1.24f
    val blockHeight = lineHeight * titleLines.size
    val top = max(330f, h * 0.48f - blockHeight * 0.25f)
    titleLines.forEachIndexed { i, s ->
        canvas.drawText(s, w / 2f, top + i * lineHeight, titlePaint.apply { textAlign = Paint.Align.CENTER })
    }

    // 作者与底部
    val author = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xDDFFF3D8.toInt(); textSize = 30f; textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    canvas.drawText(book.author.trim().ifEmpty { "佚名" }.take(16), w / 2f, h - 112f, author)
    val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFF3D8.toInt(); textSize = 18f; letterSpacing = 0.14f; textAlign = Paint.Align.CENTER
    }
    canvas.drawText("本地阅读 · 私人藏书", w / 2f, h - 68f, foot)
    return bitmap
}

private fun wrapTitle(title: String, maxChars: Int, maxLines: Int): List<String> {
    val clean = title.replace(Regex("\\s+"), " ").trim()
    if (clean.length <= maxChars) return listOf(clean)
    val out = ArrayList<String>()
    var i = 0
    while (i < clean.length && out.size < maxLines) {
        val remaining = clean.length - i
        val take = if (out.size == maxLines - 1 && remaining > maxChars) {
            // 最后一行放不下时，留下能显示的最大部分并加省略号
            (maxChars - 1).coerceAtLeast(1)
        } else maxChars
        var end = (i + take).coerceAtMost(clean.length)
        if (end < clean.length && end > i) {
            val ch = clean[end]
            if (ch.isLetterOrDigit() || ch in "，。、：；！？") {
                val space = clean.lastIndexOf(' ', end - 1)
                if (space > i && end - space < maxChars) end = space
            }
        }
        if (end <= i) end = (i + maxChars).coerceAtMost(clean.length)
        out += clean.substring(i, end).trim()
        i = end
    }
    if (i < clean.length && out.isNotEmpty()) out[out.lastIndex] = out.last().trimEnd('.', '…') + "…"
    if (out.isEmpty()) out += "未命名"
    return out
}
