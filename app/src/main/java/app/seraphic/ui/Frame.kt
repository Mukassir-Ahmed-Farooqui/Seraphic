package app.seraphic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/**
 * The mockups assume a 40dp status bar and a 24dp gesture area. On real phones we shift only by the
 * amount the actual system bars exceed that, so layouts stay identical to the designs.
 */
data class Insets(val top: Dp = 40.dp, val bottomExtra: Dp = 0.dp)

val LocalInsets = compositionLocalOf { Insets() }

@Composable
fun rememberSystemInsets(): Insets {
    val d = LocalDensity.current
    val st = with(d) { WindowInsets.statusBars.getTop(this).toDp() }
    val nb = with(d) { WindowInsets.navigationBars.getBottom(this).toDp() }
    return Insets(top = max(40.dp, st), bottomExtra = max(0.dp, nb - 24.dp))
}

/** Root of every screen: fills with --bg. */
@Composable
fun Screen(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(S.bg), content = content)
}

/** `.body`: top 40, horizontal 24. */
@Composable
fun Body(
    modifier: Modifier = Modifier, padTop: Dp = 0.dp, padEnd: Dp = 24.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start, content: @Composable ColumnScope.() -> Unit,
) {
    val ins = LocalInsets.current
    Column(
        modifier.fillMaxWidth().padding(top = ins.top + padTop, start = 24.dp, end = padEnd),
        horizontalAlignment = horizontalAlignment, content = content,
    )
}

/** `.body` pinned to the bottom, `bottom` dp from the screen edge. */
@Composable
fun BoxScope.Bottom(bottom: Dp = 36.dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val ins = LocalInsets.current
    Column(modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = bottom + ins.bottomExtra), content = content)
}

@Composable
fun BoxScope.Glow(radius: Dp, cy: Float, alpha: Float, color: Color = Color.Unspecified) {
    val halo = if (color == Color.Unspecified) S.halo else color
    val d = LocalDensity.current
    Box(
        Modifier.matchParentSize().background(object : androidx.compose.ui.graphics.ShaderBrush() {
            override fun createShader(size: androidx.compose.ui.geometry.Size): androidx.compose.ui.graphics.Shader {
                val r = with(d) { radius.toPx() }
                return androidx.compose.ui.graphics.RadialGradientShader(
                    androidx.compose.ui.geometry.Offset(size.width / 2, size.height * cy), r,
                    listOf(halo.copy(alpha = alpha), halo.copy(alpha = 0f)), listOf(0f, 0.7f),
                )
            }
        })
    )
}

@Composable
fun BoxScope.FadeBottom(height: Dp, solidFrom: Float = 1f) {
    val bg = S.bg
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(height)
            .background(Brush.verticalGradient(0f to Color.Transparent, solidFrom to bg, 1f to bg))
    )
}
