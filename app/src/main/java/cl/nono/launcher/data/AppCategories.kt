package cl.nono.launcher.data

import android.content.pm.ApplicationInfo

/**
 * Clasifica las apps en categorías para los filtros del cajón.
 * Primero mira palabras conocidas en el nombre del paquete (funciona bien con apps chilenas),
 * después la categoría que declara el desarrollador, y al final si es del sistema.
 */
object AppCategories {

    const val COMMUNICATION = "Comunicación"
    const val SOCIAL = "Redes sociales"
    const val GAMES = "Juegos"
    const val MUSIC = "Música y audio"
    const val VIDEO = "Video"
    const val PHOTOS = "Fotos"
    const val NEWS = "Noticias y lectura"
    const val TRAVEL = "Mapas y viajes"
    const val FINANCE = "Finanzas"
    const val SHOPPING = "Compras y delivery"
    const val PRODUCTIVITY = "Productividad"
    const val TOOLS = "Herramientas"
    const val SYSTEM = "Sistema"
    const val OTHER = "Otras"

    /** Orden en que aparecen los filtros. */
    val ALL = listOf(
        COMMUNICATION, SOCIAL, PRODUCTIVITY, FINANCE, SHOPPING, TRAVEL,
        MUSIC, VIDEO, PHOTOS, NEWS, GAMES, TOOLS, SYSTEM, OTHER,
    )

    private val keywords: List<Pair<String, List<String>>> = listOf(
        COMMUNICATION to listOf(
            "whatsapp", "telegram", "messag", "signal", "messenger", "gmail", "outlook", "email",
            "mail", "discord", "slack", "dialer", "contacts", "skype", "viber", "line.android",
        ),
        SOCIAL to listOf(
            "instagram", "facebook", "tiktok", "musically", "twitter", "linkedin",
            "threads", "snapchat", "pinterest", "reddit", "tumblr", "bereal",
        ),
        FINANCE to listOf(
            "banco", "bank", "bci", "santander", "bancoestado", "itau", "scotiabank", "security",
            "mach", "tenpo", "mercadopago", "paypal", "fintual", "racional", "cuentarut", "chek",
            "sii", "previred", "afp", "wallet", "pay", "cmr", "ripley", "lider.bci", "coopeuch",
        ),
        SHOPPING to listOf(
            "mercadolibre", "amazon.mshop", "aliexpress", "shein", "temu", "falabella", "paris",
            "lider", "jumbo", "unimarc", "tottus", "rappi", "pedidosya", "ubereats", "didifood",
            "cornershop", "sodimac", "shop",
        ),
        TRAVEL to listOf(
            "maps", "waze", "uber", "cabify", "didi", "indriver", "latam", "skyairline", "jetsmart",
            "booking", "airbnb", "redmovilidad", "transit", "moovit", "trip", "flight", "copec", "shell",
        ),
        MUSIC to listOf("spotify", "deezer", "music", "podcast", "radio", "soundcloud", "tidal", "shazam"),
        VIDEO to listOf(
            "youtube", "netflix", "disney", "primevideo", "amazon.avod", "hbo", "max.android",
            "twitch", "paramount", "crunchyroll", "vlc", "mxtech", "tv", "video",
        ),
        PHOTOS to listOf("camera", "gallery", "photos", "lightroom", "snapseed", "picsart", "capcut", "canva"),
        NEWS to listOf("news", "kindle", "emol", "latercera", "biobio", "cooperativa", "medium", "reader", "book"),
        PRODUCTIVITY to listOf(
            "docs", "sheets", "slides", "drive", "office", "word", "excel", "powerpoint", "teams",
            "zoom", "meet", "calendar", "keep", "notion", "todoist", "evernote", "onenote",
            "claude", "anthropic", "chatgpt", "openai", "gemini", "trello", "asana", "dropbox",
        ),
        TOOLS to listOf(
            "calculator", "clock", "deskclock", "files", "filemanager", "documentsui", "recorder",
            "notes", "flashlight", "translate", "lens", "authenticator", "vpn", "scanner",
        ),
    )

    fun classify(packageName: String, info: ApplicationInfo?): String {
        val pkg = packageName.lowercase()
        keywords.firstOrNull { (_, words) -> words.any { pkg.contains(it) } }?.let { return it.first }

        when (info?.category) {
            ApplicationInfo.CATEGORY_GAME -> return GAMES
            ApplicationInfo.CATEGORY_AUDIO -> return MUSIC
            ApplicationInfo.CATEGORY_VIDEO -> return VIDEO
            ApplicationInfo.CATEGORY_IMAGE -> return PHOTOS
            ApplicationInfo.CATEGORY_SOCIAL -> return SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> return NEWS
            ApplicationInfo.CATEGORY_MAPS -> return TRAVEL
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return PRODUCTIVITY
        }

        val isSystem = info != null && (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        return if (isSystem) SYSTEM else OTHER
    }
}
