package cl.nono.launcher.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.documentfile.provider.DocumentFile
import cl.nono.launcher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Copias de seguridad de Nono: un archivo .json con el escritorio, dock, carpetas,
 * nombres, categorías, íconos elegidos (incluidas las imágenes de galería) y ajustes.
 *
 * Los widgets no se copian: Android los vincula a este teléfono y hay que volver a agregarlos.
 */
object BackupManager {

    private const val APP_TAG = "Nono Launcher"
    private const val FORMAT = 1
    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    private const val AUTO_PREFIX = "NonoLauncher-auto-"
    private const val KEEP_AUTO = 4

    /** Archivos de preferencias que se guardan. */
    private val PREF_FILES = listOf("settings", "labels", "categories", "icons", "usage", "home_layout", "links", "jw_folder")

    /** Datos de este teléfono que no se copian (y se conservan al restaurar). */
    private val LOCAL_ONLY = mapOf(
        "home_layout" to setOf("widgets", "pending_pins"),
        "settings" to setOf("auto_backup_folder", "last_auto_backup", "last_update_check"),
    )

    // ---------- Formato ----------

    /** Preferencias → JSON, guardando el tipo de cada valor. Público para las pruebas. */
    fun encode(map: Map<String, *>, skip: Set<String> = emptySet()): JSONObject {
        val obj = JSONObject()
        for ((k, v) in map) {
            if (k in skip) continue
            val e = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is String -> JSONObject().put("t", "s").put("v", v)
                is Set<*> -> JSONObject().put("t", "S").put("v", JSONArray(v.map { it.toString() }))
                else -> null
            }
            if (e != null) obj.put(k, e)
        }
        return obj
    }

    fun decode(obj: JSONObject): Map<String, Any> {
        val out = LinkedHashMap<String, Any>()
        for (k in obj.keys()) {
            val e = obj.optJSONObject(k) ?: continue
            out[k] = when (e.optString("t")) {
                "b" -> e.getBoolean("v")
                "i" -> e.getInt("v")
                "l" -> e.getLong("v")
                "f" -> e.getDouble("v").toFloat()
                "s" -> e.getString("v")
                "S" -> e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                else -> continue
            }
        }
        return out
    }

    // ---------- Crear y restaurar ----------

    fun export(context: Context): String {
        val prefs = JSONObject()
        for (name in PREF_FILES) {
            val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            prefs.put(name, encode(all, LOCAL_ONLY[name].orEmpty()))
        }
        val icons = JSONObject()
        File(context.filesDir, "icons").listFiles()?.forEach { f ->
            icons.put(f.name, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
        }
        return JSONObject()
            .put("app", APP_TAG)
            .put("format", FORMAT)
            .put("created", System.currentTimeMillis())
            .put("appVersion", BuildConfig.VERSION_NAME)
            .put("prefs", prefs)
            .put("icons", icons)
            .toString()
    }

    /** Reemplaza la configuración actual por la del archivo. Después hay que reiniciar Nono. */
    fun restore(context: Context, json: String) {
        val root = JSONObject(json)
        require(root.optString("app") == APP_TAG) { "Ese archivo no es una copia de Nono Launcher" }

        val dir = File(context.filesDir, "icons").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        root.optJSONObject("icons")?.let { o ->
            for (name in o.keys()) {
                File(dir, File(name).name).writeBytes(Base64.decode(o.getString(name), Base64.DEFAULT))
            }
        }

        val prefs = root.getJSONObject("prefs")
        for (name in PREF_FILES) {
            val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val keep = sp.all.filterKeys { it in LOCAL_ONLY[name].orEmpty() }
            val values = prefs.optJSONObject(name)?.let { decode(it) }.orEmpty()
            sp.edit().apply {
                clear()
                (values + keep).forEach { (k, v) -> putAny(k, v) }
            }.commit()
        }
    }

    /** Vuelve todo a como venía (los widgets se conservan). */
    fun reset(context: Context) {
        for (name in PREF_FILES) {
            val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val keep = sp.all.filterKeys { it in LOCAL_ONLY[name].orEmpty() }
            sp.edit().apply { clear(); keep.forEach { (k, v) -> putAny(k, v) } }.commit()
        }
        File(context.filesDir, "icons").listFiles()?.forEach { it.delete() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun android.content.SharedPreferences.Editor.putAny(k: String, v: Any?) {
        when (v) {
            is Boolean -> putBoolean(k, v)
            is Int -> putInt(k, v)
            is Long -> putLong(k, v)
            is Float -> putFloat(k, v)
            is String -> putString(k, v)
            is Set<*> -> putStringSet(k, v as Set<String>)
        }
    }

    fun fileName(auto: Boolean = false): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        return (if (auto) AUTO_PREFIX else "NonoLauncher-") + stamp + ".json"
    }

    suspend fun writeTo(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(export(context).toByteArray()) }
            true
        }.getOrDefault(false)
    }

    suspend fun readFrom(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
    }

    /** Archivo temporal para compartir (WhatsApp, Drive, correo…). */
    fun shareFile(context: Context): File {
        val dir = File(context.cacheDir, "backups").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        return File(dir, fileName()).apply { writeText(export(context)) }
    }

    // ---------- Copia automática semanal ----------

    /** Si pasó una semana desde la última, guarda una copia en la carpeta elegida y deja solo las 4 más nuevas. */
    suspend fun autoBackupIfDue(context: Context, prefs: UserPrefs, force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val folderUri = prefs.autoBackupFolder ?: return@withContext false
        val now = System.currentTimeMillis()
        if (!force && now - prefs.lastAutoBackup < WEEK_MS) return@withContext false
        runCatching {
            val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUri)) ?: return@runCatching false
            val file = folder.createFile("application/json", fileName(auto = true).removeSuffix(".json")) ?: return@runCatching false
            context.contentResolver.openOutputStream(file.uri, "wt")!!.use { it.write(export(context).toByteArray()) }
            folder.listFiles()
                .filter { it.name?.startsWith(AUTO_PREFIX) == true }
                .sortedByDescending { it.name }
                .drop(KEEP_AUTO)
                .forEach { it.delete() }
            prefs.lastAutoBackup = now
            true
        }.getOrDefault(false)
    }
}
