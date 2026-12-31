package app.seraphic.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.seraphic.data.WFamily
import app.seraphic.data.WSize
import app.seraphic.sys.Apps
import app.seraphic.sys.MediaNow
import app.seraphic.sys.Perms

/** Media & device family (w07): now playing, mini player, battery, steps and quick toggles. */
object MediaWidgets {
    private val artFallback = Brush.linearGradient(listOf(Color(0xFF3B2F4A), Color(0xFFB86B4B), Color(0xFFE8C08A)))

    @Composable private fun Art(m: MediaNow?, size: Dp, radius: Dp) {
        Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(artFallback)) {
            m?.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }

    private fun openPlayer(w: W, ctx: Context) {
        val m = w.d.media
        if (m != null) ctx.packageManager.getLaunchIntentForPackage(m.pkg)?.let { Apps.safeStart(ctx, it) }
        else if (!w.d.notifOk) Apps.safeStart(ctx, Perms.notificationIntent())
    }

    @Composable private fun Controls(m: MediaNow?, big: Boolean) {
        val c = S
        val t = m?.controller?.transportControls
        val playing = m?.playing == true
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Ico(I.prev, Modifier.tap(scaleTo = 0.85f) { t?.skipToPrevious() }, size = 20.dp, tint = if (big) c.text else c.muted)
            if (big) Box(Modifier.size(40.dp).clip(CircleShape).background(c.text).tap(scaleTo = 0.9f) { if (playing) t?.pause() else t?.play() }, contentAlignment = Alignment.Center) {
                Ico(if (playing) I.pause else I.play, size = 18.dp, tint = c.bg)
            } else Ico(if (playing) I.pause else I.play, Modifier.tap(scaleTo = 0.85f) { if (playing) t?.pause() else t?.play() }, size = 20.dp)
            Ico(I.next, Modifier.tap(scaleTo = 0.85f) { t?.skipToNext() }, size = 20.dp, tint = if (big) c.text else c.muted)
        }
    }

    // ---- 27 Now playing
    private val now = WKind("media.now", "Now playing", WFamily.Media, listOf(WSize.M), onTap = ::openPlayer) { w ->
        val d = w.d; val c = S; val m = d.media
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Art(m, 136.dp, 20.dp)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ico(I.play, size = 12.dp, tint = c.muted); Txt(m?.app ?: "Music", T.xs, color = c.muted, maxLines = 1)
                }
                Txt(m?.title ?: "Nothing playing", T.serif(24f, 1.05f), Modifier.padding(top = 8.dp), color = if (m == null) c.muted else c.text, maxLines = 2)
                Txt(m?.artist ?: if (d.notifOk) "Play something and it shows here" else "Tap to allow notification access", T.xs, Modifier.padding(top = 4.dp), color = c.muted, maxLines = 1)
                Spacer(Modifier.weight(1f))
                val frac = if (m != null && m.duration > 0) (m.position.toFloat() / m.duration).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.s3)) { Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(c.halo)) }
                Box(Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp)) { Controls(m, true) }
            }
        }
    }

    // ---- 28 Mini player
    private val mini = WKind("media.mini", "Mini player", WFamily.Media, listOf(WSize.Wide), onTap = ::openPlayer) { w ->
        val d = w.d; val c = S; val m = d.media
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(m, 48.dp, 12.dp)
            Column(Modifier.weight(1f)) {
                Txt(m?.title ?: "Nothing playing", T.small, maxLines = 1, color = if (m == null) c.muted else c.text)
                Txt(m?.artist ?: if (d.notifOk) "Music shows here" else "Tap to allow access", T.xs, color = c.muted, maxLines = 1)
            }
            Box(Modifier.size(width = 110.dp, height = 24.dp)) { Controls(m, false) }
        }
    }

    // ---- 29 Battery
    private val battery = WKind("device.battery", "Battery", WFamily.Media, listOf(WSize.S)) { w ->
        val c = S; val ctx = LocalContext.current
        val st = remember(w.d.battery, w.d.now / 60_000) { ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
        val charging = st?.getIntExtra(BatteryManager.EXTRA_STATUS, -1).let { it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL }
        val temp = (st?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
        val left = if (charging && Build.VERSION.SDK_INT >= 28) ctx.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() ?: -1L else -1L
        Box(Modifier.fillMaxSize()) {
            Column {
                Eyebrow("Battery")
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Txt("${w.d.battery}", T.serif(54f, 0.95f)); Txt("%", T.serif(22f), Modifier.padding(bottom = 6.dp), color = c.muted)
                }
                Txt(when { left > 0 -> "Full in ${WellWidgets.hm(left)}"; charging -> "Charging"; else -> "On battery" }, T.xs, Modifier.padding(top = 6.dp), color = if (charging) c.ok else c.muted)
            }
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { Ico(I.battery, size = 12.dp, tint = c.muted); Txt("Phone", T.xs, color = c.muted) }
                if (temp > 0) Txt("$temp°C", T.xs, color = c.faint)
            }
        }
    }

    // ---- 30 Steps
    private val steps = WKind("device.steps", "Steps", WFamily.Media, listOf(WSize.S), onTap = { w, _ -> if (!w.d.stepsOk) w.d.onAsk("steps") }) { w ->
        val c = S; val d = w.d
        val goal = w.cfg["goal"]?.toIntOrNull() ?: 10_000
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Eyebrow("Steps", Modifier.fillMaxWidth())
            HaloRing(96.dp, (d.steps ?: 0).toFloat() / goal, 3f, Modifier.padding(top = 8.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt(d.steps?.let { "%,d".format(it) } ?: "—", T.serif(24f, 1f))
                    Txt("of ${goal / 1000}k", T.xs, color = c.muted)
                }
            }
            Txt(if (!d.stepsOk) "Tap to allow Physical activity" else "Counted on this phone", T.xs, Modifier.padding(top = 6.dp), color = c.faint, align = TextAlign.Center)
        }
    }

    // ---- 31 Quick toggles
    private fun torchId(cm: CameraManager) = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }

    private val toggles = WKind("device.toggles", "Quick toggles", WFamily.Media, listOf(WSize.Wide)) { w ->
        val c = S; val ctx = LocalContext.current; val d = w.d
        var torch by remember { mutableStateOf(false) }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        var dnd by remember(d.now / 10_000) { mutableStateOf(nm?.currentInterruptionFilter?.let { it > NotificationManager.INTERRUPTION_FILTER_ALL } == true) }
        val items: List<Triple<ImageVector, Boolean, () -> Unit>> = listOf(
            Triple(I.zap, torch) {
                runCatching { val cm = ctx.getSystemService(CameraManager::class.java) ?: return@runCatching; torchId(cm)?.let { cm.setTorchMode(it, !torch); torch = !torch } }
            },
            Triple(I.belloff, dnd) {
                if (nm?.isNotificationPolicyAccessGranted == true) {
                    nm.setInterruptionFilter(if (dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY); dnd = !dnd
                } else Apps.safeStart(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            },
            Triple(I.moon, c.isLight.not()) { d.onToggleTheme() },
            Triple(I.globe, false) { Apps.safeStart(ctx, if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(Settings.ACTION_WIFI_SETTINGS)) },
            Triple(I.camera, false) { Apps.safeStart(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) },
            Triple(I.qr, false) {
                val lens = ctx.packageManager.getLaunchIntentForPackage("com.google.ar.lens")
                Apps.safeStart(ctx, lens ?: Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            },
        )
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (ic, on, act) ->
                Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) c.halo else c.s2).tap(scaleTo = 0.88f, onClick = act), contentAlignment = Alignment.Center) {
                    Ico(ic, size = 18.dp, tint = if (on) c.onHalo else c.text)
                }
            }
        }
    }

    val kinds = listOf(now, mini, battery, steps, toggles)
}
