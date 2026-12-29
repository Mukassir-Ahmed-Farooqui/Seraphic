package app.seraphic.ui

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale as dsScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.seraphic.data.Sky
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import app.seraphic.sys.Apps
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Time family (w01, w02): ten type-led clocks and moments. */
object TimeWidgets {
    private fun fmt(ms: Long, p: String, tz: TimeZone) = SimpleDateFormat(p, Locale.getDefault()).apply { timeZone = tz }.format(Date(ms))
    private fun hm(ms: Long, d: WData, tz: TimeZone = d.tz) = fmt(ms, if (d.is24) "HH:mm" else "h:mm", tz)
    private fun hma(ms: Long, d: WData) = if (d.is24) fmt(ms, "HH:mm", d.tz) else fmt(ms, "h:mm a", d.tz).lowercase(Locale.getDefault())
    private fun ampm(ms: Long, d: WData) = fmt(ms, "a", d.tz).lowercase(Locale.getDefault())
    private fun pct(f: Float) = if (f >= 0.99f && f < 1f) String.format(Locale.US, "%.1f%%", f * 100) else "${(f * 100).roundToInt()}%"

    private fun showAlarms(ctx: Context) { Apps.safeStart(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS)) }

    /** Ticks every second while [on], for widgets with a seconds hand or a running timer. */
    @Composable
    private fun seconds(d: WData, on: Boolean): Long {
        var t by remember { mutableLongStateOf(d.now) }
        LaunchedEffect(on, d.live) {
            if (on && d.live) while (true) { t = System.currentTimeMillis(); delay(1000 - t % 1000) }
        }
        return if (on && d.live) t else d.now
    }

    // ---- 01 Big clock
    private val clock = WKind("time.clock", "Clock", WFamily.Time, listOf(WSize.M), WStyle.Glass, onTap = { _, c -> showAlarms(c) }) { w ->
        val d = w.d; val c = S
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Eyebrow(fmt(d.now, "EEEE, d MMMM", d.tz))
                Txt(d.tz.getDisplayName(d.tz.inDaylightTime(Date(d.now)), TimeZone.SHORT, Locale.getDefault()).let { if (it.startsWith("GMT")) "" else it }, T.mono(12f), color = c.faint)
            }
            Row(Modifier.padding(top = 10.dp)) {
                Txt(hm(d.now, d), T.serif(96f, 0.9f, -0.03f), Modifier.alignByBaseline())
                if (!d.is24) Txt(" " + ampm(d.now, d), T.serif(40f, 1f, 0f, italic = true), Modifier.alignByBaseline(), color = c.halo)
            }
            val sub = d.next?.takeIf { sameDay(it.begin, d) }?.let { "${it.title} at ${hm(it.begin, d)}" } ?: "Nothing else on today"
            Txt(sub, T.small.copy(fontSize = T.ui(15f).fontSize), Modifier.padding(top = 8.dp), color = c.muted, maxLines = 1)
        }
    }

    private fun sameDay(t: Long, d: WData): Boolean {
        val a = Calendar.getInstance(d.tz).apply { timeInMillis = t }; val b = Calendar.getInstance(d.tz).apply { timeInMillis = d.now }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    // ---- 02 Analog
    private val analog = WKind("time.analog", "Analog", WFamily.Time, listOf(WSize.S), onTap = { _, c -> showAlarms(c) }) { w ->
        val c = S
        val now = seconds(w.d, true)
        val cal = Calendar.getInstance(w.d.tz).apply { timeInMillis = now }
        val sec = cal.get(Calendar.SECOND); val min = cal.get(Calendar.MINUTE) + sec / 60f; val hr = cal.get(Calendar.HOUR) + min / 60f
        Canvas(Modifier.align(Alignment.Center).size(136.dp)) {
            val u = size.minDimension / 136f
            val ctr = center
            drawCircle(c.line, 62 * u, style = Stroke(1 * u))
            for (i in 0 until 12) rotate(i * 30f, ctr) {
                val major = i % 3 == 0
                drawLine(if (major) c.text else c.faint, Offset(ctr.x, ctr.y - 60 * u), Offset(ctr.x, ctr.y - (if (major) 52 else 54) * u), (if (major) 1.6f else 1f) * u)
            }
            rotate(hr * 30f, ctr) { drawLine(c.text, ctr, Offset(ctr.x, ctr.y - 34 * u), 3 * u, StrokeCap.Round) }
            rotate(min * 6f, ctr) { drawLine(c.text, ctr, Offset(ctr.x, ctr.y - 50 * u), 1.8f * u, StrokeCap.Round) }
            rotate(sec * 6f, ctr) { drawLine(c.halo, Offset(ctr.x, ctr.y + 8 * u), Offset(ctr.x, ctr.y - 54 * u), 1 * u) }
            drawCircle(c.halo, 3.5f * u, ctr)
        }
    }

    // ---- 03 Day progress
    private val day = WKind("time.day", "Day", WFamily.Time, listOf(WSize.S)) { w ->
        val c = S
        val (dp, wp, yp) = Sky.progress(w.d.now, w.d.tz)
        Column {
            Eyebrow("Day")
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                HaloRing(76.dp, dp, 3f) { Txt(pct(dp), T.serif(22f)) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column { Txt("Week", T.xs, color = c.muted); Txt(pct(wp), T.mono(13f)) }
                    Column { Txt("Year", T.xs, color = c.muted); Txt(pct(yp), T.mono(13f)) }
                }
            }
            val left = ((1 - dp) * 24 * 60).roundToInt()
            Txt("${left / 60}h ${left % 60}m of today left", T.xs, Modifier.padding(top = 14.dp), color = c.faint)
        }
    }

    // ---- 04 World clocks
    private fun cityOf(tz: TimeZone) = when (tz.id) {
        "Asia/Kolkata", "Asia/Calcutta" -> "India"
        else -> tz.id.substringAfterLast('/').replace('_', ' ')
    }
    private val world = WKind("time.world", "World clocks", WFamily.Time, listOf(WSize.M)) { w ->
        val d = w.d; val c = S
        val others = listOf("Europe/London", "America/Los_Angeles", "America/New_York").map { TimeZone.getTimeZone(it) }.filter { it.id != d.tz.id }.take(2)
        val zones = listOf(d.tz) + others
        Row(Modifier.fillMaxSize()) {
            zones.forEachIndexed { i, z ->
                if (i > 0) Box(Modifier.padding(horizontal = 14.dp).width(1.dp).fillMaxHeight().background(c.line))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Txt(if (i == 0) cityOf(z) else when (z.id) { "America/Los_Angeles" -> "San Francisco"; else -> cityOf(z) }, T.xs, color = c.muted, maxLines = 1)
                    Txt(hm(d.now, d, z), T.serif(38f, 1f), Modifier.padding(top = 12.dp))
                    val diff = (z.getOffset(d.now) - d.tz.getOffset(d.now)) / 60_000
                    Txt(if (i == 0) "Today" else (if (diff < 0) "−" else "+") + "${abs(diff) / 60}h" + (if (abs(diff) % 60 != 0) " ${abs(diff) % 60}m" else ""), T.xs, Modifier.padding(top = 6.dp), color = c.faint)
                    Spacer(Modifier.weight(1f))
                    val h = Calendar.getInstance(z).apply { timeInMillis = d.now }.get(Calendar.HOUR_OF_DAY)
                    val sunUp = h in 6..17
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ico(if (sunUp) I.sun else I.moon, size = 15.dp, tint = if (sunUp) c.halo else c.muted)
                        Txt(when (h) { in 5..11 -> "Morning"; in 12..16 -> "Afternoon"; in 17..20 -> "Evening"; else -> "Night" }, T.xs, color = c.muted)
                    }
                }
            }
        }
    }

    // ---- 05 Countdown
    fun defaultCountdown(now: Long, tz: TimeZone): Long = Calendar.getInstance(tz).apply {
        timeInMillis = now; add(Calendar.YEAR, 1); set(Calendar.MONTH, Calendar.JANUARY); set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private val countdown = WKind("time.countdown", "Countdown", WFamily.Time, listOf(WSize.M), WStyle.Glass) { w ->
        val d = w.d; val c = S
        val at = w.cfg["at"]?.toLongOrNull() ?: defaultCountdown(d.now, d.tz)
        val title = w.cfg["title"]?.takeIf { it.isNotBlank() } ?: "New Year"
        val left = (at - d.now).coerceAtLeast(0) / 60_000
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Countdown", color = c.halo); Ico(I.cal, size = 18.dp, tint = c.muted)
            }
            Txt(title, T.serif(26f), Modifier.padding(top = 8.dp), maxLines = 1)
            if (left <= 0) Txt("It's here.", T.serif(44f, 1f, italic = true), Modifier.padding(top = 14.dp), color = c.halo)
            else Row(Modifier.fillMaxWidth().padding(top = 14.dp, end = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("%02d".format(left / 1440) to "days", "%02d".format(left / 60 % 24) to "hrs", "%02d".format(left % 60) to "min").forEach { (n, u) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { Txt(n, T.serif(44f, 1f)); Txt(u, T.xs, Modifier.padding(top = 4.dp), color = c.muted) }
                }
            }
        }
    }

    // ---- 06 Sun
    private val sun = WKind("time.sun", "Sun", WFamily.Time, listOf(WSize.S)) { w ->
        val d = w.d; val c = S
        val (lat, lon) = Sky.placeFor(d.tz)
        val times = Sky.sun(d.now, lat, lon, d.tz)
        Column {
            Eyebrow("Sun")
            val p = times?.let { ((d.now - it.first).toFloat() / (it.second - it.first)).coerceIn(0f, 1f) } ?: 0.5f
            Canvas(Modifier.padding(top = 10.dp).size(136.dp, 70.dp)) {
                val u = size.width / 136f
                val arc = Rect(4 * u, 2 * u, 132 * u, 130 * u)
                drawArc(c.s3, 180f, 180f, false, arc.topLeft, arc.size, style = Stroke(1.5f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * u, 4 * u))))
                drawArc(c.halo, 180f, 180f * p, false, arc.topLeft, arc.size, style = Stroke(1.8f * u))
                val a = Math.toRadians(180.0 + 180.0 * p)
                val pos = Offset((68 + 64 * cos(a)).toFloat() * u, (66 + 64 * sin(a)).toFloat() * u)
                drawCircle(c.halo.copy(alpha = 0.25f), 13 * u, pos, style = Stroke(1 * u))
                drawCircle(c.halo, 6 * u, pos)
                drawLine(c.line, Offset(0f, 66.5f * u), Offset(size.width, 66.5f * u), 1 * u)
            }
            if (times != null) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Txt("↑ " + fmt(times.first, "H:mm", d.tz), T.xs, color = c.muted); Txt("↓ " + fmt(times.second, "H:mm", d.tz), T.xs, color = c.muted)
                }
                Txt(if (d.now < times.second) "Golden hour " + hma(times.second - 3_600_000, d) else "Sunrise " + hma(times.first + 86_400_000, d), T.xs, Modifier.padding(top = 6.dp), color = c.faint)
            }
        }
    }

    // ---- 07 Moon
    private val moon = WKind("time.moon", "Moon", WFamily.Time, listOf(WSize.S)) { w ->
        val c = S
        val age = Sky.moonAge(w.d.now)
        val lit = Sky.moonLit(age).toFloat()
        Column(Modifier.fillMaxWidth()) {
            Eyebrow("Moon")
            Canvas(Modifier.padding(top = 14.dp).size(80.dp).align(Alignment.CenterHorizontally)) {
                val r = size.minDimension / 2 - 2.dp.toPx()
                drawCircle(Color(0xFF232327), r)
                val rx = r * abs(1 - 2 * lit)
                val path = Path().apply {
                    moveTo(center.x, center.y - r)
                    arcTo(Rect(center, r), -90f, 180f, false)
                    arcTo(Rect(center.x - rx, center.y - r, center.x + rx, center.y + r), 90f, if (lit > 0.5f) 180f else -180f, false)
                    close()
                }
                val waning = age > 14.765
                if (waning) dsScale(-1f, 1f, center) { drawPath(path, Color(0xFFEEEAE2)) } else drawPath(path, Color(0xFFEEEAE2))
                drawCircle(c.line, r, style = Stroke(1.dp.toPx()))
            }
            Txt(Sky.moonName(age), T.small, Modifier.fillMaxWidth().padding(top = 12.dp), align = TextAlign.Center)
            val n = Sky.daysToFull(age)
            Txt(if (n == 0) "Full tonight" else "Full in $n day" + if (n == 1) "" else "s", T.xs, Modifier.fillMaxWidth().padding(top = 3.dp), color = c.faint, align = TextAlign.Center)
        }
    }

    // ---- 08 Time strip
    private val strip = WKind("time.strip", "Time strip", WFamily.Time, listOf(WSize.Wide), onTap = { _, c -> showAlarms(c) }) { w ->
        val d = w.d; val c = S
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(hm(d.now, d), T.serif(44f, 1f))
            Column {
                Txt(fmt(d.now, "EEEE, d MMM", d.tz), T.small)
                Txt(d.alarm?.let { "Alarm " + hm(it, d) } ?: "No alarm set", T.xs, Modifier.padding(top = 3.dp), color = c.muted)
            }
        }
    }

    // ---- 09 Alarm
    private val alarm = WKind("time.alarm", "Alarm", WFamily.Time, listOf(WSize.Tiny), onTap = { _, c -> showAlarms(c) }) { w ->
        val d = w.d; val c = S
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Ico(I.clock, size = 18.dp, tint = c.halo)
            Column { Txt("Alarm", T.xs, color = c.muted); Txt(d.alarm?.let { hm(it, d) } ?: "Off", T.mono(18f)) }
            Spacer(Modifier.weight(1f))
            Toggle(d.alarm != null, Modifier.scale(0.8f))
        }
    }

    // ---- 10 Timer
    private fun mmss(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%02d:%02d".format(s / 60, s % 60) }
    private val timer = WKind("time.timer", "Timer", WFamily.Time, listOf(WSize.Tiny), onTap = { w, ctx ->
        val end = w.cfg["end"]?.toLongOrNull() ?: 0L
        val mins = w.cfg["mins"]?.toIntOrNull() ?: 5
        if (end > System.currentTimeMillis()) {
            // The ringing timer lives in the Clock app; open it so it can be stopped there.
            w.setCfg(w.cfg - "end"); Apps.safeStart(ctx, Intent(AlarmClock.ACTION_SHOW_TIMERS))
        } else {
            val ok = Apps.safeStart(ctx, Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, mins * 60)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Seraphic").putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            if (ok) w.setCfg(w.cfg + ("end" to (System.currentTimeMillis() + mins * 60_000L).toString()))
        }
    }) { w ->
        val c = S
        val end = w.cfg["end"]?.toLongOrNull() ?: 0L
        val now = seconds(w.d, end > w.d.now)
        val running = end > now
        val mins = w.cfg["mins"]?.toIntOrNull() ?: 5
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Ico(I.timer, size = 18.dp, tint = c.halo)
            Column { Txt("Timer", T.xs, color = c.muted); Txt(if (running) mmss(end - now) else mmss(mins * 60_000L), T.mono(18f)) }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(32.dp).clip(CircleShape).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) {
                Ico(if (running) I.x else I.play, size = 14.dp, tint = c.text)
            }
        }
    }

    val kinds = listOf(clock, analog, day, world, countdown, sun, moon, strip, alarm, timer)

}

