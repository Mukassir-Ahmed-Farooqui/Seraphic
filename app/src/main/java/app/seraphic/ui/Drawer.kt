package app.seraphic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

data class DrawerApp(val key: String, val label: String, val folderCount: Int = 0)

private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
private fun letterOf(s: String): Char = s.firstOrNull()?.uppercaseChar()?.let { if (it in 'A'..'Z') it else '#' } ?: '#'

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    apps: List<DrawerApp>, filters: List<Pair<String, Int>>, activeFilter: Int, onFilter: (Int) -> Unit,
    onSearch: () -> Unit, onApp: (DrawerApp) -> Unit, onAppLong: (DrawerApp) -> Unit, onClose: () -> Unit,
    scrubLetter: Char? = null, listState: LazyListState = rememberLazyListState(),
) = Screen {
    val c = S
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ins = LocalInsets.current
    val density = LocalDensity.current

    // Section index: letter -> lazy index
    val rows = remember(apps) {
        val out = ArrayList<Any>()
        var last: Char? = null
        apps.forEach { a -> val l = letterOf(a.label); if (l != last) { out += l; last = l }; out += a }
        out
    }
    val letterIndex = remember(rows) { rows.withIndex().filter { it.value is Char }.associate { (it.value as Char) to it.index } }

    var scrub by remember { mutableStateOf(scrubLetter) }
    var pull by remember { mutableStateOf(0f) }
    val closeOnPull = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0) {
                    pull += available.y
                    if (pull > with(density) { 110.dp.toPx() }) { pull = 0f; onClose() }
                } else if (available.y <= 0f) pull = 0f
                return Offset.Zero
            }
        }
    }

    Body(padEnd = 44.dp) {
        InputBox(Modifier.padding(top = 14.dp).tap(scaleTo = 0.99f, onClick = onSearch), height = 48.dp) {
            Ico(I.search, size = 18.dp)
            Txt("Search apps, contacts, web", T.ui(15.5f), color = c.faint)
        }
        Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filters.forEachIndexed { i, (name, n) ->
                Chip(if (n >= 0) "$name $n" else name, on = i == activeFilter, height = 30.dp, fontSize = 12.5f, onClick = { onFilter(i) })
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().nestedScroll(closeOnPull),
            state = listState,
            contentPadding = PaddingValues(bottom = 120.dp + ins.bottomExtra),
        ) {
            items(rows.size, key = { i -> rows[i].let { if (it is DrawerApp) it.key else "L$it" } }) { i ->
                when (val r = rows[i]) {
                    is Char -> Txt(r.toString(), T.mono(11.5f), Modifier.padding(top = 14.dp, bottom = 4.dp), color = c.faint)
                    is DrawerApp -> Row(
                        Modifier.fillMaxWidth().combinedClickable(
                            remember { MutableInteractionSource() }, null,
                            onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onAppLong(r) },
                            onClick = { onApp(r) },
                        ).padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(r.label, T.serif(25f, 1.2f), maxLines = 1)
                        if (r.folderCount > 0) FolderPill(r.folderCount, Modifier.padding(start = 8.dp))
                    }
                }
            }
            if (apps.isEmpty()) item { Txt("Nothing here yet.", T.small, Modifier.padding(top = 24.dp), color = c.muted) }
        }
    }

    // Alphabet scrubber: right 10, top 150, 21dp per letter
    val top = ins.top + 110.dp
    Column(
        Modifier.align(Alignment.TopEnd).padding(top = top, end = 10.dp).width(22.dp)
            .pointerInput(letterIndex) {
                val rowH = 21.dp.toPx()
                fun pick(y: Float) {
                    val l = LETTERS[(y / rowH).toInt().coerceIn(0, 25)]
                    if (l != scrub) {
                        scrub = l
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val target = letterIndex[l] ?: letterIndex.entries.firstOrNull { it.key >= l }?.value
                        if (target != null) scope.launch { listState.scrollToItem(target) }
                    }
                }
                detectVerticalDragGestures(
                    onDragStart = { pick(it.y) }, onDragEnd = { scrub = null }, onDragCancel = { scrub = null },
                    onVerticalDrag = { ch, _ -> ch.consume(); pick(ch.position.y) },
                )
            }
            .pointerInput(letterIndex) {
                detectTapGestures(onPress = {
                    val l = LETTERS[(it.y / 21.dp.toPx()).toInt().coerceIn(0, 25)]
                    (letterIndex[l] ?: letterIndex.entries.firstOrNull { e -> e.key >= l }?.value)?.let { t -> scope.launch { listState.scrollToItem(t) } }
                })
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LETTERS.forEach { l ->
            val on = l == scrub
            Box(Modifier.height(21.dp).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Txt(l.toString(), T.mono(10f, if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) c.halo else if (letterIndex.containsKey(l)) c.faint else c.faint.copy(alpha = 0.45f), align = TextAlign.Center)
            }
        }
    }
    // Bubble beside the active letter: right 46, centred on the letter
    val s = scrub
    AnimatedVisibility(
        s != null, Modifier.align(Alignment.TopEnd)
            .padding(end = 46.dp)
            .offset(y = top + 21.dp * (LETTERS.indexOf(s ?: 'A')) - 22.dp),
        enter = fadeIn(tween(100)) + scaleIn(tween(140), 0.6f), exit = fadeOut(tween(160)) + scaleOut(tween(160), 0.8f),
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(c.halo), contentAlignment = Alignment.Center) {
            Txt((s ?: ' ').toString(), T.serif(30f, 1f), color = c.onHalo)
        }
    }
    FadeBottom(120.dp)
}

// ---------------------------------------------------------------- 13 Search
data class SearchContact(val name: String, val sub: String, val number: String)

@Composable
fun SearchScreen(
    query: String, onQuery: (String) -> Unit, apps: List<DrawerApp>, contacts: List<SearchContact>, contactsAllowed: Boolean,
    onApp: (DrawerApp) -> Unit, onCall: (SearchContact) -> Unit, onText: (SearchContact) -> Unit, onAllowContacts: () -> Unit,
    onAddToday: (String) -> Unit, onWeb: (String) -> Unit, onClose: () -> Unit, autoFocus: Boolean = true,
) = Screen {
    val c = S
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { fr.requestFocus() } }
    val q = query.trim()
    Body {
        InputBox(Modifier.padding(top = 14.dp), height = 52.dp, focused = true) {
            Ico(I.search, size = 18.dp)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Txt("Search apps, contacts, web", T.ui(15.5f), color = c.faint)
                BasicTextField(
                    query, onQuery, Modifier.fillMaxWidth().focusRequester(fr), singleLine = true,
                    textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { apps.firstOrNull()?.let(onApp) ?: if (q.isNotEmpty()) onWeb(q) else Unit }),
                )
            }
            Ico(I.x, Modifier.tap(scaleTo = 0.85f) { if (query.isEmpty()) onClose() else onQuery("") }, size = 18.dp, tint = c.muted)
        }
        if (q.isNotEmpty()) {
            Column(Modifier.fillMaxWidth()) {
                if (apps.isNotEmpty()) {
                    Eyebrow("Apps", Modifier.padding(top = 22.dp))
                    apps.take(4).forEachIndexed { i, a ->
                        Row(
                            Modifier.fillMaxWidth().padding(top = if (i == 0) 6.dp else 2.dp).tap(scaleTo = 0.99f) { onApp(a) },
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Text(highlight(a.label, q, c.halo), color = if (i == 0) c.text else c.muted, style = T.serif(if (i == 0) 30f else 24f), maxLines = 1)
                            if (i == 0) Txt("↵ to open", T.xs, color = c.muted)
                        }
                    }
                    Hair(Modifier.padding(vertical = 16.dp))
                } else androidx.compose.foundation.layout.Spacer(Modifier.height(22.dp))
                Eyebrow("Contacts")
                if (!contactsAllowed) {
                    Li(last = true, onClick = onAllowContacts) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(c.s2), contentAlignment = Alignment.Center) { Ico(I.user, size = 15.dp, tint = c.muted) }
                        LiText("Search your contacts too", "Allow once, stays on this phone", Modifier.weight(1f))
                        Ico(I.right, size = 18.dp, tint = c.faint)
                    }
                } else if (contacts.isEmpty()) {
                    Txt("No contacts match", T.small, Modifier.padding(vertical = 15.dp), color = c.faint)
                }
                contacts.forEachIndexed { i, ct ->
                    Li(last = i == contacts.lastIndex, onClick = { onCall(ct) }) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(c.s2), contentAlignment = Alignment.Center) {
                            Txt(initials(ct.name), T.small)
                        }
                        Column(Modifier.weight(1f)) {
                            androidx.compose.material3.Text(highlight(ct.name, q, c.halo), color = c.text, style = T.ui(15.5f), maxLines = 1)
                            Txt(ct.sub, T.small, Modifier.padding(top = 2.dp), color = c.muted)
                        }
                        Ico(I.phone, Modifier.tap(scaleTo = 0.85f) { onCall(ct) }, size = 18.dp, tint = c.muted)
                        Ico(I.msg, Modifier.tap(scaleTo = 0.85f) { onText(ct) }, size = 18.dp, tint = c.muted)
                    }
                }
                Eyebrow("Actions", Modifier.padding(top = 16.dp))
                Li(onClick = { onAddToday(q) }) {
                    Ico(I.plus, size = 18.dp, tint = c.muted); Txt("Add “$q” to Today", T.ui(15.5f), Modifier.weight(1f), maxLines = 1)
                }
                Li(last = true, onClick = { onWeb(q) }) {
                    Ico(I.globe, size = 18.dp, tint = c.muted); Txt("Search the web for “$q”", T.ui(15.5f), Modifier.weight(1f), maxLines = 1)
                }
            }
        } else {
            Eyebrow("Try", Modifier.padding(top = 22.dp))
            Txt("An app, a friend, or anything for Today.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
        }
    }
}

fun initials(n: String): String = n.split(' ', '.').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase(Locale.getDefault()) }

fun highlight(text: String, q: String, color: androidx.compose.ui.graphics.Color) = buildAnnotatedString {
    val i = text.indexOf(q, ignoreCase = true)
    if (q.isEmpty() || i < 0) { append(text); return@buildAnnotatedString }
    append(text.substring(0, i))
    withStyle(SpanStyle(color = color)) { append(text.substring(i, i + q.length)) }
    append(text.substring(i + q.length))
}
