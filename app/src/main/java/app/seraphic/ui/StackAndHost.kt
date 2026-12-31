package app.seraphic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import app.seraphic.sys.AppHost

/** Smart stack (w09): several M widgets in one tile; swipe up/down, and it turns to what matters now. */
object StackWidget {
    const val DEFAULT = "plan.next,media.now,every.pass,weather.hourly"
    fun kids(cfg: Map<String, String>) = (cfg["kids"] ?: DEFAULT).split(',').map { it.trim() }.filter { Catalog.get(it)?.sizes?.contains(WSize.M) == true }

    /** The page that matters now: music playing, a flight within 4 hours, an event within the hour; else the first. */
    fun smartIndex(kids: List<String>, d: WData, cfg: Map<String, String>): Int {
        fun at(k: String) = kids.indexOf(k).takeIf { it >= 0 }
        if (d.media?.playing == true) at("media.now")?.let { return it }
        val boards = PassTime.parse(cfg["date"], cfg["boards"], d.tz)
        if (boards != null && boards - d.now in 0..4 * 3_600_000L) at("every.pass")?.let { return it }
        val next = d.events.firstOrNull { !it.allDay && it.end > d.now }
        if (next != null && next.begin - d.now < 3_600_000L) at("plan.next")?.let { return it }
        return 0
    }

    val kind = WKind("stack", "Smart stack", WFamily.Everyday, listOf(WSize.M), WStyle.Glass,
        fields = listOf("city" to "City (for weather)") + EverydayWidgets.passFields) { w ->
        val c = S
        val ks = kids(w.cfg)
        if (ks.isEmpty()) { Txt("Pick widgets for this stack in its settings.", T.small, color = c.muted); return@WKind }
        val pager = rememberPagerState { ks.size }
        val smart = smartIndex(ks, w.d, w.cfg)
        var touched by remember { mutableLongStateOf(0L) }
        LaunchedEffect(pager) { snapshotFlow { pager.isScrollInProgress }.collect { if (it) touched = System.currentTimeMillis() } }
        // Turn to what matters, unless the user swiped in the last 10 minutes.
        LaunchedEffect(smart) { if (System.currentTimeMillis() - touched > 600_000L && pager.currentPage != smart) pager.animateScrollToPage(smart) }
        Box(Modifier.fillMaxSize()) {
            VerticalPager(pager, Modifier.fillMaxSize()) { i ->
                Box(Modifier.fillMaxSize().padding(end = 14.dp)) { Catalog.get(ks[i])?.let { k -> k.body(this, W(WSize.M, w.d, w.cfg, w.setCfg)) } }
            }
            Column(Modifier.align(Alignment.CenterEnd), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ks.indices.forEach { i -> Box(Modifier.width(4.dp).height(if (i == pager.currentPage) 12.dp else 4.dp).clip(RoundedCornerShape(2.dp)).background(if (i == pager.currentPage) c.text else c.s3)) }
            }
        }
    }
}

/** Reads a pass's date and boarding time into epoch millis. */
object PassTime {
    fun parse(date: String?, time: String?, tz: java.util.TimeZone): Long? = runCatching {
        if (date.isNullOrBlank() || time.isNullOrBlank()) return null
        val f = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).apply { timeZone = tz; isLenient = false }
        f.parse("${date.trim()} ${time.trim()}")?.time
    }.getOrNull()
}

/** Another app's widget, hosted with AppWidgetHost. cfg: id (the app widget id), label. */
object AppHostWidget {
    val kind = WKind("app.host", "App widget", WFamily.Everyday, WSize.entries, WStyle.Card, bleed = true, hidden = true) { w ->
        val ctx = LocalContext.current
        val id = w.cfg["id"]?.toIntOrNull()
        val info = id?.let { AppHost.info(ctx, it) }
        if (id == null || info == null || !w.d.live) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Eyebrow(w.cfg["label"] ?: "App widget")
                Txt(if (!w.d.live) "Preview" else "This widget's app was removed.", T.small, Modifier.padding(top = 10.dp), color = S.muted)
            }
            return@WKind
        }
        val (wd, hd) = w.size.dims(((LocalDensity.current.run { ctx.resources.displayMetrics.widthPixels.toDp() } - 48.dp - GAP.dp) / 2))
        LaunchedEffect(id, w.size) { AppHost.setSize(ctx, id, wd.value.toInt(), hd.value.toInt()) }
        AndroidView(factory = { AppHost.host(it).createView(it, id, info).apply { setPadding(0, 0, 0, 0) } }, modifier = Modifier.fillMaxSize())
    }
}
