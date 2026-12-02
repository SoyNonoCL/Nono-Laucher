package cl.nono.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/**
 * Todo lo que tiene que ver con las apps instaladas:
 * listarlas, abrirlas, ver su info, desinstalarlas y enterarse de cambios.
 */
class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val iconSizePx = (56 * context.resources.displayMetrics.density).toInt()

    /** Lee todas las apps con ícono, ordenadas alfabéticamente (respetando tildes). */
    suspend fun loadApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val collator = Collator.getInstance(Locale.getDefault())
        launcherApps.getActivityList(null, Process.myUserHandle())
            .filter { it.componentName.packageName != context.packageName } // no mostrarnos a nosotros mismos
            .map { info ->
                val label = info.label.toString()
                AppInfo(
                    key = info.componentName.flattenToString(),
                    label = label,
                    originalLabel = label,
                    packageName = info.componentName.packageName,
                    component = info.componentName,
                    user = info.user,
                    icon = info.getBadgedIcon(0).toBitmap(iconSizePx, iconSizePx).asImageBitmap(),
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    fun launch(app: AppInfo) {
        runCatching { launcherApps.startMainActivity(app.component, app.user, null, null) }
    }

    fun openAppInfo(app: AppInfo) {
        runCatching { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /**
     * Dock inicial: busca las apps predeterminadas de teléfono, mensajes,
     * navegador y cámara.
     */
    fun defaultDock(apps: List<AppInfo>, size: Int): List<String?> {
        val pm = context.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.cl")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        val picked = intents.mapNotNull { intent ->
            val pkg = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName
            apps.firstOrNull { it.packageName == pkg }?.key
        }.distinct()
        return List(size) { picked.getOrNull(it) }
    }

    /** Avisa cuando se instala, desinstala o actualiza una app. */
    fun registerChanges(onChange: () -> Unit): LauncherApps.Callback {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = onChange()
            override fun onPackageAdded(packageName: String, user: UserHandle) = onChange()
            override fun onPackageChanged(packageName: String, user: UserHandle) = onChange()
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChange()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return callback
    }

    fun unregister(callback: LauncherApps.Callback) {
        launcherApps.unregisterCallback(callback)
    }
}
