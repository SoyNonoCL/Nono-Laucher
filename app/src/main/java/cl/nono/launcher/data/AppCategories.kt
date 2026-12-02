package cl.nono.launcher.data

import android.content.pm.ApplicationInfo
import java.text.Normalizer

/**
 * Clasifica las apps en categorías para los filtros del cajón. En orden:
 *  1. Nombre exacto de apps conocidas (incluye apps chilenas).
 *  2. Palabras en el nombre del paquete.
 *  3. La categoría que declara el desarrollador.
 *  4. Si es del sistema → "Sistema"; si no → "Otras".
 * Siempre puedes corregirla con "Cambiar categoría".
 */
object AppCategories {

    // Va primero: lo usan las tablas de abajo al crearse
    private val accents = Regex("\\p{Mn}+")
    private fun norm(text: String) =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFD).replace(accents, "").lowercase()

    const val COMMUNICATION = "Comunicación"
    const val SOCIAL = "Redes sociales"
    const val AI = "Inteligencia artificial"
    const val PRODUCTIVITY = "Productividad"
    const val FINANCE = "Finanzas"
    const val SERVICES = "Cuentas y trámites"
    const val SHOPPING = "Compras y delivery"
    const val TRANSPORT = "Transporte"
    const val TRAVEL = "Mapas y viajes"
    const val BIBLE = "Estudio bíblico"
    const val HOME_TV = "Hogar y TV"
    const val MUSIC = "Música y audio"
    const val VIDEO = "Video"
    const val PHOTOS = "Fotos"
    const val READING = "Lectura y estudio"
    const val GAMES = "Juegos"
    const val BROWSERS = "Navegadores"
    const val SECURITY = "Seguridad"
    const val HEALTH = "Salud"
    const val TOOLS = "Herramientas"
    const val SYSTEM = "Sistema"
    const val OTHER = "Otras"

    /** Orden en que aparecen los filtros. */
    val ALL = listOf(
        COMMUNICATION, SOCIAL, AI, PRODUCTIVITY, FINANCE, SERVICES, SHOPPING, TRANSPORT,
        TRAVEL, BIBLE, HOME_TV, MUSIC, VIDEO, PHOTOS, READING, GAMES, BROWSERS,
        SECURITY, HEALTH, TOOLS, SYSTEM, OTHER,
    )

    /** 1. Apps conocidas por su nombre (sin tildes, en minúscula). */
    private val byLabel: Map<String, String> = buildMap {
        fun add(category: String, vararg labels: String) = labels.forEach { put(norm(it), category) }

        add(COMMUNICATION,
            "WhatsApp", "WhatsApp Business", "Telegram", "Mensajes", "Messenger", "Gmail", "Outlook",
            "Proton Mail", "Teléfono", "Contactos", "Truecaller", "Meet", "Teams", "Slowly", "Signal", "Discord")
        add(SOCIAL,
            "Instagram", "TikTok", "Threads", "X", "LinkedIn", "Pinterest", "Facebook", "Lite", "Reddit", "Snapchat")
        add(AI, "ChatGPT", "Claude", "Gemini", "Copilot", "Asistente", "Perplexity", "Meta AI")
        add(PRODUCTIVITY,
            "Documentos", "Hojas de cálculo", "Diapositivas", "Drive", "Word", "Excel", "PowerPoint",
            "OneDrive", "Notion", "Notas de Keep", "Notas", "Notebook", "Tasks", "Calendario", "Adobe Scan",
            "GitHub", "Google One", "Docs", "Sheets", "Slides", "Keep")
        add(FINANCE,
            "BancoEstado", "BancoEstado Empresas", "Bci", "BciPass", "Santander CL", "Santander PASS",
            "MACHBANK", "MACH", "Mercado Pago", "Tenpo", "Fintual", "Dale Coopeuch", "Prex Chile", "Onepay",
            "Tapp", "Billetera", "Banco de Chile", "Itaú", "Scotiabank", "Racional", "Cuenta RUT")
        add(SERVICES,
            "Enel Clientes", "Entel", "WOM", "Virgin Mobile", "LipiApp MiCilindro", "Movired", "e-RUT",
            "e-Factura", "Peajes Santiago", "Nueva Masvida", "Mundo Mayor", "Movistar", "Claro",
            "Aguas Andinas", "Metrogas", "ClaveÚnica", "Mi Previred", "Fonasa")
        add(SHOPPING,
            "Mercado Libre", "McDonald's", "Rappi", "PedidosYa", "Uber Eats", "Falabella", "Lider",
            "Jumbo", "AliExpress", "Temu", "Shein", "Amazon Shopping")
        add(TRANSPORT,
            "Uber", "Cabify", "inDrive", "DiDi", "Red", "Copec", "Shell", "Aramco Estaciones", "Moovit")
        add(TRAVEL, "Maps", "Waze", "Google Maps", "Booking.com", "Airbnb", "LATAM", "SKY", "JetSMART")
        add(BIBLE,
            "Biblia", "JW Library", "JW Language", "Aletheia Interlineal", "Velada", "Privilegios",
            "Actas Privadas", "Broadcasting Player")
        add(HOME_TV,
            "Amazon Alexa", "Apollo Lighting", "Home", "Google Home", "Xiaomi Home", "Roku Remote",
            "Fire TV", "Google TV", "Web Video Caster", "Send Files To TV", "Smart Connect", "SmartThings")
        add(MUSIC, "Spotify", "Dolby Atmos", "Sound Connect", "YouTube Music", "Deezer", "Shazam", "Chitralaya")
        add(VIDEO,
            "Netflix", "Disney+", "HBO Max", "Max", "Prime Video", "Paramount+", "Apple TV", "DramaWave",
            "YouTube", "Crunchyroll", "Twitch")
        add(PHOTOS, "Cámara", "Fotos", "Snapseed", "PhotoScan", "Lightroom", "Galería")
        add(READING, "Lithium", "Preply", "Kindle", "Duolingo")
        add(GAMES, "Monument Valley", "Monument Valley 3", "Tetris", "Steam", "Play Games", "Juegos")
        add(BROWSERS, "Chrome", "Brave", "Edge", "Firefox", "Opera", "DuckDuckGo", "Samsung Internet")
        add(SECURITY,
            "Authy", "Autenticador", "Bitwarden", "Proton VPN", "Moto Secure", "Localizador",
            "Google Authenticator", "Microsoft Authenticator")
        add(HEALTH, "Fit", "Health", "Mi Fitness", "Moto Unplugged", "Salud", "Bienestar digital")
        add(TOOLS,
            "Calculadora", "Reloj", "Files", "Grabadora", "Lens", "Seal", "F-Droid", "Flip Clock", "Clima",
            "Google", "LineX", "WSColors", "Nova Launcher", "Nova Launcher Prime", "Teclado Microsoft SwiftKey",
            "Fondos interactivos", "Rewards", "Play Store")
        add(SYSTEM,
            "Ajustes", "Ayuda del dispositivo", "Moto", "Family Space", "Ventana de entrega rápida", "Kit de SIM")
    }

    /** 2. Palabras en el nombre del paquete (para apps que instales después). */
    private val byPackage: List<Pair<String, List<String>>> = listOf(
        AI to listOf("openai", "chatgpt", "anthropic", "claude", "gemini", "copilot", "perplexity"),
        BIBLE to listOf("jw.", ".jw", "bible", "biblia"),
        BROWSERS to listOf("chrome", "brave", "firefox", "mozilla", "emmx", "opera.browser", "duckduckgo", "browser"),
        SECURITY to listOf("authenticator", "authy", "bitwarden", "vpn", "keepass", "1password", "lastpass"),
        COMMUNICATION to listOf(
            "whatsapp", "telegram", "messag", "signal", "messenger", "gmail", "outlook", "protonmail",
            "android.email", "discord", "dialer", "contacts", "skype", "viber", "truecaller",
        ),
        SOCIAL to listOf("instagram", "facebook", "tiktok", "musically", "twitter", "linkedin", "threads",
            "snapchat", "pinterest", "reddit", "bereal"),
        FINANCE to listOf(
            "banco", "bank", "bci", "santander", "bancoestado", "itau", "scotiabank", "mach", "tenpo",
            "mercadopago", "paypal", "fintual", "racional", "cuentarut", "coopeuch", "prex", "onepay", "wallet",
        ),
        SERVICES to listOf(
            "enel", "entel", "wom", "virgin", "movistar", "claro", "aguasandinas", "metrogas", "lipigas",
            "abastible", "sii", "previred", "isapre", "fonasa", "chileatiende", "registrocivil", "movired", "peaje",
        ),
        SHOPPING to listOf(
            "mercadolibre", "amazon.mshop", "aliexpress", "shein", "temu", "falabella", "lider", "jumbo",
            "unimarc", "tottus", "rappi", "pedidosya", "ubereats", "mcdonalds", "sodimac",
        ),
        TRANSPORT to listOf("ubercab", "uber.", "cabify", "didi", "indriver", "copec", "shell", "aramco",
            "redmovilidad", "moovit", "metro"),
        TRAVEL to listOf("maps", "waze", "latam", "skyairline", "jetsmart", "booking", "airbnb", "trip", "flight"),
        HOME_TV to listOf("alexa", "smarthome", "chromecast", "roku", "firetv", "smartthings", "tuya", "googletv",
            "castify", "webvideocaster"),
        HEALTH to listOf("fitness", "apps.fitness", "health", "wellbeing", "isapre"),
        MUSIC to listOf("spotify", "deezer", "music", "podcast", "radio", "soundcloud", "tidal", "shazam", "dolby"),
        VIDEO to listOf("youtube", "netflix", "disney", "primevideo", "amazon.avod", "hbo", "paramount",
            "crunchyroll", "twitch", "vlc", "mxtech"),
        PHOTOS to listOf("camera", "gallery", "photos", "lightroom", "snapseed", "picsart", "capcut", "canva"),
        READING to listOf("kindle", "reader", "book", "duolingo", "news", "medium"),
        PRODUCTIVITY to listOf("docs", "sheets", "slides", "drive", "office", "word", "excel", "powerpoint",
            "teams", "zoom", "calendar", "keep", "notion", "todoist", "evernote", "onenote", "trello", "dropbox"),
        TOOLS to listOf("calculator", "clock", "deskclock", "files", "documentsui", "recorder", "lens",
            "translate", "scanner", "launcher", "iconpack", "icons", "keyboard", "inputmethod"),
    )

    fun classify(packageName: String, label: String, info: ApplicationInfo?): String {
        byLabel[norm(label)]?.let { return it }

        val pkg = packageName.lowercase()
        byPackage.firstOrNull { (_, words) -> words.any { pkg.contains(it) } }?.let { return it.first }

        when (info?.category) {
            ApplicationInfo.CATEGORY_GAME -> return GAMES
            ApplicationInfo.CATEGORY_AUDIO -> return MUSIC
            ApplicationInfo.CATEGORY_VIDEO -> return VIDEO
            ApplicationInfo.CATEGORY_IMAGE -> return PHOTOS
            ApplicationInfo.CATEGORY_SOCIAL -> return SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> return READING
            ApplicationInfo.CATEGORY_MAPS -> return TRAVEL
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return PRODUCTIVITY
        }

        val isSystem = info != null && (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        return if (isSystem) SYSTEM else OTHER
    }

}
