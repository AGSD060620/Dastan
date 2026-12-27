package com.ricardo.dastan.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("书架", Icons.Outlined.Home),
    NavItem("藏书", Icons.Outlined.AutoStories),
    NavItem("我的", Icons.Outlined.Person),
)

/** 深色墨滴（浅色乳白磨砂底上，深色模式也保持浅磨砂底 + 深墨）。 */

/**
 * 底部胶囊导航：居中悬浮、浅色乳白磨砂玻璃，只画中间胶囊不画整条底栏。
 * 宽度约为屏宽的 36–40%，按屏幕宽度在 156–196dp 之间伸缩。
 *
 * 选中背景是「墨滴相连 Liquid Ink」：切换时源墨滴收缩、目标墨滴生长，
 * 两滴之间用贝塞尔曲线拉出细颈相连（双叶融合），动画值在三格之间连续
 * 插值，缓动平滑无弹跳、不过度果冻。Canvas/Path 实现，不用 GIF。
 */
@Composable
fun DastanBottomNav(
    current: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 连续动画位置：0=书架 1=藏书 2=我的，插值过程即墨滴流动过程。
    val inkPos by animateFloatAsState(
        targetValue = current.toFloat(),
        animationSpec = tween(
            durationMillis = 420,
            easing = CubicBezierEasing(0.22f, 0.61f, 0.21f, 1f),
        ),
        label = "liquidInk",
    )
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val capsuleWidth = (maxWidth * 0.44f).coerceIn(176.dp, 220.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.width(capsuleWidth).height(58.dp)
                    .frostedGlass(RoundedCornerShape(50), elevation = 9.dp),
            ) {
                // 墨滴层（图标之下）；墨色跟随系统深浅色，先捕获再进 Canvas
                val inkColor = FrostedGlass.ink
                val onInkColor = FrostedGlass.onInk
                Canvas(Modifier.fillMaxSize()) {
                    val pad = 6.dp.toPx()
                    val slotW = (size.width - pad * 2) / navItems.size
                    val cy = size.height / 2f
                    val baseR = 24.dp.toPx()
                    fun centerX(i: Int) = pad + slotW * (i + 0.5f)
                    fun radius(i: Int): Float {
                        val d = abs(inkPos - i)
                        if (d >= 1f) return 0f
                        // 离动画中心越远越小：源滴收缩、目标滴生长
                        return baseR * (1f - 0.38f * d)
                    }
                    // 先画相邻两滴之间的细颈桥（双叶融合）
                    for (i in 0 until navItems.lastIndex) {
                        val r1 = radius(i)
                        val r2 = radius(i + 1)
                        if (r1 <= 0f || r2 <= 0f) continue
                        val p = (inkPos - i).coerceIn(0f, 1f)
                        // 细颈半高：两端粗、中间最细，呈有机拉伸感
                        val neck = minOf(r1, r2) * (0.62f - 0.34f * sin(Math.PI * p).toFloat())
                        val x1 = centerX(i)
                        val x2 = centerX(i + 1)
                        val midX = (x1 + x2) / 2f
                        val bridge = Path().apply {
                            moveTo(x1, cy - r1 * 0.86f)
                            cubicTo(midX, cy - neck, midX, cy - neck, x2, cy - r2 * 0.86f)
                            lineTo(x2, cy + r2 * 0.86f)
                            cubicTo(midX, cy + neck, midX, cy + neck, x1, cy + r1 * 0.86f)
                            close()
                        }
                        drawPath(bridge, inkColor)
                    }
                    // 再画墨滴本体（横向轻微拉伸，流动感）
                    for (i in navItems.indices) {
                        val r = radius(i)
                        if (r <= 0f) continue
                        val d = abs(inkPos - i)
                        val stretch = 1f + 0.16f * (1f - d) * if (d > 0.02f) 1f else 0f
                        drawOval(
                            color = inkColor,
                            topLeft = Offset(centerX(i) - r * stretch, cy - r),
                            size = Size(r * 2 * stretch, r * 2),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    navItems.forEachIndexed { index, item ->
                        val selected = current == index
                        // 图标颜色跟随墨滴：墨滴盖到哪格，哪格图标与墨滴反色
                        val inked = inkPos.roundToInt() == index
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics {
                                    this.selected = selected
                                    role = Role.Tab
                                }
                                .clickable { onSelect(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label,
                                    tint = if (inked) onInkColor else FrostedGlass.onGlassMuted,
                                    modifier = Modifier.size(if (inked) 20.dp else 23.dp),
                                )
                                if (inked) Text(item.label, color = onInkColor,
                                    fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
