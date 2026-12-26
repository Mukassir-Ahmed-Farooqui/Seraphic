package app.seraphic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.seraphic.data.Todo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    dateLine: String, todos: List<Todo>,
    onToggle: (String) -> Unit, onDelete: (String) -> Unit, onMove: (Int, Int) -> Unit,
    onAdd: (String, String) -> Unit, onClose: () -> Unit, onClearDone: () -> Unit,
    onPickTime: ((String) -> Unit) -> Unit = {}, initialDraft: String = "", initialTime: String = "", autoFocus: Boolean = false,
) = Screen {
    val c = S
    val haptic = LocalHapticFeedback.current
    var draft by remember { mutableStateOf(initialDraft) }
    var time by remember { mutableStateOf(initialTime) }
    var menu by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { fr.requestFocus() } }
    val done = todos.count { it.done }

    Body(Modifier.imePadding().verticalScroll(rememberScrollState())) {
        TopBar(I.down, onLeft = onClose, right = { IconBtn(I.dots) { menu = !menu } })
        Eyebrow(dateLine)
        Txt("Today", T.h1, Modifier.padding(top = 6.dp))
        Txt(
            if (todos.isEmpty()) "Nothing yet · unfinished items roll over at 4 am" else "$done of ${todos.size} done · unfinished items roll over at 4 am",
            T.small, Modifier.padding(top = 6.dp), color = c.muted,
        )
        ReorderColumn(todos, { it.id }, onMove, Modifier.padding(top = 14.dp)) { t, _, dragging, drag ->
            SwipeRow(onDelete = { onDelete(t.id) }) {
                val line = c.line
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (dragging) c.s2 else c.bg)
                        .drawBehind { drawRect(line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx())) }
                        .then(drag)
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ico(I.grip, size = 15.dp, tint = c.faint)
                    Check(t.done, onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle(t.id) })
                    Column(Modifier.weight(1f)) {
                        Txt(t.text, if (t.done) T.ui(16f).copy(textDecoration = TextDecoration.LineThrough) else T.ui(16f), color = if (t.done) c.faint else c.text)
                        if (t.note.isNotEmpty()) Txt(t.note, T.xs, Modifier.padding(top = 2.dp), color = c.muted)
                    }
                }
            }
        }
        val submit = {
            if (draft.isNotBlank()) { onAdd(draft, if (time.isNotEmpty()) "at $time" else ""); draft = ""; time = "" }
        }
        InputBox(Modifier.padding(top = 18.dp, bottom = 24.dp), focused = true) {
            Ico(I.plus, size = 18.dp, tint = c.halo)
            Box(Modifier.weight(1f)) {
                if (draft.isEmpty()) Txt("Add something for today", T.ui(15.5f), color = c.faint)
                BasicTextField(
                    draft, { draft = it }, Modifier.fillMaxWidth().focusRequester(fr), singleLine = true,
                    textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            }
            Pill(time.ifEmpty { "Time" }, Modifier.tap(scaleTo = 0.92f) { onPickTime { time = it } }, icon = I.clock, color = if (time.isEmpty()) c.faint else c.muted)
        }
    }
    if (menu) {
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectHorizontalDragGestures { _, _ -> } }.then(Modifier.tap(scaleTo = 1f) { menu = false }))
        Card(
            Modifier.align(Alignment.TopEnd).padding(top = LocalInsets.current.top + 52.dp, end = 24.dp),
            padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 6.dp), radius = 18.dp,
        ) {
            Li(last = true, padV = 12.dp, onClick = { menu = false; onClearDone() }) {
                Ico(I.check, size = 18.dp, tint = c.muted); Txt("Clear completed", T.ui(15f))
            }
        }
    }
}

/** Swipe left to delete, with a stop-coloured reveal. */
@Composable
fun SwipeRow(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val c = S
    val x = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var gone by remember { mutableStateOf(false) }
    AnimatedVisibility(!gone, exit = shrinkVertically(tween(200)) + fadeOut(tween(160))) {
        Box(
            Modifier.pointerInput(Unit) {
                val limit = 96.dp.toPx()
                detectHorizontalDragGestures(
                    onDragEnd = { scope.launch { if (x.value < -limit) { x.animateTo(-size.width.toFloat(), tween(160)); gone = true; onDelete() } else x.animateTo(0f) } },
                    onHorizontalDrag = { ch, dx -> ch.consume(); scope.launch { x.snapTo((x.value + dx).coerceAtMost(0f)) } },
                )
            }
        ) {
            if (x.value < 0f) Box(Modifier.matchParentSize().background(c.stop.copy(alpha = 0.16f)), contentAlignment = Alignment.CenterEnd) {
                Ico(I.trash, Modifier.padding(end = 18.dp), size = 18.dp, tint = c.stop)
            }
            Box(Modifier.offset { IntOffset(x.value.roundToInt(), 0) }) { content() }
        }
    }
}
