package cl.nono.launcher.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import kotlin.math.ceil

/** Host de widgets de Nono: los crea, los muestra y los borra. */
class NonoWidgetHost(context: Context, id: Int) : AppWidgetHost(context, id) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        NonoWidgetHostView(context)
}

/** Todo lo de widgets que habla con Android, en un solo lugar. */
object WidgetHub {

    const val HOST_ID = 2026
    const val REQUEST_CONFIGURE = 7001
    const val REQUEST_RECONFIGURE = 7002

    private var host: NonoWidgetHost? = null
    private val views = HashMap<Int, NonoWidgetHostView>()

    private fun host(context: Context): NonoWidgetHost =
        host ?: NonoWidgetHost(context.applicationContext, HOST_ID).also { host = it }

    private fun manager(context: Context) = AppWidgetManager.getInstance(context)

    fun startListening(context: Context) { runCatching { host(context).startListening() } }
    fun stopListening(context: Context) { runCatching { host(context).stopListening() } }

    /** Las vistas guardan la pantalla actual: al cerrarla hay que soltarlas. */
    fun clearViews() = views.clear()

    fun info(context: Context, id: Int): AppWidgetProviderInfo? =
        runCatching { manager(context).getAppWidgetInfo(id) }.getOrNull()

    fun allocate(context: Context): Int = host(context).allocateAppWidgetId()

    fun delete(context: Context, id: Int) {
        runCatching { host(context).deleteAppWidgetId(id) }
        views.remove(id)
    }

    /** La vista del widget (se reutiliza si ya existe). null si el widget ya no existe. */
    fun view(context: Context, id: Int): NonoWidgetHostView? {
        views[id]?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            return v
        }
        val info = info(context, id) ?: return null
        val v = runCatching { host(context).createView(context, id, info) as? NonoWidgetHostView }.getOrNull() ?: return null
        views[id] = v
        return v
    }

    /** Todos los widgets disponibles (perfil personal y de trabajo). */
    fun providers(context: Context): List<AppWidgetProviderInfo> {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val profiles = runCatching { launcherApps.profiles }.getOrDefault(listOf(android.os.Process.myUserHandle()))
        return profiles.flatMap { runCatching { manager(context).getInstalledProvidersForProfile(it) }.getOrDefault(emptyList()) }
    }

    fun bindIfAllowed(context: Context, id: Int, info: AppWidgetProviderInfo): Boolean =
        runCatching { manager(context).bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null) }.getOrDefault(false)

    /** Pantalla de Android que pide permiso para poner el widget (solo la primera vez por app). */
    fun bindIntent(id: Int, info: AppWidgetProviderInfo): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)

    /** ¿El widget pide configurarse antes de ponerlo? */
    fun needsConfigure(context: Context, id: Int): Boolean {
        val i = info(context, id) ?: return false
        if (i.configure == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val optional = i.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
            val reconfigurable = i.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
            if (optional && reconfigurable) return false
        }
        return true
    }

    fun canReconfigure(context: Context, id: Int): Boolean {
        val i = info(context, id) ?: return false
        if (i.configure == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return i.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
    }

    fun startConfigure(activity: Activity, id: Int, requestCode: Int): Boolean =
        runCatching { host(activity).startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, null); true }
            .getOrDefault(false)

    /** Le avisa al widget su tamaño real (para que elija su diseño). */
    fun updateSize(id: Int, widthDp: Float, heightDp: Float) {
        val v = views[id] ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                v.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
            } else {
                @Suppress("DEPRECATION")
                v.updateAppWidgetSize(null, widthDp.toInt(), heightDp.toInt(), widthDp.toInt(), heightDp.toInt())
            }
        }
    }

    /** Tamaño inicial en casillas. */
    fun defaultSpan(info: AppWidgetProviderInfo, cellWpx: Float, cellHpx: Float, columns: Int, rows: Int): Pair<Int, Int> {
        val maxY = (rows - 1).coerceAtLeast(1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            return info.targetCellWidth.coerceIn(1, columns) to info.targetCellHeight.coerceIn(1, maxY)
        }
        if (cellWpx <= 0f || cellHpx <= 0f) return 2.coerceAtMost(columns) to 2.coerceAtMost(maxY)
        val sx = ceil(info.minWidth / cellWpx).toInt().coerceIn(1, columns)
        val sy = ceil(info.minHeight / cellHpx).toInt().coerceIn(1, maxY)
        return sx to sy
    }

    /** Límites para cambiar el tamaño: (mín. ancho, mín. alto, se puede a lo ancho, se puede a lo alto). */
    data class Limits(val minX: Int, val minY: Int, val horizontal: Boolean, val vertical: Boolean)

    fun limits(context: Context, id: Int, cellWpx: Float, cellHpx: Float): Limits {
        val i = info(context, id) ?: return Limits(1, 1, true, true)
        val w = if (i.minResizeWidth > 0) i.minResizeWidth else i.minWidth
        val h = if (i.minResizeHeight > 0) i.minResizeHeight else i.minHeight
        val minX = if (cellWpx > 0) ceil(w / cellWpx).toInt().coerceAtLeast(1) else 1
        val minY = if (cellHpx > 0) ceil(h / cellHpx).toInt().coerceAtLeast(1) else 1
        // Se permite estirar a lo ancho y a lo alto siempre, aunque la app declare
        // solo un sentido: el widget recibe su tamaño nuevo y se acomoda como pueda.
        return Limits(minX = minX.coerceAtMost(2), minY = minY.coerceAtMost(1), horizontal = true, vertical = true)
    }
}
