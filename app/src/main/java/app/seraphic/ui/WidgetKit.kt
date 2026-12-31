@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.seraphic.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.seraphic.data.Placed
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import app.seraphic.sys.CalEvent
import app.seraphic.sys.NextEvent
import app.seraphic.data.Todo
import app.seraphic.data.bento
import app.seraphic.data.bentoRows
import java.util.TimeZone

/** What widgets read: the time and a few things the phone already knows. */
data class WData(
    val now: Long,
    val tz: TimeZone = TimeZone.getDefault(),
    val is24: Boolean = false,
    val next: NextEvent? = null,
    val alarm: Long? = null,
    val battery: Int = 0,
    /** This month's calendar events (empty without Calendar access). */
    val events: List<CalEvent> = emptyList(),
    val calendarOk: Boolean = true,
    val todos: List<Todo> = emptyList(),
    val onTodo: (String) -> Unit = {},
    val onOpenToday: () -> Unit = {},
    /** Day-by-day usage, oldest first, today last (empty without Usage access). */
    val daily: app.seraphic.sys.DailyUsage = app.seraphic.sys.DailyUsage(emptyList(), emptyList(), null),
    val skipped: Int = 0,
    val wonBackMs: Long = 0,
    val focus: app.seraphic.data.Focus? = null,
    val onFocus: (Int) -> Unit = {},
    val onEndFocus: () -> Unit = {},
    val onOpenFocus: () -> Unit = {},
    // Feeds for Weather, Media & device and Everyday.
    val weather: Map<String, app.seraphic.sys.Wx> = emptyMap(),
    val quotes: Map<String, app.seraphic.sys.Quote> = emptyMap(),
    val media: app.seraphic.sys.MediaNow? = null,
    val notifOk: Boolean = true,
    val steps: Int? = null,
    val stepsOk: Boolean = true,
    val photo: app.seraphic.sys.DayPhoto? = null,
    val photosOk: Boolean = true,
    val onAsk: (String) -> Unit = {},
    val onToggleTheme: () -> Unit = {},
    /** False in previews and screenshots: no per-second tickers. */
    val live: Boolean = true,
)

/** One widget being drawn: its size, the data, its own settings and a way to change them. */
class W(val size: WSize, val d: WData, val cfg: Map<String, String> = emptyMap(), val setCfg: (Map<String, String>) -> Unit = {})

class WKind(
    val id: String, val name: String, val family: WFamily, val sizes: List<WSize>,
    val style: WStyle = WStyle.Card,
    val onTap: ((W, Context) -> Unit)? = null,
    /** Draws edge to edge (a photo, another app's widget) instead of inside the 18dp padding. */
    val bleed: Boolean = false,
    /** Text settings shown in the widget's options: key to label. */
    val fields: List<Pair<String, String>> = emptyList(),
    /** Not offered in the picker (placed another way, like other apps' widgets). */
    val hidden: Boolean = false,
    val body: @Composable BoxScope.(W) -> Unit,
)

object Catalog {
    val all: List<WKind> by lazy { TimeWidgets.kinds + PlanWidgets.kinds + WellWidgets.kinds + WeatherWidgets.kinds + MediaWidgets.kinds + EverydayWidgets.kinds + listOf(StackWidget.kind, AppHostWidget.kind) }
    fun get(id: String) = all.firstOrNull { it.id == id }
    fun of(f: WFamily?) = all.filter { !it.hidden && (f == null || it.family == f) }
}

const val GAP = 20

/** Width and height of a widget when an S widget is [unit] wide, on the 4-column bento grid with 20dp gaps. */
fun WSize.dims(unit: Dp): Pair<Dp, Dp> {
    val cell = (unit - GAP.dp) / 2
    fun span(n: Int) = cell * n + GAP.dp * (n - 1)
    return span(cols) to span(rows)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WidgetFrame(
    size: WSize, style: WStyle, unit: Dp, modifier: Modifier = Modifier, selected: Boolean = false,
    onTap: (() -> Unit)? = null, onLong: (() -> Unit)? = null, pad: Boolean = true, content: @Composable BoxScope.() -> Unit,
) {
    val (w, h) = size.dims(unit)
    val haptic = LocalHapticFeedback.current
    val paper = style == WStyle.Paper
    CompositionLocalProvider(LocalS provides if (paper) PaperColors else S) {
        val c = S
        val shape = RoundedCornerShape(28.dp)
        val glow = c.halo
        Box(
            modifier.size(w, h).clip(shape)
                .then(
                    when (style) {
                        WStyle.Bare -> Modifier
                        WStyle.Glass -> Modifier.background(c.s1).drawBehind {
                            drawRect(Brush.radialGradient(listOf(glow.copy(alpha = 0.10f), glow.copy(alpha = 0f)), Offset(this.size.width * 0.3f, 0f), 240.dp.toPx()))
                        }
                        else -> Modifier.background(c.s1)
                    }
                )
                .then(if (style != WStyle.Bare || selected) Modifier.border(if (selected) 2.dp else 1.dp, if (selected) c.halo else c.line, shape) else Modifier)
                .then(
                    if (onTap != null || onLong != null) Modifier.combinedClickable(
                        remember { MutableInteractionSource() }, null,
                        onLongClick = onLong?.let { l -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); l() } },
                        onClick = { onTap?.invoke() },
                    ) else Modifier
                )
                .then(if (pad) Modifier.padding(horizontal = 18.dp, vertical = if (size.rows == 1) 12.dp else 18.dp) else Modifier),
            content = content,
        )
    }
}

/** A placed widget drawn with its kind's body. */
@Composable
fun PlacedWidget(
    p: Placed, d: WData, unit: Dp, setCfg: (Map<String, String>) -> Unit = {}, onLong: (() -> Unit)? = null,
    selected: Boolean = false, tapOverride: (() -> Unit)? = null,
) {
    val k = Catalog.get(p.kind) ?: return
    val ctx = LocalContext.current
    val w = W(p.size, if (tapOverride != null) d.copy(onTodo = {}, onOpenToday = {}, onFocus = {}, onOpenFocus = {}, onEndFocus = {}, onAsk = {}, onToggleTheme = {}) else d, p.cfg, setCfg)
    WidgetFrame(p.size, p.style, unit, selected = selected, onTap = tapOverride ?: k.onTap?.let { t -> { t(w, ctx) } }, onLong = onLong, pad = !k.bleed) {
        k.body(this, w)
        // While editing, a cover takes the taps so even another app's widget opens its options.
        if (tapOverride != null) Box(Modifier.matchParentSize().combinedClickable(remember { MutableInteractionSource() }, null, onClick = tapOverride))
    }
}

/** A widget drawn at its real size and shrunk, for the picker. */
@Composable
fun WidgetPreview(kind: WKind, size: WSize, style: WStyle, d: WData, scale: Float, selected: Boolean, onClick: () -> Unit) {
    val unit = 172.dp
    val (w, h) = size.dims(unit)
    Box(Modifier.size(w * scale, h * scale).tap(scaleTo = 0.97f, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(w, h).graphicsLayer { scaleX = scale; scaleY = scale }) { WidgetFrame(size, style, unit, selected = selected, pad = !kind.bleed) { kind.body(this, W(size, d.copy(live = false))) } }
    }
}
