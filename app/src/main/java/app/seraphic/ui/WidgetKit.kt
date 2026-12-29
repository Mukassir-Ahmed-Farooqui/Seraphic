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
import app.seraphic.data.packRows
import app.seraphic.sys.NextEvent
import java.util.TimeZone

/** What widgets read: the time and a few things the phone already knows. */
data class WData(
    val now: Long,
    val tz: TimeZone = TimeZone.getDefault(),
    val is24: Boolean = false,
    val next: NextEvent? = null,
    val alarm: Long? = null,
    val battery: Int = 0,
    /** False in previews and screenshots: no per-second tickers. */
    val live: Boolean = true,
)

/** One widget being drawn: its size, the data, its own settings and a way to change them. */
class W(val size: WSize, val d: WData, val cfg: Map<String, String> = emptyMap(), val setCfg: (Map<String, String>) -> Unit = {})

class WKind(
    val id: String, val name: String, val family: WFamily, val sizes: List<WSize>,
    val style: WStyle = WStyle.Card,
    val onTap: ((W, Context) -> Unit)? = null,
    val body: @Composable BoxScope.(W) -> Unit,
)

object Catalog {
    val all: List<WKind> by lazy { TimeWidgets.kinds }
    fun get(id: String) = all.firstOrNull { it.id == id }
    fun of(f: WFamily?) = if (f == null) all else all.filter { it.family == f }
}

/** Width and height of a widget when an S widget is [unit] wide; gaps are 20dp like the design grid. */
fun WSize.dims(unit: Dp): Pair<Dp, Dp> {
    val w = if (wide) unit * 2 + 20.dp else unit
    val h = when (this) { WSize.L -> unit * 2 + 20.dp; WSize.Wide, WSize.Tiny -> unit * (84f / 172f); else -> unit }
    return w to h
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WidgetFrame(
    size: WSize, style: WStyle, unit: Dp, modifier: Modifier = Modifier, selected: Boolean = false,
    onTap: (() -> Unit)? = null, onLong: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit,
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
                .padding(18.dp),
            content = content,
        )
    }
}

/** A placed widget drawn with its kind's body. */
@Composable
fun PlacedWidget(p: Placed, d: WData, unit: Dp, setCfg: (Map<String, String>) -> Unit = {}, onLong: (() -> Unit)? = null, selected: Boolean = false) {
    val k = Catalog.get(p.kind) ?: return
    val ctx = LocalContext.current
    val w = W(p.size, d, p.cfg, setCfg)
    WidgetFrame(p.size, p.style, unit, selected = selected, onTap = k.onTap?.let { t -> { t(w, ctx) } }, onLong = onLong) { k.body(this, w) }
}

/** Seraphic home's widgets, packed into rows, with an Add tile at the end. */
@Composable
fun WidgetArea(
    items: List<Placed>, d: WData, modifier: Modifier = Modifier,
    onLong: (String) -> Unit = {}, onCfg: (String, Map<String, String>) -> Unit = { _, _ -> }, onAdd: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val unit = (maxWidth - 20.dp) / 2
        val sizes = items.map { it.size } + if (onAdd != null) listOf(WSize.S) else emptyList()
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            packRows(sizes).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { i ->
                        if (i < items.size) { val p = items[i]; PlacedWidget(p, d, unit, { onCfg(p.id, it) }, { onLong(p.id) }) }
                        else AddTile(unit, onAdd!!)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTile(unit: Dp, onAdd: () -> Unit) {
    WidgetFrame(WSize.S, WStyle.Card, unit, onTap = onAdd) {
        val c = S
        Eyebrow("Add")
        Column(Modifier.align(Alignment.Center).padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val dash = c.faint
            Box(
                Modifier.size(60.dp).clip(CircleShape).drawBehind {
                    drawCircle(dash, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                },
                contentAlignment = Alignment.Center,
            ) { Ico(I.plus, size = 22.dp, tint = c.muted) }
            Txt("${Catalog.all.size} Seraphic widgets,\nmore each update", T.xs, Modifier.padding(top = 12.dp), color = c.muted, align = TextAlign.Center)
        }
    }
}

/** A widget drawn at its real size and shrunk, for the picker. */
@Composable
fun WidgetPreview(kind: WKind, size: WSize, style: WStyle, d: WData, scale: Float, selected: Boolean, onClick: () -> Unit) {
    val unit = 172.dp
    val (w, h) = size.dims(unit)
    Box(Modifier.size(w * scale, h * scale).tap(scaleTo = 0.97f, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(w, h).graphicsLayer { scaleX = scale; scaleY = scale }) { WidgetFrame(size, style, unit, selected = selected) { kind.body(this, W(size, d.copy(live = false))) } }
    }
}
