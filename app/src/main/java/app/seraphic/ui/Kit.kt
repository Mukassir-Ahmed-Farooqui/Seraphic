package app.seraphic.ui

import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Clickable without ripple; a soft press-scale instead (the mockups have no ripples). */
@Composable
fun Modifier.tap(enabled: Boolean = true, scaleTo: Float = 0.97f, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) scaleTo else 1f, spring(stiffness = 900f), label = "tap")
    return this.scale(sc).clickable(src, null, enabled = enabled, onClick = onClick)
}

@Composable
fun Ico(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 22.dp, tint: Color = Color.Unspecified) {
    Icon(icon, null, modifier.size(size), tint = if (tint == Color.Unspecified) S.text else tint)
}

@Composable
fun Txt(
    text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null,
) {
    // CSS line-height below the font's natural height: Android keeps the full ascent/descent
    // on the outer lines, so crop the box the way a browser does (half-leading on each side).
    val lines = remember { IntArray(1) { 1 } }
    val lh = style.lineHeight
    val box = if (lh.isSp) Modifier.layout { m, c ->
        val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        val target = (lh.toPx() * lines[0]).roundToInt()
        if (p.height > target) {
            val off = (p.height - target) / 2
            layout(p.width, target.coerceIn(c.minHeight, c.maxHeight)) { p.place(0, -off) }
        } else layout(p.width, p.height.coerceIn(c.minHeight, c.maxHeight)) { p.place(0, 0) }
    } else Modifier
    Text(
        text, modifier.then(box), color = if (color == Color.Unspecified) S.text else color, style = style,
        maxLines = maxLines, overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align, onTextLayout = { lines[0] = it.lineCount },
    )
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    Txt(text.uppercase(), T.eyebrow, modifier, if (color == Color.Unspecified) S.muted else color)

enum class BtnKind { Pri, Sec, Halo, Ghost }

@Composable
fun Btn(
    text: String, modifier: Modifier = Modifier, kind: BtnKind = BtnKind.Pri, height: Dp = 56.dp,
    textColor: Color = Color.Unspecified, enabled: Boolean = true, fontSize: Float = 16f, icon: ImageVector? = null,
    onClick: () -> Unit = {},
) {
    val c = S
    val (bg, fg) = when (kind) {
        BtnKind.Pri -> c.text to c.bg
        BtnKind.Sec -> Color.Transparent to c.text
        BtnKind.Halo -> c.halo to c.onHalo
        BtnKind.Ghost -> Color.Transparent to c.muted
    }
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .tap(enabled, onClick = onClick)
            .clip(shape)
            .background(bg)
            .then(if (kind == BtnKind.Sec) Modifier.border(1.dp, c.line, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val tc = if (textColor == Color.Unspecified) fg else textColor
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (icon != null) Ico(icon, size = 18.dp, tint = tc)
            Txt(text, T.ui(fontSize, FontWeight.Medium), color = tc)
        }
    }
}

@Composable
fun Chip(
    text: String, modifier: Modifier = Modifier, on: Boolean = false, halo: Boolean = false,
    height: Dp = 36.dp, fontSize: Float = 14f, icon: ImageVector? = null, padH: Dp = 14.dp,
    color: Color = Color.Unspecified, borderColor: Color = Color.Unspecified, onClick: (() -> Unit)? = null,
) {
    val c = S
    val bg by animateColorAsState(if (on) c.text else Color.Transparent, tween(180), label = "chipbg")
    val fg = when {
        color != Color.Unspecified -> color
        on -> c.bg
        halo -> c.halo
        else -> c.text
    }
    val bc = when {
        borderColor != Color.Unspecified -> borderColor
        on -> c.text
        halo -> c.halo2
        else -> c.line
    }
    val shape = RoundedCornerShape(height / 2)
    Row(
        modifier
            .then(if (onClick != null) Modifier.tap(onClick = onClick) else Modifier)
            .height(height)
            .clip(shape)
            .background(bg)
            .border(1.dp, bc, shape)
            .padding(horizontal = padH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Ico(icon, size = 15.dp, tint = fg)
        if (text.isNotEmpty()) Txt(text, T.ui(fontSize), color = fg, maxLines = 1)
    }
}

@Composable
fun Toggle(on: Boolean, modifier: Modifier = Modifier, onChange: ((Boolean) -> Unit)? = null) {
    val c = S
    val haptic = LocalHapticFeedback.current
    val track by animateColorAsState(if (on) c.halo else c.s3, tween(200), label = "tt")
    val knob by animateColorAsState(if (on) c.onHalo else c.faint, tween(200), label = "tk")
    val x by animateDpAsState(if (on) 21.dp else 3.dp, spring(dampingRatio = 0.7f, stiffness = 700f), label = "tx")
    Box(
        modifier
            .size(46.dp, 28.dp)
            .then(if (onChange != null) Modifier.tap(scaleTo = 0.94f) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onChange(!on)
            } else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(track)
    ) {
        Box(Modifier.offset(x, 3.dp).size(22.dp).clip(CircleShape).background(knob))
    }
}

@Composable
fun Check(on: Boolean, modifier: Modifier = Modifier, size: Dp = 24.dp, mark: Dp = 15.dp, onClick: (() -> Unit)? = null) {
    val c = S
    val bg by animateColorAsState(if (on) c.halo else Color.Transparent, tween(180), label = "cb")
    val bc by animateColorAsState(if (on) c.halo else c.faint, tween(180), label = "cc")
    Box(
        modifier
            .then(if (onClick != null) Modifier.tap(scaleTo = 0.85f, onClick = onClick) else Modifier)
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, bc, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (on) Ico(I.check, size = mark, tint = c.onHalo) }
}

@Composable
fun BoxCheck(on: Boolean, modifier: Modifier = Modifier) {
    val c = S
    val bg by animateColorAsState(if (on) c.text else Color.Transparent, tween(160), label = "bb")
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier.size(22.dp).clip(shape).background(bg).border(1.5.dp, if (on) c.text else c.faint, shape),
        contentAlignment = Alignment.Center,
    ) { if (on) Ico(I.check, size = 15.dp, tint = c.bg) }
}

@Composable
fun Dots(count: Int, index: Int, modifier: Modifier = Modifier) {
    val c = S
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == index) 20.dp else 6.dp, spring(stiffness = 500f), label = "dot")
            Box(Modifier.size(w, 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == index) c.text else c.s3))
        }
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(18.dp), radius: Dp = 22.dp,
    borderColor: Color = Color.Unspecified, bg: Color = Color.Unspecified, content: @Composable ColumnScope.() -> Unit,
) {
    val c = S
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .clip(shape)
            .background(if (bg == Color.Unspecified) c.s1 else bg)
            .border(1.dp, if (borderColor == Color.Unspecified) c.line else borderColor, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun Hair(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(S.line))

/** `.li` row: 15dp vertical padding, bottom hairline unless last. */
@Composable
fun Li(
    modifier: Modifier = Modifier, last: Boolean = false, padV: Dp = 15.dp, onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val line = S.line
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.tap(scaleTo = 0.99f, onClick = onClick) else Modifier)
            .drawBehind {
                if (!last) drawRect(line, Offset(0f, size.height - 1.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
            }
            .padding(vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun LiText(title: String, sub: String? = null, modifier: Modifier = Modifier, titleColor: Color = Color.Unspecified, subMono: Boolean = false) {
    Column(modifier) {
        Txt(title, T.ui(15.5f), color = titleColor)
        if (sub != null) Txt(sub, if (subMono) T.mono(12f) else T.small, Modifier.padding(top = 2.dp), color = S.muted)
    }
}

@Composable
fun Pill(
    text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, transparent: Boolean = false,
    color: Color = Color.Unspecified, padding: PaddingValues = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
    fontSize: Float = 12f, iconSize: Dp = 15.dp,
) {
    val c = S
    val fg = if (color == Color.Unspecified) c.muted else color
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (transparent) Color.Transparent else c.s2).padding(padding),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Ico(icon, size = iconSize, tint = fg)
        Txt(text, T.ui(fontSize), color = fg, maxLines = 1)
    }
}

@Composable
fun HaloRing(size: Dp, pct: Float, stroke: Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val c = S
    val anim by animateFloatAsState(pct.coerceIn(0f, 1f), tween(900), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2 - 6.dp.toPx()
            val tl = Offset(center.x - r, center.y - r)
            val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
            drawCircle(c.s3, r, style = Stroke(stroke.dp.toPx()))
            drawArc(c.halo, -90f, 360f * anim, false, tl, sz, style = Stroke((stroke + 0.5f).dp.toPx(), cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun InputBox(
    modifier: Modifier = Modifier, height: Dp = 54.dp, focused: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val c = S
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().height(height).clip(shape).background(c.s1)
            .border(1.dp, if (focused) c.halo2 else c.line, shape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun IconBtn(icon: ImageVector, modifier: Modifier = Modifier, bordered: Boolean = false, tint: Color = Color.Unspecified, iconSize: Dp = 22.dp, onClick: () -> Unit = {}) {
    val c = S
    Box(
        modifier.size(40.dp).tap(scaleTo = 0.9f, onClick = onClick).clip(CircleShape)
            .then(if (bordered) Modifier.border(1.dp, c.line, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Ico(icon, size = iconSize, tint = if (tint == Color.Unspecified) c.text else tint) }
}

@Composable
fun TopBar(left: ImageVector? = I.left, title: String = "", onLeft: () -> Unit = {}, right: @Composable () -> Unit = { Spacer(Modifier.width(40.dp)) }) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        if (left != null) IconBtn(left, onClick = onLeft) else Spacer(Modifier.width(40.dp))
        Txt(title, T.ui(16f, FontWeight.Medium))
        right()
    }
}

@Composable
fun Grab(modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(S.s3))
    }

@Composable
fun Bar(pct: Float, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val c = S
    val anim by animateFloatAsState(pct.coerceIn(0f, 1f), tween(800), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(3.dp)).background(c.s3)) {
        Box(Modifier.fillMaxWidth(anim).height(height).clip(RoundedCornerShape(3.dp)).background(c.halo))
    }
}

@Composable
fun SquareIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 42.dp, radius: Dp = 14.dp, iconSize: Dp = 22.dp, bordered: Boolean = false, bg: Color = Color.Unspecified) {
    val c = S
    val shape = RoundedCornerShape(radius)
    Box(
        modifier.size(size).clip(shape).background(if (bg == Color.Unspecified) c.s1 else bg).then(if (bordered) Modifier.border(1.dp, c.line, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Ico(icon, size = iconSize, tint = tint) }
}

@Composable
fun VGap(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))
