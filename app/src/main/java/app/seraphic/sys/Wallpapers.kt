package app.seraphic.sys

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.seraphic.R
import app.seraphic.app
import app.seraphic.data.Rotation
import app.seraphic.data.Settings
import app.seraphic.data.Store
import app.seraphic.data.WallTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * The twelve bundled wallpapers (1080x2400, gold on black) and the rotation that moves through them.
 * Android doesn't let an app replace the lock screen itself, so we set the lock wallpaper and leave
 * the clock and notifications to the system.
 */
object Wallpapers {
    val names = listOf(
        "Eclipse", "Seraph", "Horizon", "Constellation", "Crescent", "Dawn",
        "Feather", "Grace", "Halo", "Ophanim", "Orrery", "Starfall",
    )
    // The first three keep their Phase 2 positions so a saved pick still points at the same picture.
    val res = listOf(
        R.drawable.lock_eclipse, R.drawable.lock_seraph, R.drawable.lock_horizon,
        R.drawable.lock_constellation, R.drawable.lock_crescent, R.drawable.lock_dawn,
        R.drawable.lock_feather, R.drawable.lock_grace, R.drawable.lock_halo,
        R.drawable.lock_ophanim, R.drawable.lock_orrery, R.drawable.lock_starfall,
    )
    val count get() = res.size

    private val lock = Mutex()
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun decode(ctx: Context, index: Int, sample: Int = 1): Bitmap? = runCatching {
        BitmapFactory.decodeResource(ctx.resources, res[index], BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private fun flags(t: WallTarget) = when (t) {
        WallTarget.Lock -> WallpaperManager.FLAG_LOCK
        WallTarget.Home -> WallpaperManager.FLAG_SYSTEM
        WallTarget.Both -> WallpaperManager.FLAG_LOCK or WallpaperManager.FLAG_SYSTEM
    }

    /** Puts wallpaper [index] on [target]. Returns false when the phone refuses it. */
    suspend fun apply(ctx: Context, index: Int, target: WallTarget): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val bmp = decode(ctx, index) ?: return@runCatching false
                WallpaperManager.getInstance(ctx).setBitmap(bmp, null, true, flags(target)) != 0
            }.getOrDefault(false)
        }
    }

    /** Moves to the next wallpaper and records it, if the rotation settings allow. */
    suspend fun rotate(ctx: Context): Boolean {
        val store = ctx.app.store
        val s: Settings = store.state.value
        val n = Rotation.next(s.lockWall, count, s.wallShuffle, s.wallPin)
        if (n < 0) return false
        // A pinned favourite already on screen needs no work.
        val ok = if (n == s.lockWall && s.wallPin >= 0) true else apply(ctx, n, s.wallTarget)
        if (ok) store.update { it.copy(lockWall = n, wallDay = Store.today()) }
        return ok
    }

    /** Called on home resume and from the worker: rotates once on the first check of a new day. */
    fun checkDaily(ctx: Context) {
        if (Rotation.dailyDue(ctx.app.store.state.value, Store.today())) io.launch { rotate(ctx) }
    }

    /** Daily changes run from WorkManager; it checks every few hours and rotates once per day. */
    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<RotateWorker>(4, TimeUnit.HOURS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("wall-rotate", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /**
     * Every-lock changes listen for the screen turning off, which Android only delivers to receivers
     * registered at runtime. The accessibility service keeps the process alive, so this stays registered.
     */
    fun listenForLock(ctx: Context) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (Rotation.everyLockDue(c.app.store.state.value)) io.launch { rotate(c) }
            }
        }
        ContextCompat.registerReceiver(ctx, r, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}

class RotateWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val s = applicationContext.app.store.state.value
        if (Rotation.dailyDue(s, Store.today())) Wallpapers.rotate(applicationContext)
        return Result.success()
    }
}
