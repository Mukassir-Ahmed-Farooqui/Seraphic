package app.seraphic

import app.seraphic.data.Block
import app.seraphic.data.Focus
import app.seraphic.data.Rule
import app.seraphic.data.RulesJson
import app.seraphic.data.Schedule
import app.seraphic.data.Settings
import app.seraphic.data.Store
import app.seraphic.data.TimeUp
import app.seraphic.data.Unlock
import app.seraphic.data.Rotation
import app.seraphic.data.WallFreq
import app.seraphic.data.WallTarget
import app.seraphic.sys.FriendCode
import app.seraphic.sys.Guard
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone

/** JVM checks (Robolectric only for org.json) for the Phase 2 engine: friend codes, schedules, persistence, labels. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class EngineTest {
    private lateinit var tz: TimeZone

    @Before fun utc() { tz = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("UTC")) }
    @After fun restore() { TimeZone.setDefault(tz) }

    // Reference values computed independently with Python's hmac over the same 10-minute step.
    private val secret = "JBSWY3DPEHPK3PXP"
    private val t = 1_700_000_000_000L

    @Test fun friendCodeMatchesReference() {
        assertEquals("958532", FriendCode.code(secret, t))
        assertEquals("269553", FriendCode.code(secret, t, -1))
    }

    @Test fun friendCodeAcceptsPreviousWindowOnly() {
        assertTrue(FriendCode.check(secret, "958532", t))
        assertTrue(FriendCode.check(secret, "269553", t))
        assertFalse(FriendCode.check(secret, "958532", t + 2 * 600_000L))
        assertFalse(FriendCode.check(secret, "12345", t))
    }

    @Test fun friendCodeIsSpentAfterOneUse() {
        Guard.spentCodes.clear()
        assertTrue(FriendCode.redeem(secret, "958532", t))
        assertFalse(FriendCode.redeem(secret, "958532", t))
    }

    @Test fun friendCodeIgnoresSpacingAndCase() {
        assertEquals(FriendCode.code(secret, t), FriendCode.code("jbsw y3dp ehpk 3pxp", t))
    }

    @Test fun newSecretsAreBase32() {
        val s = FriendCode.newSecret()
        assertEquals(16, s.length)
        assertTrue(s.all { it in "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567" })
    }

    private val mon2300 = 1_798_498_800_000L   // Monday 28 Dec 2026, 23:00 UTC
    private val sun2300 = 1_798_412_400_000L   // Sunday 27 Dec 2026, 23:00 UTC
    private val tue0600 = 1_798_524_000_000L   // Tuesday 29 Dec 2026, 06:00 UTC
    private val sat0600 = 1_798_264_800_000L   // Saturday 26 Dec 2026, 06:00 UTC

    @Test fun overnightScheduleWrapsPastMidnight() {
        val wind = Schedule("w", "Wind down", 22 * 60 + 30, 7 * 60, pkgs = setOf("x"))
        assertTrue(wind.active(mon2300))
        assertTrue(wind.active(tue0600))
        assertFalse(wind.active(tue0600 + 2 * 3_600_000L))
    }

    @Test fun weekdayScheduleSkipsWeekend() {
        val nights = Schedule("n", "Weeknights", 22 * 60, 7 * 60, days = 0b0011111, pkgs = setOf("x"))
        assertTrue(nights.active(mon2300))
        assertFalse(nights.active(sun2300))
        // Saturday 6 am belongs to Friday night, which is a weekday.
        assertTrue(nights.active(sat0600))
    }

    @Test fun scheduleWithoutAppsOrOffNeverHolds() {
        assertFalse(Schedule("a", "A", 0, 1439).active(mon2300))
        assertFalse(Schedule("b", "B", 0, 1439, pkgs = setOf("x"), on = false).active(mon2300))
    }

    @Test fun blockAndFocusWindows() {
        val b = Block(pkgs = setOf("x"), start = 1000, until = 2000)
        assertTrue(b.active(1500)); assertFalse(b.active(2000)); assertFalse(b.active(999))
        val f = Focus(1000, 2000)
        assertTrue(f.active(1999)); assertFalse(f.active(2001))
    }

    @Test fun settingsSurviveARoundTrip() {
        val s = Settings(
            rules = mapOf("com.instagram.android" to Rule("com.instagram.android", pauseSec = 15, note = "Guitar?", timeUp = TimeUp.Close, dailyMin = 45)),
            blocks = listOf(Block("b1", "detox", setOf("com.reddit.frontpage"), 10, 20, Unlock.Locked)),
            schedules = listOf(Schedule("s1", "Study", 960, 1140, 0b0111111, setOf("a", "b"), unlock = Unlock.Easy)),
            focus = Focus(1, 2, "Study", setOf("dialer")),
            lockWall = 2,
        )
        val back = Store.decode(Store.encode(s))
        assertEquals(s.rules, back.rules)
        assertEquals(s.blocks, back.blocks)
        assertEquals(s.schedules, back.schedules)
        assertEquals(s.focus, back.focus)
        assertEquals(2, back.lockWall)
    }

    @Test fun olderDataGetsDefaultSchedules() {
        val back = Store.decode("""{"theme":"Dark","home":[]}""")
        assertEquals(listOf("wind", "morn", "study"), back.schedules.map { it.id })
        assertTrue(back.schedules.none { it.on })
        assertNull(back.focus)
    }

    @Test fun ruleJsonDefaultsAreForgiving() {
        val r = RulesJson.rule(org.json.JSONObject("""{"pkg":"p"}"""))
        assertEquals(Rule("p"), r)
    }

    @Test fun scheduleLinesReadLikeTheDesign() {
        assertEquals("Every day · 10:30 pm – 7:00 am · 8 apps",
            scheduleLine(Schedule("w", "Wind down", 22 * 60 + 30, 7 * 60, pkgs = (1..8).map { "$it" }.toSet())))
        assertEquals("Mon–Fri · 7:00 – 8:30 am · 12 apps",
            scheduleLine(Schedule("m", "Slow mornings", 7 * 60, 8 * 60 + 30, 0b0011111, (1..12).map { "$it" }.toSet())))
        assertEquals("Mon–Sat · 4:00 – 7:00 pm · no apps yet", scheduleLine(Schedule("s", "Study", 16 * 60, 19 * 60, 0b0111111)))
    }

    @Test fun durationsEndInTheFuture() {
        val now = mon2300
        val d = blockDurations(now)
        assertEquals(6, d.size)
        assertTrue(d.all { it.until > now })
        assertEquals("Until midnight", d[2].label)
        assertEquals(now + 30 * 86_400_000L, d[5].until)
    }

    // ---------- Phase 3: wallpaper rotation ----------
    @Test fun rotationWalksInOrderAndWraps() {
        assertEquals(1, Rotation.next(0, 12, shuffle = false, pin = -1))
        assertEquals(0, Rotation.next(11, 12, shuffle = false, pin = -1))
        assertEquals(0, Rotation.next(-1, 12, shuffle = false, pin = -1))
    }

    @Test fun rotationShuffleNeverRepeatsAndPinWins() {
        val rnd = kotlin.random.Random(7)
        repeat(200) { assertTrue(Rotation.next(5, 12, shuffle = true, pin = -1, rnd = rnd).let { it != 5 && it in 0..11 }) }
        assertEquals(3, Rotation.next(5, 12, shuffle = true, pin = 3))
    }

    @Test fun rotationWaitsForTheUsersFirstPickAndOncePerDay() {
        val fresh = Settings()
        assertFalse(Rotation.dailyDue(fresh, 20261228))          // never overwrite a photo they set themselves
        val picked = fresh.copy(lockWall = 2, wallDay = 20261227)
        assertTrue(Rotation.dailyDue(picked, 20261228))
        assertFalse(Rotation.dailyDue(picked.copy(wallDay = 20261228), 20261228))
        assertFalse(Rotation.everyLockDue(picked))
        assertTrue(Rotation.everyLockDue(picked.copy(wallFreq = WallFreq.EveryLock)))
        assertFalse(Rotation.dailyDue(picked.copy(wallFreq = WallFreq.Off), 20261228))
    }

    @Test fun wallpaperSettingsSurviveARestart() {
        val s = Settings(lockWall = 9, wallFreq = WallFreq.EveryLock, wallTarget = WallTarget.Lock, wallPin = 9, wallShuffle = true, wallDay = 20261228)
        val back = Store.decode(Store.encode(s))
        assertEquals(listOf(9, 9, 20261228), listOf(back.lockWall, back.wallPin, back.wallDay))
        assertEquals(WallFreq.EveryLock, back.wallFreq); assertEquals(WallTarget.Lock, back.wallTarget); assertTrue(back.wallShuffle)
    }

    // ---------- widgets (Phase 3) ----------
    @Test fun bentoFillsGapsBesideSmallTiles() {
        val S = app.seraphic.data.WSize.S; val M = app.seraphic.data.WSize.M; val T = app.seraphic.data.WSize.Tiny
        val cells = app.seraphic.data.bento(listOf(M, S, T, T, S))
        assertEquals(listOf(app.seraphic.data.Cell(0, 0), app.seraphic.data.Cell(0, 2), app.seraphic.data.Cell(2, 2), app.seraphic.data.Cell(2, 3), app.seraphic.data.Cell(0, 4)), cells)
        assertEquals(6, app.seraphic.data.bentoRows(listOf(M, S, T, T, S), cells))
    }

    @Test fun habitStreakCountsBackFromToday() {
        assertEquals(3, app.seraphic.ui.PlanWidgets.streak(setOf(10L, 9L, 8L, 6L), 10L))
        assertEquals(2, app.seraphic.ui.PlanWidgets.streak(setOf(9L, 8L), 10L))
        assertEquals(0, app.seraphic.ui.PlanWidgets.streak(setOf(7L), 10L))
    }

    @Test fun underGoalStreakSkipsTodayAndEmptyDays() {
        val h = 3_600_000L
        assertEquals(2, app.seraphic.ui.WellWidgets.underGoalStreak(listOf(5 * h, 2 * h, 3 * h, 9 * h), 4 * h))
        assertEquals(0, app.seraphic.ui.WellWidgets.underGoalStreak(listOf(2 * h, 0L, 1 * h), 4 * h))
        assertEquals("2h 05", app.seraphic.ui.WellWidgets.hm(125 * 60_000L))
    }

    @Test fun widgetJsonRoundTrips() {
        val p = app.seraphic.data.Placed("ab12", "time.countdown", app.seraphic.data.WSize.M, app.seraphic.data.WStyle.Glass, mapOf("title" to "Goa", "at" to "1767225600000"), grid = 1)
        assertEquals(p, app.seraphic.data.WidgetsJson.get(app.seraphic.data.WidgetsJson.put(p)))
    }

    @Test fun sunriseInHyderabadIsEarlyMorning() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val now = 1798431060000L // 2026-12-28 09:41 IST
        val (rise, set) = app.seraphic.data.Sky.sun(now, 17.385, 78.487, ist)!!
        val c = java.util.Calendar.getInstance(ist)
        c.timeInMillis = rise; val rh = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        c.timeInMillis = set; val sh = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        assertTrue("sunrise $rh", rh in (6 * 60 + 30)..(6 * 60 + 55))
        assertTrue("sunset $sh", sh in (17 * 60 + 40)..(18 * 60 + 5))
    }

    @Test fun moonAndProgressAreSane() {
        val fullMoon = 1798075680000L // 2026-12-24 01:28 UTC, full moon
        val age = app.seraphic.data.Sky.moonAge(fullMoon)
        assertTrue("age $age", age in 13.0..16.5)
        assertTrue(app.seraphic.data.Sky.moonLit(age) > 0.9)
        val (d, w, y) = app.seraphic.data.Sky.progress(1798431060000L, TimeZone.getTimeZone("Asia/Kolkata"))
        assertTrue(d in 0.39f..0.42f); assertTrue(w in 0f..1f); assertTrue(y > 0.98f)
    }

    @Test fun passTimeReadsDateAndBoarding() {
        val tz = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val t = app.seraphic.ui.PassTime.parse("2027-01-04", "07:40", tz)!!
        org.junit.Assert.assertEquals(1799028600000L, t)
        org.junit.Assert.assertNull(app.seraphic.ui.PassTime.parse("", "07:40", tz))
        org.junit.Assert.assertNull(app.seraphic.ui.PassTime.parse("2027-13-40", "07:40", tz))
    }

    @Test fun peopleRoundTrip() {
        val list = listOf("Ammi" to "+911", "Ayaan Khan" to "+922")
        val cfg = mapOf("people" to app.seraphic.ui.EverydayWidgets.peopleCfg(list))
        org.junit.Assert.assertEquals(list, app.seraphic.ui.EverydayWidgets.people(cfg))
        org.junit.Assert.assertEquals("AK", app.seraphic.ui.EverydayWidgets.initials("Ayaan Khan"))
    }
}
