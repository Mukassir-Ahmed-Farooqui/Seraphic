package app.seraphic.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.seraphic.data.Placed
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.data.WStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun nextStyle(s: WStyle) = WStyle.entries[(s.ordinal + 1) % WStyle.entries.size]

@Composable
private fun StyleRow(style: WStyle, onClick: () -> Unit) {
    val c = S
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).border(1.dp, c.line, shape).tap(scaleTo = 0.99f, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(I.palette, size = 20.dp, tint = c.halo)
        Column(Modifier.weight(1f)) {
            Txt("Style", T.ui(15f))
            Txt(WStyle.entries.joinToString(" · ") { it.label }, T.xs, Modifier.padding(top = 2.dp), color = c.muted, maxLines = 1)
        }
        Txt(style.label, T.small, color = c.halo)
        Ico(I.right, size = 18.dp, tint = c.faint)
    }
}

@Composable
private fun SizeChips(sizes: List<WSize>, selected: WSize, onPick: (WSize) -> Unit) {
    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sizes.forEach { s -> Chip(s.label, on = s == selected, onClick = { onPick(s) }) }
    }
}

// ---------------------------------------------------------------- w10 Add a widget
@Composable
fun BoxScope.WidgetPickerSheet(
    visible: Boolean, d: WData, onAdd: (Placed) -> Unit, onDismiss: () -> Unit,
    onApp: (android.appwidget.AppWidgetProviderInfo) -> Unit = {},
) {
    val c = S
    val ctx = LocalContext.current
    var family by remember { mutableStateOf<WFamily?>(null) }
    var others by remember { mutableStateOf(false) }
    var kindId by remember { mutableStateOf(Catalog.all.first().id) }
    val kind = Catalog.get(kindId) ?: Catalog.all.first()
    var size by remember(kindId) { mutableStateOf(kind.sizes.first()) }
    var style by remember(kindId) { mutableStateOf(kind.style) }
    Sheet(visible, onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt("Add a widget", T.h2); IconBtn(I.search, bordered = true, iconSize = 18.dp)
        }
        Row(Modifier.padding(top = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("All", on = family == null && !others, height = 40.dp, fontSize = 15f, padH = 18.dp, onClick = { family = null; others = false })
            WFamily.entries.forEach { f -> Chip(f.label, on = family == f && !others, height = 40.dp, fontSize = 15f, padH = 18.dp, onClick = { family = f; others = false }) }
            Chip("Other apps", on = others, height = 40.dp, fontSize = 15f, padH = 18.dp, onClick = { others = true })
        }
        if (others) {
            // Widgets other apps offer, hosted inside Seraphic's widget page.
            val providers = remember(visible, others) { app.seraphic.sys.AppHost.providers(ctx) }
            Eyebrow("From your apps", Modifier.padding(top = 22.dp))
            if (providers.isEmpty()) Txt("No other app on this phone offers widgets.", T.p, Modifier.padding(top = 12.dp), color = c.muted)
            Column(Modifier.padding(top = 6.dp).heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                providers.forEachIndexed { i, pr ->
                    Li(last = i == providers.lastIndex, onClick = { onApp(pr.info) }) {
                        LiText(pr.label, pr.app, Modifier.weight(1f)); Ico(I.plus, size = 18.dp, tint = c.halo)
                    }
                }
            }
            return@Sheet
        }
        val list = Catalog.of(family)
        Eyebrow(if (family == null) "Suggested for you" else family!!.label, Modifier.padding(top = 22.dp))
        if (list.isEmpty()) {
            Txt("${family!!.label} widgets arrive in the next update.", T.p, Modifier.padding(top = 12.dp), color = c.muted)
        } else {
            LaunchedEffect(family) { if (list.none { it.id == kindId }) kindId = list.first().id }
            Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                list.forEach { k ->
                    Column {
                        val s = if (k.id == kindId) size else k.sizes.first()
                        WidgetPreview(k, s, if (k.id == kindId) style else k.style, d, 0.88f, k.id == kindId) { kindId = k.id }
                        Txt("${k.name} · ${s.label.substringBefore(" ")}", T.small, Modifier.padding(top = 10.dp), color = if (k.id == kindId) c.text else c.muted)
                    }
                }
            }
        }
        Eyebrow("Sizes", Modifier.padding(top = 22.dp))
        SizeChips(kind.sizes, size) { size = it }
        Box(Modifier.padding(top = 18.dp)) { StyleRow(style) { style = nextStyle(style) } }
        Btn("Add to home", Modifier.padding(top = 18.dp), onClick = { onAdd(Placed(kind = kind.id, size = size, style = style)) })
    }
}

// ---------------------------------------------------------------- long-press on a widget
@Composable
fun BoxScope.WidgetOptionsSheet(
    p: Placed?, grids: List<String>, d: WData,
    onChange: (Placed) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit,
) {
    val c = S
    val ctx = LocalContext.current
    val kind = p?.let { Catalog.get(it.kind) }
    Sheet(p != null && kind != null, onDismiss) {
        if (p == null || kind == null) return@Sheet
        Txt(kind.name, T.h2)
        Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
            if (kind.id == "time.countdown") {
                Eyebrow("Counting down to", Modifier.padding(top = 20.dp))
                var title by remember(p.id) { mutableStateOf(p.cfg["title"] ?: "New Year") }
                InputBox(Modifier.padding(top = 10.dp)) {
                    BasicTextField(
                        title, { title = it; onChange(p.copy(cfg = p.cfg + ("title" to it))) }, Modifier.weight(1f), singleLine = true,
                        textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                    )
                }
                val at = p.cfg["at"]?.toLongOrNull() ?: TimeWidgets.defaultCountdown(d.now, d.tz)
                Li(Modifier.padding(top = 4.dp), last = true, onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = at }
                    DatePickerDialog(ctx, { _, y, m, day ->
                        val t = Calendar.getInstance().apply { set(y, m, day, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                        onChange(p.copy(cfg = p.cfg + ("at" to t.toString())))
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }) {
                    LiText("Date", SimpleDateFormat("EEE, d MMMM yyyy", Locale.getDefault()).format(Date(at)), Modifier.weight(1f)); Ico(I.cal, size = 18.dp, tint = c.muted)
                }
            }
            if (kind.id == "well.screen" || kind.id == "well.streak") {
                Eyebrow("Daily goal", Modifier.padding(top = 20.dp))
                val g = p.cfg["goal"]?.toIntOrNull() ?: 240
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 120, 180, 240, 300).forEach { m -> Chip("${m / 60}h", on = g == m, onClick = { onChange(p.copy(cfg = p.cfg + ("goal" to "$m"))) }) }
                }
            }
            if (kind.id == "plan.note" || kind.id == "plan.habits") {
                val note = kind.id == "plan.note"
                Eyebrow(if (note) "Note" else "Habits, one per line (up to 3)", Modifier.padding(top = 20.dp))
                var text by remember(p.id) { mutableStateOf(if (note) p.cfg["text"].orEmpty() else PlanWidgets.habits(p.cfg).joinToString("\n")) }
                InputBox(Modifier.padding(top = 10.dp), height = 120.dp) {
                    BasicTextField(
                        text, { v ->
                            text = v
                            onChange(p.copy(cfg = p.cfg + if (note) mapOf("text" to v, "t" to System.currentTimeMillis().toString()) else mapOf("habits" to v)))
                        }, Modifier.weight(1f).padding(vertical = 14.dp),
                        textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                    )
                }
            }
            if (kind.id == "time.timer") {
                Eyebrow("Length", Modifier.padding(top = 20.dp))
                val mins = p.cfg["mins"]?.toIntOrNull() ?: 5
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 5, 10, 25, 50).forEach { m -> Chip("${m}m", on = m == mins, onClick = { onChange(p.copy(cfg = p.cfg + ("mins" to m.toString()))) }) }
                }
            }
            if (kind.id == "device.steps") {
                Eyebrow("Daily goal", Modifier.padding(top = 20.dp))
                val g = p.cfg["goal"]?.toIntOrNull() ?: 10_000
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5_000, 8_000, 10_000, 12_000).forEach { n -> Chip("${n / 1000}k", on = g == n, onClick = { onChange(p.copy(cfg = p.cfg + ("goal" to "$n"))) }) }
                }
            }
            if (kind.id == "every.people") {
                Eyebrow("People, one per line: name, number (up to 4)", Modifier.padding(top = 20.dp))
                var text by remember(p.id) { mutableStateOf(EverydayWidgets.people(p.cfg).joinToString("\n") { "${it.first}, ${it.second}" }) }
                InputBox(Modifier.padding(top = 10.dp), height = 140.dp) {
                    BasicTextField(
                        text, { v ->
                            text = v
                            val list = v.lines().mapNotNull { l -> val i = l.lastIndexOf(','); if (i <= 0) null else l.substring(0, i).trim() to l.substring(i + 1).trim() }
                                .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
                            onChange(p.copy(cfg = p.cfg + ("people" to EverydayWidgets.peopleCfg(list))))
                        }, Modifier.weight(1f).padding(vertical = 14.dp),
                        textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                    )
                }
            }
            if (kind.id == "stack") {
                Eyebrow("In this stack", Modifier.padding(top = 20.dp))
                val kids = StackWidget.kids(p.cfg)
                val choices = Catalog.all.filter { !it.hidden && it.id != "stack" && WSize.M in it.sizes }
                Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { k ->
                        Chip(k.name, on = k.id in kids, onClick = {
                            val next = if (k.id in kids) kids - k.id else kids + k.id
                            onChange(p.copy(cfg = p.cfg + ("kids" to next.joinToString(","))))
                        })
                    }
                }
            }
            kind.fields.forEach { (key, label) ->
                Eyebrow(label, Modifier.padding(top = 20.dp))
                var v by remember(p.id, key) { mutableStateOf(p.cfg[key].orEmpty()) }
                InputBox(Modifier.padding(top = 10.dp)) {
                    BasicTextField(
                        v, { nv -> v = nv; onChange(p.copy(cfg = p.cfg + (key to nv))) }, Modifier.weight(1f), singleLine = true,
                        textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                    )
                }
            }
            if (kind.sizes.size > 1) { Eyebrow("Size", Modifier.padding(top = 20.dp)); SizeChips(kind.sizes, p.size) { onChange(p.copy(size = it)) } }
            Eyebrow("Style", Modifier.padding(top = 20.dp, bottom = 10.dp))
            Seg(listOf("Card", "Glass", "Bare", "Paper"), p.style.ordinal) { onChange(p.copy(style = WStyle.entries[it])) }
            if (grids.size > 1) {
                Eyebrow("Grid", Modifier.padding(top = 20.dp))
                Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    grids.forEachIndexed { i, g -> Chip(g.ifBlank { "Untitled" }, on = p.grid == i, onClick = { onChange(p.copy(grid = i)) }) }
                }
            }
            Btn("Remove widget", Modifier.padding(top = 20.dp), BtnKind.Ghost, height = 44.dp, fontSize = 14f, textColor = c.stop, onClick = onRemove)
        }
    }
}
