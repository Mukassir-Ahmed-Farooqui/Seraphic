package app.seraphic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.seraphic.data.Rule
import app.seraphic.data.Schedule
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.seraphic.data.Todo
import app.seraphic.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders every Phase 1 and Phase 2 screen with the mockups' sample content, at the mockups' 412x915 @2x. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class ScreensTest {

    private fun shot(name: String, light: Boolean = false, content: @Composable () -> Unit) =
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            SeraphicTheme(light) {
                Box(Modifier.size(412.dp, 915.dp)) {
                    content()
                    FakeSystemBars()
                }
            }
        }

    private val todos = listOf(
        Todo("1", "Call mom about Sunday", done = true), Todo("2", "Finish chapter 4 notes"), Todo("3", "Gym, 6:30 pm"),
    )
    private val home = HomeState(
        "9:41", "Friday, 25 December", "Standup at 10:30 · 18° clear", 78, todos,
        listOf("Messages", "Maps", "Calendar", "Notes", "Spotify", "Camera").map { HomeItem(it, it) }, "1h 12m today",
    )

    // ---------- Phase 3 widgets ----------
    private val wd = WData(
        now = 1798431060000L, tz = java.util.TimeZone.getTimeZone("Asia/Kolkata"),
        next = app.seraphic.sys.NextEvent("Standup with Ayaan", 1798434000000L), alarm = 1798501800000L, battery = 78, live = false,
    )
    private fun pw(kind: String, size: app.seraphic.data.WSize, cfg: Map<String, String> = emptyMap()) =
        app.seraphic.data.Placed(kind, kind, size, Catalog.get(kind)!!.style, cfg)

    @Composable private fun WidgetPage(eyebrow: String, title: String, italic: String, sub: String, items: List<app.seraphic.data.Placed>, d: WData = wd) {
        Body(padTop = 50.dp) {
            Eyebrow(eyebrow, Modifier.padding(top = 14.dp))
            Row(Modifier.padding(top = 6.dp)) { Txt(title, T.h1); Txt(italic, T.h1.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) }
            Txt(sub, T.small, Modifier.padding(top = 6.dp), color = S.muted)
            Box(Modifier.padding(top = 18.dp)) { BentoGrid(items, d, false, 0, WidgetPageActions()) }
        }
    }
    private val ev = listOf(
        app.seraphic.sys.CalEvent(1, "Standup", 1798434000000L, 1798435800000L, "Google Meet", false),
        app.seraphic.sys.CalEvent(2, "Lunch with Riya", 1798443000000L, 1798446600000L, "Paradise, Banjara Hills", false),
        app.seraphic.sys.CalEvent(3, "Study hours", 1798453800000L, 1798464600000L, "Block active", false),
        app.seraphic.sys.CalEvent(4, "New Year's Eve dinner", 1798732800000L, 1798740000000L, "", false),
    )
    private val wdp get() = wd.copy(events = ev, todos = listOf(Todo("1", "Submit LFX proposal", done = true), Todo("2", "Call Ammi"), Todo("3", "Fix pill drag bug")))

    @Test fun w01() = shot("w01-time") {
        WidgetPage("Widgets · Time", "Time, ", "kept quietly", "Type-led clocks that sit like a magazine cover.", listOf(
            pw("time.clock", app.seraphic.data.WSize.M), pw("time.analog", app.seraphic.data.WSize.S),
            pw("time.day", app.seraphic.data.WSize.S), pw("time.world", app.seraphic.data.WSize.M),
        ))
    }
    @Test fun w02() = shot("w02-moments") {
        WidgetPage("Widgets · Time", "Moments ", "ahead", "Count down, follow the light, keep alarms one tap away.", listOf(
            pw("time.countdown", app.seraphic.data.WSize.M, mapOf("title" to "Goa with the gang", "at" to "1799472000000")),
            pw("time.sun", app.seraphic.data.WSize.S), pw("time.moon", app.seraphic.data.WSize.S),
            pw("time.strip", app.seraphic.data.WSize.Wide), pw("time.alarm", app.seraphic.data.WSize.Tiny), pw("time.timer", app.seraphic.data.WSize.Tiny),
        ))
    }
    @Test fun w03() = shot("w03-calendar") {
        WidgetPage("Widgets · Plan", "Your days, ", "at a glance", "Month and agenda, read from the calendars on this phone.",
            listOf(pw("plan.month", app.seraphic.data.WSize.L), pw("plan.agenda", app.seraphic.data.WSize.M)), wdp)
    }
    @Test fun w04() = shot("w04-plan") {
        WidgetPage("Widgets · Plan", "Small ", "promises", "Habits, to-dos, notes and the next thing on your day.", listOf(
            pw("plan.habits", app.seraphic.data.WSize.M, mapOf("d0" to (20790L..20815L).filter { it != 20800L }.joinToString(","), "d1" to "20805,20807,20809,20811,20813,20814", "d2" to (20795L..20814L).joinToString(","))),
            pw("plan.todo", app.seraphic.data.WSize.S), pw("plan.note", app.seraphic.data.WSize.S, mapOf("text" to "Buy strings before Sunday. Ask Ayaan about the jam.", "t" to "1798423860000")),
            pw("plan.next", app.seraphic.data.WSize.M),
        ), wdp)
    }
    @Test fun w05() = shot("w05-wellbeing") {
        val h = 3_600_000L; val m = 60_000L
        val dd = wdp.copy(
            daily = app.seraphic.sys.DailyUsage(
                listOf(3 * h, 3 * h, 2 * h, 3 * h, 2 * h, 2 * h, 3 * h, 2 * h + 30 * m, 3 * h + 20 * m, 2 * h + 50 * m, 4 * h + 30 * m, 3 * h + 50 * m, 1 * h + 50 * m, 2 * h + 12 * m),
                listOf(40, 38, 41, 36, 39, 37, 40, 44, 38, 42, 35, 39, 30, 31), 1798428120000L),
            skipped = 23, wonBackMs = 1 * h + 52 * m,
        )
        WidgetPage("Widgets · Wellbeing", "Time ", "won back", "Gentle numbers that reward you for looking away.", listOf(
            pw("well.screen", app.seraphic.data.WSize.M), pw("well.won", app.seraphic.data.WSize.S), pw("well.unlocks", app.seraphic.data.WSize.S),
            pw("well.focus", app.seraphic.data.WSize.M), pw("well.breathe", app.seraphic.data.WSize.S), pw("well.streak", app.seraphic.data.WSize.S),
        ), dd)
    }
    private val wx = app.seraphic.sys.Wx(
        "Hyderabad", 24, 1, true, 29, 17, 48, 6, 72,
        listOf(Triple(10, 1, 24), Triple(11, 1, 26), Triple(12, 2, 27), Triple(13, 2, 28), Triple(14, 3, 28), Triple(15, 2, 27)),
        listOf(app.seraphic.sys.WxDay(6, 1, 17, 29), app.seraphic.sys.WxDay(7, 2, 16, 28), app.seraphic.sys.WxDay(1, 3, 17, 27), app.seraphic.sys.WxDay(2, 61, 18, 25), app.seraphic.sys.WxDay(3, 1, 16, 28)),
        0L,
    )
    private val city = mapOf("city" to "Hyderabad")
    @Test fun w06() = shot("w06-weather") {
        WidgetPage("Widgets · Weather", "Outside, ", "briefly", "Open-Meteo forecasts for the city you set. No account.", listOf(
            pw("weather.now", app.seraphic.data.WSize.S, city), pw("weather.air", app.seraphic.data.WSize.S, city),
            pw("weather.hourly", app.seraphic.data.WSize.M, city), pw("weather.days", app.seraphic.data.WSize.M, city),
        ), wd.copy(weather = mapOf("hyderabad" to wx)))
    }
    @Test fun w07() = shot("w07-media") {
        val m = app.seraphic.sys.MediaNow("Spotify", "com.spotify.music", "Pink + White", "Frank Ocean", null, true, 62_000, 184_000, null)
        WidgetPage("Widgets · Media", "Play, ", "then put it down", "Music controls, battery, steps and a few quick toggles.", listOf(
            pw("media.now", app.seraphic.data.WSize.M), pw("device.battery", app.seraphic.data.WSize.S), pw("device.steps", app.seraphic.data.WSize.S),
            pw("media.mini", app.seraphic.data.WSize.Wide), pw("device.toggles", app.seraphic.data.WSize.Wide),
        ), wd.copy(media = m, steps = 6420))
    }
    @Test fun w08() = shot("w08-everyday") {
        val q = mapOf("^NSEI" to app.seraphic.sys.Quote("^NSEI", 26150.0, 0.42, 0L), "BTC-USD" to app.seraphic.sys.Quote("BTC-USD", 94000.0, -1.8, 0L), "INR=X" to app.seraphic.sys.Quote("INR=X", 85.62, 0.1, 0L))
        WidgetPage("Widgets · Everyday", "The small ", "things", "A pass, your people, a line to keep and a photo.", listOf(
            pw("every.pass", app.seraphic.data.WSize.M, mapOf("airline" to "IndiGo", "flight" to "6E 2134", "from" to "HYD", "to" to "GOI", "boards" to "07:40", "gate" to "24B", "seat" to "14C", "date" to "2027-01-04")),
            pw("every.watch", app.seraphic.data.WSize.S), pw("every.photo", app.seraphic.data.WSize.S),
            pw("every.people", app.seraphic.data.WSize.M, mapOf("people" to "Ammi|+910000000001;Ayaan Khan|+910000000002;Riya|+910000000003;Zoya|+910000000004")),
            pw("every.quote", app.seraphic.data.WSize.M),
        ), wd.copy(quotes = q))
    }
    @Test fun w11() = shot("w11-stack") {
        val m = app.seraphic.sys.MediaNow("Spotify", "com.spotify.music", "Pink + White", "Frank Ocean", null, true, 62_000, 184_000, null)
        WidgetPage("Widgets · Smart stack", "One tile, ", "what matters now", "Swipe through, or let it turn to music, a flight or your next event.", listOf(
            pw("stack", app.seraphic.data.WSize.M, city), pw("app.host", app.seraphic.data.WSize.M, mapOf("label" to "Google Keep")),
        ), wdp.copy(media = m, weather = mapOf("hyderabad" to wx)))
    }
    @Test fun w09() = shot("w09-widgets-page") {
        WidgetsScreen(
            listOf("Morning", "Focus"),
            listOf(pw("time.clock", app.seraphic.data.WSize.M), pw("time.day", app.seraphic.data.WSize.S), pw("time.alarm", app.seraphic.data.WSize.Tiny), pw("time.timer", app.seraphic.data.WSize.Tiny),
                pw("plan.next", app.seraphic.data.WSize.M).copy(id = "n", grid = 1)),
            wdp, WidgetPageActions(),
        )
    }
    @Test fun w10() = shot("w10-picker") {
        Box(Modifier.fillMaxSize()) { WidgetPickerSheet(true, wd, {}, {}) }
    }

    @Test fun s01() = shot("01-welcome") { WelcomeScreen {} }
    @Test fun s02() = shot("02-goals") { GoalsScreen(setOf("scroll", "sleep", "present"), {}, {}, {}) }
    @Test fun s03() = shot("03-reality") {
        RealityScreen(
            true, (5 * 60 + 12) * 60_000L, 112,
            listOf(RealityRow("Instagram", 94 * 60_000L), RealityRow("YouTube", 71 * 60_000L), RealityRow("WhatsApp", 38 * 60_000L), RealityRow("Chrome", 27 * 60_000L), RealityRow("X", 22 * 60_000L)),
            {}, {}, {},
        )
    }
    @Test fun s04() = shot("04-essentials") {
        val names = listOf("Phone", "Messages", "Camera", "Maps", "Calendar", "Spotify", "Notes", "Gmail", "Bank", "Clock", "Uber")
        EssentialsScreen(names.map { PickApp(it, it) }, listOf("Phone", "Messages", "Camera", "Maps", "Calendar", "Notes"), {}, {}, {})
    }
    @Test fun s05() = shot("05-distractions") {
        val d = listOf("Instagram" to 94, "YouTube" to 71, "X" to 22, "Reddit" to 18, "Netflix" to 15, "Snapchat" to 9)
        DistractionsScreen(d.map { Distraction(it.first, it.first, it.second * 60_000L) }, setOf("Instagram", "YouTube", "X", "Reddit", "Snapchat"), {}, setOf("pause"), {}, {}, {})
    }
    @Test fun s06() = shot("06-permissions") {
        PermissionsScreen(listOf(
            PermRow("home", "Home app", "So Seraphic replaces your home screen", I.grid, PermState.Done, true),
            PermRow("usage", "Usage access", "To show your real screen time", I.chart, PermState.Done, true),
            PermRow("a11y", "Accessibility", "To notice which app is open and pause it", I.layers, PermState.Allow, true),
            PermRow("notif", "Notification access", "To filter noise and build digests", I.bell, PermState.Allow, true),
            PermRow("cal", "Calendar", "For your next-event line on home", I.cal, PermState.Optional, false),
        ), {}, {})
    }
    @Test fun s07() = shot("07-accessibility") { AccessibilityScreen({}, {}, {}) }
    @Test fun s08() = shot("08-ready") { ReadyScreen(6, 5, true, {}, {}) }
    @Test fun s09() = shot("09-home") { HomeScreen(home, HomeActions()) }
    @Test fun s12() = shot("12-drawer") {
        val apps = listOf("Airtel", "Amazon", "Bank", "Books", "Calculator", "Calendar", "Camera", "Chrome", "Clock", "Drive", "Gmail", "GPay")
        DrawerScreen(apps.map { DrawerApp(it, it, if (it == "Bank") 3 else 0) }, listOf("All" to 84, "Paused" to 6, "Work" to -1), 0, {}, {}, {}, {}, {}, scrubLetter = 'C')
    }
    @Test fun s13() = shot("13-search") {
        SearchScreen("spo", {}, listOf(DrawerApp("s", "Spotify")), listOf(SearchContact("Spoorthi P.", "Mobile", "1")), true, {}, {}, {}, {}, {}, {}, {}, autoFocus = false)
    }
    @Test fun s14() = shot("14-folder") {
        Box(Modifier.fillMaxSize()) {
            HomeScreen(home, HomeActions())
            FolderPanel(FolderView("b", "Bank", listOf("GPay", "HDFC Bank", "Zerodha", "Splitwise").map { DrawerApp(it, it) }), {}, {}, { _, _ -> }, {}, {}, previewDragIndex = 1)
        }
    }
    @Test fun s15() = shot("15-longpress") {
        Box(Modifier.fillMaxSize()) {
            HomeScreen(home, HomeActions())
            AppSheet(AppSheetData("s", "s", "Spotify", "22m today · opened 9 times", true, null), emptyList(), {}, AppSheetActions())
        }
    }
    @Test fun s16() = shot("16-todo") {
        TodayScreen(
            "Friday, 25 December",
            listOf(Todo("1", "Call mom about Sunday", true), Todo("2", "Finish chapter 4 notes", note = "by 6 pm"), Todo("3", "Gym, 6:30 pm"), Todo("4", "Pay electricity bill", note = "tomorrow")),
            {}, {}, { _, _ -> }, { _, _ -> }, {}, {}, initialDraft = "Buy groceries", initialTime = "7 pm",
        )
    }
    @Test fun s17() = shot("17-home-light", light = true) { HomeScreen(home, HomeActions()) }
    @Test fun s99() = shot("99-home-options") {
        Box(Modifier.fillMaxSize()) {
            HomeScreen(home, HomeActions())
            HomeOptionsSheet(true, 0, true, {}, {}, {}, {}, {}, "0.1.1-phase1")
        }
    }

    // ---------------------------------------------------------------- Phase 2
    @Test fun s18() = shot("18-pause") {
        PauseScreen("Instagram", 6, 10, "Wouldn't you rather\nplay guitar?", "Your note · 4th open today · 41m so far", {}, {})
    }
    @Test fun s19() = shot("19-session") {
        Box(Modifier.fillMaxSize()) {
            FakeFeed(dim = true)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            SessionSheet(true, "Instagram", 41 * 60_000L, 60, {}, {})
        }
    }
    @Test fun s20() = shot("20-inapp") {
        Box(Modifier.fillMaxSize()) {
            FakeFeed()
            Box(Modifier.align(Alignment.TopCenter).padding(top = 100.dp)) { SessionPill(194_000L, 300_000L, { _, _ -> }, {}) }
            PillHint(Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = 56.dp))
        }
    }
    @Test fun s21() = shot("21-timeup-soft") {
        Box(Modifier.fillMaxSize()) {
            FakeFeed(dim = true)
            TimeUpSheet(true, "Instagram", 5, 46 * 60_000L, 60, true, {}, {})
        }
    }
    @Test fun s22() = shot("22-timeup-hard") {
        ClosedScreen("YouTube", 45, "4:00 am", listOf(Instead(I.book, "Read · Kindle"), Instead(I.wind, "2-minute breathing")), {}, {})
    }
    @Test fun s23() = shot("23-doomscroll") {
        Box(Modifier.fillMaxSize()) {
            FakeFeed(dim = true)
            ScrollCheckCard(38, 9, {}, {}, Modifier.padding(start = 20.dp, end = 20.dp, top = 240.dp))
        }
    }
    @Test fun s24() = shot("24-shorts") {
        Box(Modifier.fillMaxSize().background(Color(0xFF0F0F0F))) {
            Row(Modifier.padding(top = 40.dp).height(52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("\u25B6 YouTube", T.ui(19f, FontWeight.SemiBold), color = Color.White)
            }
            ShortsScreen("Shorts", 14, "Go to Subscriptions", "Change in Instagram & YouTube rules", {}, {}, transparent = true)
        }
    }
    @Test fun s25() = shot("25-rule") {
        RuleScreen("Instagram", Rule("ig", note = "Wouldn't you rather play guitar?", dailyMin = 60, grayscale = true), true, {}, {}, {})
    }
    @Test fun s26() = shot("26-intentions") {
        IntentionsScreen(23, (60 + 52) * 60_000L, listOf(
            RuleRow("1", "Instagram", "10s pause · remind · 60m/day", 46 * 60_000L), RuleRow("2", "YouTube", "15s pause · close · 45m/day", 45 * 60_000L),
            RuleRow("3", "X", "10s pause · remind", 12 * 60_000L), RuleRow("4", "Reddit", "30s pause · close", 0), RuleRow("5", "Snapchat", "10s pause · remind", 4 * 60_000L),
        ), {}, {}, {})
    }
    @Test fun s27() = shot("27-blocks") {
        BlocksScreen(
            50, {}, {}, "Only Phone, Messages and Maps stay open.",
            listOf(ActiveBlock("r", "Reddit · 30-day detox", "Day 9 of 30 · strict", "21d left")),
            listOf(
                ScheduleRow("wind", "Wind down", "Every day · 10:30 pm – 7:00 am · 8 apps", true, I.moon),
                ScheduleRow("morn", "Slow mornings", "Mon–Fri · 7:00 – 8:30 am · 12 apps", true, I.leaf),
                ScheduleRow("study", "Study hours", "Mon–Sat · 4:00 – 7:00 pm · 6 apps", false, I.book),
            ), "Ayaan", {}, {}, {}, { _, _ -> }, {}, {},
        )
    }
    @Test fun s28() = shot("28-newblock") {
        Box(Modifier.fillMaxSize()) {
            NewBlockSheet(true, listOf("i" to "Instagram", "y" to "YouTube", "x" to "X"),
                listOf(Duration("1h", "", 1), Duration("2h", "", 1), Duration("Until 6 pm", "until 6 pm", 1), Duration("Tomorrow", "", 1), Duration("7 days", "", 1), Duration("30 days", "", 1)),
                {}, {}, { _, _ -> }, {})
        }
    }
    @Test fun s29() = shot("29-schedule") {
        ScheduleScreen(Schedule("wind", "Wind down", 22 * 60 + 30, 7 * 60, grayscale = true), "Instagram, YouTube, X, Netflix +4", {}, {}, { _, _ -> }, {})
    }
    @Test fun s30() = shot("30-blocked") {
        BlockedScreen(0.30f, "21", "days left", "Reddit is on a 30-day detox", twoLine("Day 9.", "Still going."),
            "You've skipped Reddit 37 times since this started. That's roughly 6 hours back.", {}, {})
    }
    @Test fun s31() = shot("31-unlock") {
        UnlockScreen("YouTube", "I am choosing to open YouTube during my study hours, and that's okay.", "I am choosing to", {}, 47_000L, 60_000L, {}, autoFocus = false)
    }
    @Test fun s32() = shot("32-friendcode") {
        FriendCodeScreen("Ayaan", "Reddit", "481", {}, false, {}, {}, autoFocus = false)
    }
    @Test fun s33() = shot("33-focus") {
        FocusScreen("Study", (31 * 60 + 8) * 1000L, 50 * 60_000L, 79,
            listOf(FocusApp(I.phone, "Phone"), FocusApp(I.msg, "Messages"), FocusApp(I.pin, "Maps")), {}, {})
    }
    @Test fun s98() = shot("98-lockscreen") {
        Box(Modifier.fillMaxSize()) {
            HomeScreen(home, HomeActions())
            LockWallSheet(true, LockWalls.names.map { Wall(it, null) }, 1, false, WallPrefs(pin = 1), WallActions(), {})
        }
    }
}

/** Stand-in for the app behind the intercept sheets (the mockups' fake Instagram feed). */
@Composable
private fun FakeFeed(dim: Boolean = false) {
    Box(Modifier.fillMaxSize().background(Color.Black).alpha(if (dim) 0.35f else 1f)) {
        Row(
            Modifier.padding(top = 40.dp).fillMaxWidth().height(52.dp).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("Instagram", T.serif(24f), color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Ico(I.heart, tint = Color.White); Ico(I.send, tint = Color.White) }
        }
        listOf(92, 620).forEach { y ->
            Column(Modifier.padding(top = y.dp)) {
                Row(Modifier.height(48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFC13584), Color(0xFFF77737)))))
                    Box(Modifier.size(110.dp, 10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF3A3A3A)))
                }
                Box(Modifier.fillMaxWidth().height(400.dp).background(Brush.linearGradient(listOf(Color(0xFF5B4A6E), Color(0xFFC27A5A), Color(0xFFE8B37A)), end = androidx.compose.ui.geometry.Offset(600f, 1400f))))
                Row(Modifier.padding(12.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Ico(I.heart, tint = Color(0xFFDDDDDD)); Ico(I.msg, tint = Color(0xFFDDDDDD)); Ico(I.send, tint = Color(0xFFDDDDDD))
                }
                Box(Modifier.padding(horizontal = 14.dp).size(230.dp, 9.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF333333)))
            }
        }
    }
}


/** Mock status bar + gesture pill so renders line up with design/shots. */
@Composable
private fun FakeSystemBars() {
    val c = S
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("9:41", T.ui(13f, FontWeight.Medium))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.3.dp), verticalAlignment = Alignment.Bottom) {
                    listOf(4, 6.5f, 9, 12).forEach { h -> Box(Modifier.size(3.dp, h.toFloat().dp).clip(RoundedCornerShape(1.dp)).background(c.text)) }
                }
                Box(Modifier.size(16.dp, 12.dp))
                Box(Modifier.size(23.dp, 12.dp).border(1.dp, c.text.copy(alpha = .5f), RoundedCornerShape(3.5.dp)).padding(2.dp)) {
                    Box(Modifier.width(14.dp).fillMaxSize().clip(RoundedCornerShape(2.dp)).background(c.text))
                }
            }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(108.dp, 4.dp).alpha(0.55f)
                .clip(RoundedCornerShape(4.dp)).background(c.text)
        )
    }
}
