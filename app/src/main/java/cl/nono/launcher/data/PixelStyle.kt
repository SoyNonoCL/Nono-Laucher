package cl.nono.launcher.data

import cl.nono.launcher.DockBackground
import cl.nono.launcher.DrawerLayout
import cl.nono.launcher.FolderBackground
import cl.nono.launcher.FolderIconStyle
import cl.nono.launcher.MenuStyle
import cl.nono.launcher.PageEffect
import cl.nono.launcher.PageIndicatorStyle
import cl.nono.launcher.SearchBarPosition
import cl.nono.launcher.icons.IconShape
import org.json.JSONObject

/**
 * "Estilo Pixel": deja Nono lo más parecido posible a un Google Pixel.
 * Antes de aplicarlo guarda tus ajustes, para poder volver a ellos con un toque.
 */
object PixelStyle {

    fun apply(prefs: UserPrefs) {
        ensureBackup(prefs)
        prefs.iconShape = IconShape.CIRCLE
        prefs.showClock = false   // Pixel: fecha y clima, sin reloj grande
        prefs.homeLook = prefs.homeLook.copy(
            dockBackground = DockBackground.NONE,
            searchBar = SearchBarPosition.BOTTOM,
            indicator = PageIndicatorStyle.AUTO,
            effect = PageEffect.NORMAL,
        )
        prefs.drawerOptions = prefs.drawerOptions.copy(layout = DrawerLayout.VERTICAL, showChips = false, azBar = false, filtersAsTabs = false)
        prefs.folderLook = prefs.folderLook.copy(background = FolderBackground.THEME, radius = 28, iconStyle = FolderIconStyle.GRID, showName = true)
        prefs.menuStyle = MenuStyle.ICONS
        prefs.showSuggestions = true
        prefs.pixelOptions = cl.nono.launcher.PixelOptions(font = true, searchBar = true, depth = true, drawer = true)
        prefs.pixelStyle = true
    }

    /** Vuelve a como tenías todo antes del Estilo Pixel. */
    fun restore(prefs: UserPrefs) {
        prefs.pixelStyle = false
        prefs.pixelOptions = cl.nono.launcher.PixelOptions()
        val o = runCatching { JSONObject(prefs.pixelBackup ?: return) }.getOrNull() ?: return
        fun <T : Enum<T>> e(values: Array<T>, key: String, def: T) = values.firstOrNull { it.name == o.optString(key) } ?: def
        prefs.iconShape = IconShape.from(o.optString("shape"))
        prefs.showClock = o.optBoolean("clock", true)
        prefs.homeLook = prefs.homeLook.copy(
            dockBackground = e(DockBackground.values(), "dockBg", DockBackground.NONE),
            searchBar = e(SearchBarPosition.values(), "searchBar", SearchBarPosition.BOTTOM),
            indicator = e(PageIndicatorStyle.values(), "indicator", PageIndicatorStyle.DOTS),
            effect = e(PageEffect.values(), "effect", PageEffect.NORMAL),
        )
        prefs.drawerOptions = prefs.drawerOptions.copy(
            layout = e(DrawerLayout.values(), "drawerLayout", DrawerLayout.VERTICAL),
            showChips = o.optBoolean("chips", true),
            azBar = o.optBoolean("az", true),
            filtersAsTabs = o.optBoolean("tabs", false),
        )
        prefs.folderLook = prefs.folderLook.copy(
            background = e(FolderBackground.values(), "folderBg", FolderBackground.THEME),
            radius = o.optInt("folderRadius", 32),
            iconStyle = e(FolderIconStyle.values(), "folderIcon", FolderIconStyle.GRID),
            showName = o.optBoolean("folderName", true),
        )
        prefs.menuStyle = e(MenuStyle.values(), "menu", MenuStyle.LIST)
        prefs.showSuggestions = o.optBoolean("suggestions", true)
    }

    /** Guarda tus ajustes actuales la primera vez que tocas algo del Estilo Pixel. */
    fun ensureBackup(prefs: UserPrefs) {
        if (prefs.pixelStyle) return
        val current = prefs.pixelOptions   // se fija antes, para que las partes no tocadas sigan como estaban
        prefs.pixelBackup = backup(prefs).toString()
        prefs.pixelOptions = current
        prefs.pixelStyle = true
    }

    /** Lo que tenías antes, para apagar una parte sola. */
    fun saved(prefs: UserPrefs): JSONObject = runCatching { JSONObject(prefs.pixelBackup ?: "{}") }.getOrDefault(JSONObject())

    private fun backup(prefs: UserPrefs) = JSONObject().apply {
        put("shape", prefs.iconShape.name)
        put("clock", prefs.showClock)
        prefs.homeLook.let { put("dockBg", it.dockBackground.name); put("searchBar", it.searchBar.name); put("indicator", it.indicator.name); put("effect", it.effect.name) }
        prefs.drawerOptions.let { put("drawerLayout", it.layout.name); put("chips", it.showChips); put("az", it.azBar); put("tabs", it.filtersAsTabs) }
        prefs.folderLook.let { put("folderBg", it.background.name); put("folderRadius", it.radius); put("folderIcon", it.iconStyle.name); put("folderName", it.showName) }
        put("menu", prefs.menuStyle.name)
        put("suggestions", prefs.showSuggestions)
    }
}
