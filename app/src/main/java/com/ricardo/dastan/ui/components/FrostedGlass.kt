package com.ricardo.dastan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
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
 * 液态磨砂玻璃（依布拉音 2026-12-26 改：按系统颜色变换）。
 *
 * 跟随系统深浅色：浅色模式 = 乳白 / 浅米白半透明玻璃 + 深灰黑字；
 * 深色模式 = 深暖灰半透明玻璃 + 米白字。选中态淡紫，两套都保留。
 * 所有属性都是 @Composable getter，内部读 isSystemInDarkTheme()，
 * 系统切换深浅色时浮层自动跟着变，调用处不用传参。
 *
 * 背景模糊说明：Compose 没有跨组件的实时 backdrop blur API（Modifier.blur
 * 模糊的是组件自身内容，不是后方内容）。因此采用降级方案——半透明底
 * 隐约透出后方内容 + 斜向折射光泽渐变 + 高光描边 + 柔和阴影，在所有设备上一致、流畅。
 */
object FrostedGlass {
    /** 当前是否深色模式（系统）。 */
    val dark: Boolean
        @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

    /** 半透明玻璃底（斜向渐变模拟光线折射）。 */
    val containerBrush: Brush
        @Composable get() = if (dark) Brush.linearGradient(
            colors = listOf(
                Color(0xE83A342C), // 深暖灰，约 95% 不透明
                Color(0xE62E2921), // 约 90%
                Color(0xD924201A), // 约 85%，隐约透出后方
            ),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        ) else Brush.linearGradient(
            colors = listOf(
                Color(0xE8FFFFFF), // 乳白，约 95% 不透明
                Color(0xE6FBF7EE), // 浅米白，约 90%
                Color(0xD9F5EFE2), // 米色渐深，约 85%，隐约透出后方
            ),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )

    /** 弹窗等需要更实底色的浮层（保证文字对比度）。 */
    val dialogContainer: Color
        @Composable get() = if (dark) Color(0xF52E2921) else Color(0xF5FCF9F2)

    /** 高光描边渐变：左上最亮，右下渐淡，模拟玻璃边缘反光。 */
    val edgeBrush: Brush
        @Composable get() = if (dark) Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.38f),
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.16f),
            ),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        ) else Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.55f),
                Color(0xFFE8DFCE).copy(alpha = 0.45f),
            ),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )

    /** 玻璃上的主文字。 */
    val onGlass: Color
        @Composable get() = if (dark) Color(0xFFF3EDE0) else Color(0xFF2B2620)

    /** 玻璃上的次要文字。 */
    val onGlassMuted: Color
        @Composable get() = if (dark) Color(0xFFB4AA97) else Color(0xFF6E6659)

    /** 选中态：淡紫半透明高亮。 */
    val selectedContainer: Color
        @Composable get() = (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.22f else 0.12f)

    /** 选中态文字 / 图标，保证对比度。 */
    val selectedContent: Color
        @Composable get() = if (dark) Color(0xFFF5F2EC) else Color(0xFF111111)

    /** 进度线等强调色。 */
    val accent: Color
        @Composable get() = if (dark) Color(0xFFF5F2EC) else Color(0xFF111111)

    /** 墨滴导航的墨滴色：浅玻璃上深墨，深玻璃上乳白墨。 */
    val ink: Color
        @Composable get() = if (dark) Color(0xFFF3EDE0) else Color(0xFF2B2620)

    /** 墨滴内部图标色（与墨滴反色）。 */
    val onInk: Color
        @Composable get() = if (dark) Color(0xFF2B2620) else Color(0xFFFBF7EE)

    /** 扇形目录盘面底色。 */
    val disc: Color
        @Composable get() = if (dark) Color(0xE82E2921) else Color(0xE8FBF7EE)

    /** 扇形目录盘面边缘高光。 */
    val discEdge: Color
        @Composable get() = if (dark) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.9f)

    /** 扇形目录盘面内圈线。 */
    val discRing: Color
        @Composable get() = if (dark) Color(0xFF6E6250).copy(alpha = 0.8f)
        else Color(0xFFE3D9C6).copy(alpha = 0.8f)

    /** 柔和阴影色。 */
    val shadowColor: Color
        @Composable get() = if (dark) Color.Black.copy(alpha = 0.55f)
        else Color(0xFF8A7B63).copy(alpha = 0.35f)
}

/**
 * 给浮层套液态磨砂玻璃材质（跟随系统深浅色）：柔和阴影 → 裁剪 → 半透明渐变底 → 高光描边。
 * 只用于交互浮层（胶囊导航、进度入口、扇形目录、菜单/弹窗），不要铺满整页。
 */
@Composable
fun Modifier.frostedGlass(
    shape: Shape,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 0.75.dp,
): Modifier {
    val shadow = FrostedGlass.shadowColor
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = shadow,
            spotColor = shadow,
        )
        .clip(shape)
        .background(FrostedGlass.containerBrush)
        .border(borderWidth, FrostedGlass.edgeBrush, shape)
}
