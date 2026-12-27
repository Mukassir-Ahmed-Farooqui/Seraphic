package app.seraphic.ui

import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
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
