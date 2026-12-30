package app.seraphic.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Wellbeing family (w05): screen time, won back, unlocks, focus, breathe and days under goal. */
object WellWidgets {
    /** "2h 12" like the design, or "48m" under an hour. */
    fun hm(ms: Long): String { val m = ms / 60_000; return if (m >= 60) "${m / 60}h ${"%02d".format(m % 60)}" else "${m}m" }
    private fun goalMs(cfg: Map<String, String>) = (cfg["goal"]?.toIntOrNull() ?: 240) * 60_000L

    /** Days in a row, ending yesterday, whose screen time stayed under [goal]; today counts too once it's over and under. */
    fun underGoalStreak(days: List<Long>, goal: Long): Int {
        if (days.isEmpty()) return 0
        val past = days.dropLast(1)
        var n = 0
        for (i in past.indices.reversed()) { if (past[i] in 1 until goal) n++ else break }
        return n
    }

    @Composable private fun NoUsage(d: WData) {
        if (d.daily.ms.isEmpty()) Txt("Allow Usage access in Seraphic to see this.", T.xs, Modifier.padding(top = 8.dp), color = S.muted)
    }

    // ---- 17 Screen time
    private val screen = WKind("well.screen", "Screen time", WFamily.Wellbeing, listOf(WSize.M)) { w ->
        val d = w.d; val c = S
        val days = d.daily.ms.takeLast(7)
        val today = days.lastOrNull() ?: 0L
        val goal = goalMs(w.cfg)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            HaloRing(124.dp, today.toFloat() / goal, 3f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt(hm(today), T.serif(30f, 1f))
                    Txt("of ${goal / 3_600_000}h goal", T.xs, Modifier.padding(top = 4.dp), color = c.muted)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Eyebrow("Screen time")
                if (days.isEmpty()) NoUsage(d)
                Spacer(Modifier.weight(1f))
                val max = (days.maxOrNull() ?: 1L).coerceAtLeast(1L)
                val labels = days.indices.map { i -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(d.now - (days.size - 1 - i) * 86_400_000L)).take(1) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    days.forEachIndexed { i, ms ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.width(14.dp).height(64.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.width(14.dp).height((64f * ms / max).coerceAtLeast(4f).dp).clip(RoundedCornerShape(4.dp)).background(if (i == days.lastIndex) c.halo else c.s3))
                            }
                            Txt(labels[i], T.xs, color = c.faint)
                        }
                    }
                }
            }
        }
    }

    // ---- 18 Won back
    private val won = WKind("well.won", "Won back", WFamily.Wellbeing, listOf(WSize.S), WStyle.Glass) { w ->
        val d = w.d; val c = S
        Box(Modifier.fillMaxSize()) {
            Column {
                Eyebrow("Won back")
                Txt(hm(d.wonBackMs), T.serif(54f, 0.95f), Modifier.padding(top = 14.dp), maxLines = 1)
                Txt(if (d.skipped == 0) "Skip an open to start" else "${d.skipped} open${if (d.skipped == 1) "" else "s"} skipped today", T.xs, Modifier.padding(top = 8.dp), color = c.muted)
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.s3)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((d.wonBackMs / (3 * 3_600_000f)).coerceIn(0f, 1f)).background(c.halo))
            }
        }
    }

    // ---- 19 Unlocks
    private val unlocks = WKind("well.unlocks", "Unlocks", WFamily.Wellbeing, listOf(WSize.S)) { w ->
        val d = w.d; val c = S
        val u = d.daily.unlocks
        val today = u.lastOrNull() ?: 0
        val prev = u.dropLast(1).takeLast(7)
        val avg = if (prev.isEmpty()) 0 else prev.sum() / prev.size
        Box(Modifier.fillMaxSize()) {
            Column {
                Eyebrow("Unlocks")
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt("$today", T.serif(54f, 0.95f))
                    if (avg > 0) {
                        val pct = (today - avg) * 100 / avg
                        Txt((if (pct <= 0) "−" else "+") + "${kotlin.math.abs(pct)}%", T.xs, Modifier.padding(bottom = 8.dp), color = if (pct <= 0) c.ok else c.warn)
                    }
                }
                Txt(d.daily.firstUnlockToday?.let { "First at " + SimpleDateFormat(if (d.is24) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(it)).lowercase() } ?: if (u.isEmpty()) "" else "No unlocks yet",
                    T.xs, Modifier.padding(top = 8.dp), color = c.muted)
                if (u.isEmpty()) NoUsage(d)
            }
            if (avg > 0) Txt("Avg $avg · last 7 days", T.xs, Modifier.align(Alignment.BottomStart), color = c.faint)
        }
    }

    // ---- 20 Focus
    private val focus = WKind("well.focus", "Focus", WFamily.Wellbeing, listOf(WSize.M), onTap = { w, _ ->
        val f = w.d.focus
        if (f == null || !f.active(System.currentTimeMillis())) w.d.onFocus(w.cfg["m"]?.toIntOrNull() ?: 50)
    }) { w ->
        val d = w.d; val c = S
        val f = d.focus?.takeIf { it.active(d.now) }
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Eyebrow("Focus", color = c.halo); Ico(I.zap, size = 18.dp, tint = c.halo) }
            if (f != null) {
                Txt("${(f.end - d.now + 59_999) / 60_000} min left", T.serif(28f), Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("End focus", onClick = d.onEndFocus)
                }
                Txt("Ends at " + SimpleDateFormat(if (d.is24) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(f.end)).lowercase(), T.xs, Modifier.padding(top = 12.dp), color = c.faint)
            } else {
                Txt("Start a session", T.serif(28f), Modifier.padding(top = 6.dp))
                val m = w.cfg["m"]?.toIntOrNull() ?: 50
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25, 50, 90).forEach { n -> Chip("${n}m", on = n == m, onClick = { if (n == m) d.onFocus(n) else w.setCfg(w.cfg + ("m" to "$n")) }) }
                    Chip("", icon = I.edit, padH = 16.dp, onClick = d.onOpenFocus)
                }
                Txt("Tap again to start · Phone, Messages and Maps stay open", T.xs, Modifier.padding(top = 12.dp), color = c.faint, maxLines = 1)
            }
        }
    }

    // ---- 21 Breathe
    private val breathe = WKind("well.breathe", "Breathe", WFamily.Wellbeing, listOf(WSize.S)) { w ->
        val c = S
        var until by remember { mutableLongStateOf(0L) }
        var now by remember { mutableLongStateOf(0L) }
        val on = until > now && w.d.live
        LaunchedEffect(until) { while (until > System.currentTimeMillis()) { now = System.currentTimeMillis(); delay(500) }; now = System.currentTimeMillis() }
        val t = rememberInfiniteTransition(label = "breathe")
        // 4s in, 6s out.
        val s by t.animateFloat(0.62f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Reverse), label = "s")
        Column(Modifier.fillMaxSize().tap(scaleTo = 0.97f) { if (on) until = 0L else { now = System.currentTimeMillis(); until = now + 120_000L } }, horizontalAlignment = Alignment.CenterHorizontally) {
            Eyebrow("Breathe", Modifier.fillMaxWidth())
            Box(
                Modifier.padding(top = 12.dp).size(92.dp).scale(if (on) s + 0.1f else 1f).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(c.halo.copy(alpha = 0.35f), c.halo.copy(alpha = 0.05f)))),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(52.dp).scale(if (on) s else 1f).border(1.dp, c.halo, CircleShape)) }
            Txt(if (on) (if (s > 0.81f) "Breathe out" else "Breathe in") + " · ${(until - now) / 1000}s" else "Tap for 2 minutes", T.xs, Modifier.padding(top = 10.dp), color = c.muted, align = TextAlign.Center)
        }
    }

    // ---- 22 Under goal
    private val streak = WKind("well.streak", "Under goal", WFamily.Wellbeing, listOf(WSize.S)) { w ->
        val d = w.d; val c = S
        val goal = goalMs(w.cfg)
        val n = underGoalStreak(d.daily.ms, goal)
        val last7 = d.daily.ms.dropLast(1).takeLast(7)
        Box(Modifier.fillMaxSize()) {
            Column {
                Eyebrow("Under ${goal / 3_600_000}h")
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Bottom) {
                    Txt("$n", T.serif(54f, 0.95f)); Txt(if (n == 1) " day" else " days", T.serif(22f, italic = true), Modifier.padding(bottom = 6.dp), color = c.muted)
                }
                if (d.daily.ms.isEmpty()) NoUsage(d)
            }
            Row(Modifier.align(Alignment.BottomStart), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                last7.forEach { ms -> Box(Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).background(if (ms in 1 until goal) c.halo else c.s3)) }
            }
        }
    }

    val kinds = listOf(screen, won, unlocks, focus, breathe, streak)
}
