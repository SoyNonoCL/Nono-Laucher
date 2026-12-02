package cl.nono.launcher.icons

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

/** Íconos hechos con una imagen de tu galería. */
object CustomIcons {

    private const val SIZE = 192

    private fun dir(context: Context) = File(context.filesDir, "icons").apply { mkdirs() }

    /**
     * Recorta la imagen al centro (cuadrada), le redondea las esquinas y la guarda.
     * Devuelve la ruta del archivo, o null si no se pudo leer.
     */
    suspend fun saveFromGallery(context: Context, uri: Uri, appKey: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            // Primero solo medimos, para no cargar una foto de 50 MB entera en memoria
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE * 2) sample *= 2
            val src = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null

            val side = min(src.width, src.height)
            val crop = Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2)
            val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val radius = SIZE * 0.28f
            canvas.drawRoundRect(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(src, crop, Rect(0, 0, SIZE, SIZE), paint)
            src.recycle()

            val file = File(dir(context), "icon_${appKey.hashCode().toUInt()}_${System.currentTimeMillis()}.png")
            file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file.absolutePath
        }.getOrNull()
    }

    fun load(path: String): Bitmap? = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()

    fun delete(path: String) {
        runCatching { File(path).takeIf { it.parentFile?.name == "icons" }?.delete() }
    }
}

/**
 * Íconos temáticos estilo Pixel (Android 13+): la versión monocromática que trae cada app,
 * pintada con los colores de tu fondo de pantalla (Material You).
 */
object ThemedIcons {

    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun isDark(context: Context) =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun colors(context: Context): Pair<Int, Int> {
        val dark = isDark(context)
        val bg = context.getColor(if (dark) android.R.color.system_neutral1_800 else android.R.color.system_accent1_100)
        val fg = context.getColor(if (dark) android.R.color.system_accent1_100 else android.R.color.system_neutral2_700)
        return bg to fg
    }

    /** Cambia cuando cambias el fondo o el modo oscuro: hay que volver a pintar. */
    fun signature(context: Context): String =
        if (!supported) "" else colors(context).let { "${it.first}/${it.second}" }

    /** null si la app no trae ícono monocromático (se usa el original). */
    fun render(context: Context, base: Drawable, sizePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val adaptive = base as? AdaptiveIconDrawable ?: return null
        val mono = adaptive.monochrome?.constantState?.newDrawable()?.mutate() ?: return null
        val (bg, fg) = colors(context)

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
        val r = sizePx / 2f
        canvas.drawCircle(r, r, r, paint)
        // Las capas adaptativas miden 108dp y se ven solo los 72dp del centro
        val extra = (sizePx * 0.25f).toInt()
        mono.setBounds(-extra, -extra, sizePx + extra, sizePx + extra)
        mono.setTint(fg)
        mono.draw(canvas)
        return out
    }
}
