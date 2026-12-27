package app.seraphic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.seraphic.data.Rule
import app.seraphic.data.Schedule
import app.seraphic.data.TimeUp
import app.seraphic.data.Unlock
import app.seraphic.data.hasDay

// ---------------------------------------------------------------- 26 Intentions
data class RuleRow(val pkg: String, val label: String, val summary: String, val todayMs: Long)

fun ruleSummary(r: Rule): String = listOfNotNull(
    if (r.pause) "${r.pauseSec}s pause" else "no pause",
    if (r.timeUp == TimeUp.Remind) "remind" else "close",
    if (r.dailyMin > 0) "${r.dailyMin}m/day" else null,
).joinToString(" · ")

private fun shortDur(ms: Long): String { val m = ms / 60_000; return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }

@Composable
fun IntentionsScreen(skipped: Int, wonBackMs: Long, rows: List<RuleRow>, onBack: () -> Unit, onAdd: () -> Unit, onRule: (String) -> Unit) {
    val c = S
    Screen {
        Body(Modifier.verticalScroll(rememberScrollState())) {
            TopBar(onLeft = onBack, right = { IconBtn(I.plus, bordered = true, iconSize = 18.dp, onClick = onAdd) })
            Txt("Intentions", T.h1)
            Txt("Apps that ask before they take your time.", T.p, Modifier.padding(top = 6.dp), color = c.muted)
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(Modifier.weight(1f), PaddingValues(14.dp)) { Txt("$skipped", T.serif(34f)); Txt("opens skipped today", T.xs, color = c.muted) }
                val h = wonBackMs / 3_600_000; val m = wonBackMs / 60_000 % 60
                Card(Modifier.weight(1f), PaddingValues(14.dp)) { Txt(if (h > 0) "${h}h ${m.toString().padStart(2, '0')}" else "${m}m", T.serif(34f)); Txt("won back today", T.xs, color = c.muted) }
            }
            Column(Modifier.padding(top = 12.dp)) {
                if (rows.isEmpty()) Txt("No intentions yet. Tap + to give an app a pause.", T.p, Modifier.padding(top = 20.dp), color = c.muted)
                rows.forEachIndexed { i, r ->
                    Li(last = i == rows.lastIndex, onClick = { onRule(r.pkg) }) {
                        Column(Modifier.weight(1f)) {
                            Txt(r.label, T.serif(25f), maxLines = 1)
                            Txt(r.summary, T.small, Modifier.padding(top = 2.dp), color = c.muted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Txt(shortDur(r.todayMs), T.mono(13f)); Txt("today", T.xs, color = c.faint)
                        }
                    }
                }
            }
            VGap(40.dp)
        }
    }
}

// ---------------------------------------------------------------- 25 Rule editor
private val BUDGETS = listOf(0, 15, 30, 45, 60, 90, 120)

@Composable
fun RuleScreen(
    label: String, initial: Rule, exists: Boolean, onBack: () -> Unit, onSave: (Rule) -> Unit, onRemove: () -> Unit,
) {
    val c = S
    var r by remember(initial) { mutableStateOf(initial) }
    Screen {
        Body(Modifier.verticalScroll(rememberScrollState())) {
            TopBar(onLeft = onBack, right = { Txt("Save", T.small, Modifier.tap { onSave(r) }.padding(8.dp), color = c.halo) })
            Eyebrow("Intention rule")
            Txt(label, T.h1, Modifier.padding(top = 6.dp), maxLines = 1)
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(Modifier.fillMaxWidth(), PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Txt("Mindful pause", T.ui(15.5f)); Txt("Wait before it opens", T.small, color = c.muted) }
                        Toggle(r.pause) { r = r.copy(pause = it) }
                    }
                    val secs = listOf(5, 10, 15, 30)
                    Seg(secs.map { "${it}s" }, secs.indexOf(r.pauseSec).coerceAtLeast(0), Modifier.padding(top = 14.dp)) { r = r.copy(pauseSec = secs[it]) }
                    InputBox(Modifier.padding(top = 12.dp), height = 48.dp) {
                        Txt("Note", T.ui(14f), color = c.muted)
                        Box(Modifier.weight(1f)) {
                            if (r.note.isEmpty()) Txt("Wouldn't you rather…", T.serif(18f, italic = true), color = c.faint)
                            BasicTextField(r.note, { r = r.copy(note = it.take(80)) }, Modifier.fillMaxWidth(), singleLine = true,
                                textStyle = T.serif(18f, italic = true).copy(color = c.text), cursorBrush = SolidColor(c.halo))
                        }
                    }
                }
                Card(Modifier.fillMaxWidth(), PaddingValues(16.dp)) {
                    Txt("When time is up", T.ui(15.5f)); Txt("After each session", T.small, color = c.muted)
                    Seg(listOf("Remind me", "Close the app"), r.timeUp.ordinal, Modifier.padding(top = 14.dp)) { r = r.copy(timeUp = TimeUp.entries[it]) }
                }
                Card(Modifier.fillMaxWidth(), PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                    Li(onClick = { r = r.copy(dailyMin = BUDGETS[(BUDGETS.indexOf(r.dailyMin).coerceAtLeast(0) + 1) % BUDGETS.size]) }) {
                        LiText("Daily budget", "Firm stop when reached", Modifier.weight(1f))
                        Txt(if (r.dailyMin > 0) "${r.dailyMin}m" else "off", T.mono(13f), color = if (r.dailyMin > 0) c.text else c.muted)
                        Ico(I.right, size = 18.dp, tint = c.faint)
                    }
                    ToggleRow("Block Shorts & Reels", null, r.blockShorts) { r = r.copy(blockShorts = it) }
                    ToggleRow("Scroll check", "Nudge after 8 min of fast scrolling", r.scrollCheck) { r = r.copy(scrollCheck = it) }
                    ToggleRow("Grayscale", "Takes effect with the grayscale update", r.grayscale) { r = r.copy(grayscale = it) }
                    ToggleRow("Skip pause from notifications", "Tap a DM, go straight in", r.skipFromNotif, last = true) { r = r.copy(skipFromNotif = it) }
                }
            }
            if (exists) Btn("Remove this intention", Modifier.padding(top = 18.dp), BtnKind.Ghost, height = 44.dp, fontSize = 14f, textColor = c.stop, onClick = onRemove)
            VGap(40.dp)
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String?, on: Boolean, last: Boolean = false, onChange: (Boolean) -> Unit) {
    Li(last = last, onClick = { onChange(!on) }) {
        LiText(title, sub, Modifier.weight(1f)); Toggle(on, onChange = onChange)
    }
}

// ---------------------------------------------------------------- 27 Blocks
data class ActiveBlock(val id: String, val title: String, val sub: String, val left: String)
data class ScheduleRow(val id: String, val name: String, val sub: String, val on: Boolean, val icon: ImageVector)

@Composable
fun BlocksScreen(
    focusMinutes: Int, onFocusMinutes: (Int) -> Unit, onStartFocus: () -> Unit, focusLine: String,
    active: List<ActiveBlock>, schedules: List<ScheduleRow>, partner: String?,
    onBack: () -> Unit, onAdd: () -> Unit, onSchedule: (String) -> Unit, onToggleSchedule: (String, Boolean) -> Unit,
    onBlock: (String) -> Unit, onPartner: () -> Unit,
) {
    val c = S
    Screen {
        Body(Modifier.verticalScroll(rememberScrollState())) {
            TopBar(onLeft = onBack, right = { IconBtn(I.plus, bordered = true, iconSize = 18.dp, onClick = onAdd) })
            Txt("Blocks", T.h1)
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.padding(top = 20.dp).fillMaxWidth().clip(shape)
                    .background(Brush.linearGradient(listOf(Color(0xFF1D1B17), Color(0xFF131315))))
                    .border(1.dp, Color(0xFF3A342A), shape).tap(scaleTo = 0.99f, onClick = onStartFocus).padding(20.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Focus now", color = c.halo); Ico(I.zap, size = 18.dp, tint = c.halo)
                }
                Txt("Start a focus session", T.serif(30f), Modifier.padding(top = 8.dp))
                Txt(focusLine, T.small, Modifier.padding(top = 4.dp), color = c.muted)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(25, 50, 90)
                    presets.forEach { m -> Chip("${m}m", on = m == focusMinutes) { onFocusMinutes(m) } }
                    val custom = focusMinutes !in presets
                    Chip(if (custom) "${focusMinutes}m" else "", on = custom, icon = if (custom) null else I.edit, padH = if (custom) 14.dp else 13.dp) {
                        onFocusMinutes(if (custom) (focusMinutes + 15).let { if (it > 240) 15 else it } else 120)
                    }
                }
            }
            if (active.isNotEmpty()) {
                Eyebrow("Active now", Modifier.padding(top = 26.dp))
                active.forEachIndexed { i, b ->
                    Li(last = i == active.lastIndex, onClick = { onBlock(b.id) }) {
                        Ico(I.lock, size = 18.dp, tint = c.stop)
                        LiText(b.title, b.sub, Modifier.weight(1f))
                        Txt(b.left, T.mono(11.5f), color = c.muted)
                    }
                }
            }
            Eyebrow("Schedules", Modifier.padding(top = 22.dp))
            schedules.forEachIndexed { i, s ->
                Li(last = i == schedules.lastIndex, onClick = { onSchedule(s.id) }) {
                    Ico(s.icon, size = 18.dp, tint = c.muted)
                    LiText(s.name, s.sub, Modifier.weight(1f))
                    Toggle(s.on) { onToggleSchedule(s.id, it) }
                }
            }
            Eyebrow("Accountability", Modifier.padding(top = 22.dp))
            Li(last = true, onClick = onPartner) {
                Ico(I.key, size = 18.dp, tint = c.halo)
                LiText(if (partner != null) "$partner holds your codes" else "Add a partner", "Unlock a Locked block with their code", Modifier.weight(1f))
                Ico(I.right, size = 18.dp, tint = c.faint)
            }
            VGap(40.dp)
        }
    }
}

// ---------------------------------------------------------------- 28 New block
data class Duration(val label: String, val button: String, val until: Long)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxScope.NewBlockSheet(
    visible: Boolean, apps: List<Pair<String, String>>, durations: List<Duration>, onRemoveApp: (String) -> Unit, onAddApps: () -> Unit,
    onBlock: (Duration, Unlock) -> Unit, onDismiss: () -> Unit, initialDuration: Int = 2, initialUnlock: Unlock = Unlock.Thoughtful,
) {
    val c = S
    Sheet(visible, onDismiss) {
        var dur by remember { mutableStateOf(initialDuration) }
        var unlock by remember { mutableStateOf(initialUnlock) }
        Txt("Block for a while", T.h2)
        Eyebrow("Apps", Modifier.padding(top = 20.dp))
        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            apps.forEach { (pkg, name) -> HaloChipX(name) { onRemoveApp(pkg) } }
            Chip("Add", icon = I.plus, color = c.muted, onClick = onAddApps)
        }
        Eyebrow("For how long", Modifier.padding(top = 24.dp))
        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            durations.forEachIndexed { i, d -> Chip(d.label, on = i == dur, height = 42.dp, padH = 18.dp) { dur = i } }
        }
        Eyebrow("Unlocking", Modifier.padding(top = 24.dp))
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(Unlock.Easy, "Easy", "One tap to end early"),
                Triple(Unlock.Thoughtful, "Thoughtful", "Wait 60s and type why"),
                Triple(Unlock.Locked, "Locked", "No early unlock, or a friend's code"),
            ).forEach { (u, t, s) ->
                val on = u == unlock
                Card(Modifier.fillMaxWidth().tap(scaleTo = 0.98f) { unlock = u }, PaddingValues(horizontal = 16.dp, vertical = 14.dp), borderColor = if (on) c.halo2 else Color.Unspecified) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Check(on, mark = 13.dp)
                        Column(Modifier.weight(1f)) { Txt(t, T.ui(15f)); Txt(s, T.xs, color = c.muted) }
                    }
                }
            }
        }
        val d = durations.getOrNull(dur)
        val n = apps.size
        Btn(if (n == 0) "Pick apps to block" else "Block $n ${if (n == 1) "app" else "apps"} ${d?.button ?: ""}", Modifier.padding(top = 22.dp), enabled = n > 0 && d != null) {
            if (d != null) onBlock(d, unlock)
        }
    }
}

@Composable
private fun HaloChipX(text: String, onRemove: () -> Unit) {
    val c = S
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.height(36.dp).clip(shape).border(1.dp, c.halo2, shape).tap(onClick = onRemove).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { Txt(text, T.ui(14f), color = c.halo, maxLines = 1); Ico(I.x, size = 15.dp, tint = c.halo) }
}

// ---------------------------------------------------------------- 29 Schedule editor
@Composable
fun ScheduleScreen(
    initial: Schedule, appsLine: String, onBack: () -> Unit, onSave: (Schedule) -> Unit,
    onPickTime: (Int, (Int) -> Unit) -> Unit, onApps: (Schedule) -> Unit,
) {
    val c = S
    var s by remember(initial) { mutableStateOf(initial) }
    Screen {
        Body(Modifier.verticalScroll(rememberScrollState())) {
            TopBar(onLeft = onBack, right = { Txt("Save", T.small, Modifier.tap { onSave(s) }.padding(8.dp), color = c.halo) })
            Eyebrow("Schedule")
            Txt(s.name, T.h1, Modifier.padding(top = 6.dp))
            Card(Modifier.padding(top = 22.dp).fillMaxWidth(), PaddingValues(20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.tap { onPickTime(s.from) { s = s.copy(from = it) } }) { Txt("From", T.xs, color = c.muted); TimeBig(s.from) }
                    Ico(I.right, Modifier.padding(bottom = 10.dp), tint = c.faint)
                    Column(Modifier.tap { onPickTime(s.to) { s = s.copy(to = it) } }, horizontalAlignment = Alignment.End) { Txt("To", T.xs, color = c.muted); TimeBig(s.to) }
                }
                DayBar(s.from, s.to, Modifier.padding(top = 20.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                "MTWTFSS".forEachIndexed { i, d ->
                    val on = s.days.hasDay(i)
                    Box(
                        Modifier.size(40.dp).tap(scaleTo = 0.9f) { s = s.copy(days = s.days xor (1 shl i)) }.clip(CircleShape).background(if (on) c.text else Color.Transparent)
                            .then(if (on) Modifier else Modifier.border(1.dp, c.line, CircleShape)),
                        contentAlignment = Alignment.Center,
                    ) { Txt("$d", T.ui(14f), color = if (on) c.bg else c.muted) }
                }
            }
            Card(Modifier.padding(top = 18.dp).fillMaxWidth(), PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                Li(onClick = { onApps(s) }) { LiText("Apps", appsLine, Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint) }
                ToggleRow("Silence notifications", "Takes effect with the notification filter", s.silence) { s = s.copy(silence = it) }
                ToggleRow("Grayscale whole phone", null, s.grayscale) { s = s.copy(grayscale = it) }
                Li(last = true, onClick = { s = s.copy(unlock = Unlock.entries[(s.unlock.ordinal + 1) % Unlock.entries.size]) }) {
                    LiText("Unlocking", unlockLine(s.unlock), Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint)
                }
            }
            VGap(40.dp)
        }
    }
}

fun unlockLine(u: Unlock) = when (u) {
    Unlock.Easy -> "Easy · one tap to end early"
    Unlock.Thoughtful -> "Thoughtful · wait and type why"
    Unlock.Locked -> "Locked · only a friend's code"
}

@Composable
private fun TimeBig(min: Int) {
    val h = min / 60; val m = min % 60
    Row(verticalAlignment = Alignment.Bottom) {
        Txt("${if (h % 12 == 0) 12 else h % 12}:${m.toString().padStart(2, '0')}", T.serif(44f, 1f))
        Txt(if (h < 12) " am" else " pm", T.serif(20f, 1f), Modifier.padding(bottom = 4.dp))
    }
}

@Composable
private fun DayBar(from: Int, to: Int, modifier: Modifier = Modifier) {
    val c = S
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.s3)) {
            val f = from / 1440f; val t = to / 1440f
            if (from <= to) Span(f, t) else { Span(0f, t); Span(f, 1f) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12a", "6a", "12p", "6p", "12a").forEach { Txt(it, T.mono(11.5f), color = c.faint) }
        }
    }
}

@Composable
private fun BoxScope.Span(from: Float, to: Float) {
    val c = S
    Row(Modifier.matchParentSize()) {
        if (from > 0f) Spacer(Modifier.weight(from))
        if (to - from > 0f) Box(Modifier.weight(to - from).fillMaxSize().clip(RoundedCornerShape(2.dp)).background(c.halo))
        if (1f - to > 0f) Spacer(Modifier.weight(1f - to))
    }
}

// ---------------------------------------------------------------- 33 Focus session
data class FocusApp(val icon: ImageVector, val label: String)

@Composable
fun FocusScreen(label: String, leftMs: Long, totalMs: Long, paused: Int, apps: List<FocusApp>, onApp: (Int) -> Unit, onEnd: () -> Unit) {
    val c = S
    Screen {
        Glow(460.dp, 0.36f, 0.10f)
        Body(padTop = 80.dp, horizontalAlignment = Alignment.CenterHorizontally) {
            Eyebrow("Focus · $label")
            val s = (leftMs / 1000).coerceAtLeast(0)
            HaloRing(260.dp, if (totalMs > 0) leftMs / totalMs.toFloat() else 0f, 1.4f, Modifier.padding(top = 40.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt("${s / 60}:${(s % 60).toString().padStart(2, '0')}", T.serif(76f, 1f, -0.03f))
                    Txt("of ${totalMs / 60_000} minutes", T.small, Modifier.padding(top = 8.dp), color = c.muted)
                }
            }
            Row(Modifier.padding(top = 36.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("$paused apps paused", icon = I.lock)
            }
        }
        Bottom(40.dp) {
            Row(Modifier.fillMaxWidth().padding(bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)) {
                apps.forEachIndexed { i, a ->
                    Column(Modifier.tap { onApp(i) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(c.s1).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) { Ico(a.icon, size = 18.dp) }
                        Txt(a.label, T.xs, color = c.muted)
                    }
                }
            }
            var holding by remember { mutableStateOf(false) }
            Box(
                Modifier.fillMaxWidth().height(44.dp).pointerInput(Unit) {
                    detectTapGestures(onPress = { holding = true; tryAwaitRelease(); holding = false }, onLongPress = { onEnd() })
                },
                contentAlignment = Alignment.Center,
            ) { Txt(if (holding) "Keep holding…" else "Hold to end early", T.ui(14f, FontWeight.Medium), color = c.muted) }
        }
    }
}

// ---------------------------------------------------------------- Partner (screen 32's other side)
@Composable
fun BoxScope.PartnerSheet(
    visible: Boolean, partner: String?, secret: String?, holding: List<Pair<String, String>>, codeLeft: String,
    onCreate: (String) -> Unit, onRemove: () -> Unit, onShare: () -> Unit, onHold: (String, String) -> Unit, onDropHolding: (String) -> Unit, onDismiss: () -> Unit,
) {
    val c = S
    Sheet(visible, onDismiss) {
        Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
            Txt("Accountability", T.h2)
            Txt("A partner reads you a code when a Locked block should end early. No account, no server: both phones make the code from one shared key.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
            Eyebrow("Your partner", Modifier.padding(top = 20.dp))
            if (partner == null || secret == null) {
                var name by remember { mutableStateOf("") }
                InputBox(Modifier.padding(top = 10.dp), focused = name.isNotEmpty()) {
                    Ico(I.user, size = 18.dp, tint = c.halo)
                    Box(Modifier.weight(1f)) {
                        if (name.isEmpty()) Txt("Their name", T.ui(15.5f), color = c.faint)
                        BasicTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo))
                    }
                }
                Btn("Make a shared key", Modifier.padding(top = 12.dp), enabled = name.isNotBlank()) { onCreate(name.trim()) }
            } else {
                Card(Modifier.padding(top = 10.dp).fillMaxWidth()) {
                    Txt(partner, T.ui(15.5f)); Txt("Key to give them", T.xs, Modifier.padding(top = 8.dp), color = c.muted)
                    Txt(secret, T.mono(18f), Modifier.padding(top = 4.dp), color = c.halo)
                    Txt("In their Seraphic: Blocks → Accountability → Hold a code, enter your name and this key.", T.xs, Modifier.padding(top = 8.dp), color = c.faint)
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Send key", Modifier.weight(1f), BtnKind.Sec, height = 48.dp, fontSize = 15f, icon = I.send, onClick = onShare)
                    Btn("Remove", Modifier.weight(1f), BtnKind.Ghost, height = 48.dp, fontSize = 15f, textColor = c.stop, onClick = onRemove)
                }
            }
            Eyebrow("Codes you hold", Modifier.padding(top = 22.dp))
            holding.forEach { (name, code) ->
                Li(onClick = { onDropHolding(name) }) {
                    LiText(name, "Long-lived · next code in $codeLeft", Modifier.weight(1f))
                    Txt(code.chunked(3).joinToString(" "), T.mono(22f), color = c.halo)
                }
            }
            var hn by remember { mutableStateOf("") }
            var hk by remember { mutableStateOf("") }
            InputBox(Modifier.padding(top = 10.dp)) {
                Box(Modifier.weight(1f)) {
                    if (hn.isEmpty()) Txt("Friend's name", T.ui(15.5f), color = c.faint)
                    BasicTextField(hn, { hn = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo))
                }
            }
            InputBox(Modifier.padding(top = 8.dp)) {
                Box(Modifier.weight(1f)) {
                    if (hk.isEmpty()) Txt("Their key", T.ui(15.5f), color = c.faint)
                    BasicTextField(hk, { hk = it.uppercase().take(24) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = T.mono(15f).copy(color = c.text), cursorBrush = SolidColor(c.halo))
                }
            }
            Btn("Hold a code", Modifier.padding(top = 10.dp), BtnKind.Sec, height = 48.dp, fontSize = 15f, enabled = hn.isNotBlank() && hk.filter { it.isLetterOrDigit() }.length >= 16) {
                onHold(hn.trim(), hk); hn = ""; hk = ""
            }
        }
    }
}

// ---------------------------------------------------------------- Lock screen wallpapers
data class Wall(val name: String, val thumb: ImageBitmap?)

@Composable
fun BoxScope.LockWallSheet(visible: Boolean, walls: List<Wall>, current: Int, busy: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = S
    Sheet(visible, onDismiss) {
        Txt("Lock screen", T.h2)
        Txt("Three quiet wallpapers made for Seraphic. Tap one to set it on your lock screen.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            walls.forEachIndexed { i, w ->
                val on = i == current
                val shape = RoundedCornerShape(18.dp)
                Column(Modifier.weight(1f).tap(enabled = !busy, scaleTo = 0.96f) { onPick(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(220.dp).clip(shape).background(c.s2).border(if (on) 2.dp else 1.dp, if (on) c.halo else c.line, shape)) {
                        w.thumb?.let { androidx.compose.foundation.Image(it, w.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        if (on) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { Check(true, size = 22.dp, mark = 13.dp) }
                    }
                    Txt(w.name, T.small, Modifier.padding(top = 8.dp), color = if (on) c.text else c.muted, align = TextAlign.Center)
                }
            }
        }
        Txt(if (busy) "Setting…" else "Your home screen stays Seraphic's plain dark.", T.xs, Modifier.fillMaxWidth().padding(top = 14.dp), color = c.faint, align = TextAlign.Center)
    }
}
