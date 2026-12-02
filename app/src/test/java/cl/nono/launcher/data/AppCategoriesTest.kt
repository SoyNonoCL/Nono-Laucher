package cl.nono.launcher.data

import cl.nono.launcher.data.AppCategories as C
import org.junit.Assert.assertEquals
import org.junit.Test

/** Las apps que tiene instaladas el dueño del teléfono, con la categoría esperada. */
class AppCategoriesTest {

    private val expected = mapOf(
        "Actas Privadas" to C.BIBLE, "Adobe Scan" to C.PRODUCTIVITY, "Ajustes" to C.SYSTEM,
        "Aletheia Interlineal" to C.BIBLE, "Amazon Alexa" to C.HOME_TV, "Apollo Lighting" to C.HOME_TV,
        "Apple TV" to C.VIDEO, "Aramco Estaciones" to C.TRANSPORT, "Asistente" to C.AI,
        "Autenticador" to C.SECURITY, "Authy" to C.SECURITY, "Ayuda del dispositivo" to C.SYSTEM,
        "BancoEstado" to C.FINANCE, "BancoEstado Empresas" to C.FINANCE, "Bci" to C.FINANCE,
        "BciPass" to C.FINANCE, "Biblia" to C.BIBLE, "Billetera" to C.FINANCE, "Bitwarden" to C.SECURITY,
        "Brave" to C.BROWSERS, "Broadcasting Player" to C.BIBLE, "Cabify" to C.TRANSPORT,
        "Calculadora" to C.TOOLS, "Calendario" to C.PRODUCTIVITY, "Cámara" to C.PHOTOS, "ChatGPT" to C.AI,
        "Chrome" to C.BROWSERS, "Claude" to C.AI, "Clima" to C.TOOLS, "Contactos" to C.COMMUNICATION,
        "Copec" to C.TRANSPORT, "Copilot" to C.AI, "Dale Coopeuch" to C.FINANCE,
        "Diapositivas" to C.PRODUCTIVITY, "Disney+" to C.VIDEO, "Documentos" to C.PRODUCTIVITY,
        "Dolby Atmos" to C.MUSIC, "DramaWave" to C.VIDEO, "Drive" to C.PRODUCTIVITY,
        "e-Factura" to C.SERVICES, "e-RUT" to C.SERVICES, "Edge" to C.BROWSERS,
        "Enel Clientes" to C.SERVICES, "Entel" to C.SERVICES, "Excel" to C.PRODUCTIVITY,
        "F-Droid" to C.TOOLS, "Family Space" to C.SYSTEM, "Files" to C.TOOLS, "Fintual" to C.FINANCE,
        "Fire TV" to C.HOME_TV, "Firefox" to C.BROWSERS, "Fit" to C.HEALTH, "Flip Clock" to C.TOOLS,
        "Fondos interactivos" to C.TOOLS, "Fotos" to C.PHOTOS, "Gemini" to C.AI,
        "GitHub" to C.PRODUCTIVITY, "Gmail" to C.COMMUNICATION, "Google" to C.TOOLS,
        "Google One" to C.PRODUCTIVITY, "Google TV" to C.HOME_TV, "Grabadora" to C.TOOLS,
        "HBO Max" to C.VIDEO, "Health" to C.HEALTH, "Hojas de cálculo" to C.PRODUCTIVITY,
        "Home" to C.HOME_TV, "inDrive" to C.TRANSPORT, "Instagram" to C.SOCIAL, "Juegos" to C.GAMES,
        "JW Language" to C.BIBLE, "JW Library" to C.BIBLE, "Kit de SIM" to C.SYSTEM, "Lens" to C.TOOLS,
        "LineX" to C.TOOLS, "LinkedIn" to C.SOCIAL, "LipiApp MiCilindro" to C.SERVICES, "Lite" to C.SOCIAL,
        "Lithium" to C.READING, "Localizador" to C.SECURITY, "MACHBANK" to C.FINANCE, "Maps" to C.TRAVEL,
        "McDonald's" to C.SHOPPING, "Meet" to C.COMMUNICATION, "Mensajes" to C.COMMUNICATION,
        "Mercado Libre" to C.SHOPPING, "Mercado Pago" to C.FINANCE, "Messenger" to C.COMMUNICATION,
        "Mi Fitness" to C.HEALTH, "Monument Valley" to C.GAMES, "Monument Valley 3" to C.GAMES,
        "Moto" to C.SYSTEM, "Moto Secure" to C.SECURITY, "Moto Unplugged" to C.HEALTH,
        "Movired" to C.SERVICES, "Mundo Mayor" to C.SERVICES, "Netflix" to C.VIDEO,
        "Notas" to C.PRODUCTIVITY, "Notas de Keep" to C.PRODUCTIVITY, "Notebook" to C.PRODUCTIVITY,
        "Notion" to C.PRODUCTIVITY, "Nova Launcher" to C.TOOLS, "Nova Launcher Prime" to C.TOOLS,
        "Nueva Masvida" to C.SERVICES, "OneDrive" to C.PRODUCTIVITY, "Onepay" to C.FINANCE,
        "Outlook" to C.COMMUNICATION, "Paramount+" to C.VIDEO, "Peajes Santiago" to C.SERVICES,
        "PhotoScan" to C.PHOTOS, "Pinterest" to C.SOCIAL, "Play Games" to C.GAMES, "Play Store" to C.TOOLS,
        "PowerPoint" to C.PRODUCTIVITY, "Preply" to C.READING, "Prex Chile" to C.FINANCE,
        "Prime Video" to C.VIDEO, "Privilegios" to C.BIBLE, "Proton Mail" to C.COMMUNICATION,
        "Proton VPN" to C.SECURITY, "Red" to C.TRANSPORT, "Reloj" to C.TOOLS, "Rewards" to C.TOOLS,
        "Roku Remote" to C.HOME_TV, "Santander CL" to C.FINANCE, "Santander PASS" to C.FINANCE,
        "Seal" to C.TOOLS, "Send Files To TV" to C.HOME_TV, "Shell" to C.TRANSPORT,
        "Slowly" to C.COMMUNICATION, "Smart Connect" to C.HOME_TV, "Snapseed" to C.PHOTOS,
        "Sound Connect" to C.MUSIC, "Spotify" to C.MUSIC, "Steam" to C.GAMES, "Tapp" to C.FINANCE,
        "Tasks" to C.PRODUCTIVITY, "Teams" to C.COMMUNICATION, "Teclado Microsoft SwiftKey" to C.TOOLS,
        "Teléfono" to C.COMMUNICATION, "Telegram" to C.COMMUNICATION, "Tenpo" to C.FINANCE,
        "Tetris" to C.GAMES, "Threads" to C.SOCIAL, "TikTok" to C.SOCIAL, "Truecaller" to C.COMMUNICATION,
        "Uber" to C.TRANSPORT, "Velada" to C.BIBLE, "Ventana de entrega rápida" to C.SYSTEM,
        "Virgin Mobile" to C.SERVICES, "Waze" to C.TRAVEL, "Web Video Caster" to C.HOME_TV,
        "WhatsApp" to C.COMMUNICATION, "WhatsApp Business" to C.COMMUNICATION, "WOM" to C.SERVICES,
        "Word" to C.PRODUCTIVITY, "WSColors" to C.TOOLS, "X" to C.SOCIAL, "Xiaomi Home" to C.HOME_TV,
    )

    @Test fun todasLasAppsDelTelefono() {
        val wrong = expected.mapNotNull { (label, cat) ->
            val got = C.classify("com.ejemplo.app", label, null)
            if (got != cat) "$label: $got (esperado $cat)" else null
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun appsNuevasPorPaquete() {
        assertEquals(C.FINANCE, C.classify("cl.bancochile.mi_banco", "Mi Banco", null))
        assertEquals(C.AI, C.classify("ai.perplexity.app.android", "Perplexity AI", null))
        assertEquals(C.BIBLE, C.classify("org.jw.jwlibrary.mobile", "Biblioteca JW", null))
        assertEquals(C.SERVICES, C.classify("cl.sii.app", "SII Móvil", null))
        assertEquals(C.OTHER, C.classify("com.desconocida.app", "Algo Raro", null))
    }
}
