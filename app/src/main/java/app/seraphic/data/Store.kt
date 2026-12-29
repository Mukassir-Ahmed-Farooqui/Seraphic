package app.seraphic.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

private val Context.ds by preferencesDataStore("seraphic")

enum class ThemeMode { Dark, Paper, System }

data class Todo(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val done: Boolean = false,
    val note: String = "",
    val doneAt: Long = 0L,
)

data class Folder(val id: String, val name: String, val apps: List<String>)

/** Everything the user has decided, persisted. Keys of apps are "package/activity". */
data class Settings(
    val onboarded: Boolean = false,
    val theme: ThemeMode = ThemeMode.Dark,
    val goals: Set<String> = setOf("scroll", "sleep", "present"),
    val home: List<String> = emptyList(),          // app keys or "folder:<id>"
    val distractions: Set<String> = emptySet(),    // package names
    val pauseChip: Set<String> = setOf("pause"),
    val renamed: Map<String, String> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    val folders: List<Folder> = emptyList(),
    val todos: List<Todo> = emptyList(),
    // Phase 2
    val rules: Map<String, Rule> = emptyMap(),
    val blocks: List<Block> = emptyList(),
    val schedules: List<Schedule> = Store.defaultSchedules(),
    val focus: Focus? = null,
    val partner: Partner? = null,
    val holding: List<Holding> = emptyList(),
    val stats: Stats = Stats(),
    val lockWall: Int = -1,              // index of the wallpaper showing now, -1 none chosen yet
    // Phase 3: rotating wallpaper collection
    val wallFreq: WallFreq = WallFreq.Daily,
    val wallTarget: WallTarget = WallTarget.Both,
    val wallPin: Int = -1,               // pinned favourite, -1 none
    val wallShuffle: Boolean = false,
    val wallDay: Int = 0,                // yyyymmdd of the last rotation or pick
    val widgets: List<Placed> = emptyList(),
    val grids: List<String> = listOf("Widgets"),
)

class Store(private val ctx: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _s = MutableStateFlow(Settings())
    val state: StateFlow<Settings> = _s
    @Volatile var loaded = false; private set

    private object K {
        val data = stringPreferencesKey("data_v1")
        val onboarded = booleanPreferencesKey("onboarded")
    }

    suspend fun load() {
        val p: Preferences = ctx.ds.data.first()
        val raw = p[K.data]
        _s.value = if (raw != null) decode(raw).copy(onboarded = p[K.onboarded] ?: false) else Settings()
        rollover()
        loaded = true
    }

    fun update(f: (Settings) -> Settings) {
        val n = f(_s.value)
        _s.value = n
        scope.launch {
            ctx.ds.edit { it[K.data] = encode(n); it[K.onboarded] = n.onboarded }
        }
    }

    /** Done items disappear at the first 4 am after they were checked; unfinished ones roll over. */
    fun rollover() {
        val cut = last4am()
        val cur = _s.value
        val keep = cur.todos.filter { !(it.done && it.doneAt < cut) }
        if (keep.size != cur.todos.size) update { it.copy(todos = keep) }
    }

    // ---------- to-dos ----------
    fun addTodo(text: String, note: String = "") {
        if (text.isBlank()) return
        update { it.copy(todos = it.todos + Todo(text = text.trim(), note = note)) }
    }
    fun toggleTodo(id: String) = update { s ->
        s.copy(todos = s.todos.map { if (it.id == id) it.copy(done = !it.done, doneAt = if (!it.done) System.currentTimeMillis() else 0) else it })
    }
    fun deleteTodo(id: String) = update { s -> s.copy(todos = s.todos.filterNot { it.id == id }) }
    fun editTodo(id: String, text: String) = update { s -> s.copy(todos = s.todos.map { if (it.id == id) it.copy(text = text) else it }) }
    fun moveTodo(from: Int, to: Int) = update { s ->
        val l = s.todos.toMutableList(); if (from in l.indices && to in l.indices) l.add(to, l.removeAt(from)); s.copy(todos = l)
    }

    // ---------- apps ----------
    fun rename(key: String, label: String?) = update { s ->
        s.copy(renamed = if (label.isNullOrBlank()) s.renamed - key else s.renamed + (key to label.trim()))
    }
    fun setHidden(key: String, hide: Boolean) = update { s ->
        s.copy(hidden = if (hide) s.hidden + key else s.hidden - key, home = if (hide) s.home - key else s.home)
    }
    fun toggleHome(key: String) = update { s -> s.copy(home = if (key in s.home) s.home - key else s.home + key) }
    fun moveHome(from: Int, to: Int) = update { s ->
        val l = s.home.toMutableList(); if (from in l.indices && to in l.indices) l.add(to, l.removeAt(from)); s.copy(home = l)
    }
    fun addToFolder(key: String, folderName: String) = update { s ->
        val name = folderName.trim().ifEmpty { "Folder" }
        val cleaned = s.folders.map { f -> f.copy(apps = f.apps - key) }
        val existing = cleaned.firstOrNull { it.name.equals(name, true) }
        val folders = if (existing != null) cleaned.map { if (it.id == existing.id) it.copy(apps = it.apps + key) else it }
        else cleaned + Folder(UUID.randomUUID().toString().take(8), name, listOf(key))
        val f = folders.first { key in it.apps }
        var home = s.home
        if (key in home) home = home.map { if (it == key) "folder:${f.id}" else it }.distinct()
        s.copy(folders = folders.filter { it.apps.isNotEmpty() }, home = home)
    }
    fun removeFromFolder(key: String) = update { s ->
        val folders = s.folders.map { it.copy(apps = it.apps - key) }
        val gone = folders.filter { it.apps.isEmpty() }.map { "folder:${it.id}" }.toSet()
        s.copy(folders = folders.filter { it.apps.isNotEmpty() }, home = s.home.filterNot { it in gone })
    }
    fun renameFolder(id: String, name: String) = update { s ->
        s.copy(folders = s.folders.map { if (it.id == id) it.copy(name = name.ifBlank { it.name }) else it })
    }
    fun reorderFolder(id: String, from: Int, to: Int) = update { s ->
        s.copy(folders = s.folders.map { f ->
            if (f.id != id) f else { val l = f.apps.toMutableList(); if (from in l.indices && to in l.indices) l.add(to, l.removeAt(from)); f.copy(apps = l) }
        })
    }

    // ---------- intentions ----------
    fun setRule(r: Rule) = update { it.copy(rules = it.rules + (r.pkg to r)) }
    fun removeRule(pkg: String) = update { it.copy(rules = it.rules - pkg) }
    /** Distractions picked in onboarding start with the design's default rule. */
    fun seedRules() = update { s ->
        val add = s.distractions.filter { it !in s.rules }.associateWith { Rule(it) }
        if (add.isEmpty()) s else s.copy(rules = s.rules + add)
    }

    // ---------- blocks ----------
    fun addBlock(b: Block) = update { s -> s.copy(blocks = s.blocks.filter { it.until > System.currentTimeMillis() } + b) }
    fun endBlock(id: String) = update { s -> s.copy(blocks = s.blocks.filterNot { it.id == id }) }
    fun setSchedule(x: Schedule) = update { s ->
        s.copy(schedules = if (s.schedules.any { it.id == x.id }) s.schedules.map { if (it.id == x.id) x else it } else s.schedules + x)
    }
    fun startFocus(minutes: Int, allowed: Set<String>, label: String = "Focus") = update {
        val now = System.currentTimeMillis(); it.copy(focus = Focus(now, now + minutes * 60_000L, label, allowed))
    }
    fun endFocus() = update { it.copy(focus = null) }

    // ---------- widgets ----------
    fun addWidget(p: Placed) = update { it.copy(widgets = it.widgets + p) }
    fun removeWidget(id: String) = update { s -> s.copy(widgets = s.widgets.filterNot { it.id == id }) }
    fun editWidget(id: String, f: (Placed) -> Placed) = update { s -> s.copy(widgets = s.widgets.map { if (it.id == id) f(it) else it }) }
    /** Moves widget [id] into [grid], just before widget [before] (or to the end of that grid). */
    fun placeWidget(id: String, grid: Int, before: String?) = update { s ->
        val w = s.widgets.firstOrNull { it.id == id } ?: return@update s
        val l = s.widgets.filterNot { it.id == id }.toMutableList()
        val at = before?.let { b -> l.indexOfFirst { it.id == b } }?.takeIf { it >= 0 }
            ?: (l.indexOfLast { it.grid == grid }.takeIf { it >= 0 }?.plus(1) ?: l.size)
        l.add(at, w.copy(grid = grid)); s.copy(widgets = l)
    }
    fun addGrid(name: String) = update { it.copy(grids = it.grids + name) }
    fun renameGrid(i: Int, name: String) = update { s -> s.copy(grids = s.grids.mapIndexed { j, n -> if (j == i) name else n }) }
    /** Removes grid [i] and its widgets; later grids shift down by one. Keeps at least one grid. */
    fun removeGrid(i: Int) = update { s ->
        if (s.grids.size <= 1) return@update s.copy(widgets = s.widgets.filterNot { it.grid == i })
        s.copy(
            grids = s.grids.filterIndexed { j, _ -> j != i },
            widgets = s.widgets.filterNot { it.grid == i }.map { if (it.grid > i) it.copy(grid = it.grid - 1) else it },
        )
    }

    // ---------- stats ----------
    fun recordSkip(pkg: String, savedMs: Long) = update { s ->
        val st = s.stats.rolled()
        s.copy(stats = st.copy(skipped = st.skipped + 1, wonBackMs = st.wonBackMs + savedMs, skipsByPkg = st.skipsByPkg + (pkg to (st.skipsByPkg[pkg] ?: 0) + 1)))
    }
    fun recordShorts() = update { s ->
        val now = System.currentTimeMillis(); val st = s.stats
        val fresh = now - st.shortsWeekStart > 7 * 86_400_000L
        s.copy(stats = st.copy(shortsWeek = if (fresh) 1 else st.shortsWeek + 1, shortsWeekStart = if (fresh) now else st.shortsWeekStart))
    }

    companion object {
        fun today(): Int = Calendar.getInstance().let { it.get(Calendar.YEAR) * 10000 + (it.get(Calendar.MONTH) + 1) * 100 + it.get(Calendar.DAY_OF_MONTH) }
        fun Stats.rolled(): Stats = if (day == today()) this else copy(day = today(), skipped = 0, wonBackMs = 0)

        fun last4am(now: Long = System.currentTimeMillis()): Long {
            val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, 4); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            if (c.timeInMillis > now) c.add(Calendar.DAY_OF_YEAR, -1)
            return c.timeInMillis
        }

        fun encode(s: Settings): String = JSONObject().apply {
            put("theme", s.theme.name)
            put("goals", JSONArray(s.goals.toList()))
            put("home", JSONArray(s.home))
            put("distractions", JSONArray(s.distractions.toList()))
            put("pauseChip", JSONArray(s.pauseChip.toList()))
            put("renamed", JSONObject(s.renamed))
            put("hidden", JSONArray(s.hidden.toList()))
            put("folders", JSONArray(s.folders.map { JSONObject().put("id", it.id).put("name", it.name).put("apps", JSONArray(it.apps)) }))
            put("rules", JSONArray(s.rules.values.map { RulesJson.rule(it) }))
            put("blocks", JSONArray(s.blocks.map { RulesJson.block(it) }))
            put("schedules", JSONArray(s.schedules.map { RulesJson.schedule(it) }))
            s.focus?.let { put("focus", RulesJson.focus(it)) }
            s.partner?.let { put("partner", JSONObject().put("name", it.name).put("secret", it.secret)) }
            put("holding", JSONArray(s.holding.map { JSONObject().put("name", it.name).put("secret", it.secret) }))
            put("stats", RulesJson.stats(s.stats))
            put("lockWall", s.lockWall)
            put("wallFreq", s.wallFreq.name)
            put("wallTarget", s.wallTarget.name)
            put("wallPin", s.wallPin)
            put("wallShuffle", s.wallShuffle)
            put("wallDay", s.wallDay)
            put("widgets", JSONArray(s.widgets.map { WidgetsJson.put(it) }))
            put("grids", JSONArray(s.grids))
            put("todos", JSONArray(s.todos.map { JSONObject().put("id", it.id).put("text", it.text).put("done", it.done).put("note", it.note).put("doneAt", it.doneAt) }))
        }.toString()

        private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

        /** The three schedules from the design, off until the user picks apps for them. */
        fun defaultSchedules() = listOf(
            Schedule("wind", "Wind down", 22 * 60 + 30, 7 * 60, on = false),
            Schedule("morn", "Slow mornings", 7 * 60, 8 * 60 + 30, days = 0b0011111, on = false),
            Schedule("study", "Study hours", 16 * 60, 19 * 60, days = 0b0111111, on = false),
        )

        private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { getString(it) }

        fun decode(raw: String): Settings = runCatching {
            val o = JSONObject(raw)
            Settings(
                theme = runCatching { ThemeMode.valueOf(o.optString("theme")) }.getOrDefault(ThemeMode.Dark),
                goals = o.optJSONArray("goals").strings().toSet(),
                home = o.optJSONArray("home").strings(),
                distractions = o.optJSONArray("distractions").strings().toSet(),
                pauseChip = o.optJSONArray("pauseChip").strings().toSet(),
                renamed = o.optJSONObject("renamed")?.let { r -> r.keys().asSequence().associateWith { r.getString(it) } } ?: emptyMap(),
                hidden = o.optJSONArray("hidden").strings().toSet(),
                folders = o.optJSONArray("folders")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { Folder(it.getString("id"), it.getString("name"), it.optJSONArray("apps").strings()) } } } ?: emptyList(),
                rules = o.optJSONArray("rules").objs().map { RulesJson.rule(it) }.associateBy { it.pkg },
                blocks = o.optJSONArray("blocks").objs().map { RulesJson.block(it) },
                schedules = if (o.has("schedules")) o.optJSONArray("schedules").objs().map { RulesJson.schedule(it) } else defaultSchedules(),
                focus = o.optJSONObject("focus")?.let { RulesJson.focus(it) },
                partner = o.optJSONObject("partner")?.let { Partner(it.optString("name"), it.optString("secret")) },
                holding = o.optJSONArray("holding").objs().map { Holding(it.optString("name"), it.optString("secret")) },
                stats = o.optJSONObject("stats")?.let { RulesJson.stats(it) } ?: Stats(),
                lockWall = o.optInt("lockWall", -1),
                wallFreq = runCatching { WallFreq.valueOf(o.optString("wallFreq")) }.getOrDefault(WallFreq.Daily),
                wallTarget = runCatching { WallTarget.valueOf(o.optString("wallTarget")) }.getOrDefault(WallTarget.Both),
                wallPin = o.optInt("wallPin", -1),
                wallShuffle = o.optBoolean("wallShuffle", false),
                wallDay = o.optInt("wallDay", 0),
                widgets = o.optJSONArray("widgets").objs().mapNotNull { WidgetsJson.get(it) },
                grids = o.optJSONArray("grids")?.let { a -> (0 until a.length()).map { a.getString(it) } }?.takeIf { it.isNotEmpty() } ?: listOf("Widgets"),
                todos = o.optJSONArray("todos")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { Todo(it.getString("id"), it.getString("text"), it.optBoolean("done"), it.optString("note"), it.optLong("doneAt")) } } } ?: emptyList(),
            )
        }.getOrDefault(Settings())
    }
}
