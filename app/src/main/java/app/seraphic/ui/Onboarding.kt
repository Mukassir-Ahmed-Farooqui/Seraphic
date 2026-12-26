package app.seraphic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.seraphic.sys.Usage

// ---------------------------------------------------------------- 01 Welcome
@Composable
fun WelcomeScreen(onBegin: () -> Unit) = Screen {
    Glow(420.dp, 0.34f, 0.10f)
    Body(padTop = 150.dp, horizontalAlignment = Alignment.CenterHorizontally) {
        HaloRing(150.dp, 1f, 1.2f) { Txt("S", T.serif(44f, 1f)) }
        Txt("Seraphic", T.h1.copy(fontSize = T.serif(54f).fontSize, lineHeight = T.serif(54f, 1.02f).lineHeight), Modifier.padding(top = 44.dp), align = TextAlign.Center)
        Txt("your phone, at peace.", T.serif(22f, italic = true), Modifier.padding(top = 10.dp), color = S.muted)
    }
    Bottom(44.dp) {
        Btn("Begin", onClick = onBegin)
        Txt(
            "Free. No ads. No account. Everything stays on this phone.", T.xs,
            Modifier.fillMaxWidth().padding(top = 20.dp), color = S.faint, align = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------- shared step header
@Composable
private fun StepHeader(index: Int, onSkip: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Dots(5, index)
        if (onSkip != null) Txt("Skip", T.small, Modifier.tap(onClick = onSkip).padding(vertical = 8.dp), color = S.muted)
    }
}

@Composable
private fun headline(plain: String, accent: String?) = buildAnnotatedString {
    append(plain)
    if (accent != null) withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = S.halo)) { append(accent) }
}

// ---------------------------------------------------------------- 02 Goals
data class Goal(val id: String, val icon: ImageVector, val title: String, val sub: String)

val Goals = listOf(
    Goal("scroll", I.scroll, "Scroll less", "Shorts, reels, endless feeds"),
    Goal("sleep", I.moon, "Sleep better", "A quiet phone after dark"),
    Goal("focus", I.zap, "Deep focus", "Protect work and study hours"),
    Goal("present", I.users, "Be present", "With people, not the screen"),
    Goal("mornings", I.leaf, "Calmer mornings", "No phone for the first hour"),
)

@Composable
fun GoalsScreen(selected: Set<String>, onToggle: (String) -> Unit, onContinue: () -> Unit, onSkip: () -> Unit) = Screen {
    val c = S
    Body {
        StepHeader(0, onSkip)
        Eyebrow("Step 1 of 5", Modifier.padding(top = 18.dp))
        androidx.compose.material3.Text(headline("What would you like\nyour phone to ", "give back?"), Modifier.padding(top = 10.dp), color = c.text, style = T.h2)
        Txt("Pick any. Seraphic shapes its defaults around them.", T.p, Modifier.padding(top = 10.dp), color = c.muted)
        Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Goals.forEach { g ->
                val on = g.id in selected
                Card(
                    Modifier.fillMaxWidth().tap(scaleTo = 0.985f) { onToggle(g.id) },
                    padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    borderColor = if (on) c.halo2 else Color.Unspecified,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Ico(g.icon, tint = if (on) c.halo else c.muted)
                        Column(Modifier.weight(1f)) {
                            Txt(g.title, T.ui(16f))
                            Txt(g.sub, T.small, Modifier.padding(top = 2.dp), color = c.muted)
                        }
                        Check(on)
                    }
                }
            }
        }
    }
    Bottom { Btn("Continue", onClick = onContinue) }
}

// ---------------------------------------------------------------- 03 Reality check
data class RealityRow(val label: String, val ms: Long)

@Composable
fun RealityScreen(
    granted: Boolean, avgMs: Long, unlocks: Int, rows: List<RealityRow>,
    onGrant: () -> Unit, onContinue: () -> Unit, onSkip: () -> Unit,
) = Screen {
    val c = S
    Body {
        StepHeader(1, onSkip)
        Eyebrow("Step 2 of 5 · Last 7 days", Modifier.padding(top = 18.dp))
        if (granted) {
            Txt(Usage.fmt(avgMs), T.serif(88f, 0.9f), Modifier.padding(top = 16.dp))
            val days = (avgMs * 365.0 / 86_400_000.0).toInt()
            androidx.compose.material3.Text(
                buildAnnotatedString {
                    append("a day on your phone. That's ")
                    withStyle(SpanStyle(color = c.text)) { append("$days days a year") }
                    append(", and ")
                    withStyle(SpanStyle(color = c.text)) { append("$unlocks unlocks") }
                    append(" daily.")
                },
                Modifier.padding(top = 8.dp), color = c.muted, style = T.p,
            )
            Card(Modifier.fillMaxWidth().padding(top = 26.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("Where it goes"); Pill("daily avg")
                    }
                    val top = rows.take(5)
                    val max = (top.firstOrNull()?.ms ?: 1L).coerceAtLeast(1L) / 0.94f
                    if (top.isEmpty()) Txt("Not enough history yet. Check back tomorrow.", T.small, color = c.muted)
                    top.forEach { r ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Txt(r.label, T.small, maxLines = 1); Txt(Usage.fmt(r.ms), T.mono(12.5f), color = c.muted)
                            }
                            Bar(r.ms / max)
                        }
                    }
                }
            }
        } else {
            Txt("Let's look\nhonestly.", T.serif(64f, 0.95f), Modifier.padding(top = 16.dp))
            Txt("Seraphic can show your real last 7 days: hours, unlocks and where the time goes. It needs Usage access, and the numbers never leave this phone.", T.p, Modifier.padding(top = 12.dp), color = c.muted)
            Card(Modifier.fillMaxWidth().padding(top = 26.dp).tap(onClick = onGrant)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SquareIcon(I.chart, c.text, bg = c.s2)
                    LiText("Usage access", "To show your real screen time", Modifier.weight(1f))
                    Chip("Allow", on = true, height = 32.dp)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(18.dp)).background(c.s1).padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Ico(I.feather, tint = c.halo)
            androidx.compose.material3.Text(
                buildAnnotatedString {
                    append("People who set intentions with Seraphic usually win back ")
                    withStyle(SpanStyle(color = c.text)) { append("about 2 hours") }
                    append(" a day by week three.")
                }, color = c.muted, style = T.ui(13f, lh = 1.45f),
            )
        }
    }
    Bottom { Btn(if (granted) "Let's change that" else "Allow usage access", onClick = if (granted) onContinue else onGrant) }
}

// ---------------------------------------------------------------- 04 Essentials
data class PickApp(val key: String, val label: String)

@Composable
fun EssentialsScreen(
    apps: List<PickApp>, selected: List<String>, onToggle: (String) -> Unit, onContinue: () -> Unit, onSkip: () -> Unit,
    max: Int = 7,
) = Screen {
    val c = S
    var q by remember { mutableStateOf("") }
    val shown = if (q.isBlank()) apps else apps.filter { it.label.contains(q.trim(), true) }
    Body {
        StepHeader(2, onSkip)
        Eyebrow("Step 3 of 5", Modifier.padding(top = 18.dp))
        Txt("Your essentials", T.h2, Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt("These live on your home screen.", T.p, color = c.muted)
            Pill("${selected.size} of $max", color = c.halo)
        }
        InputBox(Modifier.padding(top = 18.dp), height = 46.dp) {
            Ico(I.search, size = 18.dp)
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Txt("Search apps", T.ui(15.5f), color = c.faint)
                BasicTextField(q, { q = it }, singleLine = true, textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo), modifier = Modifier.fillMaxWidth())
            }
        }
        LazyColumn(Modifier.padding(top = 6.dp).fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 150.dp)) {
            items(shown, key = { it.key }) { a ->
                val on = a.key in selected
                Li(padV = 13.dp, onClick = { if (on || selected.size < max) onToggle(a.key) }) {
                    Txt(a.label, T.serif(26f), Modifier.weight(1f), color = if (on) c.text else c.faint, maxLines = 1)
                    BoxCheck(on)
                }
            }
        }
    }
    FadeBottom(150.dp, 0.45f)
    Bottom { Btn("Continue", onClick = onContinue) }
}

// ---------------------------------------------------------------- 05 Distractions
data class Distraction(val pkg: String, val label: String, val msPerDay: Long)

@Composable
fun DistractionsScreen(
    items: List<Distraction>, selected: Set<String>, onToggle: (String) -> Unit,
    chips: Set<String>, onChip: (String) -> Unit, onContinue: () -> Unit, onSkip: () -> Unit,
) = Screen {
    val c = S
    Body {
        StepHeader(3, onSkip)
        Eyebrow("Step 4 of 5", Modifier.padding(top = 18.dp))
        androidx.compose.material3.Text(headline("Which apps pull\nyou in ", "without asking?"), Modifier.padding(top = 10.dp), color = c.text, style = T.h2)
        Txt("Seraphic adds a mindful pause and a session timer. Fine-tune each one later.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
        Column(Modifier.padding(top = 14.dp)) {
            items.take(6).forEachIndexed { i, d ->
                Li(last = i == items.take(6).lastIndex, onClick = { onToggle(d.pkg) }) {
                    LiText(d.label, if (d.msPerDay > 0) "${Usage.fmt(d.msPerDay)} / day" else "installed", Modifier.weight(1f), subMono = true)
                    Toggle(d.pkg in selected, onChange = { onToggle(d.pkg) })
                }
            }
            if (items.isEmpty()) Txt("No usual suspects found. You can add pause rules for any app later.", T.small, Modifier.padding(vertical = 16.dp), color = c.muted)
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("10s pause", icon = I.timer, halo = "pause" in chips, onClick = { onChip("pause") })
            Chip("Ask for time", icon = I.clock, halo = "time" in chips, onClick = { onChip("time") })
            Chip("Block shorts", icon = I.video, halo = "shorts" in chips, onClick = { onChip("shorts") })
        }
    }
    Bottom { Btn("Continue", onClick = onContinue) }
}

// ---------------------------------------------------------------- 06 Permissions
enum class PermState { Done, Allow, Optional }
data class PermRow(val id: String, val title: String, val sub: String, val icon: ImageVector, val state: PermState, val required: Boolean)

@Composable
fun PermissionsScreen(rows: List<PermRow>, onAction: (String) -> Unit, onContinue: () -> Unit) = Screen {
    val c = S
    val req = rows.filter { it.required }
    val done = req.count { it.state == PermState.Done }
    Body {
        StepHeader(4, null)
        Eyebrow("Step 5 of 5", Modifier.padding(top = 18.dp))
        Txt("A few quiet\npermissions", T.h2, Modifier.padding(top = 10.dp))
        Txt("Each one has a single job. Nothing ever leaves your phone.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
        Column(Modifier.padding(top = 12.dp)) {
            rows.forEachIndexed { i, r ->
                val d = r.state == PermState.Done
                Li(padV = 16.dp, last = i == rows.lastIndex, onClick = { if (!d) onAction(r.id) }) {
                    SquareIcon(if (d) I.check else r.icon, if (d) c.ok else c.text)
                    LiText(r.title, r.sub, Modifier.weight(1f))
                    when (r.state) {
                        PermState.Done -> Chip("Done", height = 32.dp, color = c.ok, borderColor = Color.Transparent)
                        PermState.Allow -> Chip("Allow", on = true, height = 32.dp)
                        PermState.Optional -> Chip("Optional", height = 32.dp)
                    }
                }
            }
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Ico(I.shield, size = 18.dp, tint = c.halo)
            Txt("No internet permission for your data. Ever.", T.small, color = c.muted)
        }
    }
    Bottom {
        if (done >= req.size) Btn("Continue", onClick = onContinue)
        else Btn("$done of ${req.size} required done", kind = BtnKind.Sec, textColor = c.muted, onClick = onContinue)
    }
}

// ---------------------------------------------------------------- 07 Accessibility disclosure
@Composable
fun AccessibilityScreen(onBack: () -> Unit, onOpen: () -> Unit, onNotNow: () -> Unit) = Screen {
    val c = S
    Body {
        TopBar(I.left, onLeft = onBack)
        SquareIcon(I.layers, c.halo, Modifier.padding(top = 12.dp), size = 64.dp, radius = 22.dp, iconSize = 28.dp, bordered = true)
        Txt("Why Seraphic uses\nAccessibility", T.h2, Modifier.padding(top = 22.dp))
        Txt("Android only lets a few kinds of apps know what's on screen. Seraphic uses this to:", T.p, Modifier.padding(top = 12.dp), color = c.muted)
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(
                Triple("See ", "which app", " you just opened, so it can pause it"),
                Triple("Spot ", "Shorts and Reels", " and gently close them"),
                Triple("Notice ", "endless scrolling", " by rhythm, never by content"),
                Triple("Read the ", "website address", " in your browser to block sites you chose"),
            ).forEach { (a, b, d) ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Ico(I.check, size = 18.dp, tint = c.halo)
                    androidx.compose.material3.Text(
                        buildAnnotatedString { append(a); withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(b) }; append(d) },
                        color = c.text, style = T.ui(13f, lh = 1.5f),
                    )
                }
            }
        }
        Card(Modifier.fillMaxWidth().padding(top = 24.dp), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ico(I.eyeoff, size = 18.dp, tint = c.muted)
                Txt("It never reads your messages, passwords or typing, stores nothing it sees, and sends nothing anywhere.", T.ui(13f, lh = 1.5f), color = c.muted)
            }
        }
    }
    Bottom(30.dp) {
        Btn("I understand, open settings", onClick = onOpen)
        Btn("Not now", Modifier.padding(top = 8.dp), kind = BtnKind.Ghost, height = 44.dp, onClick = onNotNow)
    }
}

// ---------------------------------------------------------------- 08 Ready
@Composable
fun ReadyScreen(essentials: Int, distractions: Int, isHome: Boolean, onToggleHome: () -> Unit, onGo: () -> Unit) = Screen {
    val c = S
    Glow(380.dp, 0.36f, 0.12f)
    Body(padTop = 130.dp, horizontalAlignment = Alignment.CenterHorizontally) {
        HaloRing(170.dp, 1f, 1.2f) { Ico(I.check, size = 40.dp, tint = c.halo) }
        androidx.compose.material3.Text(
            buildAnnotatedString { append("Breathe.\n"); withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("You're set.") } },
            Modifier.padding(top = 40.dp), color = c.text, style = T.h1, textAlign = TextAlign.Center,
        )
        Txt(
            "$essentials essentials on home. $distractions ${if (distractions == 1) "app" else "apps"} marked for a mindful pause. Your Today list is ready.",
            T.p, Modifier.padding(top = 14.dp).widthIn(max = 300.dp), color = c.muted, align = TextAlign.Center,
        )
    }
    Bottom {
        Card(Modifier.fillMaxWidth().tap(onClick = onToggleHome), padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ico(I.grid, size = 18.dp, tint = c.halo)
                Txt("Make Seraphic your home app", T.small, Modifier.weight(1f))
                Toggle(isHome, onChange = { onToggleHome() })
            }
        }
        Btn("Go to my home", Modifier.padding(top = 12.dp), onClick = onGo)
    }
}

