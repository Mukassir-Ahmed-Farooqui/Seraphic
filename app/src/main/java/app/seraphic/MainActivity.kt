package app.seraphic

import app.seraphic.data.WallFreq
import app.seraphic.data.WallTarget
import app.seraphic.sys.Wallpapers
import app.seraphic.ui.WallActions
import app.seraphic.ui.WallPrefs
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.Manifest
import android.annotation.SuppressLint
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import app.seraphic.ui.*
import app.seraphic.sys.AppInfo
import app.seraphic.sys.Apps
import app.seraphic.data.Block
import app.seraphic.sys.Contacts
import app.seraphic.sys.FriendCode
import app.seraphic.sys.Guard
import app.seraphic.data.Holding
import app.seraphic.sys.NextEvent
import app.seraphic.data.Partner
import app.seraphic.sys.Perms
import app.seraphic.sys.Feeds
import app.seraphic.data.Rule
import app.seraphic.data.Schedule
import app.seraphic.data.Settings
import app.seraphic.data.Store
import app.seraphic.data.ThemeMode
import app.seraphic.data.Unlock
import app.seraphic.sys.Usage
import app.seraphic.sys.WeekUsage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Route { Welcome, Goals, Reality, Essentials, Distractions, Permissions, Accessibility, Ready, Home, Drawer, Search, Today, Widgets, Intentions, Rule, Blocks, Schedule }

private val ONBOARDING = listOf(Route.Welcome, Route.Goals, Route.Reality, Route.Essentials, Route.Distractions, Route.Permissions, Route.Ready)

class MainActivity : ComponentActivity() {
    private val homePressed = MutableStateFlow(0)
    private val deepRule = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        deepRule.value = intent?.getStringExtra(EXTRA_RULE)
        setContent { Root(homePressed, deepRule) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_RULE)?.let { deepRule.value = it; return }
        if (intent.action == Intent.ACTION_MAIN) homePressed.value++
    }

    companion object {
        private const val EXTRA_RULE = "rule"
        /** Opens the intention rule editor for [pkg] (from the Shorts screen). */
        fun ruleIntent(ctx: android.content.Context, pkg: String): Intent =
            Intent(ctx, MainActivity::class.java).putExtra(EXTRA_RULE, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    override fun onStart() {
        super.onStart()
        app.seraphic.sys.AppHost.start(this)
    }

    override fun onStop() {
        super.onStop()
        app.seraphic.sys.AppHost.stop(this)
    }

    override fun onResume() {
        super.onResume()
        app.refreshLive()
    }
}

@SuppressLint("WrongConstant")
private fun expandNotifications(ctx: android.content.Context) {
    runCatching {
        val sb = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
    }
}

@Composable
private fun Root(homePressed: MutableStateFlow<Int>, deepRule: MutableStateFlow<String?>) {
    val ctx = LocalContext.current
    val a = ctx.app
    val st by a.store.state.collectAsState()
    val apps by a.apps.collectAsState()
    val todayUsage by a.today.collectAsState()
    val week by a.week.collectAsState()
    val battery by a.battery.collectAsState()
    val next by a.next.collectAsState()

    val light = when (st.theme) { ThemeMode.Dark -> false; ThemeMode.Paper -> true; ThemeMode.System -> !isSystemInDarkTheme() }
    val activity = ctx as ComponentActivity
    SideEffect {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
        }
    }

    var route by remember { mutableStateOf(if (st.onboarded) Route.Home else Route.Welcome) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumeTick++ }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }

    // Overlays
    var sheetKey by remember { mutableStateOf<String?>(null) }
    var folderId by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastText by remember { mutableStateOf("") }
    var editingHome by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var drawerFilter by remember { mutableIntStateOf(0) }
    val kb = LocalSoftwareKeyboardController.current

    fun say(t: String) { toastText = t; toast = t }
    LaunchedEffect(toast) { if (toast != null) { delay(2200); toast = null } }

    // Phase 2 state
    var rulePkg by remember { mutableStateOf<String?>(null) }
    var ruleBack by remember { mutableStateOf(Route.Intentions) }
    var schedDraft by remember { mutableStateOf<Schedule?>(null) }
    var newBlock by remember { mutableStateOf<Set<String>?>(null) }
    var picker by remember { mutableStateOf<Pick?>(null) }
    var partnerSheet by remember { mutableStateOf(false) }
    var lockSheet by remember { mutableStateOf(false) }
    var lockBusy by remember { mutableStateOf(false) }
    var widgetPicker by remember { mutableStateOf(false) }
    var widgetGrid by remember { mutableIntStateOf(0) }
    var widgetEdit by remember { mutableStateOf<String?>(null) }
    var focusMinutes by remember { mutableIntStateOf(50) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun openShortcut(key: String) {
        when (key) {
            "seraphic:intentions" -> route = Route.Intentions
            "seraphic:blocks" -> route = Route.Blocks
            "seraphic:lock" -> { route = Route.Home; lockSheet = true }
            "seraphic:widgets" -> route = Route.Widgets
            else -> { route = Route.Home; options = true }
        }
    }
    fun closeAll() { sheetKey = null; folderId = null; options = false; pickFor = null; newBlock = null; picker = null; partnerSheet = false; lockSheet = false; widgetPicker = false; widgetEdit = null }
    val dr by deepRule.collectAsState()
    LaunchedEffect(dr) { dr?.let { closeAll(); rulePkg = it; ruleBack = Route.Home; route = Route.Rule; deepRule.value = null } }
    val hp by homePressed.collectAsState()
    LaunchedEffect(hp) { if (hp > 0 && st.onboarded) { closeAll(); kb?.hide(); query = ""; route = Route.Home } }

    // Clock ticks on the minute
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000) } }
    LaunchedEffect(resumeTick) { a.refreshWeek() }

    val byKey = remember(apps) { apps.associateBy { it.key } }
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    fun pkgLabel(p: String) = byPkg[p]?.let { st.renamed[it.key] ?: it.label } ?: Guard.label(ctx, p)
    fun label(ai: AppInfo) = st.renamed[ai.key] ?: ai.label
    fun launch(ai: AppInfo) { Apps.launch(ctx, ai) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick++; a.refreshLive() }
    val homeRole = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resumeTick++ }

    // Other apps' widgets: allocate an id, get the user's permission to bind, run the app's setup, then place it.
    var hostPending by remember { mutableStateOf<Pair<Int, android.appwidget.AppWidgetProviderInfo>?>(null) }
    fun placeHosted(id: Int, info: android.appwidget.AppWidgetProviderInfo) {
        val label = runCatching { info.loadLabel(ctx.packageManager) }.getOrNull() ?: "App widget"
        a.store.addWidget(app.seraphic.data.Placed(
            kind = "app.host", size = app.seraphic.sys.AppHost.sizeFor(info, ctx.resources.displayMetrics.density), style = app.seraphic.data.WStyle.Card,
            cfg = mapOf("id" to id.toString(), "label" to label), grid = widgetGrid.coerceIn(0, (st.grids.size - 1).coerceAtLeast(0)),
        ))
        hostPending = null; widgetPicker = false; route = Route.Widgets
        say("$label added. Hold it to rearrange")
    }
    val hostConfigure = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val pend = hostPending ?: return@rememberLauncherForActivityResult
        if (r.resultCode == android.app.Activity.RESULT_OK) placeHosted(pend.first, pend.second)
        else { app.seraphic.sys.AppHost.delete(ctx, pend.first); hostPending = null }
    }
    fun configureOrPlace(id: Int, info: android.appwidget.AppWidgetProviderInfo) {
        hostPending = id to info
        val conf = info.configure ?: return placeHosted(id, info)
        val started = runCatching {
            hostConfigure.launch(Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(conf)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        }.isSuccess
        // A setup screen we may not open (not exported): place the widget with its defaults.
        if (!started) placeHosted(id, info)
    }
    val hostBind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val pend = hostPending ?: return@rememberLauncherForActivityResult
        if (r.resultCode == android.app.Activity.RESULT_OK) configureOrPlace(pend.first, pend.second)
        else { app.seraphic.sys.AppHost.delete(ctx, pend.first); hostPending = null; say("Not added") }
    }
    fun addHosted(info: android.appwidget.AppWidgetProviderInfo) {
        val id = app.seraphic.sys.AppHost.allocate(ctx)
        if (app.seraphic.sys.AppHost.bind(ctx, id, info.provider)) { configureOrPlace(id, info); return }
        hostPending = id to info
        runCatching {
            hostBind.launch(Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile))
        }.onFailure { app.seraphic.sys.AppHost.delete(ctx, id); hostPending = null; say("This widget can't be added") }
    }

    fun requestHome() {
        if (Perms.isHome(ctx)) { Apps.safeStart(ctx, Intent(android.provider.Settings.ACTION_HOME_SETTINGS)); return }
        runCatching { homeRole.launch(Perms.homeIntent(ctx)) }.onFailure { Apps.safeStart(ctx, Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }
    }

    val showOnHome = st.lockWall >= 0 && st.wallTarget != WallTarget.Lock
    val homeWall by produceState<ImageBitmap?>(null, st.lockWall, showOnHome) {
        value = if (showOnHome) withContext(Dispatchers.IO) { Wallpapers.decode(ctx, st.lockWall, 2)?.asImageBitmap() } else null
    }
    val events by a.events.collectAsState()
    val daily: app.seraphic.sys.DailyUsage = a.daily.collectAsState().value
    val wx by Feeds.weather.collectAsState()
    val quotes by Feeds.quotes.collectAsState()
    val media by Feeds.media.collectAsState()
    val steps by Feeds.steps.collectAsState()
    val photo by Feeds.photo.collectAsState()
    // Fetch only what the placed widgets show; the short wait lets typing in a city field settle first.
    LaunchedEffect(now / 600_000, resumeTick, st.widgets) {
        delay(1500)
        val kinds = st.widgets.flatMap { p -> if (p.kind == "stack") StackWidget.kids(p.cfg) + p.kind else listOf(p.kind) }.toSet()
        val cities = st.widgets.filter { it.kind.startsWith("weather.") || it.kind == "stack" }.mapNotNull { it.cfg["city"]?.takeIf { c -> c.isNotBlank() } }
        val symbols = st.widgets.filter { it.kind == "every.watch" }.flatMap { EverydayWidgets.symbols(it.cfg) }
        Feeds.refresh(ctx, cities, symbols, "device.steps" in kinds, "every.photo" in kinds)
    }
    fun askFor(what: String) {
        when (what) {
            "steps" -> if (android.os.Build.VERSION.SDK_INT >= 29) permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            "photos" -> permLauncher.launch(if (android.os.Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    val wdata = remember(now, battery, next, resumeTick, events, st.todos, daily, st.stats, st.focus, wx, quotes, media, steps, photo, light) {
        WData(
            now = now, is24 = DateFormat.is24HourFormat(ctx), next = next, battery = battery,
            events = events, calendarOk = Perms.calendar(ctx), todos = st.todos,
            onTodo = { a.store.toggleTodo(it) }, onOpenToday = { route = Route.Today },
            daily = daily, skipped = with(Store.Companion) { st.stats.rolled() }.skipped, wonBackMs = with(Store.Companion) { st.stats.rolled() }.wonBackMs, focus = st.focus,
            onFocus = { m -> a.store.startFocus(m, Defaults.focusApps(ctx).toSet(), "Focus"); say("Focus on for $m min") },
            onEndFocus = { a.store.endFocus() }, onOpenFocus = { route = Route.Blocks },
            alarm = runCatching { ctx.getSystemService(android.app.AlarmManager::class.java)?.nextAlarmClock?.triggerTime }.getOrNull(),
            weather = wx, quotes = quotes, media = media, notifOk = Perms.notifications(ctx),
            steps = steps, stepsOk = Feeds.stepsGranted(ctx), photo = photo, photosOk = Feeds.photosGranted(ctx),
            onAsk = { askFor(it) },
            onToggleTheme = { a.store.update { it.copy(theme = if (light) ThemeMode.Dark else ThemeMode.Paper) } },
        )
    }
    val ins = rememberSystemInsets()
    SeraphicTheme(light) {
        CompositionLocalProvider(LocalInsets provides ins) {
            Box(Modifier.fillMaxSize()) {
                AnimatedContent(
                    route, label = "route",
                    transitionSpec = {
                        val onb = initialState in ONBOARDING || initialState == Route.Accessibility
                        when {
                            targetState == Route.Widgets ->
                                (slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 380f)) { -it } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(260)) { it / 4 } + fadeOut(tween(200)))
                            initialState == Route.Widgets ->
                                (slideInHorizontally(tween(280)) { it / 4 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(260)) { -it } + fadeOut(tween(200)))
                            targetState == Route.Drawer || targetState == Route.Today ->
                                (slideInVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) { it / 3 } + fadeIn(tween(200))) togetherWith fadeOut(tween(150))
                            initialState == Route.Drawer || initialState == Route.Today ->
                                fadeIn(tween(220)) togetherWith (slideOutVertically(tween(220)) { it / 3 } + fadeOut(tween(180)))
                            onb && targetState != Route.Home ->
                                (slideInHorizontally(tween(320)) { it / 5 } + fadeIn(tween(260))) togetherWith (slideOutHorizontally(tween(260)) { -it / 6 } + fadeOut(tween(180)))
                            else -> fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                        }
                    },
                ) { r ->
                    when (r) {
                        Route.Welcome -> WelcomeScreen { route = Route.Goals }
                        Route.Goals -> GoalsScreen(
                            st.goals, { g -> a.store.update { it.copy(goals = if (g in it.goals) it.goals - g else it.goals + g) } },
                            { route = Route.Reality }, { route = Route.Reality },
                        )
                        Route.Reality -> {
                            val granted = remember(resumeTick) { Usage.granted(ctx) }
                            LaunchedEffect(granted) { if (granted) a.refreshWeek() }
                            val w = week
                            val rows = w?.perApp?.mapNotNull { u -> apps.firstOrNull { it.pkg == u.pkg }?.let { RealityRow(label(it), u.ms) } } ?: emptyList()
                            RealityScreen(
                                granted && w != null, w?.dailyAvgMs ?: 0, w?.dailyUnlocks ?: 0, rows,
                                onGrant = { Apps.safeStart(ctx, Perms.usageIntent(ctx)) },
                                onContinue = { route = Route.Essentials }, onSkip = { route = Route.Essentials },
                            )
                        }
                        Route.Essentials -> {
                            val defaults = remember(apps) { Defaults.essentials(ctx, apps) }
                            LaunchedEffect(defaults) {
                                if (st.home.isEmpty() && defaults.isNotEmpty() && !editingHome) a.store.update { it.copy(home = defaults.take(6)) }
                            }
                            val ordered = remember(apps, defaults) {
                                val d = defaults.mapNotNull { byKey[it] }
                                d + apps.filter { it.key !in defaults }
                            }
                            val homeKeys = st.home.filter { !it.startsWith("folder:") }
                            EssentialsScreen(
                                ordered.map { PickApp(it.key, label(it)) }, homeKeys,
                                onToggle = { a.store.toggleHome(it) },
                                onContinue = { if (editingHome) { editingHome = false; route = Route.Home } else route = Route.Distractions },
                                onSkip = { if (editingHome) { editingHome = false; route = Route.Home } else route = Route.Distractions },
                                max = 7 - st.home.count { it.startsWith("folder:") },
                            )
                        }
                        Route.Distractions -> {
                            val items = remember(apps, week) { Defaults.distractions(ctx, apps, week, st.home) }
                            LaunchedEffect(items) {
                                if (st.distractions.isEmpty() && items.isNotEmpty()) a.store.update { it.copy(distractions = items.take(5).map { d -> d.pkg }.toSet()) }
                            }
                            DistractionsScreen(
                                items.map { it.copy(label = byKey.values.firstOrNull { ai -> ai.pkg == it.pkg }?.let(::label) ?: it.label) },
                                st.distractions,
                                onToggle = { p -> a.store.update { it.copy(distractions = if (p in it.distractions) it.distractions - p else it.distractions + p) } },
                                chips = st.pauseChip,
                                onChip = { ch -> a.store.update { it.copy(pauseChip = if (ch in it.pauseChip) it.pauseChip - ch else it.pauseChip + ch) } },
                                onContinue = { route = Route.Permissions }, onSkip = { route = Route.Permissions },
                            )
                        }
                        Route.Permissions -> {
                            val rows = remember(resumeTick) {
                                listOf(
                                    PermRow("home", "Home app", "So Seraphic replaces your home screen", I.grid, if (Perms.isHome(ctx)) PermState.Done else PermState.Allow, true),
                                    PermRow("usage", "Usage access", "To show your real screen time", I.chart, if (Usage.granted(ctx)) PermState.Done else PermState.Allow, true),
                                    PermRow("a11y", "Accessibility", "To notice which app is open and pause it", I.layers, if (Perms.accessibility(ctx)) PermState.Done else PermState.Allow, true),
                                    PermRow("notif", "Notification access", "To filter noise and build digests", I.bell, if (Perms.notifications(ctx)) PermState.Done else PermState.Allow, true),
                                    PermRow("cal", "Calendar", "For your next-event line on home", I.cal, if (Perms.calendar(ctx)) PermState.Done else PermState.Optional, false),
                                )
                            }
                            PermissionsScreen(rows, onAction = { id ->
                                when (id) {
                                    "home" -> requestHome()
                                    "usage" -> Apps.safeStart(ctx, Perms.usageIntent(ctx))
                                    "a11y" -> route = Route.Accessibility
                                    "notif" -> Apps.safeStart(ctx, Perms.notificationIntent())
                                    "cal" -> permLauncher.launch(Manifest.permission.READ_CALENDAR)
                                }
                            }, onContinue = { route = if (st.onboarded) Route.Home else Route.Ready })
                        }
                        Route.Accessibility -> AccessibilityScreen(
                            onBack = { route = Route.Permissions },
                            onOpen = { Apps.safeStart(ctx, Perms.accessibilityIntent()); route = Route.Permissions },
                            onNotNow = { route = Route.Permissions },
                        )
                        Route.Ready -> {
                            val isHome = remember(resumeTick) { Perms.isHome(ctx) }
                            ReadyScreen(st.home.size, st.distractions.size, isHome, onToggleHome = { requestHome() }, onGo = {
                                a.store.update { it.copy(onboarded = true) }; if ("pause" in st.pauseChip) a.store.seedRules(); a.refreshLive(); route = Route.Home; say("Hold anywhere on home for Seraphic settings")
                            })
                        }
                        Route.Home -> if (st.focus != null) {
                            val f = st.focus!!
                            var t by remember { mutableStateOf(System.currentTimeMillis()) }
                            LaunchedEffect(f) { while (true) { t = System.currentTimeMillis(); if (t >= f.end) { a.store.endFocus(); break }; delay(1000) } }
                            FocusScreen(f.label, f.end - t, f.end - f.start, (apps.map { it.pkg }.toSet() - f.allowed).size,
                                listOf(FocusApp(I.phone, "Phone"), FocusApp(I.msg, "Messages"), FocusApp(I.pin, "Maps")),
                                onApp = { i ->
                                    when (i) {
                                        0 -> Apps.dialer(ctx)
                                        1 -> Apps.safeStart(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))
                                        else -> Apps.safeStart(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS))
                                    }
                                },
                                onEnd = { a.store.endFocus(); say("Focus ended early") })
                        } else HomeScreen(
                            homeState(st, byKey, now, battery, next, todayUsage.sumOf { it.ms }, ctx),
                            HomeActions(
                                onClock = { Apps.safeStart(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS)) },
                                onDate = {
                                    val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()
                                    Apps.safeStart(ctx, Intent(Intent.ACTION_VIEW, uri))
                                },
                                onRing = { Apps.safeStart(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) },
                                onOpenToday = { route = Route.Today },
                                onToggleTodo = { a.store.toggleTodo(it) },
                                onItem = { item ->
                                    if (item.id.startsWith("folder:")) folderId = item.id.removePrefix("folder:")
                                    else byKey[item.id]?.let(::launch)
                                },
                                onItemLong = { item -> if (item.id.startsWith("folder:")) folderId = item.id.removePrefix("folder:") else sheetKey = item.id },
                                onPhone = { Apps.dialer(ctx) },
                                onCamera = { if (!Apps.safeStart(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) Apps.safeStart(ctx, Intent(MediaStore.ACTION_IMAGE_CAPTURE)) },
                                onScreenTime = { if (!Usage.granted(ctx)) Apps.safeStart(ctx, Perms.usageIntent(ctx)) else say("${Usage.fmt(todayUsage.sumOf { it.ms })} on your phone today") },
                                onSwipeUp = { drawerFilter = 0; route = Route.Drawer },
                                onSwipeDown = { expandNotifications(ctx) },
                                onLongPress = { options = true },
                                onSwipeRight = { route = Route.Widgets },
                            ),
                            homeWall,
                        )
                        Route.Drawer -> {
                            BackHandler { route = Route.Home }
                            val visible = apps.filter { it.key !in st.hidden }
                            val filters = buildList {
                                add("All" to visible.size)
                                st.folders.forEach { add(it.name to it.apps.count { k -> byKey.containsKey(k) }) }
                                if (st.hidden.isNotEmpty()) add("Hidden" to st.hidden.count { byKey.containsKey(it) })
                            }
                            val f = drawerFilter.coerceIn(0, filters.lastIndex)
                            val list: List<DrawerApp> = when {
                                f == 0 -> (visible.map { DrawerApp(it.key, label(it)) } + Shortcuts.all.take(1) +
                                    st.folders.map { DrawerApp("folder:${it.id}", it.name, it.apps.count { k -> byKey.containsKey(k) }) })
                                    .sortedBy { it.label.lowercase(Locale.getDefault()) }
                                f <= st.folders.size -> st.folders[f - 1].apps.mapNotNull { byKey[it] }.map { DrawerApp(it.key, label(it)) }
                                else -> st.hidden.mapNotNull { byKey[it] }.map { DrawerApp(it.key, label(it)) }.sortedBy { it.label.lowercase() }
                            }
                            DrawerScreen(
                                list, filters, f, { drawerFilter = it },
                                onSearch = { query = ""; route = Route.Search },
                                onApp = { d -> if (d.key.startsWith("seraphic:")) openShortcut(d.key) else if (d.key.startsWith("folder:")) folderId = d.key.removePrefix("folder:") else byKey[d.key]?.let(::launch) },
                                onAppLong = { d ->
                                    when {
                                        d.key.startsWith("seraphic:") -> openShortcut(d.key)
                                        d.key.startsWith("folder:") -> folderId = d.key.removePrefix("folder:")
                                        d.key in st.hidden -> { a.store.setHidden(d.key, false); say("${d.label} is back in your list") }
                                        else -> sheetKey = d.key
                                    }
                                },
                                onClose = { route = Route.Home },
                            )
                        }
                        Route.Search -> {
                            BackHandler { kb?.hide(); route = Route.Drawer }
                            val q = query.trim()
                            val results = remember(q, apps, st.renamed, st.hidden) {
                                if (q.isEmpty()) emptyList() else apps.filter { it.key !in st.hidden }
                                    .map { it to label(it) }
                                    .filter { (_, l) -> l.contains(q, true) || l.split(' ').any { w -> w.startsWith(q, true) } }
                                    .sortedWith(compareBy({ if (it.second.startsWith(q, true)) 0 else 1 }, { it.second.length }))
                                    .map { (ai, l) -> DrawerApp(ai.key, l) } + Shortcuts.match(q)
                            }
                            val contactsOk = remember(resumeTick) { Perms.contacts(ctx) }
                            var contacts by remember { mutableStateOf(emptyList<SearchContact>()) }
                            LaunchedEffect(q, contactsOk) {
                                contacts = if (q.length >= 2 && contactsOk) Contacts.search(ctx, q).map { SearchContact(it.name, it.type.ifEmpty { "Phone" }, it.number) } else emptyList()
                            }
                            SearchScreen(
                                query, { query = it }, results, contacts, contactsOk,
                                onApp = { d -> kb?.hide(); query = ""; if (d.key.startsWith("seraphic:")) openShortcut(d.key) else { byKey[d.key]?.let(::launch); route = Route.Home } },
                                onCall = { Apps.call(ctx, it.number) }, onText = { Apps.sms(ctx, it.number) },
                                onAllowContacts = { permLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                onAddToday = { a.store.addTodo(it); say("Added to Today"); query = "" },
                                onWeb = { Apps.web(ctx, it) },
                                onClose = { kb?.hide(); route = Route.Drawer },
                            )
                        }
                        Route.Widgets -> {
                            BackHandler { route = Route.Home }
                            WidgetsScreen(
                                st.grids, st.widgets, wdata,
                                WidgetPageActions(
                                    onClose = { route = Route.Home },
                                    onAdd = { g -> widgetGrid = g; widgetPicker = true },
                                    onOptions = { widgetEdit = it },
                                    onCfg = { id, cfg -> a.store.editWidget(id) { it.copy(cfg = cfg) } },
                                    onPlace = { id, g, before -> a.store.placeWidget(id, g, before) },
                                    onNewGrid = { a.store.addGrid("Grid ${st.grids.size + 1}") },
                                    onRenameGrid = { i, n -> a.store.renameGrid(i, n) },
                                    onRemoveGrid = { i -> a.store.removeGrid(i); say("Grid removed") },
                                ),
                            )
                        }
                        Route.Today -> {
                            BackHandler { kb?.hide(); route = Route.Home }
                            TodayScreen(
                                SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now)), st.todos,
                                onToggle = { a.store.toggleTodo(it) }, onDelete = { a.store.deleteTodo(it) }, onMove = { f, t -> a.store.moveTodo(f, t) },
                                onAdd = { t, n -> a.store.addTodo(t, n) }, onClose = { kb?.hide(); route = Route.Home },
                                onClearDone = { a.store.update { it.copy(todos = it.todos.filterNot { t -> t.done }) } },
                                onPickTime = { set ->
                                    val c = java.util.Calendar.getInstance()
                                    TimePickerDialog(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert, { _, h, m ->
                                        val cal = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m) }
                                        set(timeLabel(ctx, cal.timeInMillis))
                                    }, c.get(java.util.Calendar.HOUR_OF_DAY) + 1, 0, DateFormat.is24HourFormat(ctx)).show()
                                },
                                autoFocus = st.todos.isEmpty(),
                            )
                        }
                        Route.Intentions -> {
                            BackHandler { route = Route.Home }
                            val stats = with(Store.Companion) { st.stats.rolled() }
                            IntentionsScreen(
                                stats.skipped, stats.wonBackMs,
                                st.rules.values.map { r -> RuleRow(r.pkg, pkgLabel(r.pkg), ruleSummary(r), todayUsage.firstOrNull { it.pkg == r.pkg }?.ms ?: 0) }
                                    .sortedByDescending { it.todayMs },
                                onBack = { route = Route.Home }, onAdd = { picker = Pick.Rule },
                                onRule = { rulePkg = it; ruleBack = Route.Intentions; route = Route.Rule },
                            )
                        }
                        Route.Rule -> {
                            val p = rulePkg
                            BackHandler { route = ruleBack }
                            if (p == null) LaunchedEffect(Unit) { route = Route.Intentions } else RuleScreen(
                                pkgLabel(p), st.rules[p] ?: Rule(p), p in st.rules,
                                onBack = { route = ruleBack },
                                onSave = { r -> a.store.setRule(r); say("Saved"); route = ruleBack },
                                onRemove = { a.store.removeRule(p); say("${pkgLabel(p)} opens freely again"); route = ruleBack },
                            )
                        }
                        Route.Blocks -> {
                            BackHandler { route = Route.Home }
                            val n = System.currentTimeMillis()
                            BlocksScreen(
                                focusMinutes, { focusMinutes = it },
                                onStartFocus = { a.store.startFocus(focusMinutes, Defaults.focusApps(ctx).toSet(), "Focus"); route = Route.Home },
                                focusLine = "Only Phone, Messages and Maps stay open.",
                                active = st.blocks.filter { it.until > n }.map { b -> activeBlock(b, n) { pkgLabel(it) } },
                                schedules = st.schedules.map { s -> ScheduleRow(s.id, s.name, scheduleLine(s), s.on && s.pkgs.isNotEmpty(), scheduleIcon(s.id)) },
                                partner = st.partner?.name,
                                onBack = { route = Route.Home }, onAdd = { newBlock = emptySet() },
                                onSchedule = { id -> schedDraft = st.schedules.firstOrNull { it.id == id }; route = Route.Schedule },
                                onToggleSchedule = { id, on ->
                                    val s = st.schedules.first { it.id == id }
                                    if (on && s.pkgs.isEmpty()) { schedDraft = s.copy(on = true); route = Route.Schedule; say("Pick the apps it rests first") }
                                    else a.store.setSchedule(s.copy(on = on))
                                },
                                onBlock = { id ->
                                    val b = st.blocks.firstOrNull { it.id == id }
                                    if (b?.unlock == Unlock.Easy) { a.store.endBlock(id); say("Block ended") }
                                    else say("Open the app to unlock it early")
                                },
                                onPartner = { partnerSheet = true },
                            )
                        }
                        Route.Schedule -> {
                            BackHandler { route = Route.Blocks }
                            val d = schedDraft
                            if (d == null) LaunchedEffect(Unit) { route = Route.Blocks } else ScheduleScreen(
                                d, appsLine(d.pkgs.map { pkgLabel(it) }),
                                onBack = { route = Route.Blocks },
                                onSave = { s -> a.store.setSchedule(s.copy(on = s.on || s.pkgs.isNotEmpty())); say("Saved"); route = Route.Blocks },
                                onPickTime = { min, set ->
                                    TimePickerDialog(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert, { _, h, m -> set(h * 60 + m) },
                                        min / 60, min % 60, DateFormat.is24HourFormat(ctx)).show()
                                },
                                onApps = { cur -> schedDraft = cur; picker = Pick.Schedule },
                            )
                        }
                    }
                }

                // ---- overlays
                val sheetApp = sheetKey?.let { byKey[it] }
                val usage = sheetApp?.let { ap -> todayUsage.firstOrNull { it.pkg == ap.pkg } }
                val inFolder = sheetApp?.let { ap -> st.folders.firstOrNull { ap.key in it.apps }?.name }
                AppSheet(
                    sheetApp?.let {
                        AppSheetData(
                            it.key, it.pkg, label(it),
                            if (!Usage.granted(ctx)) "Usage access is off"
                            else if (usage == null) "Not opened today" else "${Usage.fmt(usage.ms)} today · opened ${usage.opens} ${if (usage.opens == 1) "time" else "times"}",
                            it.key in st.home, inFolder,
                            st.rules[it.pkg]?.let(::ruleSummary),
                            st.blocks.firstOrNull { b -> b.active(System.currentTimeMillis()) && it.pkg in b.pkgs }?.let { "Blocked now" },
                        )
                    },
                    st.folders.map { it.name }, onDismiss = { sheetKey = null },
                    AppSheetActions(
                        onRename = { v -> sheetKey?.let { a.store.rename(it, v) }; sheetKey = null },
                        onFolder = { name -> sheetKey?.let { a.store.addToFolder(it, name) }; say("Moved to $name"); sheetKey = null },
                        onRemoveFromFolder = { sheetKey?.let { a.store.removeFromFolder(it) }; sheetKey = null },
                        onHide = { sheetKey?.let { a.store.setHidden(it, true) }; say("Hidden. Find it under Hidden in your app list."); sheetKey = null },
                        onInfo = { sheetApp?.let { Apps.appInfo(ctx, it.pkg) }; sheetKey = null },
                        onToggleHome = {
                            sheetKey?.let { k ->
                                if (k !in st.home && st.home.size >= 7) say("Home holds 7. Remove one first.") else a.store.toggleHome(k)
                            }
                        },
                        onIntention = { sheetApp?.let { rulePkg = it.pkg; ruleBack = route; route = Route.Rule }; sheetKey = null },
                        onBlock = { sheetApp?.let { newBlock = setOf(it.pkg) }; sheetKey = null },
                        onGrayscale = { say("Per-app grayscale arrives in a later update") },
                        onUninstall = { sheetApp?.let { Apps.uninstall(ctx, it.pkg) }; sheetKey = null },
                    ),
                )

                val folder = st.folders.firstOrNull { it.id == folderId }
                FolderPanel(
                    folder?.let { f -> FolderView(f.id, f.name, f.apps.mapNotNull { byKey[it] }.map { DrawerApp(it.key, label(it)) }) },
                    onDismiss = { folderId = null },
                    onOpen = { d -> byKey[d.key]?.let(::launch); folderId = null },
                    onMove = { from, to -> folder?.let { a.store.reorderFolder(it.id, from, to) } },
                    onRename = { n -> folder?.let { a.store.renameFolder(it.id, n) } },
                    onAddApps = { pickFor = folderId; folderId = null },
                )
                val pickFolder = st.folders.firstOrNull { it.id == pickFor }
                PickAppsSheet(
                    pickFolder != null, "Add to ${pickFolder?.name ?: ""}",
                    apps.filter { it.key !in st.hidden }.map { DrawerApp(it.key, label(it)) }, pickFolder?.apps?.toSet() ?: emptySet(),
                    onToggle = { k -> pickFolder?.let { f -> if (k in f.apps) a.store.removeFromFolder(k) else a.store.addToFolder(k, f.name) } },
                    onDismiss = { val id = pickFor; pickFor = null; if (st.folders.any { it.id == id }) folderId = id },
                )
                HomeOptionsSheet(
                    options, st.theme.ordinal, remember(resumeTick, options) { Perms.isHome(ctx) }, onDismiss = { options = false },
                    onTheme = { i -> a.store.update { it.copy(theme = ThemeMode.entries[i]) } },
                    onEditHome = { options = false; editingHome = true; route = Route.Essentials },
                    onSetHome = { options = false; requestHome() },
                    onPermissions = { options = false; route = Route.Permissions },
                    version = BuildConfigLite.version(ctx),
                    onIntentions = { options = false; route = Route.Intentions },
                    onBlocks = { options = false; route = Route.Blocks },
                    onLockScreen = { options = false; lockSheet = true },
                )

                // ---- Phase 2 sheets
                val durations = remember(newBlock) { blockDurations() }
                NewBlockSheet(
                    newBlock != null && picker == null, (newBlock ?: emptySet()).map { it to pkgLabel(it) }, durations,
                    onRemoveApp = { p -> newBlock = newBlock?.minus(p) }, onAddApps = { picker = Pick.Block },
                    onBlock = { d, u ->
                        val pk = newBlock ?: emptySet()
                        val days = (d.until - System.currentTimeMillis()) / 86_400_000L
                        a.store.addBlock(Block(name = if (days >= 6) "detox" else "", pkgs = pk, until = d.until, unlock = u))
                        say("Blocked ${d.button}"); newBlock = null
                    },
                    onDismiss = { newBlock = null },
                )
                val pickList = remember(apps) {
                    apps.distinctBy { it.pkg }.filter { !Guard.exempt(ctx, it.pkg) }.map { DrawerApp(it.pkg, st.renamed[it.key] ?: it.label) }.sortedBy { it.label.lowercase() }
                }
                PickAppsSheet(
                    picker != null,
                    when (picker) { Pick.Rule -> "Add an intention"; Pick.Block -> "Apps to block"; else -> "Apps it rests" },
                    if (picker == Pick.Rule) pickList.filter { it.key !in st.rules } else pickList,
                    when (picker) { Pick.Block -> newBlock ?: emptySet(); Pick.Schedule -> schedDraft?.pkgs ?: emptySet(); else -> emptySet() },
                    onToggle = { p ->
                        when (picker) {
                            Pick.Rule -> { picker = null; rulePkg = p; ruleBack = Route.Intentions; route = Route.Rule }
                            Pick.Block -> newBlock = (newBlock ?: emptySet()).let { if (p in it) it - p else it + p }
                            Pick.Schedule -> schedDraft = schedDraft?.let { s -> s.copy(pkgs = if (p in s.pkgs) s.pkgs - p else s.pkgs + p) }
                            null -> {}
                        }
                    },
                    onDismiss = { picker = null },
                )
                var codeTick by remember { mutableStateOf(0L) }
                LaunchedEffect(partnerSheet) { while (partnerSheet) { codeTick = System.currentTimeMillis(); delay(1000) } }
                PartnerSheet(
                    partnerSheet, st.partner?.name, st.partner?.secret?.let { FriendCode.pretty(it) },
                    st.holding.map { it.name to FriendCode.code(it.secret, codeTick.coerceAtLeast(1)) },
                    (FriendCode.msLeft(codeTick.coerceAtLeast(1)) / 1000).let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" },
                    onCreate = { n -> a.store.update { it.copy(partner = Partner(n, FriendCode.newSecret())) } },
                    onRemove = { a.store.update { it.copy(partner = null) } },
                    onShare = {
                        st.partner?.let { p ->
                            Apps.safeStart(ctx, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                                "Will you hold my Seraphic unlock codes? In Seraphic: Blocks → Accountability → Hold a code. Key: ${FriendCode.pretty(p.secret)}").let { Intent.createChooser(it, "Send key") })
                        }
                    },
                    onHold = { n, k -> a.store.update { it.copy(holding = it.holding.filterNot { h -> h.name == n } + Holding(n, k.filter { c -> c.isLetterOrDigit() })) } },
                    onDropHolding = { n -> a.store.update { it.copy(holding = it.holding.filterNot { h -> h.name == n }) } },
                    onDismiss = { partnerSheet = false },
                )
                val walls = remember(lockSheet) { if (lockSheet) LockWalls.thumbs(ctx) else emptyList() }
                fun setWall(i: Int, target: WallTarget, msg: String?) {
                    lockBusy = true
                    scope.launch {
                        val ok = Wallpapers.apply(ctx, i, target)
                        lockBusy = false
                        if (ok) { a.store.update { it.copy(lockWall = i, wallDay = Store.today()) }; msg?.let(::say) }
                        else say("This phone didn't accept the wallpaper")
                    }
                }
                LockWallSheet(
                    lockSheet, walls, st.lockWall, lockBusy,
                    WallPrefs(st.wallFreq, st.wallTarget, st.wallPin, st.wallShuffle),
                    WallActions(
                        onPick = { i ->
                            val where = when (st.wallTarget) { WallTarget.Lock -> "lock screen"; WallTarget.Home -> "home screen"; WallTarget.Both -> "lock and home screens" }
                            // Picking a different picture releases a pin on another one.
                            if (st.wallPin >= 0 && st.wallPin != i) a.store.update { it.copy(wallPin = -1) }
                            setWall(i, st.wallTarget, "${LockWalls.names[i]} is on your $where")
                        },
                        onFreq = { f -> a.store.update { it.copy(wallFreq = f) }; say(when (f) { WallFreq.Daily -> "A new wallpaper each day"; WallFreq.EveryLock -> "A new wallpaper each time you lock"; WallFreq.Off -> "Rotation off" }) },
                        onTarget = { t -> a.store.update { it.copy(wallTarget = t) }; if (st.lockWall >= 0) setWall(st.lockWall, t, null) },
                        onShuffle = { v -> a.store.update { it.copy(wallShuffle = v) } },
                        onPin = { v -> if (st.lockWall >= 0) { a.store.update { it.copy(wallPin = if (v) st.lockWall else -1) }; say(if (v) "${LockWalls.names[st.lockWall]} pinned" else "Unpinned") } },
                    ),
                    onDismiss = { lockSheet = false },
                )
                WidgetPickerSheet(widgetPicker, wdata.copy(live = false), onAdd = { p ->
                    a.store.addWidget(p.copy(grid = widgetGrid.coerceIn(0, st.grids.size - 1))); widgetPicker = false; route = Route.Widgets
                    say("${Catalog.get(p.kind)?.name ?: "Widget"} added. Hold it to rearrange")
                }, onDismiss = { widgetPicker = false }, onApp = { addHosted(it) })
                val editing = st.widgets.firstOrNull { it.id == widgetEdit }
                WidgetOptionsSheet(
                    editing, st.grids, wdata,
                    onChange = { p -> if (p.grid != editing?.grid) a.store.placeWidget(p.id, p.grid, null); a.store.editWidget(p.id) { p } },
                    onRemove = {
                        // Give another app's widget id back to the system so its app stops updating it.
                        if (editing?.kind == "app.host") editing.cfg["id"]?.toIntOrNull()?.let { app.seraphic.sys.AppHost.delete(ctx, it) }
                        widgetEdit?.let { a.store.removeWidget(it) }; widgetEdit = null; say("Widget removed")
                    },
                    onDismiss = { widgetEdit = null },
                )
                Toast(if (toast != null) toastText else null)
            }
        }
    }
}

private fun timeLabel(ctx: android.content.Context, t: Long): String =
    if (DateFormat.is24HourFormat(ctx)) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
    else SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t)).lowercase(Locale.getDefault()).replace(":00", "")

private fun homeState(
    st: Settings, byKey: Map<String, AppInfo>, now: Long, battery: Int, next: NextEvent?, screenMs: Long,
    ctx: android.content.Context,
): HomeState {
    val is24 = DateFormat.is24HourFormat(ctx)
    val time = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now))
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now))
    val sub = next?.let { "${it.title} at ${SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(it.begin))}" }
        ?: if (Perms.calendar(ctx)) "Nothing else on the calendar today" else "Battery $battery%"
    val items = st.home.mapNotNull { id ->
        if (id.startsWith("folder:")) st.folders.firstOrNull { it.id == id.removePrefix("folder:") }?.let { f ->
            HomeItem(id, f.name, f.apps.count { byKey.containsKey(it) })
        } else byKey[id]?.let { HomeItem(id, st.renamed[id] ?: it.label) }
    }
    return HomeState(time, date, sub, battery, st.todos, items, if (Usage.granted(ctx)) "${Usage.fmt(screenMs)} today" else "Screen time off")
}

/** Seraphic's own screens, findable from the app list and search like any app. */
object Shortcuts {
    val all = listOf(
        DrawerApp("seraphic:options", "Seraphic"),
        DrawerApp("seraphic:intentions", "Intentions"),
        DrawerApp("seraphic:blocks", "Blocks & focus"),
        DrawerApp("seraphic:lock", "Lock screen"),
        DrawerApp("seraphic:widgets", "Widgets"),
    )
    private val words = mapOf(
        "seraphic:options" to "seraphic settings options theme home permissions",
        "seraphic:intentions" to "seraphic intentions pause rules budget limit sessions",
        "seraphic:blocks" to "seraphic blocks block focus schedule detox strict partner",
        "seraphic:lock" to "seraphic lock screen wallpaper wallpapers rotate gallery eclipse seraph horizon constellation crescent dawn feather grace halo ophanim orrery starfall",
        "seraphic:widgets" to "seraphic widgets widget add clock analog world countdown sun moon alarm timer weather air music player battery steps toggles pass people quote photo watchlist stack",
    )
    fun match(q: String) = if (q.length < 2) emptyList() else all.filter { d ->
        d.label.contains(q, true) || words.getValue(d.key).split(' ').any { it.startsWith(q, true) }
    }
}

object BuildConfigLite {
    fun version(ctx: android.content.Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" }.getOrDefault("")
}

/** Sensible starting picks, found by asking Android which apps handle each everyday job. */
object Defaults {
    private fun pkgFor(ctx: android.content.Context, i: Intent): String? =
        runCatching { ctx.packageManager.resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }
            .getOrNull()?.takeIf { it != "android" && !it.contains("resolver") }

    fun essentials(ctx: android.content.Context, apps: List<AppInfo>): List<String> {
        val wanted = listOfNotNull(
            pkgFor(ctx, Intent(Intent.ACTION_DIAL)),
            pkgFor(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
            pkgFor(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=cafe"))),
            pkgFor(ctx, Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build())),
            "com.google.android.keep", "com.samsung.android.app.notes",
            "com.spotify.music",
            pkgFor(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
            pkgFor(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS)),
        ).distinct()
        return wanted.mapNotNull { p -> apps.firstOrNull { it.pkg == p }?.key }
    }

    /** Phone, Messages and Maps: the apps a focus session leaves open. */
    fun focusApps(ctx: android.content.Context): List<String> = listOfNotNull(
        pkgFor(ctx, Intent(Intent.ACTION_DIAL)),
        pkgFor(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
        pkgFor(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=cafe"))),
    )

    private val usual = listOf(
        "com.instagram.android", "com.google.android.youtube", "com.twitter.android", "com.reddit.frontpage",
        "com.netflix.mediaclient", "com.snapchat.android", "com.facebook.katana", "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill", "in.mohalla.video", "com.linkedin.android", "com.pinterest",
    )

    fun distractions(ctx: android.content.Context, apps: List<AppInfo>, week: WeekUsage?, home: List<String>): List<Distraction> {
        val homePkgs = home.mapNotNull { k -> apps.firstOrNull { it.key == k }?.pkg }.toSet()
        val launchable = apps.associateBy { it.pkg }
        val fromUsage = week?.perApp.orEmpty()
            .filter { it.pkg in launchable && it.pkg !in homePkgs && it.ms > 5 * 60_000 }
            .map { Distraction(it.pkg, launchable.getValue(it.pkg).label, it.ms) }
        val known = usual.filter { it in launchable && fromUsage.none { d -> d.pkg == it } }
            .map { Distraction(it, launchable.getValue(it).label, 0) }
        val ranked = (fromUsage.filter { it.pkg in usual } + fromUsage.filter { it.pkg !in usual } + known)
        return ranked.distinctBy { it.pkg }.take(6)
    }
}

enum class Pick { Rule, Block, Schedule }

private fun clockLabel(t: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t)).lowercase(Locale.getDefault())

private fun hm(min: Int): String {
    val h = min / 60; val m = min % 60
    val hh = if (h % 12 == 0) 12 else h % 12
    return "$hh:${m.toString().padStart(2, '0')}"
}

fun scheduleLine(s: Schedule): String {
    val days = when (s.days and 0b1111111) {
        0b1111111 -> "Every day"; 0b0011111 -> "Mon–Fri"; 0b0111111 -> "Mon–Sat"; 0b1100000 -> "Weekends"
        else -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").filterIndexed { i, _ -> s.days and (1 shl i) != 0 }.joinToString(", ").ifEmpty { "No days" }
    }
    val fromAm = s.from < 720; val toAm = s.to < 720
    val time = if (fromAm == toAm) "${hm(s.from)} – ${hm(s.to)} ${if (toAm) "am" else "pm"}"
    else "${hm(s.from)} ${if (fromAm) "am" else "pm"} – ${hm(s.to)} ${if (toAm) "am" else "pm"}"
    val apps = if (s.pkgs.isEmpty()) "no apps yet" else "${s.pkgs.size} ${if (s.pkgs.size == 1) "app" else "apps"}"
    return "$days · $time · $apps"
}

fun scheduleIcon(id: String) = when (id) { "wind" -> I.moon; "morn" -> I.leaf; "study" -> I.book; else -> I.clock }

fun appsLine(labels: List<String>): String = when {
    labels.isEmpty() -> "None yet"
    labels.size <= 4 -> labels.joinToString(", ")
    else -> labels.take(4).joinToString(", ") + " +${labels.size - 4}"
}

fun activeBlock(b: Block, now: Long, label: (String) -> String): ActiveBlock {
    val names = b.pkgs.map(label).sorted()
    val who = if (names.size <= 2) names.joinToString(", ") else "${names.take(2).joinToString(", ")} +${names.size - 2}"
    val totalDays = ((b.until - b.start) / 86_400_000L).toInt()
    val mode = b.unlock.name.lowercase().let { if (it == "locked") "strict" else it }
    val leftMs = b.until - now
    val left = when {
        leftMs >= 2 * 86_400_000L -> "${leftMs / 86_400_000L}d left"
        leftMs >= 3_600_000L -> "${leftMs / 3_600_000L}h ${leftMs / 60_000 % 60}m left"
        else -> "${(leftMs / 60_000).coerceAtLeast(1)}m left"
    }
    return if (totalDays >= 2) {
        val day = ((now - b.start) / 86_400_000L + 1).toInt()
        ActiveBlock(b.id, "$who · $totalDays-day ${b.name.ifBlank { "block" }}", "Day $day of $totalDays · $mode", left)
    } else ActiveBlock(b.id, who, "Until ${clockLabel(b.until)} · $mode", left)
}

/** The design's durations, resolved to real end times now. */
fun blockDurations(now: Long = System.currentTimeMillis()): List<Duration> {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = now }
    val h = c.get(java.util.Calendar.HOUR_OF_DAY)
    fun at(dayOffset: Int, hour: Int) = java.util.Calendar.getInstance().apply {
        timeInMillis = now; add(java.util.Calendar.DAY_OF_YEAR, dayOffset)
        set(java.util.Calendar.HOUR_OF_DAY, hour); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val evening = if (h < 17) Duration("Until 6 pm", "until 6 pm", at(0, 18)) else Duration("Until midnight", "until midnight", at(1, 0))
    return listOf(
        Duration("1h", "for 1 hour", now + 3_600_000L),
        Duration("2h", "for 2 hours", now + 7_200_000L),
        evening,
        Duration("Tomorrow", "through tomorrow", at(2, 0)),
        Duration("7 days", "for 7 days", now + 7 * 86_400_000L),
        Duration("30 days", "for 30 days", now + 30 * 86_400_000L),
    )
}
