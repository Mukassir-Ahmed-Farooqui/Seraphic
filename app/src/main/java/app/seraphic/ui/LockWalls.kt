package app.seraphic.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.seraphic.data.WallFreq
import app.seraphic.data.WallTarget
import app.seraphic.sys.Wallpapers

/** Thumbnails for the wallpaper gallery. The rotation itself lives in sys/Wallpapers. */
object LockWalls {
    val names get() = Wallpapers.names
    fun thumbs(ctx: Context): List<Wall> = names.indices.map { i -> Wall(names[i], Wallpapers.decode(ctx, i, 4)?.asImageBitmap()) }
}

data class Wall(val name: String, val thumb: ImageBitmap?)

/** What the gallery's settings show. */
data class WallPrefs(
    val freq: WallFreq = WallFreq.Daily,
    val target: WallTarget = WallTarget.Both,
    val pin: Int = -1,
    val shuffle: Boolean = false,
)

class WallActions(
    val onPick: (Int) -> Unit = {},
    val onFreq: (WallFreq) -> Unit = {},
    val onTarget: (WallTarget) -> Unit = {},
    val onShuffle: (Boolean) -> Unit = {},
    val onPin: (Boolean) -> Unit = {},
)

// ---------------------------------------------------------------- Wallpaper gallery (12) + rotation
@Composable
fun BoxScope.LockWallSheet(
    visible: Boolean, walls: List<Wall>, current: Int, busy: Boolean, prefs: WallPrefs,
    a: WallActions, onDismiss: () -> Unit,
) {
    val c = S
    Sheet(visible, onDismiss) {
        Txt("Wallpapers", T.h2)
        Txt("Twelve quiet wallpapers made for Seraphic. Tap one to set it now.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
        Column(Modifier.padding(top = 16.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            walls.chunked(3).forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth().padding(top = if (r == 0) 0.dp else 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { j, w ->
                        val i = r * 3 + j
                        val on = i == current
                        val shape = RoundedCornerShape(16.dp)
                        Column(Modifier.weight(1f).tap(enabled = !busy, scaleTo = 0.96f) { a.onPick(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(150.dp).clip(shape).background(c.s2).border(if (on) 2.dp else 1.dp, if (on) c.halo else c.line, shape)) {
                                w.thumb?.let { Image(it, w.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                if (on) Box(Modifier.align(Alignment.TopEnd).padding(7.dp)) { Check(true, size = 20.dp, mark = 12.dp) }
                                if (i == prefs.pin) Box(Modifier.align(Alignment.TopStart).padding(7.dp)) { Pill("Pinned", fontSize = 10f) }
                            }
                            Txt(w.name, T.small, Modifier.padding(top = 7.dp), color = if (on) c.text else c.muted, align = TextAlign.Center, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            Eyebrow("Change", Modifier.padding(top = 24.dp, bottom = 8.dp))
            Seg(listOf("Daily", "Every lock", "Off"), prefs.freq.ordinal) { a.onFreq(WallFreq.entries[it]) }
            Eyebrow("Show on", Modifier.padding(top = 18.dp, bottom = 8.dp))
            Seg(listOf("Lock", "Home", "Both"), prefs.target.ordinal) { a.onTarget(WallTarget.entries[it]) }
            Eyebrow("Order", Modifier.padding(top = 18.dp, bottom = 8.dp))
            Seg(listOf("In order", "Shuffle"), if (prefs.shuffle) 1 else 0) { a.onShuffle(it == 1) }
            Li(Modifier.padding(top = 10.dp), last = true, onClick = { a.onPin(prefs.pin != current) }) {
                LiText("Pin this one", if (current >= 0) "Keep ${walls.getOrNull(current)?.name ?: "it"} and skip the rotation" else "Pick a wallpaper first", Modifier.weight(1f))
                Toggle(current >= 0 && prefs.pin == current, onChange = if (current >= 0) { v -> a.onPin(v) } else null)
            }
        }
        Txt(
            if (busy) "Setting…" else "Android keeps its own clock and notifications on the lock screen.",
            T.xs, Modifier.fillMaxWidth().padding(top = 14.dp), color = c.faint, align = TextAlign.Center,
        )
    }
}
