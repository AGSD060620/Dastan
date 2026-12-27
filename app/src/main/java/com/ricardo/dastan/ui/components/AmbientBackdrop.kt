package com.ricardo.dastan.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier, glow: Color? = null) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
}
