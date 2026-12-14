package cl.nono.launcher.data

import android.content.Context
import cl.nono.launcher.Appearance
import cl.nono.launcher.*
import cl.nono.launcher.DockBackground
import cl.nono.launcher.GlanceStyle
import cl.nono.launcher.HomeLook
import cl.nono.launcher.PageEffect
import cl.nono.launcher.PageIndicatorStyle
import cl.nono.launcher.SearchBarPosition
import cl.nono.launcher.GridSpec
import cl.nono.launcher.icons.IconShape

/** Preferencias del usuario, nombres y categorías personalizadas. */
class UserPrefs(context: Context) {

    private val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val labels = context.getSharedPreferences("labels", Context.MODE_PRIVATE)
    private val categories = context.getSharedPreferences("categories", Context.MODE_PRIVATE)
    private val icons = context.getSharedPreferences("icons", Context.MODE_PRIVATE)
    private val usage = context.getSharedPreferences("usage", Context.MODE_PRIVATE)

    private fun bool(name: String, def: Boolean) = settings.getBoolean(name, def)
    private fun int(name: String, def: Int) = settings.getInt(name, def)
    private fun put(name: String, value: Any) = settings.edit().apply {
        when (value) {
            is Boolean -> putBoolean(name, value)
            is Int -> putInt(name, value)
            is Long -> putLong(name, value)
        }
    }.apply()

    var autoUpdate: Boolean
        get() = bool("auto_update", true)
        set(value) = put("auto_update", value)

    var weatherEnabled: Boolean
        get() = bool("weather", true)
        set(value) = put("weather", value)

    var badgesEnabled: Boolean
        get() = bool("badges", true)
        set(value) = put("badges", value)

    var settingsIconAdded: Boolean
        get() = bool("settings_icon_added", false)
        set(value) = put("settings_icon_added", value)

    var lastUpdateCheck: Long
        get() = settings.getLong("last_update_check", 0L)
        set(value) = put("last_update_check", value)

    // ---------- Distribución ----------

    var gridSpec: GridSpec
        get() = GridSpec(
            columns = int("grid_cols", 5),
            rows = int("grid_rows", 5),
            pages = int("grid_pages", 3),
            dockSize = int("dock_size", 5),
            glanceRows = int("glance_rows", 1),
        )
        set(g) {
            put("grid_cols", g.columns); put("grid_rows", g.rows)
            put("grid_pages", g.pages); put("dock_size", g.dockSize)
            put("glance_rows", g.glanceRows)
        }

    var glanceStyle: GlanceStyle
        get() = GlanceStyle.from(settings.getString("glance_style", null))
        set(value) = settings.edit().putString("glance_style", value.name).apply()

    var showClock: Boolean
        get() = bool("show_clock", true)
        set(value) = put("show_clock", value)

    /** Indicador de uso de RAM en "De un vistazo". */
    var showRam: Boolean
        get() = bool("show_ram", true)
        set(value) = put("show_ram", value)

    /** Control multimedia en "De un vistazo". */
    var showMedia: Boolean
        get() = bool("show_media", true)
        set(value) = put("show_media", value)

    // ---------- Estilo Pixel ----------
    /** true si ya se guardó una copia de tus ajustes antes del Estilo Pixel. */
    var pixelStyle: Boolean
        get() = bool("pixel_style", false)
        set(v) = put("pixel_style", v)
    var pixelOptions: cl.nono.launcher.PixelOptions
        get() {
            // Quien activó el Estilo Pixel en la v129 (todo junto) lo mantiene completo
            val def = pixelStyle
            return cl.nono.launcher.PixelOptions(
                font = bool("pixel_font", def),
                searchBar = bool("pixel_search", def),
                depth = bool("pixel_depth", def),
                drawer = bool("pixel_drawer", def),
            )
        }
        set(o) {
            settings.edit().putBoolean("pixel_font", o.font).putBoolean("pixel_search", o.searchBar)
                .putBoolean("pixel_depth", o.depth).putBoolean("pixel_drawer", o.drawer).apply()
        }

    /** Carpeta JW en el cajón (sitios oficiales + apps JW y de estudio). */
    var jwFolder: Boolean
        get() = bool("jw_folder", true)
        set(v) = put("jw_folder", v)

    // ---------- Android 17 / Moto ----------
    /** Vibraciones suaves como en Pixel. */
    var haptics: Boolean
        get() = bool("haptics", true)
        set(v) = put("haptics", v)
    /** Pantalla fluida: pide la frecuencia más alta (120 Hz en tu Moto) mientras Nono está a la vista. */
    var highRefresh: Boolean
        get() = bool("high_refresh", true)
        set(v) = put("high_refresh", v)
    /** Mostrar RAM Boost (memoria del almacenamiento) en el indicador. */
    var showSwap: Boolean
        get() = bool("show_swap", true)
        set(v) = put("show_swap", v)
    /** Tus ajustes de antes del Estilo Pixel (para volver). */
    var pixelBackup: String?
        get() = settings.getString("pixel_backup", null)
        set(v) = settings.edit().putString("pixel_backup", v).apply()

    // ---------- Fondo del día ----------
    var dailyWallpaper: Boolean
        get() = bool("daily_wallpaper", false)
        set(v) = put("daily_wallpaper", v)
    var dailyWallpaperSource: cl.nono.launcher.wallpapers.DailySource
        get() = runCatching { cl.nono.launcher.wallpapers.DailySource.valueOf(settings.getString("daily_wallpaper_source", null) ?: "") }
            .getOrDefault(cl.nono.launcher.wallpapers.DailySource.NONO)
        set(v) = put("daily_wallpaper_source", v.name)
    var dailyWallpaperTarget: cl.nono.launcher.wallpapers.WallpaperTarget
        get() = runCatching { cl.nono.launcher.wallpapers.WallpaperTarget.valueOf(settings.getString("daily_wallpaper_target", null) ?: "") }
            .getOrDefault(cl.nono.launcher.wallpapers.WallpaperTarget.HOME)
        set(v) = put("daily_wallpaper_target", v.name)
    var dailyWallpaperWifiOnly: Boolean
        get() = bool("daily_wallpaper_wifi", true)
        set(v) = put("daily_wallpaper_wifi", v)

    var iconShape: IconShape
        get() = IconShape.from(settings.getString("icon_shape", null))
        set(value) = settings.edit().putString("icon_shape", value.name).apply()

    var drawerColumns: Int
        get() = int("drawer_cols", 5)
        set(value) = put("drawer_cols", value)

    // ---------- Apariencia (prefijo "home" o "drawer") ----------

    fun appearance(area: String): Appearance = Appearance(
        iconSize = int("${area}_icon", 54),
        labelSize = int("${area}_label", 12),
        showLabels = bool("${area}_labels", true),
        shadow = bool("${area}_shadow", area == HOME),
        twoLines = bool("${area}_two_lines", false),
    )

    fun setAppearance(area: String, a: Appearance) {
        put("${area}_icon", a.iconSize)
        put("${area}_label", a.labelSize)
        put("${area}_labels", a.showLabels)
        put("${area}_shadow", a.shadow)
        put("${area}_two_lines", a.twoLines)
    }

    // ---------- Nombres personalizados ----------

    /** key de la app → nombre que le pusiste. */
    fun customLabels(): Map<String, String> =
        labels.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()

    /** null = volver al nombre original. */
    fun setCustomLabel(key: String, label: String?) {
        labels.edit().apply { if (label == null) remove(key) else putString(key, label) }.apply()
    }

    fun clearCustomLabels() = labels.edit().clear().apply()

    // ---------- Categorías elegidas a mano ----------

    fun categoryOverrides(): Map<String, String> =
        categories.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()

    /** null = automática. */
    fun setCategory(key: String, category: String?) {
        categories.edit().apply { if (category == null) remove(key) else putString(key, category) }.apply()
    }

    // ---------- Detalles del escritorio ----------

    var homeLook: HomeLook
        get() = HomeLook(
            marginH = int("look_margin_h", 8),
            marginV = int("look_margin_v", 8),
            dockBackground = runCatching { DockBackground.valueOf(settings.getString("look_dock_bg", null)!!) }.getOrDefault(DockBackground.NONE),
            dockRadius = int("look_dock_radius", 28),
            searchBar = runCatching { SearchBarPosition.valueOf(settings.getString("look_search", null)!!) }.getOrDefault(SearchBarPosition.BOTTOM),
            indicator = runCatching { PageIndicatorStyle.valueOf(settings.getString("look_indicator", null)!!) }.getOrDefault(PageIndicatorStyle.DOTS),
            effect = runCatching { PageEffect.valueOf(settings.getString("look_effect", null)!!) }.getOrDefault(PageEffect.NORMAL),
            parallax = bool("look_parallax", true),
            widgetRadius = int("look_widget_radius", 0),
        )
        set(l) {
            settings.edit()
                .putInt("look_margin_h", l.marginH).putInt("look_margin_v", l.marginV)
                .putString("look_dock_bg", l.dockBackground.name).putInt("look_dock_radius", l.dockRadius)
                .putString("look_search", l.searchBar.name).putString("look_indicator", l.indicator.name)
                .putString("look_effect", l.effect.name).putBoolean("look_parallax", l.parallax)
                .putInt("look_widget_radius", l.widgetRadius)
                .apply()
        }

    var allowRotation: Boolean
        get() = bool("allow_rotation", false)
        set(value) = put("allow_rotation", value)

    /** Apps nuevas → al escritorio (como Pixel). */
    var addNewApps: Boolean
        get() = bool("add_new_apps", true)
        set(value) = put("add_new_apps", value)

    /** Apps que no se muestran en el cajón ni en la búsqueda. */
    var hiddenApps: Set<String>
        get() = settings.getStringSet("hidden_apps", emptySet()).orEmpty()
        set(value) = settings.edit().putStringSet("hidden_apps", value).apply()

    // ---------- F: menú y globitos ----------

    private inline fun <reified E : Enum<E>> enumPref(name: String, def: E): E =
        runCatching { enumValueOf<E>(settings.getString(name, null)!!) }.getOrDefault(def)

    var menuStyle: MenuStyle
        get() = enumPref("menu_style", MenuStyle.LIST)
        set(v) = settings.edit().putString("menu_style", v.name).apply()

    var showAppShortcuts: Boolean
        get() = bool("menu_shortcuts", true)
        set(value) = put("menu_shortcuts", value)

    var badgeLook: BadgeLook
        get() = BadgeLook(
            kind = enumPref("badge_kind", BadgeKind.NUMBER),
            corner = enumPref("badge_corner", BadgeCorner.TOP_END),
            size = enumPref("badge_size", BadgeSize.MEDIUM),
            color = enumPref("badge_color", BadgeColor.RED),
            outline = bool("badge_outline", false),
        )
        set(b) {
            settings.edit().putString("badge_kind", b.kind.name).putString("badge_corner", b.corner.name)
                .putString("badge_size", b.size.name).putString("badge_color", b.color.name)
                .putBoolean("badge_outline", b.outline).apply()
        }

    // ---------- G: gestos ----------

    fun gesture(g: Gesture): String = settings.getString("gesture_${g.name}", null) ?: g.novaDefault
    fun setGesture(g: Gesture, value: String) = settings.edit().putString("gesture_${g.name}", value).apply()

    // ---------- H: búsqueda ----------

    var searchTap: SearchTap
        get() = enumPref("search_tap", SearchTap.NONO)
        set(v) = settings.edit().putString("search_tap", v.name).apply()

    // ---------- I: cajón y carpetas ----------

    var drawerOptions: DrawerOptions
        get() = DrawerOptions(
            layout = enumPref("drawer_layout", DrawerLayout.VERTICAL),
            filtersAsTabs = bool("drawer_tabs", false),
            foldersFirst = bool("drawer_folders_first", true),
            azBar = bool("drawer_az", true),
            showKeyboard = bool("drawer_keyboard", false),
            showChips = bool("drawer_chips", true),
        )
        set(o) {
            settings.edit().putString("drawer_layout", o.layout.name).putBoolean("drawer_tabs", o.filtersAsTabs)
                .putBoolean("drawer_folders_first", o.foldersFirst).putBoolean("drawer_az", o.azBar)
                .putBoolean("drawer_keyboard", o.showKeyboard).putBoolean("drawer_chips", o.showChips).apply()
        }

    var folderLook: FolderLook
        get() = FolderLook(
            mode = enumPref("folder_mode", FolderMode.WINDOW),
            iconStyle = enumPref("folder_icon", FolderIconStyle.GRID),
            background = enumPref("folder_bg", FolderBackground.THEME),
            radius = int("folder_radius", 32),
            columns = int("folder_cols", 4),
            showName = bool("folder_name", true),
        )
        set(f) {
            settings.edit().putString("folder_mode", f.mode.name).putString("folder_icon", f.iconStyle.name)
                .putString("folder_bg", f.background.name).putInt("folder_radius", f.radius)
                .putInt("folder_cols", f.columns).putBoolean("folder_name", f.showName).apply()
        }

    // ---------- Copias de seguridad ----------

    /** Carpeta elegida para la copia semanal (o null). */
    var autoBackupFolder: String?
        get() = settings.getString("auto_backup_folder", null)
        set(value) = settings.edit().putString("auto_backup_folder", value).apply()

    var lastAutoBackup: Long
        get() = settings.getLong("last_auto_backup", 0L)
        set(value) = put("last_auto_backup", value)

    // ---------- Cajón ----------

    var autoFolders: Boolean
        get() = bool("auto_folders", true)
        set(value) = put("auto_folders", value)

    var showSuggestions: Boolean
        get() = bool("drawer_suggestions", true)
        set(value) = put("drawer_suggestions", value)

    /** Apps que sacaste de una carpeta automática. */
    var autoFolderExcluded: Set<String>
        get() = settings.getStringSet("auto_excluded", emptySet()).orEmpty()
        set(value) = settings.edit().putStringSet("auto_excluded", value).apply()

    /** Orden que elegiste dentro de las carpetas automáticas (id → apps en orden). */
    fun autoFolderOrder(id: String): List<String> =
        settings.getString("auto_order_$id", null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    fun setAutoFolderOrder(id: String, order: List<String>) =
        settings.edit().putString("auto_order_$id", order.joinToString("\n")).apply()

    /** Globitos: apps que activaste o quitaste a mano (por paquete). */
    var badgeForcedOn: Set<String>
        get() = settings.getStringSet("badge_on", emptySet())!!.toSet()
        set(v) = settings.edit().putStringSet("badge_on", v).apply()
    var badgeForcedOff: Set<String>
        get() = settings.getStringSet("badge_off", emptySet())!!.toSet()
        set(v) = settings.edit().putStringSet("badge_off", v).apply()

    /** Categorías que creaste tú. */
    var customCategories: List<String>
        get() = settings.getString("custom_categories", null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
        set(value) = settings.edit().putString("custom_categories", value.distinct().joinToString("\n")).apply()

    // ---------- Uso (solo lo que abres desde Nono) ----------

    fun recordLaunch(key: String) {
        usage.edit()
            .putInt("c:$key", usage.getInt("c:$key", 0) + 1)
            .putLong("t:$key", System.currentTimeMillis())
            .apply()
    }

    /** (key → veces abierta, key → última vez). */
    fun usageStats(): Pair<Map<String, Int>, Map<String, Long>> {
        val counts = HashMap<String, Int>()
        val times = HashMap<String, Long>()
        usage.all.forEach { (k, v) ->
            when {
                k.startsWith("c:") && v is Int -> counts[k.removePrefix("c:")] = v
                k.startsWith("t:") && v is Long -> times[k.removePrefix("t:")] = v
            }
        }
        return counts to times
    }

    // ---------- Íconos ----------

    /** Pack de íconos para todo el launcher (paquete), o null. */
    var iconPack: String?
        get() = settings.getString("icon_pack", null)
        set(value) = settings.edit().putString("icon_pack", value).apply()

    var themedIcons: Boolean
        get() = bool("themed_icons", false)
        set(value) = put("themed_icons", value)

    /**
     * Ícono elegido a mano por app:
     * "pack:<paquete>|<nombre>", "file:<ruta>" o "original".
     */
    fun iconOverrides(): Map<String, String> =
        icons.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()

    fun setIconOverride(key: String, value: String?) {
        icons.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }

    fun clearIconOverrides() = icons.edit().clear().apply()

    companion object {
        const val HOME = "home"
        const val DRAWER = "drawer"
    }
}
