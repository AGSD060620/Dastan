package com.ricardo.dastan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("书架", Icons.Outlined.Home),
    NavItem("藏书", Icons.Outlined.AutoStories),
    NavItem("我的", Icons.Outlined.Person),
)

/**
 * 底部胶囊导航：只画中间胶囊，不画整条底栏。
 * 宽度约为屏宽的 36–40%，按屏幕宽度在 156–196dp 之间伸缩。
 */
@Composable
fun DastanBottomNav(
    current: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val capsuleWidth = (maxWidth * 0.38f).coerceIn(156.dp, 196.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // 浅色磨砂玻璃胶囊：与系统主题分开控制，深色模式下也保持浅玻璃。
            Box(
                modifier = Modifier.width(capsuleWidth).height(56.dp)
                    .frostedGlass(RoundedCornerShape(50), elevation = 12.dp),
            ) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    navItems.forEachIndexed { index, item ->
                        val selected = current == index
                        Box(
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                                .semantics {
                                    this.selected = selected
                                    role = Role.Tab
                                }
                                .clickable { onSelect(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) FrostedGlass.selectedContainer
                                        else Color.Transparent
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label,
                                    tint = if (selected) FrostedGlass.selectedContent
                                    else FrostedGlass.onGlassMuted,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
