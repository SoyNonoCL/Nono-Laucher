package cl.nono.launcher.wallpapers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Fondos dibujados por Nono: sin internet y sin derechos de autor de nadie. */
object GeneratedWallpapers {

    enum class Style(val label: String) {
        GRADIENT("Degradado"), AURORA("Aurora"), WAVES("Ondas"), BOKEH("Luces"), SHAPES("Formas"),
    }

    /** Un fondo concreto: estilo + paleta + semilla (la misma semilla da el mismo dibujo). */
    data class Spec(val style: Style, val palette: Int, val seed: Int) {
        val id get() = "nono:${style.name}:$palette:$seed"
    }

    /** Paletas: la primera son tus colores de Material You (Android 12+). */
    fun palettes(context: Context): List<IntArray> {
        val fixed = listOf(
            intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt(), 0xFF6DD5FA.toInt()), // océano
            intArrayOf(0xFF2B1055.toInt(), 0xFF7597DE.toInt(), 0xFFD53369.toInt(), 0xFFDAAE51.toInt()), // atardecer
            intArrayOf(0xFF0B3D2E.toInt(), 0xFF1E6F50.toInt(), 0xFF7BC67B.toInt(), 0xFFE9F5DB.toInt()), // bosque
            intArrayOf(0xFF1A1A2E.toInt(), 0xFF16213E.toInt(), 0xFFE94560.toInt(), 0xFF0F3460.toInt()), // noche
            intArrayOf(0xFFFFE5EC.toInt(), 0xFFFFC2D1.toInt(), 0xFFFB6F92.toInt(), 0xFFFF8FAB.toInt()), // rosado
            intArrayOf(0xFF001219.toInt(), 0xFF005F73.toInt(), 0xFF0A9396.toInt(), 0xFFEE9B00.toInt()), // turquesa
            intArrayOf(0xFF212121.toInt(), 0xFF424242.toInt(), 0xFF9E9E9E.toInt(), 0xFFF5F5F5.toInt()), // grises
            intArrayOf(0xFF3A0CA3.toInt(), 0xFF4361EE.toInt(), 0xFF4CC9F0.toInt(), 0xFFF72585.toInt()), // neón
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fixed
        val r = context.resources
        fun c(id: Int) = runCatching { r.getColor(id, null) }.getOrDefault(Color.GRAY)
        val you = intArrayOf(
            c(android.R.color.system_accent1_800), c(android.R.color.system_accent1_400),
            c(android.R.color.system_accent3_300), c(android.R.color.system_accent2_100),
        )
        return listOf(you) + fixed
    }

    fun paletteName(i: Int, context: Context): String {
        val names = listOf("Océano", "Atardecer", "Bosque", "Noche", "Rosado", "Turquesa", "Grises", "Neón")
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) (listOf("Tus colores") + names).getOrElse(i) { "" } else names.getOrElse(i) { "" }
    }

    /** Lista de fondos para la galería: todos los estilos con varias paletas. */
    fun catalog(context: Context, batch: Int): List<Spec> {
        val n = palettes(context).size
        val rnd = Random(batch * 7919)
        return (0 until 12).map { i ->
            Spec(Style.entries[(i + batch) % Style.entries.size], if (batch == 0 && i < Style.entries.size) 0 else rnd.nextInt(n), rnd.nextInt(1_000_000))
        }
    }

    fun render(context: Context, spec: Spec, w: Int, h: Int): Bitmap {
        val pal = palettes(context).let { it[spec.palette.coerceIn(0, it.size - 1)] }
        val rnd = Random(spec.seed)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val s = minOf(w, h).toFloat()
        when (spec.style) {
            Style.GRADIENT -> {
                val a = rnd.nextFloat() * 2 * PI
                val cx = w / 2f; val cy = h / 2f; val r = maxOf(w, h).toFloat()
                p.shader = LinearGradient(
                    cx - cos(a).toFloat() * r / 2, cy - sin(a).toFloat() * r / 2,
                    cx + cos(a).toFloat() * r / 2, cy + sin(a).toFloat() * r / 2,
                    intArrayOf(pal[0], pal[1], pal[2]), null, Shader.TileMode.CLAMP,
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            Style.AURORA -> {
                c.drawColor(darken(pal[0], 0.55f))
                repeat(5) { i ->
                    val col = pal[1 + i % 3]
                    val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * h
                    val r = s * (0.5f + rnd.nextFloat() * 0.6f)
                    p.shader = RadialGradient(x, y, r, intArrayOf(withAlpha(col, 170), withAlpha(col, 0)), null, Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, r, p)
                }
            }
            Style.WAVES -> {
                p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), pal[3], pal[2], Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                p.shader = null
                val layers = 5
                repeat(layers) { i ->
                    val base = h * (0.35f + i * 0.13f)
                    val amp = s * (0.04f + rnd.nextFloat() * 0.05f)
                    val freq = 1f + rnd.nextFloat() * 1.5f
                    val phase = rnd.nextFloat() * 6.28f
                    val path = Path().apply {
                        moveTo(0f, h.toFloat())
                        var x = 0f
                        while (x <= w) {
                            lineTo(x, base + amp * sin(x / w * freq * 2 * PI.toFloat() + phase))
                            x += w / 60f
                        }
                        lineTo(w.toFloat(), h.toFloat()); close()
                    }
                    p.color = blend(pal[1], pal[0], i / (layers - 1f))
                    c.drawPath(path, p)
                }
            }
            Style.BOKEH -> {
                p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), darken(pal[0], 0.6f), darken(pal[1], 0.5f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                p.shader = null
                p.maskFilter = BlurMaskFilter(s * 0.012f, BlurMaskFilter.Blur.NORMAL)
                repeat(28) {
                    p.color = withAlpha(pal[1 + rnd.nextInt(3)], 40 + rnd.nextInt(90))
                    c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, s * (0.03f + rnd.nextFloat() * 0.12f), p)
                }
                p.maskFilter = null
            }
            Style.SHAPES -> {
                c.drawColor(pal[3])
                repeat(4) { i ->
                    p.color = pal[i % 3]
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
                    val sz = s * (0.35f + rnd.nextFloat() * 0.45f)
                    when (rnd.nextInt(3)) {
                        0 -> c.drawCircle(cx, cy, sz / 2, p)
                        1 -> c.drawRoundRect(RectF(cx - sz / 2, cy - sz / 4, cx + sz / 2, cy + sz / 4), sz / 4, sz / 4, p)
                        else -> c.drawRoundRect(RectF(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2), sz * 0.28f, sz * 0.28f, p)
                    }
                }
            }
        }
        return b
    }

    private fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)
    private fun darken(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())
    private fun blend(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
}
