package com.ricardo.dastan.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 正常目录式侧边抽屉（依布拉音 2026-12-27：目录恢复正常式，从侧边弹出，替换扇形）。
 * 左侧滑入的章节列表：编号 + 章名，当前章黑白高亮；点遮罩或关闭按钮收起。
 * 黑白玻璃材质与全局一致（封面彩色不受影响）。
 */
@Composable
fun SideChapterDrawer(
    visible: Boolean,
    bookTitle: String,
    chapterTitles: List<String>,
    currentIndex: Int,
    onChapterClick: (Int) -> Unit,
    onClose: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val anim by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 380f),
        label = "tocDrawer",
    )
    if (anim <= 0.01f) return
    val onGlass = FrostedGlass.onGlass
    val muted = FrostedGlass.onGlassMuted
    Box(modifier.fillMaxSize()) {
        // 遮罩：随抽屉进度淡入，点按收起
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f * anim))
                .clickable { onClose() }
        )
        // 抽屉面板：从左边缘滑入
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.82f)
                .widthIn(max = 340.dp)
                .offset(x = (-360 * (1f - anim)).dp)
                .frostedGlass(
                    RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                    elevation = 16.dp,
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "目录",
                        color = onGlass,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Serif,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "《$bookTitle》· 共 ${chapterTitles.size} 章 · 当前第 ${currentIndex + 1} 章",
                        color = muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭目录", tint = onGlass.copy(alpha = 0.78f))
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = onGlass.copy(alpha = 0.12f))
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(chapterTitles) { i, title ->
                    val current = i == currentIndex
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (current) FrostedGlass.selectedContainer else Color.Transparent)
                            .clickable { onChapterClick(i) }
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 当前章指示点（黑白）
                        Box(
                            Modifier.size(6.dp).clip(CircleShape)
                                .background(if (current) FrostedGlass.accent else Color.Transparent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${i + 1}",
                            color = if (current) FrostedGlass.selectedContent else muted,
                            fontSize = 13.sp,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.widthIn(min = 30.dp),
                        )
                        Text(
                            title.ifBlank { "第 ${i + 1} 章" },
                            color = if (current) FrostedGlass.selectedContent else onGlass.copy(alpha = 0.88f),
                            fontSize = 15.sp,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (i < chapterTitles.lastIndex) {
                        HorizontalDivider(
                            color = onGlass.copy(alpha = 0.06f),
                            modifier = Modifier.padding(start = 46.dp),
                        )
                    }
                }
            }
        }
    }
}
