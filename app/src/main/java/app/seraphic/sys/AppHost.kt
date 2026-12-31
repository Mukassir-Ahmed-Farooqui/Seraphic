package app.seraphic.sys

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle

/** Hosts other apps' widgets inside Seraphic's widget page. */
object AppHost {
    private const val HOST_ID = 0x5E4A
    @Volatile private var hostRef: AppWidgetHost? = null
    fun host(ctx: Context): AppWidgetHost = hostRef ?: synchronized(this) { hostRef ?: AppWidgetHost(ctx.applicationContext, HOST_ID).also { hostRef = it } }
    fun manager(ctx: Context): AppWidgetManager = AppWidgetManager.getInstance(ctx)

    data class Provider(val info: AppWidgetProviderInfo, val label: String, val app: String)

    fun providers(ctx: Context): List<Provider> = runCatching {
        val pm = ctx.packageManager
        manager(ctx).installedProviders.map { i ->
            val app = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(i.provider.packageName, 0)).toString() }.getOrDefault(i.provider.packageName)
            Provider(i, i.loadLabel(pm) ?: app, app)
        }.sortedWith(compareBy({ it.app.lowercase() }, { it.label.lowercase() }))
    }.getOrDefault(emptyList())

    fun info(ctx: Context, id: Int): AppWidgetProviderInfo? = runCatching { manager(ctx).getAppWidgetInfo(id) }.getOrNull()
    fun allocate(ctx: Context): Int = host(ctx).allocateAppWidgetId()
    /** True when Seraphic may already bind without asking (otherwise the system asks the user). */
    fun bind(ctx: Context, id: Int, provider: ComponentName): Boolean = runCatching { manager(ctx).bindAppWidgetIdIfAllowed(id, provider) }.getOrDefault(false)
    fun delete(ctx: Context, id: Int) = runCatching { host(ctx).deleteAppWidgetId(id) }
    fun start(ctx: Context) = runCatching { host(ctx).startListening() }
    fun stop(ctx: Context) = runCatching { host(ctx).stopListening() }

    /** Tells the provider the size it is drawn at, so it can pick a layout. */
    fun setSize(ctx: Context, id: Int, wDp: Int, hDp: Int) = runCatching {
        val b = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
        }
        manager(ctx).updateAppWidgetOptions(id, b)
    }

    /** The bento size that best fits a provider's minimum size (dp). */
    fun sizeFor(info: AppWidgetProviderInfo, density: Float): app.seraphic.data.WSize {
        val w = (if (Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0) info.targetCellWidth * 90 else (info.minWidth / density).toInt())
        val h = (if (Build.VERSION.SDK_INT >= 31 && info.targetCellHeight > 0) info.targetCellHeight * 90 else (info.minHeight / density).toInt())
        return when {
            h > 200 -> app.seraphic.data.WSize.L
            w > 200 && h <= 90 -> app.seraphic.data.WSize.Wide
            w > 200 -> app.seraphic.data.WSize.M
            h <= 90 -> app.seraphic.data.WSize.Tiny
            else -> app.seraphic.data.WSize.S
        }
    }
}
