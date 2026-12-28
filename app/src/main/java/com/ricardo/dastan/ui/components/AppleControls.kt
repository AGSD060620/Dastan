package com.ricardo.dastan.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

private val appleBlue = Color(0xFF0A84FF)

@Composable
fun AppleGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

@Composable
fun AppleSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Box(
        Modifier.size(width = 50.dp, height = 30.dp).clip(CircleShape)
            .background(if (checked) Color(0xFF30D158) else MaterialTheme.colorScheme.onSurface.copy(alpha = .22f))
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(2.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(26.dp).shadow(2.dp, CircleShape).background(Color.White, CircleShape))
    }
}

@Composable
fun AppleOption(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) appleBlue else MaterialTheme.colorScheme.onSurface.copy(alpha = .09f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides
            if (selected) Color.White else MaterialTheme.colorScheme.onSurface) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { label() }
        }
    }
}

@Composable
fun AppleSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    val inactive = MaterialTheme.colorScheme.onSurface.copy(alpha = .16f)
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(36.dp)
        .semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
            setProgress { change(it.coerceIn(valueRange)); finish?.invoke(); true }
        }
        .pointerInput(valueRange, steps) {
            fun update(x: Float) {
                val inset = 12.dp.toPx()
                val f = ((x - inset) / (size.width - inset * 2).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val snapped = if (steps > 0) (f * (steps + 1)).roundToInt().toFloat() / (steps + 1) else f
                change(valueRange.start + snapped * (valueRange.endInclusive - valueRange.start))
            }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                update(down.position.x)
                do {
                    val event = awaitPointerEvent()
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    update(pointer.position.x)
                    pointer.consume()
                } while (event.changes.any { it.id == down.id && it.pressed })
                finish?.invoke()
            }
        }
    ) {
        val inset = 12.dp.toPx()
        val width = (size.width - inset * 2).coerceAtLeast(0f)
        val h = 4.dp.toPx()
        val y = (size.height - h) / 2
        drawRoundRect(inactive, Offset(inset, y), Size(width, h), CornerRadius(h))
        drawRoundRect(appleBlue, Offset(inset, y), Size(width * fraction, h), CornerRadius(h))
        drawCircle(Color.Black.copy(alpha = .15f), 11.dp.toPx(), Offset(inset + width * fraction, size.height / 2 + 1.dp.toPx()))
        drawCircle(Color.White, 10.dp.toPx(), Offset(inset + width * fraction, size.height / 2))
    }
}

@Composable
fun AppleDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Column(Modifier.widthIn(max = 400.dp).fillMaxWidth()
            .clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(22.dp)) {
            ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)) { title() }
            Spacer(Modifier.height(14.dp))
            text()
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}

@Composable
fun AppleSettingsSheet(title: String, onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(.90f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()) {
                Box(Modifier.fillMaxWidth().padding(top = 9.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 36.dp, height = 4.dp).background(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = .23f), CircleShape))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface)
                    Text("完成", Modifier.clip(CircleShape).clickable(onClick = onDismissRequest)
                        .padding(horizontal = 14.dp, vertical = 8.dp), color = appleBlue,
                        fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp), content = content)
            }
        }
    }
}
