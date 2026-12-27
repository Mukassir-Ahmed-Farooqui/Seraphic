package app.seraphic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------- 14 Folder
data class FolderView(val id: String, val name: String, val apps: List<DrawerApp>)

@Composable
fun BoxScope.FolderPanel(
    folder: FolderView?, onDismiss: () -> Unit, onOpen: (DrawerApp) -> Unit, onMove: (Int, Int) -> Unit,
    onRename: (String) -> Unit, onAddApps: () -> Unit, previewDragIndex: Int = -1,
) {
    val c = S
    Panel(folder != null, onDismiss) {
        val f = folder ?: return@Panel
        var editing by remember(f.id) { mutableStateOf(false) }
        var name by remember(f.id) { mutableStateOf(f.name) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (editing) {
                val fr = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
                BasicTextField(
                    name, { name = it }, Modifier.weight(1f).focusRequester(fr), singleLine = true,
                    textStyle = T.h2.copy(fontSize = T.serif(30f).fontSize, color = c.text), cursorBrush = SolidColor(c.halo),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { editing = false; onRename(name) }),
                )
            } else Txt(f.name, T.h2.copy(fontSize = T.serif(30f).fontSize), Modifier.weight(1f).tap(scaleTo = 0.98f) { editing = true }, maxLines = 1)
            Txt("Done", T.small, Modifier.tap { if (editing) { editing = false; onRename(name) } else onDismiss() }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), color = c.halo)
        }
        Txt("Drag to reorder · tap name to rename folder", T.xs, Modifier.padding(horizontal = 10.dp).padding(top = 4.dp), color = c.muted)
        ReorderColumn(f.apps, { it.key }, onMove, Modifier.padding(top = 14.dp), spacing = 4.dp) { a, i, dragging, drag ->
            val lifted = dragging || i == previewDragIndex
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth()
                    .then(if (lifted) Modifier.padding(start = 8.dp).rotate(-1f).shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black).clip(shape).background(c.s3) else Modifier.clip(shape))
                    .then(drag)
                    .tap(scaleTo = 0.99f) { onOpen(a) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Ico(I.grip, size = 18.dp, tint = c.faint)
                Txt(a.label, T.serif(26f), Modifier.weight(1f), maxLines = 1)
                if (lifted) Txt("moving", T.xs, color = c.halo)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).tap(onClick = onAddApps).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
        ) { Ico(I.plus, size = 18.dp, tint = c.muted); Txt("Add apps", T.small, color = c.muted) }
    }
}

// ---------------------------------------------------------------- 15 App actions
data class AppSheetData(
    val key: String, val pkg: String, val label: String, val usageLine: String,
    val onHome: Boolean, val inFolder: String?, val intention: String? = null, val blocked: String? = null,
)

enum class SheetMode { Main, Rename, Folder }

class AppSheetActions(
    val onRename: (String) -> Unit = {}, val onFolder: (String) -> Unit = {}, val onRemoveFromFolder: () -> Unit = {},
    val onHide: () -> Unit = {}, val onInfo: () -> Unit = {}, val onToggleHome: () -> Unit = {},
    val onIntention: () -> Unit = {}, val onBlock: () -> Unit = {}, val onGrayscale: () -> Unit = {}, val onUninstall: () -> Unit = {},
)

@Composable
fun BoxScope.AppSheet(data: AppSheetData?, folders: List<String>, onDismiss: () -> Unit, a: AppSheetActions, startMode: SheetMode = SheetMode.Main) {
    val c = S
    Sheet(data != null, onDismiss) {
        val d = data ?: return@Sheet
        var mode by remember(d.key) { mutableStateOf(startMode) }
        Txt(d.label, T.serif(34f), maxLines = 1)
        Txt(d.usageLine, T.small, color = c.muted)
        when (mode) {
            SheetMode.Main -> {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionCard(I.edit, "Rename", Modifier.weight(1f)) { mode = SheetMode.Rename }
                    ActionCard(I.folder, "Folder", Modifier.weight(1f)) { mode = SheetMode.Folder }
                    ActionCard(I.eyeoff, "Hide", Modifier.weight(1f), onClick = a.onHide)
                    ActionCard(I.info, "App info", Modifier.weight(1f), onClick = a.onInfo)
                }
                Column(Modifier.padding(top = 12.dp)) {
                    Li(onClick = a.onToggleHome) {
                        Ico(I.grid, size = 18.dp, tint = c.muted)
                        LiText("On home screen", modifier = Modifier.weight(1f))
                        Toggle(d.onHome, onChange = { a.onToggleHome() })
                    }
                    Li(onClick = a.onIntention) {
                        Ico(I.feather, size = 18.dp, tint = c.halo)
                        LiText("Intention rule", d.intention ?: "Off · add a pause and timer", Modifier.weight(1f))
                        Ico(I.right, size = 18.dp, tint = c.faint)
                    }
                    Li(onClick = a.onBlock) {
                        Ico(I.lock, size = 18.dp, tint = c.muted)
                        LiText("Block for a while", d.blocked ?: "1h · 2h · until tomorrow · 30 days", Modifier.weight(1f))
                        Ico(I.right, size = 18.dp, tint = c.faint)
                    }
                    Li(onClick = a.onGrayscale) {
                        Ico(I.palette, size = 18.dp, tint = c.muted)
                        LiText("Grayscale this app", modifier = Modifier.weight(1f))
                        Toggle(false, onChange = { a.onGrayscale() })
                    }
                    Li(last = true, onClick = a.onUninstall) {
                        Ico(I.trash, size = 18.dp, tint = c.stop)
                        LiText("Uninstall", modifier = Modifier.weight(1f), titleColor = c.stop)
                    }
                }
            }
            SheetMode.Rename -> {
                var v by remember { mutableStateOf(d.label) }
                val fr = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
                InputBox(Modifier.padding(top = 18.dp), focused = true) {
                    Ico(I.edit, size = 18.dp, tint = c.halo)
                    BasicTextField(
                        v, { v = it }, Modifier.weight(1f).focusRequester(fr), singleLine = true,
                        textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { a.onRename(v) }),
                    )
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Reset", Modifier.weight(1f), BtnKind.Sec, height = 48.dp) { a.onRename("") }
                    Btn("Save", Modifier.weight(1f), height = 48.dp) { a.onRename(v) }
                }
            }
            SheetMode.Folder -> {
                var v by remember { mutableStateOf("") }
                Column(Modifier.padding(top = 12.dp).heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    folders.forEach { f ->
                        Li(onClick = { a.onFolder(f) }) {
                            Ico(I.folder, size = 18.dp, tint = if (f == d.inFolder) c.halo else c.muted)
                            Txt(f, T.serif(24f), Modifier.weight(1f))
                            if (f == d.inFolder) Txt("here", T.xs, color = c.halo)
                        }
                    }
                    if (d.inFolder != null) Li(onClick = a.onRemoveFromFolder) {
                        Ico(I.x, size = 18.dp, tint = c.muted); Txt("Take out of ${d.inFolder}", T.ui(15.5f), Modifier.weight(1f))
                    }
                }
                InputBox(Modifier.padding(top = 14.dp), focused = v.isNotEmpty()) {
                    Ico(I.plus, size = 18.dp, tint = c.halo)
                    Box(Modifier.weight(1f)) {
                        if (v.isEmpty()) Txt("New folder", T.ui(15.5f), color = c.faint)
                        BasicTextField(
                            v, { v = it }, Modifier.fillMaxWidth(), singleLine = true,
                            textStyle = T.ui(15.5f).copy(color = c.text), cursorBrush = SolidColor(c.halo),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (v.isNotBlank()) a.onFolder(v) }),
                        )
                    }
                    if (v.isNotBlank()) Txt("Create", T.small, Modifier.tap { a.onFolder(v) }, color = c.halo)
                }
            }
        }
    }
}

@Composable
private fun ActionCard(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.tap(scaleTo = 0.95f, onClick = onClick), padding = PaddingValues(horizontal = 6.dp, vertical = 14.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Ico(icon, size = 18.dp)
            Txt(label, T.xs)
        }
    }
}

// ---------------------------------------------------------------- Home options (long-press on empty home)
@Composable
fun BoxScope.HomeOptionsSheet(
    visible: Boolean, theme: Int, isHome: Boolean, onDismiss: () -> Unit, onTheme: (Int) -> Unit,
    onEditHome: () -> Unit, onSetHome: () -> Unit, onPermissions: () -> Unit, version: String,
    onIntentions: () -> Unit = {}, onBlocks: () -> Unit = {}, onLockScreen: () -> Unit = {},
) {
    val c = S
    Sheet(visible, onDismiss) {
        Txt("Home", T.h2.copy(fontSize = T.serif(28f).fontSize))
        Eyebrow("Theme", Modifier.padding(top = 18.dp))
        Seg(listOf("Dark", "Paper", "System"), theme, Modifier.padding(top = 10.dp), onTheme)
        Column(Modifier.padding(top = 12.dp)) {
            Li(onClick = onEditHome) {
                Ico(I.edit, size = 18.dp, tint = c.muted); LiText("Edit home apps", "Pick up to 7 essentials", Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint)
            }
            Li(onClick = onIntentions) {
                Ico(I.feather, size = 18.dp, tint = c.halo); LiText("Intentions", "Pauses, sessions and daily budgets", Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint)
            }
            Li(onClick = onBlocks) {
                Ico(I.lock, size = 18.dp, tint = c.muted); LiText("Blocks & focus", "Block for a while, schedules, focus", Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint)
            }
            Li(onClick = onLockScreen) {
                Ico(I.moon, size = 18.dp, tint = c.muted); LiText("Lock screen", "Eclipse, Seraph or Horizon", Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint)
            }
            Li(onClick = onSetHome) {
                Ico(I.grid, size = 18.dp, tint = c.halo); LiText("Seraphic as home app", if (isHome) "On" else "Off · tap to switch", Modifier.weight(1f)); Toggle(isHome, onChange = { onSetHome() })
            }
            Li(last = true, onClick = onPermissions) {
                Ico(I.shield, size = 18.dp, tint = c.muted); LiText("Permissions", "What Seraphic can see, and why", Modifier.weight(1f)); Ico(I.right, size = 18.dp, tint = c.faint)
            }
        }
        Txt("Seraphic $version · free, no ads, nothing leaves this phone", T.xs, Modifier.fillMaxWidth().padding(top = 14.dp), color = c.faint)
    }
}

@Composable
fun Seg(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = S
    val shape = RoundedCornerShape(16.dp)
    Row(modifier.fillMaxWidth().clip(shape).background(c.s1).border(1.dp, c.line, shape).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) c.s3 else Color.Transparent)
                    .tap(scaleTo = 0.97f) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Txt(o, T.ui(14f), color = if (on) c.text else c.muted) }
        }
    }
}

// ---------------------------------------------------------------- picker (Add apps to folder / pick essentials later)
@Composable
fun BoxScope.PickAppsSheet(visible: Boolean, title: String, apps: List<DrawerApp>, selected: Set<String>, onToggle: (String) -> Unit, onDismiss: () -> Unit) {
    val c = S
    Sheet(visible, onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt(title, T.h2.copy(fontSize = T.serif(28f).fontSize)); Txt("Done", T.small, Modifier.tap(onClick = onDismiss), color = c.halo)
        }
        Column(Modifier.padding(top = 8.dp).heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            apps.forEachIndexed { i, ap ->
                val on = ap.key in selected
                Li(padV = 11.dp, last = i == apps.lastIndex, onClick = { onToggle(ap.key) }) {
                    Txt(ap.label, T.serif(24f), Modifier.weight(1f), color = if (on) c.text else c.faint, maxLines = 1); BoxCheck(on)
                }
            }
        }
    }
}

