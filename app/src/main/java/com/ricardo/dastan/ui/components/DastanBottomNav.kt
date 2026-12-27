package com.ricardo.dastan.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("书架", Icons.Outlined.Home),
    NavItem("藏书", Icons.Outlined.AutoStories),
    NavItem("我的", Icons.Outlined.Person),
)

/**
 * 底部墨滴胶囊导航（v0.8.1 重做丝滑版）：
 * - 纯黑白：浅色 = 白玻璃 + 黑墨丸，深色 = 黑玻璃 + 白墨丸；
 * - 墨丸位置用弹簧动画（轻微过冲回弹，不果冻），另有一颗慢半拍的
 *   拖尾墨滴跟随，流动时拉出液态感，停下时融回墨丸；
 * - 移动中墨丸横向拉伸、纵向微压，速度越快拉得越长；
 * - 图标/标签常驻不显隐跳变，颜色、缩放、字重随墨丸接近程度连续插值；
 * - 无涟漪方块，点击即切，动画全程由同一弹簧位置驱动，不卡顿不跳帧。
 */
@Composable
fun DastanBottomNav(
    current: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val inkPos by animateFloatAsState(
        targetValue = current.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "liquidInk",
    )
    // 拖尾墨滴：更软的弹簧，天然落后于墨丸，形成液态拖尾
    val trailPos by animateFloatAsState(
        targetValue = current.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.92f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "liquidInkTrail",
    )
    val dark = FrostedGlass.dark
    val inkColor = if (dark) Color.White else Color.Black
    val onInkColor = if (dark) Color.Black else Color.White
    val mutedColor = if (dark) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.42f)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val capsuleWidth = (maxWidth * 0.62f).coerceIn(252.dp, 316.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .width(capsuleWidth)
                    .height(66.dp)
                    .frostedGlass(RoundedCornerShape(50), elevation = 12.dp),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val pad = 7.dp.toPx()
                    val slotW = (size.width - pad * 2) / navItems.size
                    val cy = size.height / 2f
                    fun centerX(pos: Float) = pad + slotW * (pos + 0.5f)

                    // 移动量：离目标越远拉伸越明显
                    val travel = abs(current - inkPos).coerceIn(0f, 1f)
                    val pillW = slotW - 6.dp.toPx() + travel * 22.dp.toPx()
                    val pillH = size.height - pad * 2 - travel * 7.dp.toPx()

                    // 拖尾墨滴（在墨丸之下，停下后被墨丸完全盖住）
                    val trailGap = abs(inkPos - trailPos)
                    if (trailGap > 0.015f) {
                        val tr = (pillH / 2f) * (0.34f + 0.3f * (1f - trailGap.coerceIn(0f, 1f)))
                        drawCircle(
                            color = inkColor.copy(alpha = 0.88f),
                            radius = tr,
                            center = Offset(centerX(trailPos), cy),
                        )
                        // 墨丸与拖尾之间的细颈
                        val neckH = tr * 0.92f
                        val x1 = centerX(trailPos)
                        val x2 = centerX(inkPos)
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(x1, cy - neckH)
                            quadraticBezierTo((x1 + x2) / 2f, cy - neckH * 0.42f, x2, cy - pillH / 2f * 0.82f)
                            lineTo(x2, cy + pillH / 2f * 0.82f)
                            quadraticBezierTo((x1 + x2) / 2f, cy + neckH * 0.42f, x1, cy + neckH)
                            close()
                        }
                        drawPath(path, inkColor.copy(alpha = 0.88f))
                    }

                    // 墨丸本体：圆角胶囊，移动中拉伸
                    drawRoundRect(
                        color = inkColor,
                        topLeft = Offset(centerX(inkPos) - pillW / 2f, cy - pillH / 2f),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                    )
                }
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    navItems.forEachIndexed { index, item ->
                        val selected = current == index
                        // 接近程度 0..1：墨丸盖到哪格，哪格就多亮一分，连续过渡
                        val closeness = (1f - abs(inkPos - index)).coerceIn(0f, 1f)
                        val contentColor = lerp(mutedColor, onInkColor, closeness)
                        val scale = 0.94f + 0.10f * closeness
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics {
                                    this.selected = selected
                                    role = Role.Tab
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSelect(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    // 选中项微微上浮，未选中沉一点，层次分明
                                    translationY = (1f - closeness) * 1.5.dp.toPx()
                                },
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                Text(
                                    item.label,
                                    color = contentColor,
                                    fontSize = 10.sp,
                                    fontWeight = if (closeness > 0.5f) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 1.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
