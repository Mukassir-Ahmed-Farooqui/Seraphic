package app.seraphic.sys

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar

/** One city's weather from Open-Meteo. Temperatures in °C. */
data class Wx(
    val city: String, val temp: Int, val code: Int, val isDay: Boolean, val hi: Int, val lo: Int, val humidity: Int, val uv: Int, val aqi: Int?,
    /** Next six hours from now: hour label (0-23), code, temp. */
    val hours: List<Triple<Int, Int, Int>>,
    /** Five days: weekday (Calendar.DAY_OF_WEEK), code, lo, hi. */
    val days: List<WxDay>,
    val at: Long,
)
data class WxDay(val dow: Int, val code: Int, val lo: Int, val hi: Int)

data class Quote(val symbol: String, val price: Double, val changePct: Double, val at: Long)

data class MediaNow(
    val app: String, val pkg: String, val title: String, val artist: String, val art: Bitmap?, val playing: Boolean,
    val position: Long, val duration: Long, val controller: MediaController?,
)

data class DayPhoto(val bitmap: Bitmap, val caption: String)

/** Network and device data the widgets read: weather, quotes, media, steps and a photo. Kept small and cached. */
object Feeds {
    val weather = MutableStateFlow<Map<String, Wx>>(emptyMap())
    val quotes = MutableStateFlow<Map<String, Quote>>(emptyMap())
    val media = MutableStateFlow<MediaNow?>(null)
    val steps = MutableStateFlow<Int?>(null)
    val photo = MutableStateFlow<DayPhoto?>(null)

    private val geo = HashMap<String, Triple<Double, Double, String>>()

    fun get(url: String): JSONObject? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 Seraphic")
        c.inputStream.bufferedReader().use { JSONObject(it.readText()) }.also { c.disconnect() }
    }.getOrNull()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Refreshes weather for [city] when it is older than 30 minutes. */
    fun loadWeather(city: String) {
        val key = city.trim().lowercase(); if (key.isEmpty()) return
        val old = weather.value[key]
        if (old != null && System.currentTimeMillis() - old.at < 30 * 60_000L) return
        val g = geo[key] ?: get("https://geocoding-api.open-meteo.com/v1/search?name=${enc(city.trim())}&count=1")
            ?.optJSONArray("results")?.optJSONObject(0)?.let { Triple(it.getDouble("latitude"), it.getDouble("longitude"), it.getString("name")) }
            ?.also { geo[key] = it } ?: return
        val f = get("https://api.open-meteo.com/v1/forecast?latitude=${g.first}&longitude=${g.second}" +
            "&current=temperature_2m,weather_code,relative_humidity_2m,uv_index,is_day&hourly=temperature_2m,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=5") ?: return
        val aqi = get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${g.first}&longitude=${g.second}&current=us_aqi")
            ?.optJSONObject("current")?.optInt("us_aqi", -1)?.takeIf { it >= 0 }
        runCatching {
            val cur = f.getJSONObject("current"); val h = f.getJSONObject("hourly"); val d = f.getJSONObject("daily")
            val nowIso = cur.getString("time").take(13)
            val ht = h.getJSONArray("time"); val htemp = h.getJSONArray("temperature_2m"); val hcode = h.getJSONArray("weather_code")
            var start = 0; for (i in 0 until ht.length()) if (ht.getString(i).take(13) == nowIso) { start = i; break }
            val hours = (start until minOf(start + 6, ht.length())).map { i -> Triple(ht.getString(i).substring(11, 13).toInt(), hcode.getInt(i), Math.round(htemp.getDouble(i)).toInt()) }
            val dt = d.getJSONArray("time")
            val days = (0 until dt.length()).map { i ->
                val p = dt.getString(i).split("-").map { it.toInt() }
                val dow = Calendar.getInstance().apply { set(p[0], p[1] - 1, p[2]) }.get(Calendar.DAY_OF_WEEK)
                WxDay(dow, d.getJSONArray("weather_code").getInt(i), Math.round(d.getJSONArray("temperature_2m_min").getDouble(i)).toInt(), Math.round(d.getJSONArray("temperature_2m_max").getDouble(i)).toInt())
            }
            val wx = Wx(g.third, Math.round(cur.getDouble("temperature_2m")).toInt(), cur.getInt("weather_code"), cur.optInt("is_day", 1) == 1,
                days.firstOrNull()?.hi ?: 0, days.firstOrNull()?.lo ?: 0, cur.optInt("relative_humidity_2m"), Math.round(cur.optDouble("uv_index", 0.0)).toInt(), aqi,
                hours, days, System.currentTimeMillis())
            weather.value = weather.value + (key to wx)
        }
    }

    /** Refreshes Yahoo Finance quotes older than 10 minutes. */
    fun loadQuotes(symbols: List<String>) {
        val out = HashMap(quotes.value)
        symbols.map { it.trim() }.filter { it.isNotEmpty() }.forEach { s ->
            val old = out[s]
            if (old != null && System.currentTimeMillis() - old.at < 10 * 60_000L) return@forEach
            val m = get("https://query1.finance.yahoo.com/v8/finance/chart/${enc(s)}?range=1d&interval=1d")
                ?.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)?.optJSONObject("meta") ?: return@forEach
            val price = m.optDouble("regularMarketPrice", Double.NaN)
            val prev = m.optDouble("chartPreviousClose", m.optDouble("previousClose", Double.NaN))
            if (!price.isNaN()) out[s] = Quote(s, price, if (prev.isNaN() || prev == 0.0) 0.0 else (price - prev) / prev * 100, System.currentTimeMillis())
        }
        quotes.value = out
    }

    // ---- media sessions (needs notification access)
    private var msm: MediaSessionManager? = null
    private var active: MediaController? = null
    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) { publish() }
        override fun onPlaybackStateChanged(state: PlaybackState?) { publish() }
        override fun onSessionDestroyed() { active = null; media.value = null }
    }
    private lateinit var appCtx: Context

    private var listening = false
    fun startMedia(ctx: Context) {
        appCtx = ctx.applicationContext
        if (!Perms.notifications(ctx)) { media.value = null; return }
        val m = msm ?: ctx.getSystemService(MediaSessionManager::class.java).also { msm = it } ?: return
        val comp = ComponentName(ctx, SeraphicNotificationListener::class.java)
        runCatching {
            if (!listening) { m.addOnActiveSessionsChangedListener({ list -> pick(list ?: emptyList()) }, comp); listening = true }
            pick(m.getActiveSessions(comp))
        }
    }

    private fun pick(list: List<MediaController>) {
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (best?.sessionToken != active?.sessionToken) {
            active?.unregisterCallback(cb); active = best; best?.registerCallback(cb)
        }
        publish()
    }

    private fun publish() {
        val c = active ?: run { media.value = null; return }
        val md = c.metadata ?: run { media.value = null; return }
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) { media.value = null; return }
        val label = runCatching { appCtx.packageManager.getApplicationLabel(appCtx.packageManager.getApplicationInfo(c.packageName, 0)).toString() }.getOrDefault(c.packageName)
        val st = c.playbackState
        media.value = MediaNow(
            label, c.packageName, title,
            md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART),
            st?.state == PlaybackState.STATE_PLAYING, st?.position ?: 0, md.getLong(MediaMetadata.METADATA_KEY_DURATION), c,
        )
    }

    // ---- steps (TYPE_STEP_COUNTER counts since boot; we keep today's starting value)
    fun stepsGranted(ctx: Context) = Build.VERSION.SDK_INT < 29 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun loadSteps(ctx: Context) {
        if (!stepsGranted(ctx)) { steps.value = null; return }
        val sm = ctx.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        sm.registerListener(object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                sm.unregisterListener(this)
                val total = e.values[0].toLong()
                val p = ctx.getSharedPreferences("steps", Context.MODE_PRIVATE)
                val day = app.seraphic.data.Store.today()
                var base = p.getLong("base", -1); val baseDay = p.getInt("day", 0)
                if (baseDay != day || base < 0 || total < base) { base = if (baseDay == day && total < base) 0 else total; p.edit().putLong("base", base).putInt("day", day).apply() }
                steps.value = (total - base).toInt()
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    // ---- photo: one taken on this day in an earlier year, else a recent one
    fun photosGranted(ctx: Context) = ContextCompat.checkSelfPermission(
        ctx, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED

    fun loadPhoto(ctx: Context) {
        if (!photosGranted(ctx) || photo.value != null) return
        runCatching {
            val today = Calendar.getInstance()
            var best: Pair<Long, Long>? = null; var recent: Pair<Long, Long>? = null
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_TAKEN),
                null, null, "${MediaStore.Images.Media.DATE_TAKEN} DESC",
            )?.use { c ->
                var n = 0
                while (c.moveToNext() && n < 4000) {
                    n++
                    val id = c.getLong(0); val t = c.getLong(1)
                    if (recent == null) recent = id to t
                    val cal = Calendar.getInstance().apply { timeInMillis = t }
                    if (cal.get(Calendar.YEAR) < today.get(Calendar.YEAR) && cal.get(Calendar.MONTH) == today.get(Calendar.MONTH) && cal.get(Calendar.DAY_OF_MONTH) == today.get(Calendar.DAY_OF_MONTH)) { best = id to t; break }
                }
            }
            val pickd = best ?: recent ?: return
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, pickd.first)
            val bmp = if (Build.VERSION.SDK_INT >= 29) ctx.contentResolver.loadThumbnail(uri, Size(512, 512), null)
            else MediaStore.Images.Thumbnails.getThumbnail(ctx.contentResolver, pickd.first, MediaStore.Images.Thumbnails.MINI_KIND, null)
            val y = Calendar.getInstance().apply { timeInMillis = pickd.second }.get(Calendar.YEAR)
            photo.value = DayPhoto(bmp, if (best != null) "On this day · $y" else "Latest photo")
        }
    }

    /** Refreshes what the placed widgets need. */
    private val io = CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    fun refresh(ctx: Context, cities: List<String>, symbols: List<String>, wantSteps: Boolean, wantPhoto: Boolean) {
        io.launch {
            cities.distinct().forEach { loadWeather(it) }
            if (symbols.isNotEmpty()) loadQuotes(symbols.distinct())
            if (wantPhoto) loadPhoto(ctx)
        }
        if (wantSteps) loadSteps(ctx)
        startMedia(ctx)
    }
}
