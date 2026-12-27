package app.seraphic.ui

import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.seraphic.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The three bundled lock screens (Eclipse, Seraph, Horizon), 1080x2400. */
object LockWalls {
    val names = listOf("Eclipse", "Seraph", "Horizon")
    private val res = listOf(R.drawable.lock_eclipse, R.drawable.lock_seraph, R.drawable.lock_horizon)

    fun thumbs(ctx: Context): List<Wall> = res.mapIndexed { i, id ->
        val bmp = runCatching {
            BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inSampleSize = 4 })
        }.getOrNull()
        Wall(names[i], bmp?.asImageBitmap())
    }

    /** Sets the lock screen only; the home screen keeps Seraphic's own background. */
    suspend fun apply(ctx: Context, index: Int): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = BitmapFactory.decodeResource(ctx.resources, res[index])
            WallpaperManager.getInstance(ctx).setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK) != 0
        }.getOrDefault(false)
    }
}

// ---------------------------------------------------------------- Lock screen wallpapers
data class Wall(val name: String, val thumb: ImageBitmap?)

@Composable
fun BoxScope.LockWallSheet(visible: Boolean, walls: List<Wall>, current: Int, busy: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = S
    Sheet(visible, onDismiss) {
        Txt("Lock screen", T.h2)
        Txt("Three quiet wallpapers made for Seraphic. Tap one to set it on your lock screen.", T.p, Modifier.padding(top = 8.dp), color = c.muted)
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            walls.forEachIndexed { i, w ->
                val on = i == current
                val shape = RoundedCornerShape(18.dp)
                Column(Modifier.weight(1f).tap(enabled = !busy, scaleTo = 0.96f) { onPick(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(220.dp).clip(shape).background(c.s2).border(if (on) 2.dp else 1.dp, if (on) c.halo else c.line, shape)) {
                        w.thumb?.let { Image(it, w.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        if (on) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { Check(true, size = 22.dp, mark = 13.dp) }
                    }
                    Txt(w.name, T.small, Modifier.padding(top = 8.dp), color = if (on) c.text else c.muted, align = TextAlign.Center)
                }
            }
        }
        Txt(if (busy) "Setting…" else "Your home screen stays Seraphic's plain dark.", T.xs, Modifier.fillMaxWidth().padding(top = 14.dp), color = c.faint, align = TextAlign.Center)
    }
}
