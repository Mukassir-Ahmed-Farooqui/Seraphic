package app.seraphic.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/** What happens when an intention session runs out. */
enum class TimeUp { Remind, Close }

/** How hard it is to end a block early. */
enum class Unlock { Easy, Thoughtful, Locked }

/** An intention rule: the app asks before it takes your time (screens 18–25). */
data class Rule(
    val pkg: String,
    val pause: Boolean = true,
    val pauseSec: Int = 10,
    val note: String = "",
    val timeUp: TimeUp = TimeUp.Remind,
    val dailyMin: Int = 0,            // 0 = no daily budget
    val blockShorts: Boolean = true,
    val scrollCheck: Boolean = true,
    val grayscale: Boolean = false,
    val skipFromNotif: Boolean = true,
)

/** A one-off block ("Block for a while", screen 28). */
data class Block(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "",
    val pkgs: Set<String>,
    val start: Long = System.currentTimeMillis(),
    val until: Long,
    val unlock: Unlock = Unlock.Thoughtful,
) {
    fun active(now: Long) = now in start until until
}

/** A recurring block (screen 29). Minutes from midnight; may wrap past midnight. Days: bit 0 = Monday. */
data class Schedule(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val from: Int,
    val to: Int,
    val days: Int = 0b1111111,
    val pkgs: Set<String> = emptySet(),
    val on: Boolean = true,
    val silence: Boolean = true,
    val grayscale: Boolean = false,
    val unlock: Unlock = Unlock.Thoughtful,
) {
    fun active(now: Long): Boolean {
        if (!on || pkgs.isEmpty()) return false
        val c = Calendar.getInstance().apply { timeInMillis = now }
        val min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7           // Monday = 0
        return if (from <= to) min in from until to && days.hasDay(dow)
        else (min >= from && days.hasDay(dow)) || (min < to && days.hasDay((dow + 6) % 7))
    }
}

fun Int.hasDay(d: Int) = this and (1 shl d) != 0

/** A running focus session (screen 33): everything but the allowed apps rests. */
data class Focus(val start: Long, val end: Long, val label: String = "Focus", val allowed: Set<String> = emptySet()) {
    fun active(now: Long) = now in start until end
}

/** Accountability partner (screen 32). The partner's phone derives the same codes from [secret]. */
data class Partner(val name: String, val secret: String)

/** Someone who made *you* their partner: you hold their secret and read codes to them. */
data class Holding(val name: String, val secret: String)

/** Small counters behind the Intentions overview and the blocked screens. Day = yyyymmdd. */
data class Stats(
    val day: Int = 0,
    val skipped: Int = 0,                  // opens you turned around today
    val wonBackMs: Long = 0,               // estimate for today
    val skipsByPkg: Map<String, Int> = emptyMap(),   // all-time per package, for "skipped 37 times"
    val shortsWeek: Int = 0, val shortsWeekStart: Long = 0,
)

object RulesJson {
    fun rule(r: Rule) = JSONObject().put("pkg", r.pkg).put("pause", r.pause).put("pauseSec", r.pauseSec).put("note", r.note)
        .put("timeUp", r.timeUp.name).put("dailyMin", r.dailyMin).put("blockShorts", r.blockShorts).put("scrollCheck", r.scrollCheck)
        .put("grayscale", r.grayscale).put("skipFromNotif", r.skipFromNotif)

    fun rule(o: JSONObject) = Rule(
        o.getString("pkg"), o.optBoolean("pause", true), o.optInt("pauseSec", 10), o.optString("note"),
        runCatching { TimeUp.valueOf(o.optString("timeUp")) }.getOrDefault(TimeUp.Remind), o.optInt("dailyMin"),
        o.optBoolean("blockShorts", true), o.optBoolean("scrollCheck", true), o.optBoolean("grayscale"), o.optBoolean("skipFromNotif", true),
    )

    fun block(b: Block) = JSONObject().put("id", b.id).put("name", b.name).put("pkgs", JSONArray(b.pkgs.toList()))
        .put("start", b.start).put("until", b.until).put("unlock", b.unlock.name)

    fun block(o: JSONObject) = Block(
        o.getString("id"), o.optString("name"), o.optJSONArray("pkgs").toSet(), o.optLong("start"), o.optLong("until"),
        runCatching { Unlock.valueOf(o.optString("unlock")) }.getOrDefault(Unlock.Thoughtful),
    )

    fun schedule(s: Schedule) = JSONObject().put("id", s.id).put("name", s.name).put("from", s.from).put("to", s.to).put("days", s.days)
        .put("pkgs", JSONArray(s.pkgs.toList())).put("on", s.on).put("silence", s.silence).put("grayscale", s.grayscale).put("unlock", s.unlock.name)

    fun schedule(o: JSONObject) = Schedule(
        o.getString("id"), o.optString("name"), o.optInt("from"), o.optInt("to"), o.optInt("days", 0b1111111),
        o.optJSONArray("pkgs").toSet(), o.optBoolean("on", true), o.optBoolean("silence", true), o.optBoolean("grayscale"),
        runCatching { Unlock.valueOf(o.optString("unlock")) }.getOrDefault(Unlock.Thoughtful),
    )

    fun focus(f: Focus) = JSONObject().put("start", f.start).put("end", f.end).put("label", f.label).put("allowed", JSONArray(f.allowed.toList()))
    fun focus(o: JSONObject) = Focus(o.optLong("start"), o.optLong("end"), o.optString("label", "Focus"), o.optJSONArray("allowed").toSet())

    fun stats(s: Stats) = JSONObject().put("day", s.day).put("skipped", s.skipped).put("wonBackMs", s.wonBackMs)
        .put("skipsByPkg", JSONObject(s.skipsByPkg as Map<*, *>)).put("shortsWeek", s.shortsWeek).put("shortsWeekStart", s.shortsWeekStart)

    fun stats(o: JSONObject) = Stats(
        o.optInt("day"), o.optInt("skipped"), o.optLong("wonBackMs"),
        o.optJSONObject("skipsByPkg")?.let { m -> m.keys().asSequence().associateWith { m.optInt(it) } } ?: emptyMap(),
        o.optInt("shortsWeek"), o.optLong("shortsWeekStart"),
    )

    fun JSONArray?.toSet(): Set<String> = if (this == null) emptySet() else (0 until length()).map { getString(it) }.toSet()
}
