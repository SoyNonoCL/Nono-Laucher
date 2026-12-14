package cl.nono.launcher.ui

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.ui.zIndex
import cl.nono.launcher.data.RamInfo
import androidx.lifecycle.repeatOnLifecycle
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import cl.nono.launcher.GlanceStyle
import cl.nono.launcher.weather.Weather
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * "De un vistazo" (como en Pixel): reloj, fecha y clima arriba del escritorio.
 * Toca la hora → alarmas. Toca la fecha → calendario. Toca el clima → pronóstico.
 * Se adapta al alto disponible (1 o 2 filas).
 */
@Composable
fun AtAGlance(
    weather: Weather?,
    showWeather: Boolean,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlanceStyle = GlanceStyle.PIXEL,
    showClock: Boolean = true,
    onClockClick: () -> Unit = {},
    showRam: Boolean = false,
    showSwap: Boolean = true,
    onRamClick: () -> Unit = {},
    media: cl.nono.launcher.media.NowPlaying? = null,
    mediaAppIcon: androidx.compose.ui.graphics.ImageBitmap? = null,
) {
    val context = LocalContext.current
    // Se actualiza cada vez que cambia el minuto
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // Solo corre mientras Nono está a la vista (con la pantalla apagada no despierta al teléfono)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                val t = LocalDateTime.now()
                now = t
                delay((60 - t.second) * 1000L - t.nano / 1_000_000 + 50)
            }
        }
    }
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val time = remember(now.hour, now.minute, is24) {
        now.format(DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm"))
    }
    val date = remember(now.toLocalDate()) {
        now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale.getDefault()))
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    val weatherText = when {
        !showWeather -> null
        !hasPermission -> "Toca para ver el clima"
        weather != null -> "${weather.emoji} ${weather.tempC} °C"
        else -> null
    }
    val onWeather = { if (hasPermission) onWeatherClick() else onRequestPermission() }

    // El minuto que corre también sirve para esconder el control 10 min después de pausar
    val mediaShown = media != null && remember(media, now) { media.shouldShow() }

    BoxWithConstraints(modifier.padding(horizontal = 12.dp)) {
        val density = LocalDensity.current
        val h = maxHeight
        val w = maxWidth
        fun sp(d: Dp): TextUnit = with(density) { d.toSp() }
        val tall = h >= 150.dp
        // Uso de RAM, arriba a la derecha (con música en una sola fila no hay espacio)
        if (showRam && (!mediaShown || tall)) RamIndicator(onRamClick, showSwap, Modifier.align(Alignment.TopEnd).zIndex(1f))

        when {
            // Algo sonando: la hora arriba (si hay espacio) y el control multimedia
            mediaShown && tall -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                if (showClock) Clickable(onClockClick) {
                    Text(time, style = WallpaperTextStyle.copy(fontSize = sp(h * 0.24f).coerceMax(56f), fontWeight = FontWeight.Normal, lineHeight = sp(h * 0.27f).coerceMax(60f)))
                }
                InfoLine(date, weatherText, onDateClick, onWeather, sp(h * 0.08f).coerceMax(15f))
                Spacer(Modifier.height(6.dp))
                MediaCard(media!!, Modifier.fillMaxWidth().weight(1f, fill = false).height(96.dp), mediaAppIcon)
            }
            mediaShown -> MediaCard(media!!, Modifier.fillMaxSize().padding(vertical = 4.dp), mediaAppIcon)

            !showClock -> DateAndWeather(date, weatherText, onDateClick, onWeather, sp(h * 0.22f).coerceMax(24f), Alignment.Start)

            style == GlanceStyle.PIXEL -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Clickable(onClockClick) {
                    Text(time, style = WallpaperTextStyle.copy(fontSize = sp(h * 0.42f), fontWeight = FontWeight.Normal, lineHeight = sp(h * 0.46f)))
                }
                InfoLine(date, weatherText, onDateClick, onWeather, sp(h * 0.13f).coerceMax(18f))
            }

            style == GlanceStyle.CENTERED -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Clickable(onClockClick) {
                    Text(
                        time,
                        style = WallpaperTextStyle.copy(fontSize = sp(h * 0.55f), fontWeight = FontWeight.Light, lineHeight = sp(h * 0.58f)),
                        textAlign = TextAlign.Center,
                    )
                }
                InfoLine(date, weatherText, onDateClick, onWeather, sp(h * 0.13f).coerceMax(18f), center = true)
            }

            style == GlanceStyle.ANALOG -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .size(min(h.value * 0.92f, w.value * 0.4f).dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClockClick),
                ) {
                    AnalogClock(now.hour, now.minute, Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(14.dp))
                DateAndWeather(date, weatherText, onDateClick, onWeather, sp(h * 0.17f).coerceMax(22f), Alignment.Start)
            }

            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                // Minimalista: letra fina, sin clima
                Clickable(onClockClick) {
                    Text(time, style = WallpaperTextStyle.copy(fontSize = sp(h * 0.45f), fontWeight = FontWeight.Thin, lineHeight = sp(h * 0.48f)))
                }
                Clickable(onDateClick) {
                    Text(
                        date.uppercase(Locale.getDefault()),
                        style = WallpaperTextStyle.copy(fontSize = sp(h * 0.1f).coerceMax(14f), fontWeight = FontWeight.Light, letterSpacing = sp(1.5.dp)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** "RAM 5,1 / 8 GB" con una barrita que se pone naranja o roja si falta memoria. */
@Composable
private fun RamIndicator(onClick: () -> Unit, showSwap: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val am = remember { context.getSystemService(android.app.ActivityManager::class.java) }
    var ram by remember { mutableStateOf<RamInfo?>(null) }
    // Se mide cada 15 s solo mientras Nono está a la vista (medirlo no gasta casi nada)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                val mi = android.app.ActivityManager.MemoryInfo()
                runCatching { am?.getMemoryInfo(mi) }
                val base = RamInfo.from(mi.totalMem, mi.availMem, mi.threshold, mi.lowMemory)
                // RAM Boost: /proc/meminfo se lee en segundo plano (es un archivo chico)
                val (swapUsed, swapTotal) = if (showSwap) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { RamInfo.parseSwap(java.io.File("/proc/meminfo").readText()) }.getOrDefault(0L to 0L)
                } else 0L to 0L
                ram = base.copy(swapUsedBytes = swapUsed, swapTotalBytes = swapTotal)
                delay(15_000)
            }
        }
    }
    val r = ram ?: return
    val barColor = when (r.level) {
        RamInfo.Level.OK -> Color.White
        RamInfo.Level.HIGH -> Color(0xFFFFB74D)
        RamInfo.Level.CRITICAL -> Color(0xFFFF6B6B)
    }
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(r.label(), style = WallpaperTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        r.swapLabel()?.let { Text(it, style = WallpaperTextStyle.copy(fontSize = 10.sp), maxLines = 1) }
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier.width(76.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f)),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(r.fraction).clip(RoundedCornerShape(2.dp)).background(barColor))
        }
    }
}

private fun TextUnit.coerceMax(max: Float): TextUnit = if (value > max) TextUnit(max, type) else this

@Composable
private fun Clickable(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
    ) { content() }
}

/** "Martes, 2 de diciembre  ·  ☁ 18 °C" en una línea. */
@Composable
private fun InfoLine(
    date: String,
    weather: String?,
    onDate: () -> Unit,
    onWeather: () -> Unit,
    size: TextUnit,
    center: Boolean = false,
) {
    val style = WallpaperTextStyle.copy(fontSize = size, fontWeight = FontWeight.Medium)
    Row(
        horizontalArrangement = if (center) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (center) Modifier.fillMaxWidth() else Modifier,
    ) {
        Clickable(onDate) { Text(date, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        if (weather != null) {
            Text("·", style = style)
            Clickable(onWeather) { Text(weather, style = style, maxLines = 1) }
        }
    }
}

/** Fecha arriba y clima abajo. */
@Composable
private fun DateAndWeather(
    date: String,
    weather: String?,
    onDate: () -> Unit,
    onWeather: () -> Unit,
    size: TextUnit,
    align: Alignment.Horizontal,
) {
    Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Center, horizontalAlignment = align) {
        Clickable(onDate) {
            Text(date, style = WallpaperTextStyle.copy(fontSize = size, fontWeight = FontWeight.Medium), maxLines = 2)
        }
        if (weather != null) {
            Clickable(onWeather) {
                Text(weather, style = WallpaperTextStyle.copy(fontSize = size * 0.85f), maxLines = 1)
            }
        }
    }
}

/** Reloj de agujas, blanco con sombra suave. */
@Composable
private fun AnalogClock(hour: Int, minute: Int, modifier: Modifier) {
    Canvas(modifier) {
        val r = min(size.width, size.height) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color.Black.copy(alpha = 0.18f), r)
        drawCircle(Color.White, r * 0.96f, style = Stroke(width = r * 0.05f))
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0 - 90)
            val inner = if (i % 3 == 0) 0.72f else 0.8f
            drawLine(
                Color.White,
                c + Offset((cos(a) * r * inner).toFloat(), (sin(a) * r * inner).toFloat()),
                c + Offset((cos(a) * r * 0.86f).toFloat(), (sin(a) * r * 0.86f).toFloat()),
                strokeWidth = r * (if (i % 3 == 0) 0.06f else 0.03f),
                cap = StrokeCap.Round,
            )
        }
        fun hand(angleDeg: Double, length: Float, width: Float, color: Color) {
            val a = Math.toRadians(angleDeg - 90)
            drawLine(
                color, c,
                c + Offset((cos(a) * r * length).toFloat(), (sin(a) * r * length).toFloat()),
                strokeWidth = r * width, cap = StrokeCap.Round,
            )
        }
        hand((hour % 12) * 30.0 + minute * 0.5, 0.5f, 0.09f, Color.White)
        hand(minute * 6.0, 0.72f, 0.06f, Color.White)
        drawCircle(Color.White, r * 0.07f, c)
    }
}
