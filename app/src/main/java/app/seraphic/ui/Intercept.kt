package app.seraphic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** What the intercept window is showing (screens 18–24, 30–32). */
enum class Mode { Pause, Budget, TimeUp, Doomscroll, Shorts, Blocked }

/** Text with mixed styles (italic halo words inside serif headlines). */
@Composable
fun ATxt(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, align: TextAlign? = null) {
    Text(text, modifier, color = if (color == Color.Unspecified) S.text else color, style = style, textAlign = align)
}

/** Headline whose second line is italic, as in "YouTube rests / until tomorrow." */
@Composable
fun twoLine(first: String, second: String, secondColor: Color = Color.Unspecified): AnnotatedString {
    val c = S
    return buildAnnotatedString {
        append(first); append("\n")
        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = if (secondColor == Color.Unspecified) c.text else secondColor)) { append(second) }
    }
}

private fun mmss(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

// ---------------------------------------------------------------- 18 Mindful pause
@Composable
fun PauseScreen(
    app: String, left: Int, total: Int, note: String, detail: String,
    onContinue: () -> Unit, onClose: () -> Unit, eyebrow: String = "Opening $app",
    continueLabel: String? = null, closeLabel: String = "Not now, close it",
) {
    val c = S
    Screen {
        Glow(460.dp, 0.4f, 0.13f)
        Body(padTop = 70.dp, horizontalAlignment = Alignment.CenterHorizontally) {
            Eyebrow(eyebrow)
            Box(Modifier.padding(top = 48.dp).size(200.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(320.dp).border(1.dp, c.halo.copy(alpha = 0.05f), CircleShape))
                Box(Modifier.size(260.dp).border(1.dp, c.halo.copy(alpha = 0.10f), CircleShape))
                HaloRing(200.dp, if (total > 0) left / total.toFloat() else 0f, 1.4f) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt("$left", T.serif(72f, 1f))
                        Txt(if ((total - left) % 8 < 4) "breathe in" else "breathe out", T.xs, Modifier.padding(top = 4.dp), color = c.muted)
                    }
                }
            }
            if (note.isNotBlank()) Txt("\u201C$note\u201D", T.serif(34f, 1.15f, italic = true), Modifier.padding(top = 72.dp).widthIn(max = 320.dp), align = TextAlign.Center)
            else Txt("Take a breath first.", T.serif(34f, 1.15f, italic = true), Modifier.padding(top = 72.dp).widthIn(max = 320.dp), align = TextAlign.Center)
            Txt(detail, T.small, Modifier.padding(top = 14.dp), color = c.muted, align = TextAlign.Center)
        }
        Bottom(32.dp) {
            val ready = left <= 0
            Btn(continueLabel ?: if (ready) "Continue" else "Continue in ${left}s", kind = if (ready) BtnKind.Pri else BtnKind.Sec,
                textColor = if (ready) Color.Unspecified else c.faint, enabled = ready, onClick = onContinue)
            Spacer(Modifier.height(8.dp))
            Btn(closeLabel, kind = BtnKind.Ghost, height = 46.dp, textColor = c.text, onClick = onClose)
        }
    }
}

// ---------------------------------------------------------------- 19 Session picker
@Composable
fun BoxScope.SessionSheet(
    visible: Boolean, app: String, usedMs: Long, budgetMin: Int, onStart: (Int) -> Unit, onDismiss: () -> Unit, initial: Int = 5,
) {
    val c = S
    Sheet(visible, onDismiss) {
        var pick by remember { mutableIntStateOf(initial) }
        var custom by remember { mutableStateOf(false) }
        Eyebrow(app)
        ATxt(buildAnnotatedString {
            append("How long do you\n")
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = c.halo)) { append("actually") }
            append(" need?")
        }, T.h2, Modifier.padding(top = 8.dp))
        if (!custom) {
            Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(2, 5, 10, 15).forEach { m ->
                    val on = m == pick
                    Column(
                        Modifier.size(78.dp, 86.dp).tap(scaleTo = 0.95f) { pick = m }.clip(RoundedCornerShape(22.dp)).background(if (on) c.halo else c.s2),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Txt("$m", T.serif(34f, 1f), color = if (on) c.onHalo else c.text)
                        Txt("min", T.xs, Modifier.alpha(0.7f), color = if (on) c.onHalo else c.text)
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 22.dp).height(86.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconBtn(I.minus, bordered = true) { pick = (pick - if (pick > 10) 5 else 1).coerceAtLeast(1) }
                Row(verticalAlignment = Alignment.Bottom) { Txt("$pick", T.serif(56f, 1f)); Txt(" min", T.small, Modifier.padding(bottom = 8.dp), color = c.muted) }
                IconBtn(I.plus, bordered = true) { pick = (pick + if (pick >= 10) 5 else 1).coerceAtMost(120) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Chip(if (custom) "Presets" else "Custom", icon = I.edit, on = false) { custom = !custom; if (!custom && pick !in listOf(2, 5, 10, 15)) pick = 5 }
            Chip("Just reply to a DM", icon = I.msg) { onStart(2) }
        }
        Hair(Modifier.padding(vertical = 20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt(if (budgetMin > 0) "Today's budget" else "Today so far", T.small, color = c.muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(app.let { appUsage(usedMs) }, T.mono(13f))
                if (budgetMin > 0) Txt(" of ${budgetMin}m", T.small, color = c.muted)
            }
        }
        if (budgetMin > 0) Bar(usedMs / (budgetMin * 60_000f), Modifier.padding(top = 10.dp))
        Btn("Start $pick ${if (pick == 1) "minute" else "minutes"}", Modifier.padding(top = 22.dp)) { onStart(pick) }
    }
}

private fun appUsage(ms: Long): String { val m = ms / 60_000; return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }

// ---------------------------------------------------------------- 20 Session pill
@Composable
fun SessionPill(leftMs: Long, totalMs: Long, onDrag: (Float, Float) -> Unit, onTap: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); onDrag(d.x, d.y) } }
            .tap(scaleTo = 0.95f, onClick = onTap)
            .clip(shape).background(Color(0xE0141416)).border(1.dp, Color(0xFF333333), shape)
            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HaloRing(26.dp, if (totalMs > 0) leftMs / totalMs.toFloat() else 0f, 2f)
        Txt("${mmss(leftMs)} left", T.mono(13f), color = Color(0xFFEEEEEE))
    }
}

/** First-run hint under the pill (screen 20). */
@Composable
fun PillHint(modifier: Modifier = Modifier) {
    val c = S
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(Color(0xEB141416)).border(1.dp, Color(0xFF333333), shape).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Ico(I.feather, size = 18.dp, tint = c.halo)
        Txt("The pill floats over any app. Drag it to a corner, or tap to end early.", T.small, Modifier.weight(1f), color = Color(0xFFEEEEEE))
    }
}

// ---------------------------------------------------------------- 21 Time's up (gentle) / closing
@Composable
fun BoxScope.TimeUpSheet(
    visible: Boolean, app: String, minutes: Int, todayMs: Long, budgetMin: Int, canExtend: Boolean,
    onLeave: () -> Unit, onExtend: (Int) -> Unit,
) {
    val c = S
    Sheet(visible, onLeave) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            HaloRing(64.dp, 1f, 1.4f) { Ico(I.check, size = 18.dp, tint = c.halo) }
            Column {
                Eyebrow("$minutes ${if (minutes == 1) "minute" else "minutes"}, done")
                Txt("That was your session.", T.serif(30f, 1.05f, -0.015f), Modifier.padding(top = 4.dp))
            }
        }
        val line = buildString {
            append("You've spent ${appUsage(todayMs)} on $app today.")
            if (budgetMin > 0) append(" Your budget ends at ${budgetMin}m.")
            if (!canExtend) append(" You chose to close it when time is up.")
        }
        Txt(line, T.p, Modifier.padding(top = 16.dp), color = c.muted)
        Btn("Leave $app", Modifier.padding(top = 22.dp), onClick = onLeave)
        if (canExtend) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("+2 min", Modifier.weight(1f), BtnKind.Sec, height = 50.dp, fontSize = 15f) { onExtend(2) }
                Btn("+5 min", Modifier.weight(1f), BtnKind.Sec, height = 50.dp, fontSize = 15f) { onExtend(5) }
            }
            Txt("Extending asks again after each round", T.xs, Modifier.fillMaxWidth().padding(top = 12.dp), color = c.faint, align = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------- 22 Closed for today
data class Instead(val icon: ImageVector, val label: String)

@Composable
fun ClosedScreen(app: String, limitMin: Int, opensAt: String, instead: List<Instead>, onInstead: (Int) -> Unit, onHome: () -> Unit) {
    val c = S
    Screen {
        Glow(420.dp, 0.38f, 0.10f, c.stop)
        Body(padTop = 150.dp, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) { Ico(I.lock, size = 28.dp, tint = c.stop) }
            Eyebrow("Daily budget reached", Modifier.padding(top = 36.dp))
            ATxt(twoLine("$app rests", "until tomorrow."), T.h1, Modifier.padding(top = 14.dp), align = TextAlign.Center)
            Txt("You chose a firm limit of $limitMin minutes. It opens again at $opensAt.", T.p, Modifier.padding(top = 16.dp).widthIn(max = 300.dp), color = c.muted, align = TextAlign.Center)
            if (instead.isNotEmpty()) Card(Modifier.padding(top = 36.dp).fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Eyebrow("Instead, maybe")
                Column(Modifier.padding(top = 6.dp)) {
                    instead.forEachIndexed { i, it ->
                        Li(padV = 12.dp, last = i == instead.lastIndex, onClick = { onInstead(i) }) {
                            Ico(it.icon, size = 18.dp, tint = c.muted)
                            Txt(it.label, T.ui(15.5f), Modifier.weight(1f))
                            Ico(I.right, size = 18.dp, tint = c.faint)
                        }
                    }
                }
            }
        }
        Bottom(36.dp) { Btn("Back to home", onClick = onHome) }
    }
}

// ---------------------------------------------------------------- 23 Scroll check
@Composable
fun ScrollCheckCard(meters: Int, minutes: Int, onDone: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val c = S
    Card(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.s2), contentAlignment = Alignment.Center) { Ico(I.scroll, size = 18.dp, tint = c.halo) }
            Column {
                Eyebrow("Scroll check")
                Txt("You've scrolled $meters m of feed", T.ui(17f), Modifier.padding(top = 2.dp))
            }
        }
        Txt("That's $minutes minutes of fast, steady flicking with no pause. Still finding what you came for?", css(Inter, 13f, 1.5f), Modifier.padding(top = 14.dp), color = c.muted)
        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("I'm done", Modifier.weight(1f), height = 48.dp, fontSize = 15f, onClick = onDone)
            Btn("Yes, 2 more min", Modifier.weight(1f), BtnKind.Sec, height = 48.dp, fontSize = 15f, onClick = onMore)
        }
        Txt("Measured from scroll rhythm only. Seraphic never reads the posts.", T.xs, Modifier.fillMaxWidth().padding(top = 12.dp), color = c.faint, align = TextAlign.Center)
    }
}

// ---------------------------------------------------------------- 24 Shorts off
@Composable
fun ShortsScreen(kind: String, blockedWeek: Int, primary: String, rulesLabel: String, onPrimary: () -> Unit, onRules: () -> Unit, transparent: Boolean = false) {
    val c = S
    Box(Modifier.fillMaxSize().then(if (transparent) Modifier else Modifier.background(c.bg))) {
        Body(padTop = 170.dp, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(c.s1).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) {
                Ico(I.video, size = 28.dp, tint = c.halo)
            }
            Txt("$kind are off", T.h2, Modifier.padding(top = 30.dp))
            Txt("Seraphic closed the $kind feed. Search, subscriptions and long videos still work.", T.p, Modifier.padding(top = 10.dp).widthIn(max = 290.dp), color = c.muted, align = TextAlign.Center)
            Pill("Blocked $blockedWeek ${if (blockedWeek == 1) "time" else "times"} this week", Modifier.padding(top = 22.dp), icon = I.shield)
        }
        Bottom(32.dp) {
            Btn(primary, onClick = onPrimary)
            Spacer(Modifier.height(8.dp))
            Btn(rulesLabel, kind = BtnKind.Ghost, height = 44.dp, onClick = onRules)
        }
    }
}

// ---------------------------------------------------------------- 30 Blocked
@Composable
fun BlockedScreen(
    ringPct: Float, ringBig: String, ringSmall: String, eyebrow: String, title: AnnotatedString, body: String,
    onHome: () -> Unit, onNeed: (() -> Unit)?, needLabel: String = "I really need it",
) {
    val c = S
    Screen {
        Body(padTop = 120.dp, horizontalAlignment = Alignment.CenterHorizontally) {
            HaloRing(160.dp, ringPct, 1.2f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt(ringBig, T.serif(40f, 1f)); Txt(ringSmall, T.xs, color = c.muted)
                }
            }
            Eyebrow(eyebrow, Modifier.padding(top = 40.dp))
            ATxt(title, T.h1, Modifier.padding(top = 14.dp), align = TextAlign.Center)
            Txt(body, T.p, Modifier.padding(top = 14.dp).widthIn(max = 300.dp), color = c.muted, align = TextAlign.Center)
        }
        Bottom(32.dp) {
            Btn("Back to home", onClick = onHome)
            if (onNeed != null) {
                Spacer(Modifier.height(8.dp))
                Btn(needLabel, kind = BtnKind.Ghost, height = 44.dp, fontSize = 14f, onClick = onNeed)
            }
        }
    }
}

// ---------------------------------------------------------------- 31 Thoughtful unlock
@Composable
fun UnlockScreen(
    app: String, phrase: String, typed: String, onType: (String) -> Unit, waitLeftMs: Long, waitTotalMs: Long, onClose: () -> Unit,
    autoFocus: Boolean = true,
) {
    val c = S
    val lead = "I am choosing to"
    Screen {
        Body {
            TopBar(left = I.x, onLeft = onClose)
            Eyebrow("Unlocking $app early")
            Txt("Type this, slowly:", T.h2, Modifier.padding(top = 10.dp))
            Card(Modifier.padding(top = 16.dp).fillMaxWidth()) {
                val n = phrase.commonPrefixWith(typed, ignoreCase = true).length.coerceAtLeast(if (typed.isEmpty()) lead.length else 0)
                ATxt(buildAnnotatedString {
                    append(phrase.take(n))
                    withStyle(SpanStyle(color = c.faint)) { append(phrase.drop(n)) }
                }, T.serif(22f, 1.35f, italic = true))
            }
            val fr = remember { FocusRequester() }
            LaunchedEffect(autoFocus) { if (autoFocus) runCatching { fr.requestFocus() } }
            InputBox(Modifier.padding(top = 14.dp), focused = true) {
                BasicTextField(
                    typed, { v -> if (v.length <= typed.length + 1) onType(v) }, Modifier.weight(1f).focusRequester(fr),
                    singleLine = true, textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Txt("Then a short wait", T.small, color = c.muted)
                Txt(mmss(waitLeftMs), T.mono(13f), color = c.halo)
            }
            Bar(1f - waitLeftMs / waitTotalMs.toFloat(), Modifier.padding(top = 8.dp))
            Txt("Copy and paste won't work. Unlocks for 15 minutes.", T.xs, Modifier.padding(top = 10.dp), color = c.faint)
        }
    }
}

// ---------------------------------------------------------------- 32 Friend code
@Composable
fun FriendCodeScreen(partner: String, app: String, code: String, onCode: (String) -> Unit, wrong: Boolean, onBack: () -> Unit, onText: () -> Unit, autoFocus: Boolean = true) {
    val c = S
    Screen {
        Body {
            TopBar(onLeft = onBack)
            SquareIcon(I.key, c.halo, size = 64.dp, radius = 22.dp, iconSize = 28.dp, bordered = true)
            Txt("Ask $partner for\nthe unlock code", T.h2, Modifier.padding(top = 22.dp))
            Txt("Your accountability partner holds a one-time code for $app. It changes every 10 minutes and works once.", T.p, Modifier.padding(top = 10.dp), color = c.muted)
            val fr = remember { FocusRequester() }
            LaunchedEffect(autoFocus) { if (autoFocus) runCatching { fr.requestFocus() } }
            Box(Modifier.padding(top = 32.dp)) {
                BasicTextField(
                    code, { v -> onCode(v.filter { it.isDigit() }.take(6)) }, Modifier.size(1.dp).alpha(0f).focusRequester(fr),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                Row(Modifier.fillMaxWidth().tap(scaleTo = 1f) { runCatching { fr.requestFocus() } }, horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(6) { i ->
                        val shape = RoundedCornerShape(16.dp)
                        val bc = when { wrong -> c.stop; i == code.length -> c.halo2; else -> c.line }
                        Box(Modifier.size(52.dp, 64.dp).clip(shape).background(c.s1).border(1.dp, bc, shape), contentAlignment = Alignment.Center) {
                            Txt(code.getOrNull(i)?.toString() ?: "", T.serif(32f, 1f))
                        }
                    }
                }
            }
            if (wrong) Txt("That code didn't match. Ask for a fresh one.", T.small, Modifier.padding(top = 12.dp), color = c.stop)
            Btn("Text $partner a request", Modifier.padding(top = 26.dp), BtnKind.Sec, icon = I.send, onClick = onText)
            Txt("Codes are made on $partner's phone from a shared secret. No account, no server.", T.xs, Modifier.fillMaxWidth().padding(top = 14.dp), color = c.faint, align = TextAlign.Center)
        }
    }
}
