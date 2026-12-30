package app.seraphic.sys

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.role.RoleManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale

data class AppInfo(val key: String, val pkg: String, val label: String, val user: UserHandle?)

object Apps {
    fun load(ctx: Context): List<AppInfo> {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val out = ArrayList<AppInfo>()
        val users = runCatching { la.profiles }.getOrDefault(listOf(Process.myUserHandle()))
        for (u in users) {
            for (a in runCatching { la.getActivityList(null, u) }.getOrDefault(emptyList())) {
                val pkg = a.applicationInfo.packageName
                if (pkg == ctx.packageName) continue
                val key = pkg + "/" + a.componentName.className + if (u != Process.myUserHandle()) "#${u.hashCode()}" else ""
                out += AppInfo(key, pkg, a.label?.toString()?.trim().orEmpty().ifEmpty { pkg }, u)
            }
        }
        return out.distinctBy { it.key }.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    fun launch(ctx: Context, app: AppInfo) {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val cls = app.key.substringAfter('/').substringBefore('#')
        runCatching {
            la.startMainActivity(ComponentName(app.pkg, cls), app.user ?: Process.myUserHandle(), null, null)
        }.onFailure {
            ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let { i ->
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); runCatching { ctx.startActivity(i) }
            }
        }
    }

    fun appInfo(ctx: Context, pkg: String) = safeStart(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
    @Suppress("DEPRECATION")
    fun uninstall(ctx: Context, pkg: String) = safeStart(ctx, Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:$pkg")))
    fun dialer(ctx: Context) = safeStart(ctx, Intent(Intent.ACTION_DIAL))
    fun camera(ctx: Context) = safeStart(ctx, Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    fun call(ctx: Context, number: String) = safeStart(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
    fun sms(ctx: Context, number: String) = safeStart(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")))
    fun web(ctx: Context, q: String) = safeStart(ctx, Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, q))
        .let { if (!it) safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))) else true }

    fun safeStart(ctx: Context, i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: ActivityNotFoundException) { false } catch (e: SecurityException) { false }
}

data class AppUsage(val pkg: String, val ms: Long, val opens: Int)
data class WeekUsage(val dailyAvgMs: Long, val dailyUnlocks: Int, val perApp: List<AppUsage>)

/** Day-by-day screen time and unlocks, oldest first, today last. */
data class DailyUsage(val ms: List<Long>, val unlocks: List<Int>, val firstUnlockToday: Long?)

object Usage {
    fun granted(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun startOfToday(): Long = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    /** Foreground time and opens per package from raw events (accurate, unlike queryUsageStats buckets). */
    fun range(ctx: Context, from: Long, to: Long, exclude: Set<String> = emptySet()): Pair<List<AppUsage>, Int> {
        if (!granted(ctx)) return emptyList<AppUsage>() to 0
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val ev = runCatching { usm.queryEvents(from, to) }.getOrNull() ?: return emptyList<AppUsage>() to 0
        val time = HashMap<String, Long>(); val opens = HashMap<String, Int>()
        var curPkg: String? = null; var curStart = 0L; var unlocks = 0
        val e = UsageEvents.Event()
        val home = homePackages(ctx) + ctx.packageName + exclude
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (curPkg != null && curPkg != e.packageName) time[curPkg!!] = (time[curPkg!!] ?: 0) + (e.timeStamp - curStart)
                    if (curPkg != e.packageName) {
                        if (e.packageName !in home) opens[e.packageName] = (opens[e.packageName] ?: 0) + 1
                        curPkg = e.packageName; curStart = e.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    if (curPkg != null && (e.eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE || curPkg == e.packageName)) {
                        time[curPkg!!] = (time[curPkg!!] ?: 0) + (e.timeStamp - curStart); curPkg = null
                    }
                }
                UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
            }
        }
        if (curPkg != null) time[curPkg!!] = (time[curPkg!!] ?: 0) + (to - curStart).coerceAtMost(30 * 60_000L)
        val list = time.filterKeys { it !in home }.map { (p, ms) -> AppUsage(p, ms, opens[p] ?: 0) }.sortedByDescending { it.ms }
        return list to unlocks
    }

    fun today(ctx: Context): List<AppUsage> = range(ctx, startOfToday(), System.currentTimeMillis()).first
    fun todayTotal(ctx: Context): Long = today(ctx).sumOf { it.ms }

    fun week(ctx: Context): WeekUsage {
        val now = System.currentTimeMillis(); val from = startOfToday() - 6 * 86_400_000L
        val days = ((now - from) / 86_400_000.0).coerceAtLeast(1.0)
        val (l, unlocks) = range(ctx, from, now)
        return WeekUsage((l.sumOf { it.ms } / days).toLong(), (unlocks / days).toInt(), l.map { it.copy(ms = (it.ms / days).toLong()) })
    }

    /** Screen time and unlocks for each of the last [days] days, oldest first; today runs up to now. */
    fun daily(ctx: Context, days: Int = 14): DailyUsage {
        if (!granted(ctx)) return DailyUsage(emptyList(), emptyList(), null)
        val today = startOfToday(); val now = System.currentTimeMillis()
        val ms = ArrayList<Long>(); val un = ArrayList<Int>()
        for (i in days - 1 downTo 0) {
            val from = Calendar.getInstance().apply { timeInMillis = today; add(Calendar.DAY_OF_YEAR, -i) }.timeInMillis
            val to = if (i == 0) now else Calendar.getInstance().apply { timeInMillis = from; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
            val (l, u) = range(ctx, from, to); ms += l.sumOf { it.ms }; un += u
        }
        return DailyUsage(ms, un, firstUnlock(ctx, today, now))
    }

    private fun firstUnlock(ctx: Context, from: Long, to: Long): Long? {
        val ev = runCatching { ctx.getSystemService(UsageStatsManager::class.java).queryEvents(from, to) }.getOrNull() ?: return null
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) { ev.getNextEvent(e); if (e.eventType == UsageEvents.Event.KEYGUARD_HIDDEN) return e.timeStamp }
        return null
    }

    fun homePackages(ctx: Context): Set<String> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.queryIntentActivities(i, 0).map { it.activityInfo.packageName }.toSet() + "com.android.systemui"
    }

    fun fmt(ms: Long): String {
        val m = ms / 60_000; val h = m / 60
        return if (h > 0) "${h}h ${m % 60}m" else "${m}m"
    }
}

object Perms {
    fun isHome(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = ctx.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) return rm.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == ctx.packageName
    }
    fun homeIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)
        else Intent(Settings.ACTION_HOME_SETTINGS)

    fun usageIntent(ctx: Context) = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
        if (Build.VERSION.SDK_INT >= 29) data = Uri.parse("package:${ctx.packageName}")
    }

    fun accessibility(ctx: Context): Boolean {
        val s = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(ctx, SeraphicAccessibilityService::class.java).flattenToString()
        return s.split(':').any { it.equals(me, true) }
    }
    fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun notifications(ctx: Context): Boolean {
        val s = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        return s.contains(ctx.packageName)
    }
    fun notificationIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun calendar(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    fun contacts(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
}

object Battery {
    fun level(ctx: Context): Int = ctx.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 0
}

data class NextEvent(val title: String, val begin: Long)

data class CalEvent(val id: Long, val title: String, val begin: Long, val end: Long, val location: String, val allDay: Boolean)

object Cal {
    /** Event instances overlapping [from, to), all-day ones included, earliest first. */
    @SuppressLint("MissingPermission")
    fun events(ctx: Context, from: Long, to: Long, limit: Int = 200): List<CalEvent> {
        if (!Perms.calendar(ctx)) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, from); android.content.ContentUris.appendId(it, to)
        }.build()
        return runCatching {
            ctx.contentResolver.query(
                uri, arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.ALL_DAY),
                null, null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                val out = ArrayList<CalEvent>()
                while (c.moveToNext() && out.size < limit) out += CalEvent(c.getLong(0), c.getString(1) ?: "Event", c.getLong(2), c.getLong(3), c.getString(4) ?: "", c.getInt(5) == 1)
                out
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun next(ctx: Context): NextEvent? {
        if (!Perms.calendar(ctx)) return null
        val now = System.currentTimeMillis()
        val end = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59) }.timeInMillis
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, now); android.content.ContentUris.appendId(it, end)
        }.build()
        return runCatching {
            ctx.contentResolver.query(
                uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
                "${CalendarContract.Instances.ALL_DAY} = 0 AND ${CalendarContract.Instances.BEGIN} >= ?", arrayOf(now.toString()),
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c -> if (c.moveToFirst()) NextEvent(c.getString(0) ?: "Event", c.getLong(1)) else null }
        }.getOrNull()
    }
}

data class Contact(val name: String, val number: String, val type: String)

object Contacts {
    @SuppressLint("MissingPermission")
    fun search(ctx: Context, q: String, limit: Int = 3): List<Contact> {
        if (!Perms.contacts(ctx) || q.isBlank()) return emptyList()
        return runCatching {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.TYPE),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$q%"),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { c ->
                val out = ArrayList<Contact>()
                while (c.moveToNext() && out.size < limit * 3) {
                    val t = ContactsContract.CommonDataKinds.Phone.getTypeLabel(ctx.resources, c.getInt(2), "").toString()
                    out += Contact(c.getString(0) ?: "", c.getString(1) ?: "", t)
                }
                out.distinctBy { it.name }.sortedBy { if (it.name.startsWith(q, true)) 0 else 1 }.take(limit)
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }
}
