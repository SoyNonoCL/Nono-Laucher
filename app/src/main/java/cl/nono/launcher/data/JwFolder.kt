package cl.nono.launcher.data

import android.content.Context
import kotlinx.coroutines.sync.withLock

/**
 * Carpeta "JW" del cajón: sitios oficiales de los testigos de Jehová (como accesos directos con su ícono)
 * y las apps oficiales y de estudio que tengas instaladas.
 */
object JwFolder {
    const val ID = Keys.AUTO_FOLDER_PREFIX + "jw"
    const val NAME = "JW"

    /** Sitios oficiales en español. */
    data class Site(val label: String, val url: String)

    val sites = listOf(
        Site("JW.ORG", "https://www.jw.org/es/"),
        Site("Biblioteca en línea", "https://wol.jw.org/es/"),
        Site("Videos JW", "https://www.jw.org/es/biblioteca/videos/"),
        Site("JW Hub", "https://hub.jw.org/"),
        Site("JW Stream", "https://stream.jw.org/"),
        Site("Donaciones", "https://donate.jw.org/"),
    )

    /** Apps oficiales: todas las de org.jw (JW Library, JW Language, JW Library Sign Language…). */
    fun isOfficial(packageName: String) = packageName.startsWith("org.jw.")

    /** Apps de estudio que también van en la carpeta (por nombre, porque cada una es de otro autor). */
    private val studyWords = listOf("biblia", "bible", "aletheia", "interlineal", "broadcasting", "privilegios")

    fun isStudy(label: String): Boolean {
        val l = label.lowercase()
        return studyWords.any { l.contains(it) }
    }

    /** Arma la carpeta con las apps personales que calzan y los accesos web creados para ella. */
    fun build(apps: List<AppInfo>, linkKeys: List<String>, excluded: Set<String>, inManual: Set<String>): Folder? {
        val appKeys = apps
            .filter { !it.isWork && !it.isShortcut && (isOfficial(it.packageName) || isStudy(it.originalLabel)) }
            .map { it.key }
        val keys = (appKeys + linkKeys).filter { it !in excluded && it !in inManual }
        return if (keys.isEmpty()) null else Folder(ID, NAME, keys)
    }

    // ---------- Accesos web de la carpeta ----------

    private fun prefs(context: Context) = context.getSharedPreferences("jw_folder", Context.MODE_PRIVATE)

    /** Keys de los accesos web creados para la carpeta (en el orden de [sites]). */
    fun linkKeys(context: Context): List<String> {
        val p = prefs(context)
        return sites.mapNotNull { p.getString("key:" + it.url, null) }
    }

    /**
     * Crea los accesos que faltan, con el logo de cada sitio. Si no hay internet, lo intenta la próxima vez;
     * después de 3 intentos lo crea con la inicial (y puedes cambiarle el ícono a mano).
     * Un acceso que borras no se vuelve a crear. Devuelve true si creó alguno.
     */
    private val mutex = kotlinx.coroutines.sync.Mutex()

    suspend fun ensureLinks(context: Context): Boolean = mutex.withLock {
        val p = prefs(context)
        if (sites.all { p.contains("key:" + it.url) }) return@withLock false
        // Sin internet no se insiste a cada rato: como mucho un intento cada 30 minutos
        val now = System.currentTimeMillis()
        if (now - p.getLong("last_try", 0) < 30 * 60 * 1000) return@withLock false
        p.edit().putLong("last_try", now).apply()
        val store = CustomLinkStore(context)
        var created = false
        for (site in sites) {
            if (p.contains("key:" + site.url)) continue
            val icon = LinkIcons.favicon(site.url)
            val tries = p.getInt("tries:" + site.url, 0) + 1
            if (icon == null && tries < 3) { p.edit().putInt("tries:" + site.url, tries).apply(); continue }
            val link = CustomLink(
                id = CustomLinkStore.newId() + sites.indexOf(site),
                label = site.label,
                kind = CustomLink.Kind.WEB,
                target = site.url,
                iconPng = LinkIcons.toBase64(icon ?: LinkIcons.letter(site.label)),
            )
            store.add(link)
            p.edit().putString("key:" + site.url, link.key).apply()
            created = true
        }
        created
    }
}
