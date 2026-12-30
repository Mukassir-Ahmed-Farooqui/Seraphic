package app.seraphic

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserHandle
import app.seraphic.data.Store
import app.seraphic.sys.AppInfo
import app.seraphic.sys.AppUsage
import app.seraphic.sys.Apps
import app.seraphic.sys.Battery
import app.seraphic.sys.Cal
import app.seraphic.sys.CalEvent
import app.seraphic.sys.DailyUsage
import app.seraphic.sys.NextEvent
import app.seraphic.sys.Usage
import app.seraphic.sys.Wallpapers
import app.seraphic.sys.WeekUsage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class SeraphicApp : Application() {
    lateinit var store: Store; private set
    val apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val today = MutableStateFlow<List<AppUsage>>(emptyList())
    val week = MutableStateFlow<WeekUsage?>(null)
    /** Last two weeks, day by day, for the Wellbeing widgets. */
    val daily = MutableStateFlow(DailyUsage(emptyList(), emptyList(), null))
    val battery = MutableStateFlow(0)
    val next = MutableStateFlow<NextEvent?>(null)
    /** This month's calendar, for the Plan widgets. */
    val events = MutableStateFlow<List<CalEvent>>(emptyList())
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = Store(this)
        // Settings are tiny; reading them up front avoids a flash of onboarding on every cold start.
        runBlocking { store.load() }
        // Phase 1 users already picked distractions and the pause chip: give those apps their default rule once.
        val prefs = getSharedPreferences("migrations", MODE_PRIVATE)
        if (!prefs.getBoolean("rules_seeded", false)) {
            val s = store.state.value
            if (s.onboarded && "pause" in s.pauseChip) store.seedRules()
            prefs.edit().putBoolean("rules_seeded", true).apply()
        }
        refreshApps()
        Wallpapers.schedule(this)
        Wallpapers.listenForLock(this)
        getSystemService(LauncherApps::class.java).registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String?, u: UserHandle?) = refreshApps()
            override fun onPackageAdded(p: String?, u: UserHandle?) = refreshApps()
            override fun onPackageChanged(p: String?, u: UserHandle?) = refreshApps()
            override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refreshApps()
            override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refreshApps()
        })
    }

    fun refreshApps() { io.launch { apps.value = Apps.load(this@SeraphicApp) } }

    fun refreshLive() {
        io.launch {
            battery.value = Battery.level(this@SeraphicApp)
            next.value = Cal.next(this@SeraphicApp)
            val m = java.util.Calendar.getInstance().apply { set(java.util.Calendar.DAY_OF_MONTH, 1); set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0) }
            val from = m.timeInMillis; m.add(java.util.Calendar.MONTH, 1)
            events.value = Cal.events(this@SeraphicApp, from, m.timeInMillis)
            today.value = Usage.today(this@SeraphicApp)
            store.rollover()
            Wallpapers.checkDaily(this@SeraphicApp)
        }
    }

    fun refreshWeek() {
        io.launch {
            week.value = if (Usage.granted(this@SeraphicApp)) Usage.week(this@SeraphicApp) else null
            daily.value = Usage.daily(this@SeraphicApp)
        }
    }

    companion object {
        lateinit var instance: SeraphicApp; private set
    }
}

val Context.app: SeraphicApp get() = applicationContext as SeraphicApp
@Suppress("unused") private fun Intent.noop() = this
