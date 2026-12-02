package cl.nono.launcher.data

import android.content.Context
import cl.nono.launcher.LauncherConfig
import org.json.JSONArray
import org.json.JSONObject

/**
 * Guarda en el teléfono qué app va en cada casilla del escritorio y del dock.
 * Cada casilla tiene la "key" de una app, o null si está vacía.
 */
class HomeLayoutStore(context: Context) {

    private val prefs = context.getSharedPreferences("home_layout", Context.MODE_PRIVATE)

    fun isInitialized(): Boolean = prefs.getBoolean(KEY_INIT, false)
    fun setInitialized() = prefs.edit().putBoolean(KEY_INIT, true).apply()

    fun loadPages(): List<List<String?>> {
        val cells = LauncherConfig.CELLS_PER_PAGE
        val result = List(LauncherConfig.HOME_PAGES) { MutableList<String?>(cells) { null } }
        val raw = prefs.getString(KEY_PAGES, null) ?: return result
        runCatching {
            val pages = JSONArray(raw)
            for (p in 0 until minOf(pages.length(), result.size)) {
                val page = pages.getJSONArray(p)
                for (i in 0 until minOf(page.length(), cells)) {
                    result[p][i] = page.optString(i).ifEmpty { null }
                }
            }
        }
        return result
    }

    fun savePages(pages: List<List<String?>>) {
        val json = JSONArray(pages.map { page -> JSONArray(page.map { it ?: "" }) })
        prefs.edit().putString(KEY_PAGES, json.toString()).apply()
    }

    fun loadDock(): List<String?> {
        val result = MutableList<String?>(LauncherConfig.DOCK_SIZE) { null }
        val raw = prefs.getString(KEY_DOCK, null) ?: return result
        runCatching {
            val dock = JSONArray(raw)
            for (i in 0 until minOf(dock.length(), result.size)) {
                result[i] = dock.optString(i).ifEmpty { null }
            }
        }
        return result
    }

    fun saveDock(dock: List<String?>) {
        prefs.edit().putString(KEY_DOCK, JSONArray(dock.map { it ?: "" }).toString()).apply()
    }

    fun loadFolders(): Map<String, Folder> {
        val raw = prefs.getString(KEY_FOLDERS, null) ?: return emptyMap()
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

    fun saveFolders(folders: Map<String, Folder>) {
        val obj = JSONObject()
        folders.forEach { (id, f) ->
            obj.put(id, JSONObject().put("name", f.name).put("apps", JSONArray(f.apps)))
        }
        prefs.edit().putString(KEY_FOLDERS, obj.toString()).apply()
    }

    private companion object {
        const val KEY_INIT = "initialized"
        const val KEY_PAGES = "pages"
        const val KEY_DOCK = "dock"
        const val KEY_FOLDERS = "folders"
    }
}
