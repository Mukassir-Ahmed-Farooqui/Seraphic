package app.seraphic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.seraphic.R

/** Design tokens, 1:1 with design/kit.py (1 CSS px == 1 dp). */
@Immutable
data class SColors(
    val bg: Color, val s1: Color, val s2: Color, val s3: Color, val line: Color,
    val text: Color, val muted: Color, val faint: Color, val halo: Color, val halo2: Color,
    val warn: Color = Color(0xFFE3A46B), val stop: Color = Color(0xFFE07766), val ok: Color = Color(0xFF9FC6A2),
    val onHalo: Color = Color(0xFF141210), val kbd: Color = Color(0xFF18181B), val isLight: Boolean = false,
)

val DarkColors = SColors(
    bg = Color(0xFF0B0B0C), s1 = Color(0xFF131315), s2 = Color(0xFF1A1A1D), s3 = Color(0xFF232327),
    line = Color(0xFF2A2A2E), text = Color(0xFFEEEAE2), muted = Color(0xFF8C8981), faint = Color(0xFF5A5852),
    halo = Color(0xFFE8D8B4), halo2 = Color(0xFFB9A67F),
)

val PaperColors = SColors(
    bg = Color(0xFFF4F1EA), s1 = Color(0xFFECE8DF), s2 = Color(0xFFE4DFD4), s3 = Color(0xFFD9D3C6),
    line = Color(0xFFD6D0C3), text = Color(0xFF1A1917), muted = Color(0xFF6E6A62), faint = Color(0xFFA29D92),
    halo = Color(0xFF8A6E3A), halo2 = Color(0xFFA88C58), isLight = true,
)

val LocalS = staticCompositionLocalOf { DarkColors }
val S: SColors @Composable get() = LocalS.current

val Serif = FontFamily(
    Font(R.font.serif_display, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.serif_display_italic, FontWeight.Normal, FontStyle.Italic),
)
val Inter = FontFamily(
    Font(R.font.sans_400, FontWeight.Light),
    Font(R.font.sans_400, FontWeight.Normal),
    Font(R.font.sans_500, FontWeight.Medium),
    Font(R.font.sans_600, FontWeight.SemiBold),
)
val Mono = FontFamily(
    Font(R.font.mono_400, FontWeight.Normal),
    Font(R.font.mono_400, FontWeight.Medium),
    Font(R.font.mono_700, FontWeight.Bold),
)

/** CSS-like text: half-leading centered, no font padding. */
private val cssLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private val noPad = PlatformTextStyle(includeFontPadding = false)

fun css(
    family: FontFamily, size: Float, lineHeight: Float = 1.2f, weight: FontWeight = FontWeight.Normal,
    tracking: Float = -0.005f, italic: Boolean = false,
): TextStyle = TextStyle(
    fontFamily = family, fontSize = size.sp, lineHeight = (size * lineHeight).sp, fontWeight = weight,
    letterSpacing = tracking.em, fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    lineHeightStyle = cssLine, platformStyle = noPad,
)

object T {
    fun ui(size: Float, weight: FontWeight = FontWeight.Normal, lh: Float = 1.2f) = css(Inter, size, lh, weight)
    fun serif(size: Float, lh: Float = 1.2f, tracking: Float = -0.01f, italic: Boolean = false) =
        css(Serif, size, lh, tracking = tracking, italic = italic)
    fun mono(size: Float, weight: FontWeight = FontWeight.Normal) = css(Mono, size, 1.2f, weight, tracking = 0f)
    val h1 = css(Serif, 42f, 1.02f, tracking = -0.02f)
    val h2 = css(Serif, 32f, 1.05f, tracking = -0.015f)
    val h3 = css(Inter, 17f, 1.2f, FontWeight.Medium)
    val p = css(Inter, 15f, 1.5f)
    val small = css(Inter, 13f, 1.2f)
    val xs = css(Inter, 11.5f, 1.2f)
    val eyebrow = css(Inter, 11f, 1.2f, FontWeight.Medium, tracking = 0.14f)
    val body = css(Inter, 15f, 1.2f)
}

@Composable
fun SeraphicTheme(light: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalS provides if (light) PaperColors else DarkColors, content = content)
}

internal fun strokeIcon(name: String, d: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = addPathNodes(d), fill = null, stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

