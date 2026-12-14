package cl.nono.launcher

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import cl.nono.launcher.settings.SettingsActivity

/** Atajos para abrir otras apps o pantallas del sistema. */
object LauncherIntents {

    private fun start(context: Context, intent: Intent, fallback: Intent? = null) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            if (fallback != null) start(context, fallback)
            else Toast.makeText(context, "No encontré una app para esto", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(context, "No se pudo abrir", Toast.LENGTH_SHORT).show()
        }
    }

    /** Barra de búsqueda: abre la búsqueda de Google. */
    fun search(context: Context) = start(
        context,
        Intent("android.search.action.GLOBAL_SEARCH"),
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, ""),
    )

    fun voiceSearch(context: Context) = start(
        context,
        Intent(RecognizerIntent.ACTION_WEB_SEARCH),
        Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE),
    )

    fun webSearch(context: Context, query: String) = start(
        context,
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))),
    )

    /** Google Lens: app Lens, o Lens dentro de la app de Google; si no está, la cámara. */
    fun lens(context: Context) {
        val tries = listOfNotNull(
            context.packageManager.getLaunchIntentForPackage("com.google.ar.lens"),
            Intent().setClassName("com.google.android.googlequicksearchbox", "com.google.android.apps.search.lens.LensExportedActivity")
                .putExtra("LensHomescreenShortcut", true),
            Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        for (i in tries) {
            if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    /** "Buscar con…" desde la búsqueda de Nono. */
    fun searchWith(context: Context, provider: SearchProvider, query: String) {
        val q = Uri.encode(query)
        when (provider) {
            SearchProvider.GOOGLE -> webSearch(context, query)
            SearchProvider.PLAY -> start(context, Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$q")),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$q")))
            SearchProvider.YOUTUBE -> start(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q")))
            SearchProvider.MAPS -> start(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/$q")))
            SearchProvider.SPOTIFY -> start(context, Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$q")),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$q")))
            SearchProvider.WIKIPEDIA -> start(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://es.wikipedia.org/w/index.php?search=$q")))
        }
    }

    /** Linterna, Ajustes de widgets, etc. no tienen intent: los maneja SystemActions. */
    fun calendar(context: Context) = start(
        context,
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()),
    )

    /** App de reloj / alarmas. */
    fun clock(context: Context) = start(
        context,
        Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, "android.intent.category.APP_CLOCK"),
    )

    fun weather(context: Context) = start(
        context,
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=clima")),
    )

    fun wallpaper(context: Context) = start(
        context,
        Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Fondo de pantalla"),
    )

    /** Ajustes del teléfono (los de Android). */
    fun phoneSettings(context: Context) = start(
        context,
        // CLEAR_TASK: descarta la pantalla interna que quedó abierta (Apps, Wi-Fi…) y parte desde el inicio
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    )

    /** Permiso para leer cuántas notificaciones hay (globitos). */
    fun notificationAccess(context: Context) {
        val detail = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                cl.nono.launcher.badges.Badges.component(context).flattenToString(),
            )
        } else null
        val list = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
        start(context, detail ?: list, if (detail != null) list else null)
    }

    fun nonoSettings(context: Context, page: String? = null) =
        start(context, Intent(context, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_PAGE, page))

    /** Directo al submenú "Cajón de apps". */
    fun drawerSettings(context: Context) = nonoSettings(context, "DRAWER")

    /** Pantalla del sistema para permitir que Nono instale sus actualizaciones. */
    fun allowInstallUpdates(context: Context) = start(
        context,
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
    )
}

enum class SearchProvider(val label: String) {
    GOOGLE("Google"), PLAY("Play Store"), YOUTUBE("YouTube"), MAPS("Maps"), SPOTIFY("Spotify"), WIKIPEDIA("Wikipedia")
}
