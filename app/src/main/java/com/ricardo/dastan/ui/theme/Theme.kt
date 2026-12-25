package com.ricardo.dastan.ui.theme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
private val Scheme = lightColorScheme(
    primary = Color(0xFF5B4A68), background = Color(0xFFFAF7F0),
    surface = Color(0xFFFAF7F0), onBackground = Color(0xFF2B2620))
@Composable fun DastanTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Scheme, content = content)
