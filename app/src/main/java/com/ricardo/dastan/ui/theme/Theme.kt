package com.ricardo.dastan.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Dastan 第二阶段视觉规范：纯黑底、暖灰文字、淡紫强调、极细低对比分隔线。 */
val InkBlack = Color(0xFF050505)
val DastanLavender = Color(0xFFC9B8E6)
val DastanPaper = Color(0xFFF5F2EC)

private val DarkScheme = darkColorScheme(
    primary = DastanLavender,
    onPrimary = Color(0xFF1B1524),
    primaryContainer = Color(0xFF2A2235),
    onPrimaryContainer = Color(0xFFE9DEFA),
    secondary = Color(0xFFB7AEC5),
    onSecondary = Color(0xFF1A1720),
    secondaryContainer = Color(0xFF211E27),
    onSecondaryContainer = Color(0xFFE4DDEE),
    tertiary = Color(0xFFD3C5A9),
    onTertiary = Color(0xFF211B12),
    background = InkBlack,
    onBackground = Color(0xFFE6E3DE),
    surface = Color(0xFF080808),
    onSurface = Color(0xFFE6E3DE),
    surfaceVariant = Color(0xFF121212),
    onSurfaceVariant = Color(0xFF9A9790),
    surfaceContainerLowest = Color(0xFF050505),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF0D0D0D),
    surfaceContainerHigh = Color(0xFF141414),
    surfaceContainerHighest = Color(0xFF1A1A1A),
    outline = Color(0xFF2B2B2B),
    outlineVariant = Color(0xFF1C1C1C),
    error = Color(0xFFE7A3A3),
    onError = Color(0xFF2A1111),
    errorContainer = Color(0xFF3A1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF6E5194),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFE5FC),
    onPrimaryContainer = Color(0xFF2B1D3E),
    secondary = Color(0xFF625A6D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE4F0),
    onSecondaryContainer = Color(0xFF211B29),
    tertiary = Color(0xFF796248),
    onTertiary = Color.White,
    background = DastanPaper,
    onBackground = Color(0xFF1B1917),
    surface = DastanPaper,
    onSurface = Color(0xFF1B1917),
    surfaceVariant = Color(0xFFEDE9E2),
    onSurfaceVariant = Color(0xFF6B6761),
    surfaceContainerLowest = Color(0xFFFAF7F2),
    surfaceContainerLow = Color(0xFFF3EFE8),
    surfaceContainer = Color(0xFFEDE9E2),
    surfaceContainerHigh = Color(0xFFE7E2DB),
    surfaceContainerHighest = Color(0xFFE0DBD4),
    outline = Color(0xFFC9C3BA),
    outlineVariant = Color(0xFFDCD6CD),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color(0xFF000000),
)

/**
 * 深色主题优先：默认使用纯黑主题；关闭“深色主题”后使用浅色主题。
 * 参数沿用原设置字段 systemTheme，避免改动设置数据结构。
 */
@Composable
fun DastanTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (darkTheme) DarkScheme else LightScheme, content = content)
