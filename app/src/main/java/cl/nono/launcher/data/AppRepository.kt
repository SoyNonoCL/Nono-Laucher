package cl.nono.launcher.data

import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.ComponentName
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
import android.content.pm.LauncherActivityInfo
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toDrawable
import cl.nono.launcher.icons.CustomIcons
import cl.nono.launcher.icons.IconPackManager
import cl.nono.launcher.icons.ThemedIcons
import cl.nono.launcher.icons.IconRenderer
import cl.nono.launcher.icons.IconShape
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Todo lo que tiene que ver con las apps instaladas (perfil personal y de trabajo):
 * listarlas, abrirlas, ver su info, desinstalarlas y enterarse de cambios.
 */
class AppRepository(private val context: Context, private val prefs: UserPrefs) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    /** Tamaño en que se dibujan los íconos: el más grande que usas (escritorio o cajón), no el máximo posible. */
    @Volatile private var iconSizePx = currentIconPx()

    private fun currentIconPx(): Int {
        val dp = maxOf(prefs.appearance(UserPrefs.HOME).iconSize, prefs.appearance(UserPrefs.DRAWER).iconSize, 50) + 4
        return (dp.coerceAtMost(84) * context.resources.displayMetrics.density).toInt()
    }

    /** Íconos ya dibujados: así, cuando se actualiza una app, solo se vuelve a dibujar esa. */
    private class CachedIcon(val pkg: String, val signature: String, val icon: ImageBitmap)
    private val iconCache = HashMap<String, CachedIcon>()
    private val dirtyPackages = HashSet<String>()

    /** Una app cambió (se actualizó o cambió su ícono): su ícono se vuelve a dibujar. */
    fun invalidatePackage(pkg: String) = synchronized(iconCache) { dirtyPackages += pkg }

    /** ¿Ícono completamente transparente? Se miran 49 puntos repartidos. */
    private fun isBlank(img: ImageBitmap): Boolean {
        val b = runCatching { img.asAndroidBitmap() }.getOrNull() ?: return true
        if (b.isRecycled || b.width < 2 || b.height < 2) return true
        for (i in 1..7) for (j in 1..7) {
            val x = b.width * i / 8
            val y = b.height * j / 8
            if ((runCatching { b.getPixel(x, y) }.getOrDefault(0) ushr 24) != 0) return false
        }
        return true
    }

    /** Se cambió algo general (pack, forma, temáticos, tamaño): se redibujan todos. */
    fun invalidateAllIcons() = synchronized(iconCache) { iconCache.clear() }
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
        val overrides = prefs.iconOverrides()
        val pack = prefs.iconPack
        val themed = prefs.themedIcons && ThemedIcons.supported
        val shape = prefs.iconShape
        iconSizePx = currentIconPx()
        val global = listOf(pack.orEmpty(), themed, if (themed) ThemedIcons.signature(context) else "", shape.name, iconSizePx).joinToString("|")
        val dirty = synchronized(iconCache) { HashSet(dirtyPackages).also { dirtyPackages.clear() } }
        val seen = HashSet<String>()
        val profiles = runCatching { launcherApps.profiles }.getOrDefault(listOf(me))
        val result = profiles.flatMap { user ->
            val isWork = user != me
            val serial = userManager.getSerialNumberForUser(user)
            runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
                .filter { it.componentName.packageName != context.packageName }
                .map { info ->
                    val label = info.label.toString()
                    val component = info.componentName.flattenToString()
                    val category = AppCategories.classify(info.componentName.packageName, label, info.applicationInfo)
                    // Las apps personales mantienen la key de siempre (compatibilidad)
                    val key = if (isWork) "$component#$serial" else component
                    val pkg = info.componentName.packageName
                    val sig = global + "|" + overrides[key].orEmpty()
                    seen += key
                    val cached = synchronized(iconCache) { iconCache[key] }
                    val icon = if (cached != null && cached.signature == sig && pkg !in dirty) cached.icon
                    else {
                        // Si el dibujo salió vacío (pasa a veces con poca memoria), se usa el ícono de siempre
                        // y no se guarda en caché, para volver a intentarlo en la próxima carga
                        val drawn = runCatching { resolveIcon(info, user, overrides[key], pack, themed, shape) }.getOrNull()
                        if (drawn != null && !isBlank(drawn)) {
                            drawn.also { synchronized(iconCache) { iconCache[key] = CachedIcon(pkg, sig, it) } }
                        } else {
                            runCatching { info.getBadgedIcon(0).toBitmap(iconSizePx, iconSizePx).asImageBitmap() }.getOrNull()
                                ?.takeIf { !isBlank(it) } ?: drawn ?: androidx.compose.ui.graphics.ImageBitmap(1, 1)
                        }
                    }
                    AppInfo(
                        key = key,
                        label = label,
                        originalLabel = label,
                        packageName = info.componentName.packageName,
                        component = info.componentName,
                        user = user,
                        icon = icon,
                        isWork = isWork,
                        category = category,
                        autoCategory = category,
                    )
                }
        }
        // Se olvidan los íconos de apps desinstaladas
        synchronized(iconCache) { iconCache.keys.retainAll(seen) }
        result
    }

    /**
     * Qué ícono mostrar, en este orden:
     * 1. El que elegiste a mano (pack o galería), o "original"
     * 2. El del pack de íconos general, si tiene uno para esta app
     * 3. El ícono temático (Material You), si está activado y la app lo trae
     * 4. El original
     * Las apps de trabajo siempre llevan el maletín.
     */
    private fun resolveIcon(
        info: LauncherActivityInfo,
        user: UserHandle,
        override: String?,
        pack: String?,
        themed: Boolean,
        shape: IconShape,
    ): ImageBitmap {
        val pm = context.packageManager
        fun badged(d: Drawable): ImageBitmap =
            pm.getUserBadgedIcon(d, user).toBitmap(iconSizePx, iconSizePx).asImageBitmap()

        runCatching {
            if (override != ORIGINAL_ICON) {
                // Imagen de galería: se recorta con la forma elegida
                if (override?.startsWith("file:") == true) {
                    CustomIcons.load(override.removePrefix("file:"))?.let { bmp ->
                        val img = if (shape == IconShape.SYSTEM) bmp
                        else IconRenderer.mask(Bitmap.createScaledBitmap(bmp, iconSizePx, iconSizePx, true), shape)
                        return badged(img.toDrawable(context.resources))
                    }
                }
                // Íconos de packs: se respetan tal cual (cada pack trae su propio diseño)
                val custom: Drawable? = when {
                    override?.startsWith("pack:") == true -> {
                        val (p, name) = override.removePrefix("pack:").split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                        IconPackManager.loadDrawable(context, p, name)
                    }
                    else -> null
                } ?: pack?.let { p ->
                    IconPackManager.iconNameFor(context, p, info.componentName)
                        ?.let { IconPackManager.loadDrawable(context, p, it) }
                }
                if (custom != null) return badged(custom)

                if (themed) {
                    ThemedIcons.render(context, info.getIcon(0), iconSizePx)?.let { layers ->
                        val img = IconRenderer.mask(layers, if (shape == IconShape.SYSTEM) IconShape.CIRCLE else shape)
                        return badged(img.toDrawable(context.resources))
                    }
                }
            }
            if (shape != IconShape.SYSTEM) {
                return badged(IconRenderer.render(info.getIcon(0), shape, iconSizePx).toDrawable(context.resources))
            }
        }
        // getBadgedIcon agrega el maletín de trabajo cuando corresponde
        return info.getBadgedIcon(0).toBitmap(iconSizePx, iconSizePx).asImageBitmap()
    }

    // ---------- Accesos directos fijados ----------

    /** Solo el launcher predeterminado puede ver y abrir accesos directos. */
    fun canUseShortcuts(): Boolean = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)

    /** Accesos directos que pusiste en el escritorio (de Chrome, Brave, Firefox, Edge, etc.). */
    suspend fun loadShortcuts(): List<AppInfo> = withContext(Dispatchers.IO) {
        if (!canUseShortcuts()) return@withContext emptyList()
        val shape = prefs.iconShape
        val overrides = prefs.iconOverrides()
        val dpi = context.resources.displayMetrics.densityDpi
        val profiles = runCatching { launcherApps.profiles }.getOrDefault(listOf(me))
        profiles.flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            runCatching { launcherApps.getShortcuts(query, user) }.getOrNull().orEmpty().mapNotNull { sc ->
                runCatching {
                    val key = Keys.shortcutKey(sc.`package`, sc.id, serial)
                    val label = (sc.shortLabel ?: sc.longLabel ?: sc.`package`).toString()
                    val base = launcherApps.getShortcutIconDrawable(sc, dpi)
                        ?: context.packageManager.getApplicationIcon(sc.`package`)
                    val icon = overrides[key]?.takeIf { it.startsWith("file:") }
                        ?.let { CustomIcons.load(it.removePrefix("file:")) }
                        ?.let { if (shape == IconShape.SYSTEM) it else IconRenderer.mask(Bitmap.createScaledBitmap(it, iconSizePx, iconSizePx, true), shape) }
                        ?: IconRenderer.render(base, shape, iconSizePx)
                    AppInfo(
                        key = key,
                        label = label,
                        originalLabel = label,
                        packageName = sc.`package`,
                        component = sc.activity ?: android.content.ComponentName(sc.`package`, "shortcut"),
                        user = user,
                        icon = context.packageManager.getUserBadgedIcon(icon.toDrawable(context.resources), user)
                            .toBitmap(iconSizePx, iconSizePx).asImageBitmap(),
                        isWork = user != me,
                        shortcutId = sc.id,
                    )
                }.getOrNull()
            }
        }
    }

    /** Atajos que ofrece una app (los que aparecen al mantenerla presionada). */
    suspend fun appShortcuts(app: AppInfo): List<AppShortcut> = withContext(Dispatchers.IO) {
        if (app.isShortcut || !canUseShortcuts()) return@withContext emptyList()
        val dpi = context.resources.displayMetrics.densityDpi
        val px = (40 * context.resources.displayMetrics.density).toInt()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.packageName)
            .setActivity(app.component)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        runCatching { launcherApps.getShortcuts(query, app.user) }.getOrNull().orEmpty()
            .filter { it.isEnabled }
            .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
            .take(5)
            .map { sc ->
                AppShortcut(
                    id = sc.id,
                    label = (sc.shortLabel ?: sc.longLabel ?: "").toString(),
                    icon = runCatching { launcherApps.getShortcutIconDrawable(sc, dpi)?.toBitmap(px, px)?.asImageBitmap() }.getOrNull(),
                    app = app,
                    info = sc,
                )
            }
    }

    fun launchAppShortcut(s: AppShortcut) {
        runCatching { launcherApps.startShortcut(s.info, null, null) }
    }

    /** Fija el atajo (para ponerlo en el escritorio) y devuelve su key. */
    fun pinAppShortcut(s: AppShortcut): String? = runCatching {
        val pinnedQuery = LauncherApps.ShortcutQuery().setPackage(s.app.packageName)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        val already = launcherApps.getShortcuts(pinnedQuery, s.app.user).orEmpty().map { it.id }
        launcherApps.pinShortcuts(s.app.packageName, (already + s.id).distinct(), s.app.user)
        Keys.shortcutKey(s.app.packageName, s.id, userManager.getSerialNumberForUser(s.app.user))
    }.getOrNull()

    /** Deja fijados solo estos accesos directos (los que quitaste del escritorio se sueltan). */
    fun keepPinned(shortcuts: List<AppInfo>, keep: Set<String>) {
        if (!canUseShortcuts()) return
        shortcuts.groupBy { it.packageName to it.user }.forEach { (pkgUser, list) ->
            val ids = list.filter { it.key in keep }.mapNotNull { it.shortcutId }
            if (ids.size != list.size) runCatching { launcherApps.pinShortcuts(pkgUser.first, ids, pkgUser.second) }
        }
    }

    /** Accesos directos creados en Nono, con el ícono en la forma elegida. */
    fun loadLinks(): List<AppInfo> {
        val shape = prefs.iconShape
        val overrides = prefs.iconOverrides()
        return CustomLinkStore(context).all().map { link ->
            val key = link.key
            val o = overrides[key]
            // Ícono de un pack: se respeta tal cual
            val fromPack = o?.takeIf { it.startsWith("pack:") }?.let {
                val (p, name) = it.removePrefix("pack:").split('|', limit = 2).let { x -> x[0] to x.getOrElse(1) { "" } }
                runCatching { IconPackManager.loadDrawable(context, p, name)?.toBitmap(iconSizePx, iconSizePx) }.getOrNull()
            }
            val bmp = fromPack ?: run {
                val base = o?.takeIf { it.startsWith("file:") }?.let { CustomIcons.load(it.removePrefix("file:")) }
                    ?: link.iconPng?.let { LinkIcons.fromBase64(it) }
                    ?: LinkIcons.letter(link.label)
                LinkIcons.shaped(Bitmap.createScaledBitmap(base, iconSizePx, iconSizePx, true), shape)
            }
            AppInfo(
                key = key,
                label = link.label,
                originalLabel = link.label,
                packageName = context.packageName,
                component = ComponentName(context.packageName, key),
                user = me,
                icon = bmp.asImageBitmap(),
                shortcutId = key,
                link = link,
            )
        }
    }

    private fun launchLink(link: CustomLink) {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK
        when (link.kind) {
            CustomLink.Kind.WEB -> runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.target)).addFlags(flags))
            }.onFailure { toast("No hay un navegador para abrir este sitio") }
            CustomLink.Kind.SETTING -> {
                // Abre la pantalla del ajuste limpia (no la última subpantalla que dejaste abierta)
                val clear = flags or Intent.FLAG_ACTIVITY_CLEAR_TASK
                val ok = runCatching { context.startActivity(Intent(link.target).addFlags(clear)) }.isSuccess ||
                    (link.fallback != null && runCatching { context.startActivity(Intent(link.fallback).addFlags(clear)) }.isSuccess) ||
                    runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(clear)) }.isSuccess
                if (!ok) toast("Este teléfono no tiene ese ajuste")
            }
        }
    }

    private fun toast(msg: String) = android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()

    fun launch(app: AppInfo) {
        app.link?.let { launchLink(it); return }
        runCatching {
            val id = app.shortcutId
            if (id != null) launcherApps.startShortcut(app.packageName, id, null, null, app.user)
            else launcherApps.startMainActivity(app.component, app.user, null, null)
        }.onFailure {
            if (app.isShortcut) {
                android.widget.Toast.makeText(context, "Este acceso directo ya no funciona", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openAppInfo(app: AppInfo) {
        if (app.isLink) return   // los accesos de Nono no tienen ficha de app
        runCatching {
            if (app.isShortcut) {
                context.startActivity(
                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } else {
                launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
            }
        }
    }

    fun uninstall(app: AppInfo) {
        if (app.isShortcut) return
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
    fun registerChanges(
        onChange: (packages: List<String>) -> Unit,
        onAdded: (packageName: String, user: UserHandle) -> Unit = { _, _ -> },
    ): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = onChange(listOf(packageName))
            override fun onPackageAdded(packageName: String, user: UserHandle) {
                onAdded(packageName, user)
                onChange(listOf(packageName))
            }
            override fun onPackageChanged(packageName: String, user: UserHandle) = onChange(listOf(packageName))
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChange(packageNames.toList())
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChange(packageNames.toList())
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = onChange(emptyList())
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

/** Valor guardado cuando quieres el ícono original aunque haya pack o temáticos. */
const val ORIGINAL_ICON = "original"

/** Un atajo de una app (por ejemplo "Nuevo chat" en WhatsApp). */
data class AppShortcut(
    val id: String,
    val label: String,
    val icon: ImageBitmap?,
    val app: AppInfo,
    val info: android.content.pm.ShortcutInfo,
)
