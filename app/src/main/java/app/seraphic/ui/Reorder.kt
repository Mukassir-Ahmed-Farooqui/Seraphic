package app.seraphic.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * A Column whose rows can be long-pressed and dragged to reorder. Small lists only (folders, Today).
 * [row] receives `dragging` so the lifted row can style itself, and a modifier for the drag area.
 */
@Composable
fun <T> ReorderColumn(
    items: List<T>,
    key: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 0.dp,
    row: @Composable (item: T, index: Int, dragging: Boolean, drag: Modifier) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var dragKey by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    val cur by rememberUpdatedState(items)
    val move by rememberUpdatedState(onMove)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.forEachIndexed { index, item ->
            val k = key(item)
            androidx.compose.runtime.key(k) {
            val isDrag = dragKey == k
            val dragMod = Modifier.pointerInput(k) {
                val gap = spacing.toPx()
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragKey = k; offset = 0f; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDragEnd = { dragKey = null; offset = 0f },
                    onDragCancel = { dragKey = null; offset = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        offset += amount.y
                        val list = cur
                        val i = list.indexOfFirst { key(it) == k }
                        if (i < 0) return@detectDragGesturesAfterLongPress
                        if (offset > 0 && i < list.lastIndex) {
                            val h = (heights[key(list[i + 1])] ?: 0) + gap
                            if (offset > h / 2) { move(i, i + 1); offset -= h; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        } else if (offset < 0 && i > 0) {
                            val h = (heights[key(list[i - 1])] ?: 0) + gap
                            if (-offset > h / 2) { move(i, i - 1); offset += h; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        }
                    },
                )
            }
            Box(
                Modifier
                    .onSizeChanged { heights[k] = it.height }
                    .zIndex(if (isDrag) 1f else 0f)
                    .graphicsLayer { translationY = if (isDrag) offset else 0f }
            ) { row(item, index, isDrag, dragMod) }
            }
        }
    }
}
