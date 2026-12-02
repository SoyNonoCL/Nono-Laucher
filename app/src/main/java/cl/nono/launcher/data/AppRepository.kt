package cl.nono.launcher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Todo lo que tiene que ver con las apps instaladas (perfil personal y de trabajo):
 * listarlas, abrirlas, ver su info, desinstalarlas y enterarse de cambios.
 */
class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val iconSizePx = (80 * context.resources.displayMetrics.density).toInt()
    private val me = Process.myUserHandle()

    /** Perfil de trabajo, si existe. */
    fun workProfile(): UserHandle? = runCatching {
        launcherApps.profiles.firstOrNull { it != me }
    }.getOrNull()

    fun isWorkPaused(): Boolean {
        val work = workProfile() ?: return false
        return runCatching { userManager.isQuietModeEnabled(work) }.getOrDefault(false)
    }

    /** Pausa o reanuda las apps de trabajo (Android 9+, solo si Nono es el launcher predeterminado). */
    fun setWorkPaused(paused: Boolean): Boolean {
        val work = workProfile() ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching { userManager.requestQuietModeEnabled(paused, work) }.getOrDefault(false)
    }

    /** Lee todas las apps con ícono de todos los perfiles. */
    suspend fun loadApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val profiles = runCatching { launcherApps.profiles }.getOrDefault(listOf(me))
        profiles.flatMap { user ->
            val isWork = user != me
            val serial = userManager.getSerialNumberForUser(user)
            runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
                .filter { it.componentName.packageName != context.packageName }
                .map { info ->
                    val label = info.label.toString()
                    val component = info.componentName.flattenToString()
                    val category = AppCategories.classify(info.componentName.packageName, label, info.applicationInfo)
                    AppInfo(
                        // Las apps personales mantienen la key de siempre (compatibilidad)
                        key = if (isWork) "$component#$serial" else component,
                        label = label,
                        originalLabel = label,
                        packageName = info.componentName.packageName,
                        component = info.componentName,
                        user = user,
                        // getBadgedIcon agrega el maletín de trabajo cuando corresponde
                        icon = info.getBadgedIcon(0).toBitmap(iconSizePx, iconSizePx).asImageBitmap(),
                        isWork = isWork,
                        category = category,
                        autoCategory = category,
                    )
                }
        }
    }

    fun launch(app: AppInfo) {
        runCatching { launcherApps.startMainActivity(app.component, app.user, null, null) }
    }

    fun openAppInfo(app: AppInfo) {
        runCatching { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(app: AppInfo) {
        // Las apps de trabajo se desinstalan desde su ficha (Android no deja hacerlo directo)
        if (app.isWork) {
            openAppInfo(app)
            return
        }
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Dock inicial: teléfono, mensajes, navegador y cámara (del perfil personal). */
    fun defaultDock(apps: List<AppInfo>, size: Int): List<String?> {
        val pm = context.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.cl")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        val picked = intents.mapNotNull { intent ->
            val pkg = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            apps.firstOrNull { it.packageName == pkg && !it.isWork }?.key
        }.distinct()
        return List(size) { picked.getOrNull(it) }
    }

    /** Avisa cuando se instala, desinstala o actualiza una app, o cambia el perfil de trabajo. */
    fun registerChanges(onChange: () -> Unit): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = onChange()
            override fun onPackageAdded(packageName: String, user: UserHandle) = onChange()
            override fun onPackageChanged(packageName: String, user: UserHandle) = onChange()
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChange()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = onChange()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        return {
            launcherApps.unregisterCallback(callback)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}
