package app.seraphic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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

/** Renders every Phase 1 screen with the mockups' sample content, at the mockups' 412x915 @2x. */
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
