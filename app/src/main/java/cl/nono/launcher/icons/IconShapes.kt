package cl.nono.launcher.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Formas de ícono que puedes elegir. */
enum class IconShape(val label: String) {
    SYSTEM("Original del sistema"),
    CIRCLE("Círculo"),
    SQUARE("Cuadrado"),
    ROUNDED("Cuadrado redondeado"),
    SQUIRCLE("Squircle"),
    TEARDROP("Lágrima"),
    LEAF("Hoja");

    /** El contorno, para un ícono de [s] × [s] píxeles. */
    fun path(s: Float): Path = Path().apply {
        val rect = RectF(0f, 0f, s, s)
        fun corners(tl: Float, tr: Float, br: Float, bl: Float) = addRoundRect(
            rect,
            floatArrayOf(tl * s, tl * s, tr * s, tr * s, br * s, br * s, bl * s, bl * s),
            Path.Direction.CW,
        )
        when (this@IconShape) {
            SYSTEM, CIRCLE -> addOval(rect, Path.Direction.CW)
            SQUARE -> corners(0.04f, 0.04f, 0.04f, 0.04f)
            ROUNDED -> corners(0.22f, 0.22f, 0.22f, 0.22f)
            TEARDROP -> corners(0.5f, 0.5f, 0.12f, 0.5f)
            LEAF -> corners(0.12f, 0.5f, 0.12f, 0.5f)
            SQUIRCLE -> {
                // Superelipse |x|^4 + |y|^4 = 1
                val r = s / 2f
                for (i in 0..120) {
                    val t = Math.toRadians(i * 3.0)
                    val c = cos(t)
                    val sn = sin(t)
                    val x = r + r * sign(c).toFloat() * abs(c).pow(0.5).toFloat()
                    val y = r + r * sign(sn).toFloat() * abs(sn).pow(0.5).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
    }

    /** La misma forma para Compose (fondo de carpetas, ícono de ajustes). */
    val composeShape: Shape
        get() = if (this == SYSTEM || this == CIRCLE) CircleShape
        else GenericShape { size, _ -> addPath(this@IconShape.path(size.width).asComposePath()) }

    companion object {
        fun from(name: String?): IconShape = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** Dibuja íconos con la forma elegida (con bordes suaves). */
object IconRenderer {

    /** Íconos de apps: separa fondo y figura (íconos adaptativos) y los recorta con la forma. */
    fun render(drawable: Drawable, shape: IconShape, sizePx: Int): Bitmap {
        if (shape == IconShape.SYSTEM) return drawable.toBitmap(sizePx, sizePx)
        val d = drawable.constantState?.newDrawable()?.mutate() ?: drawable
        val layers = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(layers)
        if (d is AdaptiveIconDrawable) {
            // Las capas adaptativas miden 108dp y se ve el centro de 72dp
            val extra = (sizePx * 0.25f).toInt()
            listOfNotNull(d.background, d.foreground).forEach {
                it.setBounds(-extra, -extra, sizePx + extra, sizePx + extra)
                it.draw(canvas)
            }
        } else {
            // Ícono antiguo: va sobre fondo blanco, un poco más chico (como hace Pixel)
            canvas.drawColor(Color.WHITE)
            val inset = (sizePx * 0.16f).toInt()
            d.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            d.draw(canvas)
        }
        return mask(layers, shape)
    }

    /** Recorta una imagen cuadrada con la forma. */
    fun mask(src: Bitmap, shape: IconShape): Bitmap {
        val s = src.width
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(out).drawPath(shape.path(s.toFloat()), paint)
        return out
    }

    /** Íconos de la vista previa de ajustes (unas cuantas apps reales). */
    fun previewIcons(context: Context, shape: IconShape, count: Int, sizePx: Int): List<Bitmap> {
        val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
        return runCatching {
            launcherApps.getActivityList(null, android.os.Process.myUserHandle())
                .filter { it.componentName.packageName != context.packageName }
                .sortedBy { it.label.toString().lowercase() }
                .take(count)
                .map { render(it.getIcon(0), shape, sizePx) }
        }.getOrDefault(emptyList())
    }
}
