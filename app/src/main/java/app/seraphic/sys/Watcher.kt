package app.seraphic.sys

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.seraphic.app
import app.seraphic.ui.InterceptActivity
import app.seraphic.ui.Mode
import app.seraphic.ui.SessionPill
import app.seraphic.ui.SeraphicTheme
import kotlin.math.abs

/**
 * The pause engine. Watches which app comes to the front (window-state events only), and inside apps with a
 * rule, the scroll rhythm (never the content) and whether a Shorts/Reels player is on screen.
 */
class SeraphicAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val worker = HandlerThread("guard").apply { start() }
    private val bg = Handler(worker.looper)
    private var front: String? = null
    private var lastShown = 0L to ""

    // scroll check
    private var runStart = 0L; private var lastScroll = 0L; private var scrolledPx = 0f; private var scrollPkg = ""
    // shorts
    private var lastShortsCheck = 0L

    override fun onServiceConnected() {
        instance = this
        main.post(tick)
    }

    override fun onDestroy() {
        instance = null; hidePill(); main.removeCallbacksAndMessages(null); worker.quitSafely(); super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        e ?: return
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg == packageName || pkg.startsWith("com.android.systemui")) return
                if (Guard.exempt(this, pkg) && pkg != front) { front = pkg; hidePill(); return }
                if (pkg != front) { front = pkg; resetScroll(); onFront(pkg) }
                checkShorts(pkg)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> if (pkg == front) checkShorts(pkg)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> if (pkg == front) onScroll(pkg, e)
        }
    }

    private fun onFront(pkg: String) {
        val s = app.store.state.value
        bg.post {
            val hold = Guard.decide(this, s, pkg)
            main.post {
                if (front != pkg) return@post
                if (hold == null) { if ((Guard.sessions[pkg] ?: 0) > System.currentTimeMillis()) showPill(pkg) else hidePill(); return@post }
                hidePill()
                val mode = when (hold) {
                    is Hold.Pause -> Mode.Pause
                    is Hold.Budget -> Mode.Budget
                    is Hold.Blocked, is Hold.Scheduled, is Hold.Focusing -> Mode.Blocked
                }
                open(mode, pkg)
            }
        }
    }

    /** A session was started or extended from the intercept window: show the pill if that app is still in front. */
    fun sessionChanged(pkg: String) {
        main.post { if (front == pkg && (Guard.sessions[pkg] ?: 0) > System.currentTimeMillis()) showPill(pkg) }
    }

    private fun open(mode: Mode, pkg: String) {
        val now = System.currentTimeMillis()
        if (lastShown.second == "$mode$pkg" && now - lastShown.first < 1500) return
        lastShown = now to "$mode$pkg"
        startActivity(InterceptActivity.intent(this, mode, pkg))
    }

    // ---------------- session pill + time up
    private val tick = object : Runnable {
        override fun run() {
            val pkg = front
            val now = System.currentTimeMillis()
            if (pkg != null) {
                val end = Guard.sessions[pkg]
                if (end != null) {
                    pillLeft.longValue = (end - now).coerceAtLeast(0)
                    if (end <= now && pkg !in Guard.timeUpShown) {
                        Guard.timeUpShown.add(pkg); hidePill(); open(Mode.TimeUp, pkg)
                    }
                }
            }
            main.postDelayed(this, 1000)
        }
    }

    private var pill: ComposeView? = null
    private var pillOwner: OverlayOwner? = null
    private val pillLeft = mutableLongStateOf(0L)
    private val pillTotal = mutableLongStateOf(1L)
    private val pillLight = mutableStateOf(false)

    @SuppressLint("ClickableViewAccessibility")
    private fun showPill(pkg: String) {
        val end = Guard.sessions[pkg] ?: return
        pillLeft.longValue = end - System.currentTimeMillis()
        pillTotal.longValue = maxOf(pillLeft.longValue, Guard.sessionLength[pkg] ?: pillLeft.longValue)
        if (pill != null) return
        val wm = getSystemService(WindowManager::class.java)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = (100 * resources.displayMetrics.density).toInt() }
        val owner = OverlayOwner().also { it.start() }
        val v = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner); setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                SeraphicTheme(false) {
                    SessionPill(pillLeft.longValue, pillTotal.longValue,
                        onDrag = { dx, dy -> lp.x += dx.toInt(); lp.y += dy.toInt(); runCatching { wm.updateViewLayout(this, lp) } },
                        onTap = { front?.let { Guard.endSession(it) }; hidePill(); Guard.goHome(this@SeraphicAccessibilityService) },
                    )
                }
            }
        }
        runCatching { wm.addView(v, lp); pill = v; pillOwner = owner }
    }

    private fun hidePill() {
        pill?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        pillOwner?.stop(); pill = null; pillOwner = null
    }

    // ---------------- scroll check (rhythm only)
    private fun resetScroll() { runStart = 0; lastScroll = 0; scrolledPx = 0f; scrollPkg = "" }

    private fun onScroll(pkg: String, e: AccessibilityEvent) {
        val rule = app.store.state.value.rules[pkg] ?: return
        if (!rule.scrollCheck) return
        val now = System.currentTimeMillis()
        if (pkg != scrollPkg || now - lastScroll > 20_000) { runStart = now; scrolledPx = 0f; scrollPkg = pkg }
        lastScroll = now
        val dy = if (Build.VERSION.SDK_INT >= 28) abs(e.scrollDeltaY).toFloat() else 0f
        scrolledPx += if (dy > 0) dy else resources.displayMetrics.heightPixels * 0.6f
        if (now - runStart >= SCROLL_RUN_MS && (Guard.scrollSnooze[pkg] ?: 0) < now) {
            val meters = scrolledPx / resources.displayMetrics.ydpi * 0.0254f
            Guard.scrollSnooze[pkg] = now + 2 * 60_000
            lastScrollMeters = meters.toInt().coerceAtLeast(1); lastScrollMinutes = ((now - runStart) / 60_000).toInt()
            open(Mode.Doomscroll, pkg); runStart = now; scrolledPx = 0f
        }
    }

    // ---------------- Shorts / Reels
    private fun checkShorts(pkg: String) {
        val ids = SHORTS_IDS[pkg] ?: return
        val rule = app.store.state.value.rules[pkg] ?: return
        if (!rule.blockShorts) return
        val now = System.currentTimeMillis()
        if (now - lastShortsCheck < 700) return
        lastShortsCheck = now
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        val hit = ids.any { id -> runCatching { root.findAccessibilityNodeInfosByViewId("$pkg:id/$id") }.getOrNull()?.any { it.isVisibleToUser } == true }
        if (hit) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            app.store.recordShorts()
            open(Mode.Shorts, pkg)
        }
    }

    companion object {
        @Volatile var instance: SeraphicAccessibilityService? = null
        const val SCROLL_RUN_MS = 8 * 60_000L
        var lastScrollMeters = 0; var lastScrollMinutes = 0
        /** View ids of the vertical short-video players. Only presence is checked; nothing is read. */
        val SHORTS_IDS = mapOf(
            "com.google.android.youtube" to listOf("reel_recycler", "reel_watch_player", "reel_player_page_container"),
            "com.instagram.android" to listOf("clips_viewer_view_pager", "clips_video_container", "clips_viewer_fragment_container"),
            "com.facebook.katana" to listOf("reels_viewer_container"),
            "com.snapchat.android" to listOf("spotlight_container"),
        )
    }
}

/** Minimal lifecycle for a ComposeView living in a service-owned window. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val reg = LifecycleRegistry(this)
    private val ssc = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = reg
    override val savedStateRegistry: SavedStateRegistry get() = ssc.savedStateRegistry
    fun start() { ssc.performRestore(null); reg.currentState = Lifecycle.State.RESUMED }
    fun stop() { reg.currentState = Lifecycle.State.DESTROYED }
}

/** Notices when you tap a notification, so a DM can skip the pause. The filter itself arrives in Phase 4. */
class SeraphicNotificationListener : NotificationListenerService() {
    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn != null && reason == REASON_CLICK) Guard.fromNotif[sbn.packageName] = System.currentTimeMillis()
    }
}

