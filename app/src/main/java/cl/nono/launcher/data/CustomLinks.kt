package cl.nono.launcher.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import cl.nono.launcher.icons.IconRenderer
import cl.nono.launcher.icons.IconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Un acceso directo creado en Nono: un sitio web o una opción de Ajustes del teléfono. */
data class CustomLink(
    val id: String,
    val label: String,
    val kind: Kind,
    /** URL (web) o acción de Ajustes. */
    val target: String,
    /** Acción alternativa si la primera no existe en este teléfono. */
    val fallback: String? = null,
    /** Ícono en PNG (base64), para que viaje en la copia de seguridad. */
    val iconPng: String? = null,
) {
    enum class Kind { WEB, SETTING }

    val key: String get() = Keys.LINK_PREFIX + id

    fun toJson() = JSONObject().apply {
        put("id", id); put("label", label); put("kind", kind.name); put("target", target)
        fallback?.let { put("fallback", it) }
        iconPng?.let { put("icon", it) }
    }

    companion object {
        fun fromJson(o: JSONObject) = CustomLink(
            id = o.getString("id"),
            label = o.optString("label"),
            kind = runCatching { Kind.valueOf(o.getString("kind")) }.getOrDefault(Kind.WEB),
            target = o.getString("target"),
            fallback = o.optString("fallback").ifEmpty { null },
            iconPng = o.optString("icon").ifEmpty { null },
        )

        /** "nonocl.cl/algo" → "https://nonocl.cl/algo". Devuelve null si no parece una dirección. */
        fun normalizeUrl(input: String): String? {
            val t = input.trim()
            if (t.isEmpty() || t.contains(' ')) return null
            val withScheme = if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t)) t else "https://$t"
            val host = runCatching { Uri.parse(withScheme).host }.getOrNull() ?: return null
            if (!host.contains('.') && host != "localhost") return null
            return withScheme
        }

        /** Nombre sugerido a partir de la dirección: "www.bancoestado.cl" → "Bancoestado". */
        fun suggestLabel(url: String): String {
            val host = runCatching { Uri.parse(url).host }.getOrNull().orEmpty().removePrefix("www.").removePrefix("m.")
            val main = host.split('.').firstOrNull().orEmpty()
            return main.replaceFirstChar { it.uppercase() }.ifEmpty { "Sitio web" }
        }
    }
}

/** Una opción de Ajustes del teléfono que se puede poner en el escritorio. */
data class SettingOption(val label: String, val emoji: String, val color: Int, val action: String, val fallback: String? = null)

object SettingsCatalog {
    private const val WIRELESS = Settings.ACTION_WIRELESS_SETTINGS
    private const val SOUND = Settings.ACTION_SOUND_SETTINGS
    private const val SECURITY = Settings.ACTION_SECURITY_SETTINGS
    private const val INFO = Settings.ACTION_DEVICE_INFO_SETTINGS
    private const val DISPLAY = Settings.ACTION_DISPLAY_SETTINGS

    private val blue = 0xFF1A73E8.toInt()
    private val green = 0xFF188038.toInt()
    private val orange = 0xFFE8710A.toInt()
    private val purple = 0xFF8430CE.toInt()
    private val teal = 0xFF12A4AF.toInt()
    private val red = 0xFFD93025.toInt()
    private val gray = 0xFF5F6368.toInt()

    val all = listOf(
        SettingOption("Wi-Fi", "📶", blue, Settings.ACTION_WIFI_SETTINGS, WIRELESS),
        SettingOption("Bluetooth", "🔵", blue, Settings.ACTION_BLUETOOTH_SETTINGS, WIRELESS),
        SettingOption("Red e Internet", "🌐", blue, WIRELESS),
        SettingOption("Datos móviles", "📱", blue, Settings.ACTION_DATA_ROAMING_SETTINGS, WIRELESS),
        SettingOption("Uso de datos", "📊", blue, "android.settings.DATA_USAGE_SETTINGS", WIRELESS),
        SettingOption("Zona Wi-Fi (hotspot)", "📡", blue, "android.settings.TETHER_SETTINGS", WIRELESS),
        SettingOption("Modo avión", "✈️", blue, Settings.ACTION_AIRPLANE_MODE_SETTINGS, WIRELESS),
        SettingOption("NFC", "📲", blue, Settings.ACTION_NFC_SETTINGS, WIRELESS),
        SettingOption("Pagos sin contacto", "💳", blue, Settings.ACTION_NFC_PAYMENT_SETTINGS, Settings.ACTION_NFC_SETTINGS),
        SettingOption("VPN", "🔒", blue, Settings.ACTION_VPN_SETTINGS, WIRELESS),
        SettingOption("Dispositivos conectados / Transmitir", "📺", teal, Settings.ACTION_CAST_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS),
        SettingOption("Batería", "🔋", green, Intent.ACTION_POWER_USAGE_SUMMARY, Settings.ACTION_BATTERY_SAVER_SETTINGS),
        SettingOption("Ahorro de batería", "🪫", green, Settings.ACTION_BATTERY_SAVER_SETTINGS, Intent.ACTION_POWER_USAGE_SUMMARY),
        SettingOption("Pantalla", "☀️", orange, DISPLAY),
        SettingOption("Luz nocturna", "🌙", orange, Settings.ACTION_NIGHT_DISPLAY_SETTINGS, DISPLAY),
        SettingOption("Tema oscuro", "🌓", orange, "android.settings.DARK_THEME_SETTINGS", DISPLAY),
        SettingOption("Sonido y vibración", "🔊", purple, SOUND),
        SettingOption("No interrumpir", "⛔", purple, "android.settings.ZEN_MODE_SETTINGS", SOUND),
        SettingOption("Notificaciones", "🔔", purple, "android.settings.NOTIFICATION_SETTINGS", SOUND),
        SettingOption("Apps", "🧩", teal, Settings.ACTION_APPLICATION_SETTINGS),
        SettingOption("Apps predeterminadas", "⭐", teal, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, Settings.ACTION_APPLICATION_SETTINGS),
        SettingOption("Almacenamiento", "💾", teal, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        SettingOption("Ubicación", "📍", red, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        SettingOption("Seguridad", "🛡️", red, SECURITY),
        SettingOption("Privacidad", "🕶️", red, Settings.ACTION_PRIVACY_SETTINGS, SECURITY),
        SettingOption("Cuentas y sincronización", "👤", red, Settings.ACTION_SYNC_SETTINGS),
        SettingOption("Accesibilidad", "♿", gray, Settings.ACTION_ACCESSIBILITY_SETTINGS),
        SettingOption("Idioma", "🔤", gray, Settings.ACTION_LOCALE_SETTINGS),
        SettingOption("Teclado", "⌨️", gray, Settings.ACTION_INPUT_METHOD_SETTINGS),
        SettingOption("Fecha y hora", "🕒", gray, Settings.ACTION_DATE_SETTINGS),
        SettingOption("Usuarios", "👥", gray, "android.settings.USER_SETTINGS", INFO),
        SettingOption("Impresión", "🖨️", gray, Settings.ACTION_PRINT_SETTINGS),
        SettingOption("Actualización del sistema", "⬇️", gray, "android.settings.SYSTEM_UPDATE_SETTINGS", INFO),
        SettingOption("Información del teléfono", "ℹ️", gray, INFO),
        SettingOption("Opciones de desarrollador", "🛠️", gray, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, INFO),
    )
}

/** Guarda los accesos directos de Nono (archivo de preferencias "links", entra en la copia de seguridad). */
class CustomLinkStore(context: Context) {
    private val prefs = context.getSharedPreferences("links", Context.MODE_PRIVATE)

    fun all(): List<CustomLink> = runCatching {
        val arr = JSONArray(prefs.getString("list", "[]"))
        (0 until arr.length()).map { CustomLink.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    /** Cambia cada vez que agregas o borras uno (para que el escritorio se entere). */
    fun signature(): Int = prefs.getString("list", "[]").hashCode()

    private fun save(list: List<CustomLink>) {
        val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }
        prefs.edit().putString("list", arr.toString()).commit()
    }

    fun add(link: CustomLink) = save(all() + link)
    fun remove(id: String) = save(all().filterNot { it.id == id })
    fun rename(id: String, label: String) = save(all().map { if (it.id == id) it.copy(label = label) else it })

    companion object {
        fun newId() = System.currentTimeMillis().toString(36)
    }
}

/** Dibuja los íconos de los accesos directos. */
object LinkIcons {
    private const val SIZE = 192

    fun toBase64(b: Bitmap): String {
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun fromBase64(s: String): Bitmap? = runCatching {
        val bytes = Base64.decode(s, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    /** Círculo de color con un emoji (para los ajustes). */
    fun emoji(emoji: String, color: Int): Bitmap {
        val b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawOval(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = SIZE * 0.5f; textAlign = Paint.Align.CENTER }
        val y = SIZE / 2f - (p.descent() + p.ascent()) / 2f
        c.drawText(emoji, SIZE / 2f, y, p)
        return b
    }

    /** Círculo de color con la inicial (si no se pudo bajar el logo del sitio). */
    fun letter(label: String): Bitmap {
        val palette = intArrayOf(0xFF1A73E8.toInt(), 0xFF188038.toInt(), 0xFFE8710A.toInt(), 0xFF8430CE.toInt(), 0xFFD93025.toInt(), 0xFF12A4AF.toInt())
        val color = palette[(label.hashCode() and 0x7fffffff) % palette.size]
        val b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawOval(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE; textSize = SIZE * 0.48f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val y = SIZE / 2f - (p.descent() + p.ascent()) / 2f
        c.drawText(label.trim().firstOrNull()?.uppercase() ?: "?", SIZE / 2f, y, p)
        return b
    }

    /** Baja el logo del sitio (servicio de íconos de Google) y lo pone sobre un fondo blanco. */
    suspend fun favicon(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val host = Uri.parse(url).host ?: return@runCatching null
            val conn = URL("https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=128").openConnection() as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            val raw = conn.inputStream.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            // Si el sitio no tiene logo, Google devuelve un globito de 16 px: mejor usar la letra
            if (raw.width < 32) return@runCatching null
            val b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawOval(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val inset = SIZE * 0.2f
            c.drawBitmap(raw, null, RectF(inset, inset, SIZE - inset, SIZE - inset), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            b
        }.getOrNull()
    }

    /** Aplica la forma de íconos elegida (si no es "del sistema", que para estos es un círculo). */
    fun shaped(b: Bitmap, shape: IconShape): Bitmap =
        if (shape == IconShape.SYSTEM || shape == IconShape.CIRCLE) b else IconRenderer.mask(squareFill(b), shape)

    /** Para formas no circulares: rellena el cuadrado completo con el color del borde del círculo. */
    private fun squareFill(b: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(b.getPixel(b.width / 2, (b.height * 0.04f).toInt()))
        c.drawBitmap(b, 0f, 0f, null)
        return out
    }
}

/** Arma los accesos (se usa desde el escritorio, el cajón y Ajustes de Nono). */
object LinkFactory {
    suspend fun web(label: String, url: String): CustomLink {
        val icon = LinkIcons.favicon(url) ?: LinkIcons.letter(label)
        return CustomLink(CustomLinkStore.newId(), label, CustomLink.Kind.WEB, url, iconPng = LinkIcons.toBase64(icon))
    }

    fun setting(o: SettingOption) = CustomLink(
        CustomLinkStore.newId(), o.label, CustomLink.Kind.SETTING, o.action, o.fallback,
        LinkIcons.toBase64(LinkIcons.emoji(o.emoji, o.color)),
    )
}
