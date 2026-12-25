package com.ricardo.dastan.ui.theme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B4A68), background = Color(0xFFFAF7F0),
    surface = Color(0xFFFAF7F0), onBackground = Color(0xFF2B2620),
    onSurface = Color(0xFF2B2620))
private val DarkScheme = darkColorScheme(
    primary = Color(0xFFC9B8D8), background = Color(0xFF171512),
    surface = Color(0xFF201D19), onBackground = Color(0xFFE8E0D0),
    onSurface = Color(0xFFE8E0D0))
/** systemTheme=true 时跟随系统深色；关则固定浅色（阅读页主题另行控制）。 */
@Composable fun DastanTheme(systemTheme: Boolean = true, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (systemTheme && isSystemInDarkTheme()) DarkScheme else LightScheme,
        content = content)
