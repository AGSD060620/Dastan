package com.ricardo.dastan.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 达斯坦统一色板（依布拉音 2026-12-26）：暖白 + 深灰 + 淡紫，一套用到底。
 * 浅色：暖白底、深灰字、淡紫选中；深色：同色系的暖深灰底、暖白字、淡紫选中。
 * 各页面（书架/藏书/我的/阅读浮层）只从这里取色，不再各写一套。
 */
object DastanPalette {
    val WarmWhite = Color(0xFFF9F6F0)      // 暖白底
    val WarmSurface = Color(0xFFF1EADD)    // 暖白次级面（搜索框等）
    val Ink = Color(0xFF2B2620)            // 深灰主文字
    val Muted = Color(0xFF6E6659)          // 深灰次要文字
    val Lavender = Color(0xFFD8B9E8)       // 淡紫选中
    val LavenderDeep = Color(0xFF6D5292)   // 淡紫系强调（浅底上保证对比度）
    val DarkBg = Color(0xFF161210)         // 深色模式暖深灰底
    val DarkSurface = Color(0xFF241D18)    // 深色模式次级面
    val DarkInk = Color(0xFFF3EBDD)        // 深色模式暖白字
    val DarkMuted = Color(0xFFB4A893)      // 深色模式次要字
}

val InkBlack = DastanPalette.DarkBg
val DastanLavender = DastanPalette.Lavender
val DastanPaper = DastanPalette.WarmWhite

private val DarkScheme = darkColorScheme(
    primary = DastanPalette.Lavender,
    onPrimary = Color(0xFF2B1D3E),
    primaryContainer = Color(0xFF3A2E4A),
    onPrimaryContainer = Color(0xFFF0E4FA),
    secondary = DastanPalette.DarkMuted,
    onSecondary = DastanPalette.DarkBg,
    secondaryContainer = DastanPalette.DarkSurface,
    onSecondaryContainer = DastanPalette.DarkInk,
    tertiary = Color(0xFFD9B36A),
    onTertiary = Color(0xFF211B12),
    background = DastanPalette.DarkBg,
    onBackground = DastanPalette.DarkInk,
    surface = DastanPalette.DarkBg,
    onSurface = DastanPalette.DarkInk,
    surfaceVariant = DastanPalette.DarkSurface,
    onSurfaceVariant = DastanPalette.DarkMuted,
    surfaceContainerLowest = Color(0xFF171310),
    surfaceContainerLow = Color(0xFF241E18),
    surfaceContainer = DastanPalette.DarkSurface,
    surfaceContainerHigh = Color(0xFF352D25),
    surfaceContainerHighest = Color(0xFF40372D),
    outline = Color(0xFF4A4036),
    outlineVariant = Color(0xFF372F27),
    error = Color(0xFFE7A3A3),
    onError = Color(0xFF2A1111),
    errorContainer = Color(0xFF3A1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
)

private val LightScheme = lightColorScheme(
    primary = DastanPalette.LavenderDeep,
    onPrimary = Color.White,
    primaryContainer = DastanPalette.Lavender.copy(alpha = 0.45f),
    onPrimaryContainer = Color(0xFF2B1D3E),
    secondary = DastanPalette.Muted,
    onSecondary = Color.White,
    secondaryContainer = DastanPalette.WarmSurface,
    onSecondaryContainer = DastanPalette.Ink,
    tertiary = Color(0xFF796248),
    onTertiary = Color.White,
    background = DastanPalette.WarmWhite,
    onBackground = DastanPalette.Ink,
    surface = DastanPalette.WarmWhite,
    onSurface = DastanPalette.Ink,
    surfaceVariant = DastanPalette.WarmSurface,
    onSurfaceVariant = DastanPalette.Muted,
    surfaceContainerLowest = Color(0xFFFDFAF3),
    surfaceContainerLow = Color(0xFFF6F0E3),
    surfaceContainer = DastanPalette.WarmSurface,
    surfaceContainerHigh = Color(0xFFEADFCB),
    surfaceContainerHighest = Color(0xFFE2D5BC),
    outline = Color(0xFFC9BCA3),
    outlineVariant = Color(0xFFE0D5BE),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color(0xFF000000),
)

/**
 * 深色主题优先：默认使用暖深灰主题；关闭“深色主题”后使用暖白主题。
 * 参数沿用原设置字段 systemTheme，避免改动设置数据结构。
 */
private val DastanTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 29.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium,
        fontSize = 18.sp, lineHeight = 25.sp),
)

@Composable
fun DastanTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = DastanTypography, content = content)

/**
 * 全局统一动效物理预设（消除书架/扇形转盘/目录抽屉/墨滴导航手感割裂）。
 */
object DastanMotion {
    fun <T> tactileSpring() = androidx.compose.animation.core.spring<T>(
        dampingRatio = 0.84f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
    )

    fun <T> inkSpring() = androidx.compose.animation.core.spring<T>(
        dampingRatio = 0.68f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
    )
}
