package app.seraphic.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.seraphic.data.Placed
import app.seraphic.data.bento
import app.seraphic.data.bentoRows
import kotlin.math.roundToInt

class WidgetPageActions(
    val onClose: () -> Unit = {},
    val onAdd: (grid: Int) -> Unit = {},
    val onOptions: (id: String) -> Unit = {},
    val onCfg: (id: String, cfg: Map<String, String>) -> Unit = { _, _ -> },
    val onPlace: (id: String, grid: Int, before: String?) -> Unit = { _, _, _ -> },
    val onNewGrid: () -> Unit = {},
    val onRenameGrid: (Int, String) -> Unit = { _, _ -> },
    val onRemoveGrid: (Int) -> Unit = {},
)

/**
 * The widgets page, opened by swiping right on home. One or more bento grids the user names and fills;
 * hold a tile (or tap Edit) to rearrange by dragging, tap a tile while editing to change it.
 */
@Composable
fun WidgetsScreen(grids: List<String>, widgets: List<Placed>, d: WData, a: WidgetPageActions, editingStart: Boolean = false) = Screen(
    Modifier.pointerInput(Unit) {
        var dx = 0f
        detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = { if (dx < -80.dp.toPx()) a.onClose() }, onHorizontalDrag = { _, x -> dx += x })
    }
) {
    val c = S
    var editing by remember { mutableStateOf(editingStart) }
    val haptic = LocalHapticFeedback.current
    Body(Modifier.verticalScroll(rememberScrollState()), padTop = 34.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Eyebrow(if (editing) "Drag to rearrange" else "Swipe left for home")
                Txt("Widgets", T.h1, Modifier.padding(top = 6.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(if (editing) "Done" else "Edit", on = editing, onClick = { editing = !editing })
                IconBtn(I.plus, bordered = true, iconSize = 18.dp) { a.onAdd(0) }
            }
        }
        grids.forEachIndexed { gi, name ->
            val items = widgets.filter { it.grid == gi }
            GridHeader(name, gi, editing, grids.size, a)
            if (items.isEmpty()) EmptyGrid { a.onAdd(gi) }
            else BentoGrid(items, d, editing, gi, a, onStartEdit = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); editing = true })
        }
        if (editing) Btn("New grid", Modifier.padding(top = 28.dp), BtnKind.Sec, height = 50.dp, fontSize = 15f, icon = I.plus, onClick = a.onNewGrid)
        VGap(60.dp + LocalInsets.current.bottomExtra)
    }
}

@Composable
private fun GridHeader(name: String, gi: Int, editing: Boolean, count: Int, a: WidgetPageActions) {
    val c = S
    Row(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (editing) {
            var text by remember(name) { mutableStateOf(name) }
            BasicTextField(
                text, { text = it; a.onRenameGrid(gi, it) }, Modifier.weight(1f), singleLine = true,
                textStyle = T.serif(26f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
            )
            Ico(I.edit, size = 16.dp, tint = c.faint)
            Box(Modifier.padding(start = 14.dp)) { IconBtn(I.trash, iconSize = 18.dp, tint = c.stop) { a.onRemoveGrid(gi) } }
        } else {
            Txt(name.ifBlank { "Untitled" }, T.serif(26f), Modifier.weight(1f), maxLines = 1)
            if (count > 1) Txt("${gi + 1} of $count", T.mono(11f), color = c.faint)
        }
    }
}

@Composable
private fun EmptyGrid(onAdd: () -> Unit) {
    val c = S
    val dash = c.faint
    Box(
        Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(28.dp)).drawBehind {
            drawRoundRect(dash, cornerRadius = androidx.compose.ui.geometry.CornerRadius(28.dp.toPx()),
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
        }.tap(scaleTo = 0.98f, onClick = onAdd),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Ico(I.plus, size = 18.dp, tint = c.muted); Txt("Add a widget", T.ui(15f), color = c.muted)
        }
    }
}

/** A bento grid: 4 columns, tiles packed first-fit, and dragged tiles drop before the tile under them. */
@Composable
fun BentoGrid(items: List<Placed>, d: WData, editing: Boolean, grid: Int, a: WidgetPageActions, onStartEdit: () -> Unit = {}) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val unit = (maxWidth - GAP.dp) / 2
        val cell = (unit - GAP.dp) / 2
        val step = cell + GAP.dp
        val cells = bento(items.map { it.size })
        val rows = bentoRows(items.map { it.size }, cells)
        val density = LocalDensity.current
        var dragId by remember { mutableStateOf<String?>(null) }
        var drag by remember { mutableStateOf(Offset.Zero) }
        val latest by rememberUpdatedState(items)
        Box(Modifier.fillMaxWidth().height(if (rows == 0) 0.dp else step * rows - GAP.dp)) {
            items.forEachIndexed { i, p ->
                val x by animateDpAsState(step * cells[i].col, spring(stiffness = 500f), label = "x")
                val y by animateDpAsState(step * cells[i].row, spring(stiffness = 500f), label = "y")
                val dragging = dragId == p.id
                Box(
                    Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .offset { IntOffset((x.toPx() + if (dragging) drag.x else 0f).roundToInt(), (y.toPx() + if (dragging) drag.y else 0f).roundToInt()) }
                        .scale(if (dragging) 1.04f else 1f)
                        .then(
                            if (editing) Modifier.pointerInput(p.id) {
                                detectDragGestures(
                                    onDragStart = { dragId = p.id; drag = Offset.Zero },
                                    onDragCancel = { dragId = null },
                                    onDragEnd = {
                                        val list = latest
                                        val me = list.indexOfFirst { it.id == p.id }
                                        val cs = bento(list.map { it.size })
                                        with(density) {
                                            val (w, h) = p.size.dims(unit)
                                            val cx = step.toPx() * cs[me].col + drag.x + w.toPx() / 2
                                            val cy = step.toPx() * cs[me].row + drag.y + h.toPx() / 2
                                            val hit = list.indices.firstOrNull { j ->
                                                val (ww, hh) = list[j].size.dims(unit)
                                                val l = step.toPx() * cs[j].col; val t = step.toPx() * cs[j].row
                                                j != me && cx in l..(l + ww.toPx()) && cy in t..(t + hh.toPx())
                                            }
                                            if (hit != null) {
                                                // Dropping on a later tile goes after it, on an earlier one before it.
                                                val before = if (hit > me) list.getOrNull(hit + 1)?.id else list[hit].id
                                                a.onPlace(p.id, grid, before)
                                            } else if (cy > step.toPx() * bentoRows(list.map { it.size }, cs)) a.onPlace(p.id, grid, null)
                                        }
                                        dragId = null; drag = Offset.Zero
                                    },
                                    onDrag = { ch, delta -> ch.consume(); drag += delta },
                                )
                            } else Modifier
                        )
                ) {
                    PlacedWidget(
                        p, d, unit, { a.onCfg(p.id, it) },
                        onLong = if (editing) null else onStartEdit,
                        selected = editing,
                        tapOverride = if (editing) ({ a.onOptions(p.id) }) else null,
                    )
                }
            }
        }
    }
}

