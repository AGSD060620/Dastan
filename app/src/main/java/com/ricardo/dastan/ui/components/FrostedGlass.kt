package com.ricardo.dastan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 浅色半透明磨砂玻璃（Light Frosted Glass，依布拉音 2026-12-26 最终方向）。
 *
 * 取代此前的深色烟雾玻璃：乳白 / 浅米白半透明底、白色高光描边、柔和阴影、
 * 轻微液态折射光泽；文字深灰 / 黑；选中态淡紫半透明。
 *
 * 玻璃材质与系统主题分开控制：即使系统深色模式，浮层也保持浅色磨砂玻璃，
 * 所以这里的颜色全部写死，不读 MaterialTheme。
 *
 * 背景模糊说明：Compose 没有跨组件的实时 backdrop blur API（Modifier.blur
 * 模糊的是组件自身内容，不是后方内容）。因此采用降级方案——半透明乳白底
 * 隐约透出后方内容 + 斜向折射光泽渐变 + 白色高光描边 + 柔和阴影，在所有设备上一致、流畅。
 */
object FrostedGlass {
    /** 乳白半透明底（上亮下米，模拟光线折射）。 */
    val containerBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xF2FFFFFF), // 乳白，约 95% 不透明
            Color(0xE6FBF7EE), // 浅米白，约 90%
            Color(0xD9F5EFE2), // 米色渐深，约 85%，隐约透出后方
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    /** 弹窗等需要更实底色的浮层（保证文字对比度）。 */
    val dialogContainer: Color = Color(0xF5FCF9F2)

    /** 白色高光描边渐变：左上最亮，右下渐淡，模拟玻璃边缘反光。 */
    val edgeBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.95f),
            Color.White.copy(alpha = 0.55f),
            Color(0xFFE8DFCE).copy(alpha = 0.45f),
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    /** 玻璃上的主文字：深灰近黑。 */
    val onGlass: Color = Color(0xFF2B2620)

    /** 玻璃上的次要文字。 */
    val onGlassMuted: Color = Color(0xFF6E6659)

    /** 选中态：淡紫半透明高亮。 */
    val selectedContainer: Color = Color(0xFFD8B9E8).copy(alpha = 0.45f)

    /** 选中态文字 / 图标：深紫，保证浅底对比度。 */
    val selectedContent: Color = Color(0xFF5E4378)

    /** 进度线等强调色（浅底上用深紫）。 */
    val accent: Color = Color(0xFF6D5292)
}

/**
 * 给浮层套浅色磨砂玻璃材质：柔和阴影 → 裁剪 → 半透明乳白渐变底 → 白色高光描边。
 * 只用于交互浮层（胶囊导航、进度入口、扇形目录、菜单/弹窗），不要铺满整页。
 */
fun Modifier.frostedGlass(
    shape: Shape,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color(0xFF8A7B63).copy(alpha = 0.35f),
        spotColor = Color(0xFF8A7B63).copy(alpha = 0.35f),
    )
    .clip(shape)
    .background(FrostedGlass.containerBrush)
    .border(borderWidth, FrostedGlass.edgeBrush, shape)
