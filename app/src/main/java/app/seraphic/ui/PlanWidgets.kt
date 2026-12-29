package app.seraphic.ui

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import app.seraphic.sys.Apps
import app.seraphic.sys.CalEvent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Plan family (w03, w04): month, agenda, habits, to-do, note and up next. */
object PlanWidgets {
    private fun fmt(ms: Long, p: String, tz: TimeZone) = SimpleDateFormat(p, Locale.getDefault()).apply { timeZone = tz }.format(Date(ms))
    private fun hm(ms: Long, d: WData) = fmt(ms, if (d.is24) "HH:mm" else "h:mm", d.tz)
    private fun cal(ms: Long, tz: TimeZone) = Calendar.getInstance(tz).apply { timeInMillis = ms }
    /** Days since the epoch in the widget's zone, used as habit keys. */
    fun dayNo(ms: Long, tz: TimeZone) = Math.floorDiv(ms + tz.getOffset(ms), 86_400_000L)

    private fun openEvent(ctx: Context, e: CalEvent) {
        Apps.safeStart(ctx, Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end))
    }
    private fun openCalendar(ctx: Context, at: Long) {
        Apps.safeStart(ctx, Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(at.toString()).build()))
    }

    private fun today(d: WData) = d.events.filter { e ->
        val s = dayNo(d.now, d.tz); dayNo(e.begin, d.tz) <= s && dayNo(e.end - 1, d.tz) >= s
    }

    @Composable
    private fun NoCalendar(d: WData) {
        if (!d.calendarOk) Txt("Allow Calendar in Seraphic's settings to see events here.", T.xs, Modifier.padding(top = 10.dp), color = S.muted)
    }

    // ---- 11 Month
    private val month = WKind("plan.month", "Month", WFamily.Plan, listOf(WSize.L), onTap = { w, c -> openCalendar(c, w.d.now) }) { w ->
        val d = w.d; val c = S
        val now = cal(d.now, d.tz)
        val first = cal(d.now, d.tz).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val days = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val busy = d.events.flatMap { e ->
            val a = cal(e.begin, d.tz); val b = cal(maxOf(e.begin, e.end - 1), d.tz)
            if (a.get(Calendar.MONTH) == now.get(Calendar.MONTH) && b.get(Calendar.MONTH) == now.get(Calendar.MONTH))
                (a.get(Calendar.DAY_OF_MONTH)..b.get(Calendar.DAY_OF_MONTH)).toList() else listOf(a.get(Calendar.DAY_OF_MONTH))
        }.toSet()
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt(fmt(d.now, "MMMM", d.tz), T.serif(30f)); Txt(fmt(d.now, "yyyy", d.tz), T.mono(11.5f), color = c.faint)
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { Txt(it, T.xs, Modifier.weight(1f), color = c.faint, align = TextAlign.Center) }
            }
            val weeks = (offset + days + 6) / 7
            for (wk in 0 until weeks) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                for (dw in 0 until 7) {
                    val n = wk * 7 + dw - offset + 1
                    Box(Modifier.weight(1f).height(32.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val isToday = n == now.get(Calendar.DAY_OF_MONTH)
                            Box(Modifier.size(32.dp).clip(CircleShape).then(if (isToday) Modifier.background(c.text) else Modifier), contentAlignment = Alignment.Center) {
                                Txt("$n", T.ui(13f), color = if (isToday) c.bg else c.text)
                            }
                            if (n in busy && !isToday) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).size(4.dp).clip(CircleShape).background(c.halo))
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            val next = d.events.firstOrNull { it.begin > d.now }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(c.halo))
                Txt(next?.title ?: if (d.calendarOk) "Nothing else this month" else "Calendar access is off", T.small, Modifier.weight(1f), maxLines = 1)
                if (next != null) Txt(fmt(next.begin, "EEE", d.tz) + " " + if (next.allDay) "all day" else hm(next.begin, d), T.mono(11.5f), color = c.muted)
            }
        }
    }

    // ---- 12 Agenda
    private val agenda = WKind("plan.agenda", "Agenda", WFamily.Plan, listOf(WSize.M, WSize.L), onTap = { w, c -> openCalendar(c, w.d.now) }) { w ->
        val d = w.d; val c = S
        val list = today(d)
        val show = if (w.size == WSize.L) 6 else 2
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow("Today · ${list.size} event" + if (list.size == 1) "" else "s")
                Txt("Open", T.xs, color = c.halo)
            }
            if (list.isEmpty()) { Txt(if (d.calendarOk) "A clear day." else "", T.serif(26f, italic = true), Modifier.padding(top = 18.dp), color = c.muted); NoCalendar(d) }
            list.take(show).forEachIndexed { i, e ->
                val live = d.now in e.begin until e.end
                Row(
                    Modifier.fillMaxWidth().then(if (i > 0) Modifier.padding(top = 0.dp) else Modifier.padding(top = 6.dp)).padding(vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(if (live) c.halo else c.s3))
                    Column(Modifier.weight(1f)) {
                        Txt(e.title, T.ui(14.5f), maxLines = 1)
                        Txt(e.location.ifBlank { if (e.allDay) "All day" else hm(e.end, d).let { "Until $it" } }, T.xs, Modifier.padding(top = 2.dp), color = c.muted, maxLines = 1)
                    }
                    Txt(if (e.allDay) "All day" else hm(e.begin, d), T.mono(11.5f), color = c.muted)
                }
            }
            if (list.size > show) Txt("+${list.size - show} more today", T.xs, Modifier.padding(start = 15.dp, top = 2.dp), color = c.faint)
        }
    }

    // ---- 13 Habits
    private const val HABITS = "Read 20 pages\nGym\nNo phone after 11"
    fun habits(cfg: Map<String, String>) = (cfg["habits"] ?: HABITS).lines().map { it.trim() }.filter { it.isNotEmpty() }.take(3)
    fun doneDays(cfg: Map<String, String>, i: Int) = cfg["d$i"].orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet()
    /** Consecutive done days ending today (or yesterday, if today isn't ticked yet). */
    fun streak(done: Set<Long>, today: Long): Int {
        var day = if (today in done) today else today - 1
        var n = 0
        while (day in done) { n++; day-- }
        return n
    }
    private val habitsW = WKind("plan.habits", "Habits", WFamily.Plan, listOf(WSize.M)) { w ->
        val d = w.d; val c = S
        val today = dayNo(d.now, d.tz)
        val names = habits(w.cfg)
        val best = names.indices.maxOfOrNull { streak(doneDays(w.cfg, it), today) } ?: 0
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow("Habits · 4 weeks"); Txt(if (best > 0) "🔥 $best" else "Tap to tick", T.xs, color = c.halo)
            }
            names.forEachIndexed { i, n ->
                val done = doneDays(w.cfg, i)
                Column(Modifier.padding(top = if (i == 0) 10.dp else 12.dp).tap(scaleTo = 0.98f) {
                    val nd = if (today in done) done - today else done + today
                    w.setCfg(w.cfg + ("d$i" to nd.filter { it > today - 60 }.sorted().joinToString(",")))
                }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Txt(n, T.xs, color = if (today in done) c.text else c.muted, maxLines = 1)
                        Txt("${(0 until 28).count { (today - 27 + it) in done }}/28", T.mono(11.5f), color = c.muted)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (k in 0 until 28) Box(Modifier.weight(1f).height(9.dp).clip(RoundedCornerShape(2.dp)).background(if ((today - 27 + k) in done) c.halo else c.s3))
                    }
                }
            }
        }
    }

    // ---- 14 To-do (the Today list)
    private val todo = WKind("plan.todo", "To-do", WFamily.Plan, listOf(WSize.S, WSize.M)) { w ->
        val d = w.d; val c = S
        val show = d.todos.take(if (w.size == WSize.M) 4 else 3)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow("Today"); Txt("${d.todos.count { it.done }}/${d.todos.size}", T.xs, color = c.faint)
            }
            if (show.isEmpty()) Txt("Nothing yet.", T.serif(22f, italic = true), Modifier.padding(top = 14.dp), color = c.muted)
            show.forEach { t ->
                Row(Modifier.padding(top = 9.dp).tap(scaleTo = 0.97f) { d.onTodo(t.id) }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(16.dp).clip(CircleShape).then(if (t.done) Modifier.background(c.halo) else Modifier.border(1.2.dp, c.faint, CircleShape)),
                        contentAlignment = Alignment.Center,
                    ) { if (t.done) Ico(I.check, size = 10.dp, tint = c.onHalo) }
                    Txt(t.text, T.xs.copy(textDecoration = if (t.done) TextDecoration.LineThrough else null), color = if (t.done) c.faint else c.text, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.tap(scaleTo = 0.95f) { d.onOpenToday() }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Ico(I.plus, size = 14.dp, tint = c.muted); Txt("Add", T.xs, color = c.muted)
            }
        }
    }

    // ---- 15 Note
    private fun ago(ms: Long, now: Long): String {
        val m = (now - ms) / 60_000
        return when { m < 1 -> "just now"; m < 60 -> "${m}m ago"; m < 1440 -> "${m / 60}h ago"; else -> "${m / 1440}d ago" }
    }
    private val note = WKind("plan.note", "Note", WFamily.Plan, listOf(WSize.S, WSize.M), WStyle.Paper) { w ->
        val c = S
        val text = w.cfg["text"]?.takeIf { it.isNotBlank() }
        Column(Modifier.fillMaxSize()) {
            Eyebrow("Note")
            Txt(text ?: "Hold to write something worth keeping.", T.serif(21f, 1.2f, italic = true), Modifier.padding(top = 12.dp), color = if (text == null) c.muted else c.text, maxLines = if (w.size == WSize.S) 4 else 3)
            Spacer(Modifier.weight(1f))
            w.cfg["t"]?.toLongOrNull()?.let { Txt("Edited ${ago(it, w.d.now)}", T.xs, color = c.faint) }
        }
    }

    // ---- 16 Up next
    private fun upNext(w: W): CalEvent? = w.d.events.firstOrNull { !it.allDay && it.end > w.d.now && it.id.toString() != w.cfg["snooze"] }
    private val next = WKind("plan.next", "Up next", WFamily.Plan, listOf(WSize.M), WStyle.Glass, onTap = { w, c -> upNext(w)?.let { openEvent(c, it) } ?: openCalendar(c, w.d.now) }) { w ->
        val d = w.d; val c = S
        val e = upNext(w)
        Box(Modifier.fillMaxSize()) {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Up next")
                    if (e != null) {
                        val mins = (e.begin - d.now) / 60_000
                        val label = when { mins <= 0 -> "now"; mins < 60 -> "in $mins min"; mins < 1440 -> "in ${mins / 60}h ${mins % 60}m"; else -> fmt(e.begin, "EEE d MMM", d.tz) }
                        Box(Modifier.clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp)) { Txt(label, T.xs, color = c.muted) }
                    }
                }
                Txt(e?.title ?: "Nothing coming up", T.serif(34f, 1f), Modifier.padding(top = 12.dp), color = if (e == null) c.muted else c.text, maxLines = 1)
                if (e != null) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ico(if (e.location.contains("meet", true) || e.location.contains("zoom", true)) I.video else I.cal, size = 14.dp, tint = c.muted)
                    Txt(listOf(e.location, hm(e.begin, d) + " – " + hm(e.end, d)).filter { it.isNotBlank() }.joinToString(" · "), T.small, color = c.muted, maxLines = 1)
                } else NoCalendar(d)
            }
            if (e != null) Row(Modifier.align(Alignment.BottomStart).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Btn("Join", Modifier.weight(1f), height = 38.dp, fontSize = 14f) { openEvent(ctx, e) }
                Btn("Snooze", Modifier.width(90.dp), BtnKind.Sec, height = 38.dp, fontSize = 14f) { w.setCfg(w.cfg + ("snooze" to e.id.toString())) }
            }
        }
    }

    val kinds = listOf(month, agenda, habitsW, todo, note, next)

}
