package app.seraphic.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.seraphic.MainActivity
import app.seraphic.app
import app.seraphic.data.Settings
import app.seraphic.data.TimeUp
import app.seraphic.data.Unlock
import app.seraphic.sys.FriendCode
import app.seraphic.sys.Guard
import app.seraphic.sys.Hold
import app.seraphic.sys.SeraphicAccessibilityService
import app.seraphic.sys.Usage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class Stage { Pause, Session, TimeUp, Closed, Breathe, Scroll, Shorts, Blocked, Unlock, Friend }

/**
 * The window Seraphic puts in front of an app (screens 18–24, 30–32). It runs in its own task so finishing it
 * reveals the app underneath; leaving sends you home instead.
 */
class InterceptActivity : ComponentActivity() {
    private var pkg = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        overridePendingTransition(android.R.anim.fade_in, 0)
        pkg = intent.getStringExtra(EXTRA_PKG) ?: run { finish(); return }
        val mode = runCatching { Mode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: "") }.getOrDefault(Mode.Pause)
        setContent { Intercept(mode, pkg) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // A second hold while one is showing: show the newer one.
        setIntent(intent); recreate()
    }

    fun home() { Guard.goHome(this); finish() }

    fun proceed() { finish(); SeraphicAccessibilityService.instance?.sessionChanged(pkg) }

    override fun finish() { super.finish(); overridePendingTransition(0, android.R.anim.fade_out) }

    companion object {
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_PKG = "pkg"
        fun intent(ctx: Context, mode: Mode, pkg: String): Intent = Intent(ctx, InterceptActivity::class.java)
            .putExtra(EXTRA_MODE, mode.name).putExtra(EXTRA_PKG, pkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
    }
}

@Composable
private fun InterceptActivity.Intercept(mode: Mode, pkg: String) {
    val a = app
    val st by a.store.state.collectAsState()
    val label = remember(pkg) { Guard.label(this, pkg) }
    val rule = st.rules[pkg]
    var stage by remember {
        mutableStateOf(
            when (mode) {
                Mode.Pause -> if ((rule?.pauseSec ?: 0) > 0) Stage.Pause else Stage.Session
                Mode.Budget -> Stage.Closed
                Mode.TimeUp -> Stage.TimeUp
                Mode.Doomscroll -> Stage.Scroll
                Mode.Shorts -> Stage.Shorts
                Mode.Blocked -> Stage.Blocked
            }
        )
    }
    var todayMs by remember { mutableLongStateOf(0L) }
    var opens by remember { mutableIntStateOf(0) }
    LaunchedEffect(pkg) {
        withContext(Dispatchers.IO) { Usage.today(this@Intercept).firstOrNull { it.pkg == pkg } }?.let { todayMs = it.ms; opens = it.opens }
    }
    val avgOpenMs = if (opens > 0) todayMs / opens else 5 * 60_000L
    fun skipAndLeave() { a.store.recordSkip(pkg, avgOpenMs); home() }

    SeraphicTheme(false) {
        CompositionLocalProvider(LocalInsets provides rememberSystemInsets()) {
            Box(Modifier.fillMaxSize()) {
                when (stage) {
                    Stage.Pause -> {
                        BackHandler { skipAndLeave() }
                        val total = rule?.pauseSec ?: 10
                        var left by remember { mutableIntStateOf(total) }
                        LaunchedEffect(Unit) { while (left > 0) { delay(1000); left-- } }
                        val nth = opens + 1
                        PauseScreen(
                            label, left, total, rule?.note.orEmpty(),
                            listOfNotNull(if (rule?.note.isNullOrBlank()) null else "Your note", "${ordinal(nth)} open today", "${Usage.fmt(todayMs)} so far").joinToString(" · "),
                            onContinue = { stage = Stage.Session }, onClose = { skipAndLeave() },
                        )
                    }
                    Stage.Session -> {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
                        SessionSheet(true, label, todayMs, rule?.dailyMin ?: 0,
                            onStart = { m -> Guard.startSession(pkg, m); proceed() }, onDismiss = { skipAndLeave() })
                    }
                    Stage.TimeUp -> {
                        val canExtend = rule?.timeUp != TimeUp.Close
                        val mins = (((Guard.sessionLength[pkg] ?: 0L) + 30_000) / 60_000).toInt().coerceAtLeast(1)
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                        TimeUpSheet(true, label, mins, todayMs, rule?.dailyMin ?: 0, canExtend,
                            onLeave = { Guard.endSession(pkg); home() },
                            onExtend = { m -> Guard.extend(pkg, m); proceed() })
                    }
                    Stage.Closed -> {
                        BackHandler { home() }
                        val reader = remember { listOf("com.amazon.kindle", "com.google.android.apps.books", "com.audible.application").firstOrNull { packageManager.getLaunchIntentForPackage(it) != null } }
                        val instead = buildList {
                            if (reader != null) add(Instead(I.book, "Read · ${Guard.label(this@Intercept, reader)}"))
                            add(Instead(I.wind, "2-minute breathing"))
                        }
                        ClosedScreen(label, rule?.dailyMin ?: 0, opensAt(this@Intercept), instead,
                            onInstead = { i ->
                                if (reader != null && i == 0) { packageManager.getLaunchIntentForPackage(reader)?.let { startActivity(it) }; finish() }
                                else stage = Stage.Breathe
                            }, onHome = { home() })
                    }
                    Stage.Breathe -> {
                        BackHandler { home() }
                        var left by remember { mutableIntStateOf(120) }
                        LaunchedEffect(Unit) { while (left > 0) { delay(1000); left-- } }
                        PauseScreen(label, left, 120, "", "In for four, out for four", onContinue = { home() }, onClose = { home() },
                            eyebrow = "Two minutes, just breathing", continueLabel = if (left > 0) "Breathing… ${left}s" else "Done", closeLabel = "Back to home")
                    }
                    Stage.Scroll -> {
                        BackHandler { finish() }
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                        ScrollCheckCard(
                            SeraphicAccessibilityService.lastScrollMeters, SeraphicAccessibilityService.lastScrollMinutes.coerceAtLeast(1),
                            onDone = { home() }, onMore = { finish() },
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 240.dp),
                        )
                    }
                    Stage.Shorts -> {
                        BackHandler { finish() }
                        val yt = pkg == "com.google.android.youtube"
                        val kind = if (yt) "Shorts" else "Reels"
                        val others = st.rules.keys.filter { it in SeraphicAccessibilityService.SHORTS_IDS }.map { Guard.label(this@Intercept, it) }
                        ShortsScreen(
                            kind, st.stats.shortsWeek, if (yt) "Go to Subscriptions" else "Back to $label",
                            "Change in ${(others.ifEmpty { listOf(label) }).joinToString(" & ")} rules",
                            onPrimary = {
                                if (yt) runCatching {
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/feed/subscriptions")).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                                finish()
                            },
                            onRules = { startActivity(Intent(this@Intercept, MainActivity::class.java).putExtra("rule", pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() },
                        )
                    }
                    Stage.Blocked -> {
                        BackHandler { home() }
                        val hold = remember { Guard.decide(this@Intercept, st, pkg) }
                        if (hold == null || hold is Hold.Pause || hold is Hold.Budget) { LaunchedEffect(Unit) { finish() }; return@Box }
                        var refusal by remember { mutableStateOf(false) }
                        val v = blockedView(hold, label, st, refusal)
                        BlockedScreen(v.pct, v.big, v.small, v.eyebrow, twoLine(v.t1, v.t2), v.body, onHome = { home() },
                            onNeed = {
                                when (Guard.unlockKind(hold)) {
                                    Unlock.Easy -> { Guard.unlock(pkg); finish() }
                                    Unlock.Thoughtful -> stage = Stage.Unlock
                                    Unlock.Locked -> if (st.partner != null) stage = Stage.Friend else refusal = true
                                }
                            })
                    }
                    Stage.Unlock -> {
                        BackHandler { stage = Stage.Blocked }
                        val hold = remember { Guard.decide(this@Intercept, st, pkg) }
                        val ctxWords = when (hold) {
                            is Hold.Scheduled -> "during my ${hold.schedule.name.lowercase()}"
                            is Hold.Focusing -> "during my focus session"
                            else -> "before my block ends"
                        }
                        val phrase = "I am choosing to open $label $ctxWords, and that's okay."
                        var typed by remember { mutableStateOf("") }
                        val total = 60_000L
                        var left by remember { mutableLongStateOf(total) }
                        LaunchedEffect(Unit) { while (left > 0) { delay(250); left = (left - 250).coerceAtLeast(0) } }
                        val ok = typed.trim().equals(phrase, ignoreCase = true)
                        LaunchedEffect(ok, left) { if (ok && left == 0L) { Guard.unlock(pkg); finish() } }
                        UnlockScreen(label, phrase, typed, { typed = it }, left, total, onClose = { stage = Stage.Blocked })
                    }
                    Stage.Friend -> {
                        BackHandler { stage = Stage.Blocked }
                        val p = st.partner ?: return@Box
                        var code by remember { mutableStateOf("") }
                        var wrong by remember { mutableStateOf(false) }
                        FriendCodeScreen(p.name, label, code, { v ->
                            code = v; wrong = false
                            if (v.length == 6) { if (FriendCode.redeem(p.secret, v)) { Guard.unlock(pkg); finish() } else wrong = true }
                        }, wrong, onBack = { stage = Stage.Blocked }, onText = {
                            runCatching {
                                startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", "Could you read me my Seraphic unlock code for $label?").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        })
                    }
                }
            }
        }
    }
}

private data class BlockedView(val pct: Float, val big: String, val small: String, val eyebrow: String, val t1: String, val t2: String, val body: String)

private fun blockedView(h: Hold, label: String, st: Settings, refusal: Boolean): BlockedView {
    val now = System.currentTimeMillis()
    val skips = st.stats.skipsByPkg[h.pkg] ?: 0
    val skipLine = if (skips > 0) "You've turned $label away $skips ${if (skips == 1) "time" else "times"} so far." else "Every time you turn it away counts."
    val refuse = "This one can't end early. You chose that, and it's working."
    fun clock(t: Long) = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t)).lowercase(Locale.getDefault())
    fun left(ms: Long): Pair<String, String> {
        val m = (ms / 60_000).coerceAtLeast(1)
        return when { m >= 2 * 1440 -> "${m / 1440}" to "days left"; m >= 60 -> "${m / 60}h ${m % 60}" to "left"; else -> "$m" to "minutes left" }
    }
    return when (h) {
        is Hold.Blocked -> {
            val b = h.block; val total = (b.until - b.start).coerceAtLeast(1)
            val (big, small) = left(b.until - now)
            val days = total / 86_400_000L
            if (days >= 2) {
                val day = ((now - b.start) / 86_400_000L + 1).toInt()
                BlockedView((now - b.start) / total.toFloat(), big, small, "$label is on a $days-day ${b.name.ifBlank { "block" }.lowercase()}",
                    "Day $day.", "Still going.", if (refusal) refuse else skipLine)
            } else BlockedView((now - b.start) / total.toFloat(), big, small, if (b.name.isBlank()) "$label is blocked" else "$label · ${b.name}",
                "Until ${clock(b.until)}.", "Still going.", if (refusal) refuse else skipLine)
        }
        is Hold.Scheduled -> {
            val s = h.schedule
            val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, s.to / 60); set(Calendar.MINUTE, s.to % 60); set(Calendar.SECOND, 0) }
            if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
            val len = ((s.to - s.from + 1440) % 1440).coerceAtLeast(1) * 60_000L
            val (big, small) = left(c.timeInMillis - now)
            BlockedView(1f - (c.timeInMillis - now) / len.toFloat(), big, small, s.name, "$label rests", "until ${clock(c.timeInMillis)}.",
                if (refusal) refuse else skipLine)
        }
        is Hold.Focusing -> {
            val (big, small) = left(h.end - now)
            BlockedView((now - h.start) / (h.end - h.start).coerceAtLeast(1).toFloat(), big, small, "Focus session", "$label can wait.", "You're focusing.",
                if (refusal) refuse else "Phone, Messages and Maps stay open. Everything else is resting until ${clock(h.end)}.")
        }
        else -> BlockedView(0f, "", "", "", label, "", "")
    }
}

private fun ordinal(n: Int) = "$n" + if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

private fun opensAt(ctx: Context): String =
    if (android.text.format.DateFormat.is24HourFormat(ctx)) "00:00" else "midnight"
