package app.seraphic.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import app.seraphic.sys.Apps
import app.seraphic.sys.Wx
import java.text.DateFormatSymbols
import java.util.Calendar

/** Weather family (w06): Open-Meteo, no account; the city is set in the widget's options. */
object WeatherWidgets {
    /** WMO weather code to a short word. */
    fun label(code: Int) = when (code) {
        0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"
        45, 48 -> "Fog"; in 51..57 -> "Drizzle"; in 61..67 -> "Rain"; in 71..77 -> "Snow"
        in 80..82 -> "Showers"; 85, 86 -> "Snow showers"; in 95..99 -> "Thunderstorm"; else -> "—"
    }
    fun sunny(code: Int) = code <= 1
    fun icon(code: Int, day: Boolean = true): ImageVector = when {
        code <= 1 -> if (day) I.sun else I.moon
        code == 45 || code == 48 -> I.wind
        else -> I.cloud
    }

    /** AQI (US scale) to a word. */
    fun aqiWord(a: Int) = when { a <= 50 -> "Good"; a <= 100 -> "Moderate"; a <= 150 -> "Unhealthy for some"; a <= 200 -> "Unhealthy"; else -> "Very unhealthy" }

    private val fields = listOf("city" to "City")
    private fun wx(w: W): Wx? = w.cfg["city"]?.trim()?.lowercase()?.let { w.d.weather[it] }
    private fun openWeather(w: W, ctx: android.content.Context) {
        val city = w.cfg["city"]?.trim().orEmpty()
        Apps.safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode("weather $city"))))
    }

    @Composable private fun Empty(w: W) {
        val c = S
        Column {
            Eyebrow("Weather")
            Txt(if (w.cfg["city"].isNullOrBlank()) "Set a city" else "Loading…", T.serif(24f), Modifier.padding(top = 12.dp), color = c.muted)
            if (w.cfg["city"].isNullOrBlank()) Txt("Tap Edit on the Widgets page, then this tile.", T.xs, Modifier.padding(top = 6.dp), color = c.faint)
        }
    }

    // ---- 23 Now
    private val now = WKind("weather.now", "Weather", WFamily.Weather, listOf(WSize.S), WStyle.Glass, onTap = ::openWeather, fields = fields) { w ->
        val x = wx(w) ?: return@WKind Empty(w)
        val c = S
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt(x.city, T.small, Modifier.weight(1f), maxLines = 1)
                Ico(icon(x.code, x.isDay), size = 18.dp, tint = if (sunny(x.code)) c.halo else c.muted)
            }
            Txt("${x.temp}°", T.serif(68f, 0.95f), Modifier.padding(top = 12.dp))
            Txt("${label(x.code)} · H ${x.hi}° L ${x.lo}°", T.xs, Modifier.padding(top = 6.dp), color = c.muted, maxLines = 1)
        }
    }

    // ---- 24 Air
    private val air = WKind("weather.air", "Air", WFamily.Weather, listOf(WSize.S), onTap = ::openWeather, fields = fields) { w ->
        val x = wx(w) ?: return@WKind Empty(w)
        val c = S
        val a = x.aqi
        Column {
            Eyebrow("Air")
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(a?.toString() ?: "—", T.serif(54f, 0.95f))
                if (a != null) Txt(aqiWord(a), T.xs, Modifier.padding(bottom = 8.dp), color = if (a <= 50) c.ok else if (a <= 100) c.warn else c.stop, maxLines = 1)
            }
            BoxWithConstraints(Modifier.padding(top = 14.dp).fillMaxWidth().height(12.dp)) {
                Box(Modifier.align(Alignment.Center).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF9FC6A2), Color(0xFFE8D8B4), Color(0xFFE3A46B), Color(0xFFE07766)))))
                if (a != null) Box(Modifier.offset(x = maxWidth * (a.coerceIn(0, 200) / 200f)).width(2.dp).height(12.dp).background(c.text))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Txt("UV ${x.uv}", T.xs, color = c.muted); Txt("Hum ${x.humidity}%", T.xs, color = c.muted)
            }
        }
    }

    // ---- 25 Hourly
    private val hourly = WKind("weather.hourly", "Next hours", WFamily.Weather, listOf(WSize.M), onTap = ::openWeather, fields = fields) { w ->
        val x = wx(w) ?: return@WKind Empty(w)
        val c = S
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(x.city, T.small, maxLines = 1); Txt(label(x.code), T.xs, color = c.muted)
                }
                Txt("${x.temp}°", T.mono(13f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 22.dp)) {
                x.hours.forEachIndexed { i, (h, code, t) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt(if (i == 0) "Now" else h.toString(), T.xs, color = if (i == 0) c.text else c.muted)
                        Ico(icon(code, h in 6..18), size = 18.dp, tint = if (sunny(code)) c.halo else c.muted)
                        Txt("$t°", T.mono(13f))
                    }
                }
            }
        }
    }

    // ---- 26 Five days
    private val days = WKind("weather.days", "5 days", WFamily.Weather, listOf(WSize.M, WSize.L), onTap = ::openWeather, fields = fields) { w ->
        val x = wx(w) ?: return@WKind Empty(w)
        val c = S
        val lo = x.days.minOfOrNull { it.lo } ?: 0; val hi = x.days.maxOfOrNull { it.hi } ?: 1
        val span = (hi - lo).coerceAtLeast(1).toFloat()
        val names = DateFormatSymbols.getInstance().shortWeekdays
        Column {
            Eyebrow("5 days")
            x.days.forEachIndexed { i, d ->
                Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 4.dp else 0.dp).height(if (w.size == WSize.L) 44.dp else 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(if (i == 0) "Today" else names[d.dow], T.small, Modifier.width(46.dp))
                    Ico(icon(d.code), size = 16.dp, tint = if (sunny(d.code)) c.halo else c.muted)
                    Txt("${d.lo}°", T.mono(11.5f), Modifier.width(28.dp), color = c.muted, align = TextAlign.End)
                    BoxWithConstraints(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.s3)) {
                        Box(Modifier.offset(x = maxWidth * ((d.lo - lo) / span)).width(maxWidth * ((d.hi - d.lo) / span)).height(4.dp).clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF9FC6A2), c.halo, c.warn))))
                    }
                    Txt("${d.hi}°", T.mono(11.5f), Modifier.width(28.dp))
                }
            }
        }
    }

    val kinds = listOf(now, air, hourly, days)
}
