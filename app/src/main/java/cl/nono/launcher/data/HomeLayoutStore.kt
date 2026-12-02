package cl.nono.launcher.data

import android.content.Context
import cl.nono.launcher.widgets.WidgetItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Guarda en el teléfono qué va en cada casilla del escritorio y del dock,
 * las carpetas del escritorio y las carpetas del cajón.
 * Cada casilla tiene una "key" (app, carpeta o ajustes), o null si está vacía.
 */
class HomeLayoutStore(context: Context) {

    private val prefs = context.getSharedPreferences("home_layout", Context.MODE_PRIVATE)

    fun isInitialized(): Boolean = prefs.getBoolean(KEY_INIT, false)
    fun setInitialized() = prefs.edit().putBoolean(KEY_INIT, true).apply()

    /** Columnas y filas con que se guardó el escritorio (las versiones antiguas eran 5×5). */
    fun savedDims(): Pair<Int, Int> = prefs.getInt(KEY_COLS, 5) to prefs.getInt(KEY_ROWS, 5)

    /** Páginas tal como están guardadas (cualquier tamaño). */
    fun loadPages(): List<List<String?>> {
        val raw = prefs.getString(KEY_PAGES, null) ?: return emptyList()
        return runCatching {
            val pages = JSONArray(raw)
            (0 until pages.length()).map { p ->
                val page = pages.getJSONArray(p)
                (0 until page.length()).map { i -> page.optString(i).ifEmpty { null } }
            }
        }.getOrDefault(emptyList())
    }

    fun savePages(pages: List<List<String?>>, columns: Int, rows: Int) {
        val json = JSONArray(pages.map { page -> JSONArray(page.map { it ?: "" }) })
        prefs.edit()
            .putString(KEY_PAGES, json.toString())
            .putInt(KEY_COLS, columns)
            .putInt(KEY_ROWS, rows)
            .apply()
    }

    fun loadDock(): List<String?> {
        val raw = prefs.getString(KEY_DOCK, null) ?: return emptyList()
        return runCatching {
            val dock = JSONArray(raw)
            (0 until dock.length()).map { dock.optString(it).ifEmpty { null } }
        }.getOrDefault(emptyList())
    }

    fun saveDock(dock: List<String?>) {
        prefs.edit().putString(KEY_DOCK, JSONArray(dock.map { it ?: "" }).toString()).apply()
    }

    fun loadFolders(drawer: Boolean = false): Map<String, Folder> {
        val raw = prefs.getString(if (drawer) KEY_DRAWER_FOLDERS else KEY_FOLDERS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { id ->
                val f = obj.getJSONObject(id)
                val apps = f.getJSONArray("apps")
                Folder(
                    id = id,
                    name = f.optString("name", "Carpeta"),
                    apps = (0 until apps.length()).map { apps.getString(it) },
                )
            }
        }.getOrDefault(emptyMap())
    }

    fun saveFolders(folders: Map<String, Folder>, drawer: Boolean = false) {
        val obj = JSONObject()
        folders.forEach { (id, f) ->
            obj.put(id, JSONObject().put("name", f.name).put("apps", JSONArray(f.apps)))
        }
        prefs.edit().putString(if (drawer) KEY_DRAWER_FOLDERS else KEY_FOLDERS, obj.toString()).apply()
    }

    // ---------- Accesos directos pendientes (los agrega PinShortcutActivity) ----------

    fun addPendingPin(key: String) {
        val set = prefs.getStringSet(KEY_PENDING_PINS, emptySet()).orEmpty() + key
        prefs.edit().putStringSet(KEY_PENDING_PINS, set).commit()
    }

    fun hasPendingPins(): Boolean = prefs.getStringSet(KEY_PENDING_PINS, emptySet()).orEmpty().isNotEmpty()

    fun takePendingPins(): List<String> {
        val set = prefs.getStringSet(KEY_PENDING_PINS, emptySet()).orEmpty()
        if (set.isNotEmpty()) prefs.edit().remove(KEY_PENDING_PINS).apply()
        return set.toList()
    }

    fun loadWidgets(): List<WidgetItem> {
        val raw = prefs.getString(KEY_WIDGETS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WidgetItem(o.getInt("id"), o.getInt("page"), o.getInt("col"), o.getInt("row"), o.getInt("sx"), o.getInt("sy"))
            }
        }.getOrDefault(emptyList())
    }

    fun saveWidgets(widgets: List<WidgetItem>) {
        val arr = JSONArray(widgets.map {
            JSONObject().put("id", it.id).put("page", it.page).put("col", it.col)
                .put("row", it.row).put("sx", it.spanX).put("sy", it.spanY)
        })
        prefs.edit().putString(KEY_WIDGETS, arr.toString()).apply()
    }

    private companion object {
        const val KEY_WIDGETS = "widgets"
        const val KEY_PENDING_PINS = "pending_pins"
        const val KEY_INIT = "initialized"
        const val KEY_PAGES = "pages"
        const val KEY_DOCK = "dock"
        const val KEY_FOLDERS = "folders"
        const val KEY_DRAWER_FOLDERS = "drawer_folders"
        const val KEY_COLS = "layout_cols"
        const val KEY_ROWS = "layout_rows"
    }
}
