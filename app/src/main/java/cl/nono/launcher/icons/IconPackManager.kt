package cl.nono.launcher.icons

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Un pack de íconos instalado (LineX, WSColors, etc.). */
data class IconPack(val packageName: String, val label: String, val icon: ImageBitmap?)

/**
 * Lee los packs de íconos con el formato estándar (el mismo que usan Nova, ADW, Lawnchair…):
 * - appfilter.xml: qué ícono va para cada app
 * - drawable.xml: la lista de todos los íconos del pack (para elegir a mano)
 */
object IconPackManager {

    private val ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
        "org.adw.launcher.icons.ACTION_PICK_ICON",
    )
    private val CATEGORIES = listOf(
        "com.fede.launcher.THEME_ICONPACK",
        "com.anddoes.launcher.THEME",
        "com.teslacoilsw.launcher.THEME",
    )

    private class Parsed(
        val byComponent: Map<String, String>,
        val byPackage: Map<String, String>,
        val drawables: List<String>,
    )

    private val parsedCache = HashMap<String, Parsed>()
    /** Hasta ~8 MB de íconos de packs en memoria (se mide por tamaño, no por cantidad). */
    private val bitmapCache = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    /** Packs instalados en el teléfono. */
    fun installed(context: Context): List<IconPack> {
        val pm = context.packageManager
        val infos = ACTIONS.flatMap { runCatching { pm.queryIntentActivities(Intent(it), 0) }.getOrDefault(emptyList()) } +
            CATEGORIES.flatMap {
                runCatching { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
                    .getOrDefault(emptyList())
            }
        return infos.map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName }
            .mapNotNull { pkg ->
                runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    IconPack(pkg, pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai).toBitmap(96, 96).asImageBitmap())
                }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
    }

    /** "ComponentInfo{com.whatsapp/.Main}" → "com.whatsapp/com.whatsapp.Main" */
    fun normalizeComponent(raw: String): String? {
        val s = raw.trim().removePrefix("ComponentInfo{").removeSuffix("}").trim()
        val pkg = s.substringBefore('/', "")
        val cls = s.substringAfter('/', "")
        if (pkg.isEmpty() || cls.isEmpty()) return null
        return "$pkg/" + if (cls.startsWith(".")) pkg + cls else cls
    }

    /** Lee appfilter.xml (o el xml que se le pase) y arma los mapas. Público para las pruebas. */
    fun parseAppFilter(parser: XmlPullParser): Pair<Map<String, String>, Map<String, String>> {
        val byComponent = HashMap<String, String>()
        val byPackage = HashMap<String, String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val comp = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                val c = comp?.let { normalizeComponent(it) }
                if (c != null && !drawable.isNullOrBlank()) {
                    byComponent.putIfAbsent(c, drawable)
                    byPackage.putIfAbsent(c.substringBefore('/'), drawable)
                }
            }
            event = parser.next()
        }
        return byComponent to byPackage
    }

    fun parseDrawableList(parser: XmlPullParser): List<String> {
        val list = ArrayList<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let(list::add)
            }
            event = parser.next()
        }
        return list.distinct()
    }

    private fun resources(context: Context, pack: String): Resources? =
        runCatching { context.packageManager.getResourcesForApplication(pack) }.getOrNull()

    private fun openXml(res: Resources, pack: String, name: String): XmlPullParser? {
        val id = res.getIdentifier(name, "xml", pack)
        if (id != 0) return runCatching { res.getXml(id) }.getOrNull()
        return runCatching {
            XmlPullParserFactory.newInstance().newPullParser().apply {
                setInput(res.assets.open("$name.xml"), "UTF-8")
            }
        }.getOrNull()
    }

    @Synchronized
    private fun parsed(context: Context, pack: String): Parsed? {
        parsedCache[pack]?.let { return it }
        val res = resources(context, pack) ?: return null
        val (byComponent, byPackage) = openXml(res, pack, "appfilter")
            ?.let { runCatching { parseAppFilter(it) }.getOrNull() }
            ?: (emptyMap<String, String>() to emptyMap())
        val drawables = openXml(res, pack, "drawable")
            ?.let { runCatching { parseDrawableList(it) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: byComponent.values.distinct().sorted()
        return Parsed(byComponent, byPackage, drawables).also { parsedCache[pack] = it }
    }

    /** Nombre del ícono que el pack tiene para esta app (o null). */
    fun iconNameFor(context: Context, pack: String, component: ComponentName): String? {
        val p = parsed(context, pack) ?: return null
        return p.byComponent[component.flattenToString()] ?: p.byPackage[component.packageName]
    }

    /** Todos los íconos del pack (para el buscador). */
    fun drawableNames(context: Context, pack: String): List<String> = parsed(context, pack)?.drawables.orEmpty()

    fun loadDrawable(context: Context, pack: String, name: String): Drawable? {
        val res = resources(context, pack) ?: return null
        val id = res.getIdentifier(name, "drawable", pack).takeIf { it != 0 }
            ?: res.getIdentifier(name, "mipmap", pack).takeIf { it != 0 }
            ?: return null
        return runCatching { ResourcesCompat.getDrawable(res, id, null) }.getOrNull()
    }

    fun loadBitmap(context: Context, pack: String, name: String, sizePx: Int): ImageBitmap? {
        val cacheKey = "$pack|$name|$sizePx"
        bitmapCache.get(cacheKey)?.let { return it }
        val bmp = loadDrawable(context, pack, name)?.let {
            runCatching { it.toBitmap(sizePx, sizePx).asImageBitmap() }.getOrNull()
        } ?: return null
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    /** Si actualizas o desinstalas un pack, se vuelve a leer. */
    @Synchronized
    fun clearCache() {
        parsedCache.clear()
        bitmapCache.evictAll()
    }

    /** Nono quedó en segundo plano: se suelta la memoria de imágenes (los datos del pack se mantienen). */
    fun trimCache() = bitmapCache.evictAll()
}
