@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.seraphic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import app.seraphic.sys.Apps
import java.util.Locale
import kotlin.math.abs

/** Everyday family (w08): a pass, people, a quote, a photo and a watchlist. */
object EverydayWidgets {
    // ---- 32 Pass
    val passFields = listOf(
        "airline" to "Airline", "flight" to "Flight", "from" to "From (code)", "to" to "To (code)",
        "boards" to "Boards (time)", "gate" to "Gate", "seat" to "Seat", "date" to "Date (e.g. 2027-01-04)",
    )
    /** Bar widths for a decorative barcode that's stable for a given pass. */
    fun bars(seed: String, n: Int = 27): List<Pair<Int, Int>> {
        var h = seed.hashCode().toLong() and 0xffffffffL
        return List(n) { h = (h * 1103515245 + 12345) and 0x7fffffffL; (1 + (h % 3).toInt()) to (1 + ((h / 3) % 3).toInt()) }
    }
    private val pass = WKind("every.pass", "Boarding pass", WFamily.Everyday, listOf(WSize.M), WStyle.Paper, fields = passFields) { w ->
        val c = S; val f = w.cfg
        if (f["from"].isNullOrBlank() || f["to"].isNullOrBlank()) {
            Column {
                Eyebrow("Pass")
                Txt("Add a boarding pass", T.serif(26f), Modifier.padding(top = 12.dp))
                Txt("Tap Edit, then this tile, and fill in the flight.", T.xs, Modifier.padding(top = 6.dp), color = c.muted)
            }
            return@WKind
        }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Txt(listOf(f["airline"], f["flight"]).filter { !it.isNullOrBlank() }.joinToString(" · "), T.xs, color = c.muted)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                        Txt(f["from"]!!.uppercase(Locale.ROOT), T.serif(36f, 1f)); Txt("→", T.ui(16f), color = c.muted); Txt(f["to"]!!.uppercase(Locale.ROOT), T.serif(36f, 1f))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Txt("Boards", T.xs, color = c.muted); Txt(f["boards"].orEmpty().ifBlank { "—" }, T.mono(20f), Modifier.padding(top = 6.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
                Column { Txt("Gate", T.xs, color = c.muted); Txt(f["gate"].orEmpty().ifBlank { "—" }, T.mono(13f)) }
                Column { Txt("Seat", T.xs, color = c.muted); Txt(f["seat"].orEmpty().ifBlank { "—" }, T.mono(13f)) }
                Spacer(Modifier.weight(1f))
                val ink = c.text
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(c.s1).padding(horizontal = 8.dp, vertical = 6.dp)) {
                    val b = bars((f["flight"] ?: "") + (f["seat"] ?: "") + (f["date"] ?: ""))
                    Canvas(Modifier.width(110.dp).height(36.dp)) {
                        val total = b.sumOf { it.first + it.second }.toFloat(); val u = size.width / total
                        var x = 0f
                        b.forEach { (bw, g) -> drawRect(ink, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(bw * u, size.height)); x += (bw + g) * u }
                    }
                }
            }
        }
    }

    // ---- 33 People
    /** "Name|number;Name|number" to pairs. */
    fun people(cfg: Map<String, String>) = cfg["people"].orEmpty().split(';').mapNotNull { e -> e.split('|').takeIf { it.size == 2 && it[0].isNotBlank() }?.let { it[0] to it[1] } }.take(4)
    fun peopleCfg(list: List<Pair<String, String>>) = list.joinToString(";") { "${it.first.replace(";", " ").replace("|", " ")}|${it.second}" }
    private val tones = listOf(Color(0xFFB86B4B), Color(0xFF5B4A6E), Color(0xFF6E8A6A), Color(0xFF8A6E3A))
    fun initials(n: String) = n.trim().split(Regex("\\s+")).let { p -> if (p.size >= 2) "${p[0].take(1)}${p[1].take(1)}" else p[0].take(2) }.uppercase().ifBlank { "?" }


    private val peopleW = WKind("every.people", "People", WFamily.Everyday, listOf(WSize.M)) { w ->
        val c = S; val ctx = LocalContext.current
        val list = people(w.cfg)
        Box(Modifier.fillMaxSize()) {
            Column {
                Eyebrow("People")
                if (list.isEmpty()) Txt("Add up to four people in this widget's settings.", T.small, Modifier.padding(top = 14.dp), color = c.muted)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    list.forEachIndexed { i, (n, num) ->
                        Column(
                            Modifier.weight(1f).combinedClickable(remember { MutableInteractionSource() }, null,
                                onLongClick = { if (w.d.live) Apps.sms(ctx, num) }, onClick = { if (w.d.live) Apps.call(ctx, num) }),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(54.dp).clip(CircleShape).background(tones[(abs(n.hashCode()) + i) % tones.size]), contentAlignment = Alignment.Center) {
                                Txt(initials(n), T.serif(22f), color = Color(0xFFEEEAE2))
                            }
                            Txt(n.substringBefore(' '), T.xs, maxLines = 1)
                        }
                    }
                }
            }
            if (list.isNotEmpty()) Txt("Tap to call · hold to text", T.xs, Modifier.align(Alignment.BottomStart), color = c.faint)
        }
    }

    // ---- 34 Quote
    val quotes = listOf(
        "The cost of a thing is the amount of life which is required to be exchanged for it." to "Henry David Thoreau",
        "We suffer more often in imagination than in reality." to "Seneca",
        "Attention is the rarest and purest form of generosity." to "Simone Weil",
        "How we spend our days is, of course, how we spend our lives." to "Annie Dillard",
        "Wherever you are, be all there." to "Jim Elliot",
        "Nature does not hurry, yet everything is accomplished." to "Lao Tzu",
        "The present moment always will remain the only moment there is." to "Leo Tolstoy",
        "Very little is needed to make a happy life." to "Marcus Aurelius",
        "Beware the barrenness of a busy life." to "Socrates",
        "Simplicity is the ultimate sophistication." to "Leonardo da Vinci",
        "Do not spoil what you have by desiring what you have not." to "Epicurus",
        "Life is what happens while you are busy making other plans." to "Allen Saunders",
        "The quieter you become, the more you are able to hear." to "Rumi",
        "Rest is not idleness." to "John Lubbock",
        "To pay attention, this is our endless and proper work." to "Mary Oliver",
        "Almost everything will work again if you unplug it for a few minutes, including you." to "Anne Lamott",
        "It is not enough to be busy. The question is: what are we busy about?" to "Henry David Thoreau",
        "Time you enjoy wasting is not wasted time." to "Marthe Troly-Curtin",
        "Look deep into nature, and then you will understand everything better." to "Albert Einstein",
        "The best way out is always through." to "Robert Frost",
        "Muddy water, let stand, becomes clear." to "Lao Tzu",
        "No man ever steps in the same river twice." to "Heraclitus",
        "Well begun is half done." to "Aristotle",
        "You have power over your mind, not outside events." to "Marcus Aurelius",
        "Patience is bitter, but its fruit is sweet." to "Jean-Jacques Rousseau",
        "What you seek is seeking you." to "Rumi",
        "Knowing yourself is the beginning of all wisdom." to "Aristotle",
        "He who has a why to live can bear almost any how." to "Friedrich Nietzsche",
        "Do what you can, with what you have, where you are." to "Theodore Roosevelt",
        "In the middle of difficulty lies opportunity." to "Albert Einstein",
        "Be where your feet are." to "Proverb",
    )
    fun quoteOfDay(now: Long, tz: java.util.TimeZone) = quotes[(Math.floorMod(PlanWidgets.dayNo(now, tz), quotes.size.toLong())).toInt()]
    private val quote = WKind("every.quote", "Quote", WFamily.Everyday, listOf(WSize.M, WSize.L), WStyle.Glass) { w ->
        val c = S
        val (q, who) = quoteOfDay(w.d.now, w.d.tz)
        Column {
            Eyebrow("For today")
            Txt("“$q”", T.serif(if (q.length > 80) 21f else 25f, 1.2f, italic = true), Modifier.padding(top = 12.dp), maxLines = if (w.size == WSize.L) 8 else 3)
            Txt(who, T.xs, Modifier.padding(top = 10.dp), color = c.muted)
        }
    }

    // ---- 35 Photo
    private val photo = WKind("every.photo", "Photo", WFamily.Everyday, listOf(WSize.S, WSize.M, WSize.L), bleed = true,
        onTap = { w, ctx ->
            if (!w.d.photosOk) w.d.onAsk("photos")
            else Apps.safeStart(ctx, android.content.Intent(android.content.Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI))
        }) { w ->
        val p = w.d.photo
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2C3A44), Color(0xFF6B7D74), Color(0xFFD9B27A))))) {
            p?.let { Image(it.bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
            Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 14.dp)) {
                Txt(p?.caption ?: if (w.d.photosOk) "No photos yet" else "Tap to allow Photos", T.xs, color = Color.White.copy(alpha = 0.75f))
                Txt(if (p == null) "A photo from today" else "From your gallery", T.small, color = Color.White)
            }
        }
    }

    // ---- 36 Watchlist
    private val names = mapOf("^NSEI" to "NIFTY 50", "^BSESN" to "SENSEX", "BTC-USD" to "BTC", "ETH-USD" to "ETH", "INR=X" to "USD/INR", "GC=F" to "Gold")
    fun symbols(cfg: Map<String, String>) = (cfg["symbols"] ?: "^NSEI, BTC-USD, INR=X").split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(3)
    private val watch = WKind("every.watch", "Watchlist", WFamily.Everyday, listOf(WSize.S), fields = listOf("symbols" to "Symbols (Yahoo, comma separated)")) { w ->
        val c = S
        Box(Modifier.fillMaxSize()) {
            Column {
                Eyebrow("Watchlist")
                symbols(w.cfg).forEach { s ->
                    val q = w.d.quotes[s]
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Txt(names[s] ?: s, T.small, Modifier.weight(1f), maxLines = 1)
                        val fx = s.endsWith("=X")
                        Txt(
                            when { q == null -> "—"; fx -> "%.2f".format(q.price); else -> (if (q.changePct < 0) "−" else "+") + "%.2f%%".format(abs(q.changePct)) },
                            T.mono(11.5f), color = when { q == null || fx -> c.muted; q.changePct < 0 -> c.stop; else -> c.ok },
                        )
                    }
                }
            }
            Txt("Delayed · Yahoo Finance", T.xs, Modifier.align(Alignment.BottomStart), color = c.faint)
        }
    }

    val kinds = listOf(pass, peopleW, quote, photo, watch)
}
