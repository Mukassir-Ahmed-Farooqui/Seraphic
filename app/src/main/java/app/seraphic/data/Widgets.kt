package app.seraphic.data

import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Widget sizes as spans of the 4-column bento grid: S 2x2, M 4x2, L 4x4, Wide 4x1, Tiny 2x1. */
enum class WSize(val label: String, val cols: Int, val rows: Int) {
    S("S · 2×2", 2, 2), M("M", 4, 2), L("L", 4, 4), Wide("Wide", 4, 1), Tiny("Tiny", 2, 1);
    val wide get() = cols == 4
}

/** Card, Glass (halo glow), Bare (text straight on home), Paper (light card). */
enum class WStyle(val label: String) { Card("Card"), Glass("Glass"), Bare("Bare text"), Paper("Paper") }

enum class WFamily(val label: String) { Time("Time"), Plan("Plan"), Wellbeing("Wellbeing"), Weather("Weather"), Media("Media"), Everyday("Everyday") }

/** One widget on Seraphic's home. [cfg] holds per-widget settings such as a countdown's title and date. */
data class Placed(
    val id: String = UUID.randomUUID().toString().take(8),
    val kind: String,
    val size: WSize,
    val style: WStyle,
    val cfg: Map<String, String> = emptyMap(),
    /** Which of the user's bento grids it sits in. */
    val grid: Int = 0,
)

object WidgetsJson {
    fun put(p: Placed): JSONObject = JSONObject().put("id", p.id).put("kind", p.kind).put("size", p.size.name).put("style", p.style.name).put("cfg", JSONObject(p.cfg)).put("grid", p.grid)
    fun get(o: JSONObject): Placed? = runCatching {
        Placed(
            o.getString("id"), o.getString("kind"), WSize.valueOf(o.getString("size")),
            runCatching { WStyle.valueOf(o.optString("style")) }.getOrDefault(WStyle.Card),
            o.optJSONObject("cfg")?.let { c -> c.keys().asSequence().associateWith { c.getString(it) } } ?: emptyMap(),
            o.optInt("grid", 0),
        )
    }.getOrNull()
}

/** A widget's top-left cell in the bento grid. */
data class Cell(val col: Int, val row: Int)

/**
 * Bento packing: each widget, in order, takes the first free spot (row by row, left to right) on a
 * [cols]-wide grid, so small tiles fill the gaps beside each other: an S next to two stacked Tiny.
 */
fun bento(sizes: List<WSize>, cols: Int = 4): List<Cell> {
    val used = HashSet<Long>()
    fun key(c: Int, r: Int) = r.toLong() * 64 + c
    fun free(c: Int, r: Int, s: WSize) = c + s.cols <= cols && (0 until s.cols).all { dc -> (0 until s.rows).all { dr -> key(c + dc, r + dr) !in used } }
    return sizes.map { s ->
        var r = 0
        var cell: Cell? = null
        while (cell == null) {
            for (c in 0..cols - s.cols) if (free(c, r, s)) { cell = Cell(c, r); break }
            if (cell == null) r++
        }
        for (dc in 0 until s.cols) for (dr in 0 until s.rows) used += key(cell.col + dc, cell.row + dr)
        cell
    }
}

/** Rows the packed grid takes. */
fun bentoRows(sizes: List<WSize>, cells: List<Cell>) = sizes.indices.maxOfOrNull { cells[it].row + sizes[it].rows } ?: 0

/** Small astronomy and calendar sums for the Time widgets, free of Android so they run on the JVM. */
object Sky {
    /** Fractions of the day, week (Monday start) and year that have passed. */
    fun progress(now: Long, tz: TimeZone = TimeZone.getDefault()): Triple<Float, Float, Float> {
        val c = Calendar.getInstance(tz).apply { timeInMillis = now }
        val dayMs = (c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND)) * 1000L + c.get(Calendar.MILLISECOND)
        val day = dayMs / 86_400_000f
        val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday 0
        val week = (dow + day) / 7f
        val yearDays = c.getActualMaximum(Calendar.DAY_OF_YEAR)
        val year = (c.get(Calendar.DAY_OF_YEAR) - 1 + day) / yearDays
        return Triple(day, week, year)
    }

    /** Sunrise and sunset in epoch ms for the day containing [now], or null in polar day/night (NOAA equations). */
    fun sun(now: Long, lat: Double, lon: Double, tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long>? {
        val c = Calendar.getInstance(tz).apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val noon = c.timeInMillis
        val jd = noon / 86_400_000.0 + 2440587.5
        // Whole Julian day whose solar noon falls on this local day; a fractional day shifts the transit.
        val n = Math.round(jd - 2451545.0 + lon / 360.0).toDouble()
        val jStar = n - lon / 360.0
        val m = Math.toRadians((357.5291 + 0.98560028 * jStar) % 360)
        val cEq = 1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m)
        val lambda = Math.toRadians((Math.toDegrees(m) + cEq + 180 + 102.9372) % 360)
        val jTransit = 2451545.0 + jStar + 0.0053 * sin(m) - 0.0069 * sin(2 * lambda)
        val decl = asin(sin(lambda) * sin(Math.toRadians(23.4397)))
        val phi = Math.toRadians(lat)
        val cosW = (sin(Math.toRadians(-0.833)) - sin(phi) * sin(decl)) / (cos(phi) * cos(decl))
        if (cosW < -1 || cosW > 1) return null
        val w = Math.toDegrees(acos(cosW))
        fun ms(j: Double) = ((j - 2440587.5) * 86_400_000.0).toLong()
        return ms(jTransit - w / 360.0) to ms(jTransit + w / 360.0)
    }

    private const val SYNODIC = 29.530588853

    /** Moon age in days since the last new moon (0 until 29.53). */
    fun moonAge(now: Long): Double {
        val ref = 947182440000L // 2000-01-06 18:14 UTC new moon
        val days = (now - ref) / 86_400_000.0
        return ((days % SYNODIC) + SYNODIC) % SYNODIC
    }

    /** Illuminated fraction, 0 new to 1 full. */
    fun moonLit(age: Double): Double = (1 - cos(2 * PI * age / SYNODIC)) / 2

    fun moonName(age: Double): String = when {
        age < 1.0 || age >= SYNODIC - 1.0 -> "New moon"
        age < 6.4 -> "Waxing crescent"
        age < 8.4 -> "First quarter"
        age < 13.8 -> "Waxing gibbous"
        age < 15.8 -> "Full moon"
        age < 21.1 -> "Waning gibbous"
        age < 23.1 -> "Last quarter"
        else -> "Waning crescent"
    }

    /** Days until the next full moon (age 14.77), rounded down. */
    fun daysToFull(age: Double): Int {
        val d = 14.765 - age
        return floor(if (d < 0) d + SYNODIC else d).toInt()
    }

    /**
     * A rough place for the sun widget from the phone's time zone, until the Weather family brings a city.
     * Only the zones most likely here are listed; anything else uses the zone's offset as a longitude.
     */
    fun placeFor(tz: TimeZone): Pair<Double, Double> = when (tz.id) {
        "Asia/Kolkata", "Asia/Calcutta" -> 17.385 to 78.487
        "Europe/London" -> 51.507 to -0.128
        "America/New_York" -> 40.713 to -74.006
        "America/Los_Angeles" -> 37.775 to -122.419
        "Asia/Dubai" -> 25.205 to 55.271
        "Asia/Singapore" -> 1.352 to 103.820
        "Asia/Tokyo" -> 35.676 to 139.650
        "Australia/Sydney" -> -33.869 to 151.209
        "Europe/Berlin", "Europe/Paris" -> 50.0 to 8.0
        else -> 20.0 to tz.rawOffset / 3_600_000.0 * 15.0
    }

}
