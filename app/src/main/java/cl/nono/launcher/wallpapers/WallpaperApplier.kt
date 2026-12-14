package cl.nono.launcher.wallpapers

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

/** Dónde se pone el fondo. */
enum class WallpaperTarget(val label: String, val flags: Int) {
    HOME("Pantalla de inicio", WallpaperManager.FLAG_SYSTEM),
    LOCK("Pantalla de bloqueo", WallpaperManager.FLAG_LOCK),
    BOTH("Ambas", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** Fuente del "Fondo del día". */
enum class DailySource(val label: String) { PHOTOS("Fotos"), SPACE("Espacio (NASA)"), NONO("Creados por Nono") }

object WallpaperApplier {

    fun screenSize(context: Context): Pair<Int, Int> {
        val m = context.resources.displayMetrics
        return minOf(m.widthPixels, m.heightPixels) to maxOf(m.widthPixels, m.heightPixels)
    }

    suspend fun apply(context: Context, bmp: Bitmap, target: WallpaperTarget): Boolean = withContext(Dispatchers.IO) {
        runCatching { WallpaperManager.getInstance(context).setBitmap(bmp, null, true, target.flags) }.isSuccess
    }

    /**
     * "Fondo del día": se cambia la primera vez que vuelves al inicio cada día, desde las 6:00.
     * Sin alarmas ni trabajos en segundo plano (no gasta batería extra).
     */
    suspend fun maybeDaily(context: Context) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("daily_wallpaper", false)) return
        val today = LocalDate.now().toString()
        if (prefs.getString("daily_wallpaper_date", null) == today || LocalTime.now().hour < 6) return
        val source = runCatching { DailySource.valueOf(prefs.getString("daily_wallpaper_source", null) ?: "") }.getOrDefault(DailySource.NONO)
        val target = runCatching { WallpaperTarget.valueOf(prefs.getString("daily_wallpaper_target", null) ?: "") }.getOrDefault(WallpaperTarget.HOME)
        val wifiOnly = prefs.getBoolean("daily_wallpaper_wifi", true)
        if (source != DailySource.NONO && wifiOnly && !OnlineWallpapers.onUnmeteredNetwork(context)) return
        // Se marca antes, para no intentarlo una y otra vez si algo falla
        prefs.edit().putString("daily_wallpaper_date", today).apply()
        val (w, h) = screenSize(context)
        val rnd = Random(System.currentTimeMillis())
        val bmp: Bitmap? = runCatching {
            when (source) {
                DailySource.NONO -> withContext(Dispatchers.Default) {
                    val n = GeneratedWallpapers.palettes(context).size
                    GeneratedWallpapers.render(
                        context,
                        GeneratedWallpapers.Spec(GeneratedWallpapers.Style.entries.random(rnd), rnd.nextInt(n), rnd.nextInt(1_000_000)),
                        w, h,
                    )
                }
                DailySource.PHOTOS -> OnlineWallpapers.photos(1 + rnd.nextInt(30), w, h).randomOrNull(rnd)?.let { OnlineWallpapers.full(it.fullUrl, h) }
                DailySource.SPACE -> OnlineWallpapers.space(OnlineWallpapers.spaceTopics.random(rnd), 1 + rnd.nextInt(3))
                    .randomOrNull(rnd)?.let { OnlineWallpapers.full(it.fullUrl, h) }
            }
        }.getOrNull()
        if (bmp == null) { prefs.edit().remove("daily_wallpaper_date").apply(); return }
        apply(context, bmp, target)
    }
}
