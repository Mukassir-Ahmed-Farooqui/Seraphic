package app.seraphic.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import app.seraphic.data.Placed
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.seraphic.data.Todo

data class HomeItem(val id: String, val label: String, val folderCount: Int = 0)

data class HomeState(
    val time: String, val date: String, val sub: String, val ring: Int,
    val todos: List<Todo>, val items: List<HomeItem>, val screenTime: String,
    val widgets: List<Placed> = emptyList(),
)

class HomeActions(
    val onClock: () -> Unit = {}, val onDate: () -> Unit = {}, val onRing: () -> Unit = {},
    val onOpenToday: () -> Unit = {}, val onToggleTodo: (String) -> Unit = {},
    val onItem: (HomeItem) -> Unit = {}, val onItemLong: (HomeItem) -> Unit = {},
    val onPhone: () -> Unit = {}, val onCamera: () -> Unit = {}, val onScreenTime: () -> Unit = {},
    val onSwipeUp: () -> Unit = {}, val onSwipeDown: () -> Unit = {}, val onLongPress: () -> Unit = {},
    val onWidgetLong: (String) -> Unit = {}, val onWidgetCfg: (String, Map<String, String>) -> Unit = { _, _ -> },
    val onAddWidget: () -> Unit = {},
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(s: HomeState, a: HomeActions, wall: ImageBitmap? = null, wdata: WData? = null) = Screen(
    Modifier
        .pointerInput(Unit) {
            var total = 0f
            detectVerticalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (total < -60.dp.toPx()) a.onSwipeUp() else if (total > 60.dp.toPx()) a.onSwipeDown()
                },
                onVerticalDrag = { _, dy -> total += dy },
            )
        }
        .pointerInput(Unit) { detectTapGestures(onLongPress = { a.onLongPress() }) }
) {
    val c = S
    val haptic = LocalHapticFeedback.current
    // A Seraphic wallpaper shown on home sits under a dark veil so the text keeps its contrast.
    if (wall != null) {
        Image(wall, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.55f)))
    }
    // With widgets, home can outgrow the screen: it scrolls, and a pull past either end still opens the
    // drawer (up) or the notifications (down), like the swipes on a plain home.
    val scrolls = s.widgets.isNotEmpty()
    val density = LocalDensity.current
    val act by rememberUpdatedState(a)
    val edge = remember {
        object : NestedScrollConnection {
            var acc = 0f; var fired = false
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !fired) {
                    acc += available.y
                    val t = with(density) { 60.dp.toPx() }
                    if (acc < -t) { fired = true; act.onSwipeUp() } else if (acc > t) { fired = true; act.onSwipeDown() }
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity { acc = 0f; fired = false; return Velocity.Zero }
        }
    }
    Body(if (scrolls) Modifier.nestedScroll(edge).verticalScroll(rememberScrollState()) else Modifier, padTop = 34.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Txt(s.time, T.serif(96f, 0.86f, -0.03f), Modifier.tap(scaleTo = 0.98f, onClick = a.onClock))
                Column(Modifier.tap(scaleTo = 0.98f, onClick = a.onDate)) {
                    Txt(s.date, T.ui(15f), Modifier.padding(top = 12.dp))
                    Txt(s.sub, T.small, Modifier.padding(top = 4.dp), color = c.muted, maxLines = 1)
                }
            }
            HaloRing(46.dp, s.ring / 100f, 1.4f, Modifier.tap(scaleTo = 0.9f, onClick = a.onRing)) {
                Txt("${s.ring}", T.mono(10.5f), color = c.muted)
            }
        }

        // Today card
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .padding(top = 30.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(c.s1)
                .border(1.dp, c.line, shape)
                .combinedClickable(remember { MutableInteractionSource() }, null, onClick = a.onOpenToday)
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Today")
                Ico(I.plus, Modifier.tap(scaleTo = 0.85f, onClick = a.onOpenToday), size = 18.dp, tint = c.muted)
            }
            Column(Modifier.padding(top = 6.dp)) {
                val list = s.todos.take(3)
                if (list.isEmpty()) {
                    Txt("Nothing yet. Tap + to add the first thing.", T.ui(15f), Modifier.padding(vertical = 7.dp), color = c.faint)
                }
                list.forEach { t ->
                    Row(Modifier.padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Check(t.done, size = 20.dp, mark = 12.dp, onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); a.onToggleTodo(t.id)
                        })
                        Txt(
                            t.text,
                            if (t.done) T.ui(15f).copy(textDecoration = TextDecoration.LineThrough) else T.ui(15f),
                            color = if (t.done) c.faint else c.text, maxLines = 1,
                        )
                    }
                }
                if (s.todos.size > 3) Txt("+${s.todos.size - 3} more", T.xs, Modifier.padding(start = 32.dp, top = 2.dp, bottom = 4.dp), color = c.muted)
            }
        }

        // Widgets (Phase 3)
        if (s.widgets.isNotEmpty() && wdata != null) {
            WidgetArea(s.widgets, wdata, Modifier.padding(top = 20.dp), onLong = a.onWidgetLong, onCfg = a.onWidgetCfg, onAdd = a.onAddWidget)
        }

        // Essentials
        Column(Modifier.padding(top = 26.dp)) {
            s.items.forEach { it ->
                Row(
                    Modifier.combinedClickable(
                        remember { MutableInteractionSource() }, null,
                        onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); a.onItemLong(it) },
                        onClick = { a.onItem(it) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt(it.label, T.serif(31f, 1.38f), maxLines = 1)
                    if (it.folderCount > 0) FolderPill(it.folderCount, Modifier.padding(start = 10.dp))
                }
            }
        }
        if (scrolls) VGap(120.dp + LocalInsets.current.bottomExtra)
    }
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 34.dp + LocalInsets.current.bottomExtra),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(I.phone, tint = c.muted, onClick = a.onPhone)
        Pill(s.screenTime, Modifier.tap(onClick = a.onScreenTime), icon = I.clock, transparent = true)
        IconBtn(I.camera, tint = c.muted, onClick = a.onCamera)
    }
}

@Composable
fun FolderPill(count: Int, modifier: Modifier = Modifier) =
    Pill("$count", modifier, icon = I.folder, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 3.dp), fontSize = 10.5f, iconSize = 11.dp)

