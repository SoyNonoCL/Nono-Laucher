package cl.nono.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nono.launcher.weather.Weather
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "De un vistazo" (como en Pixel): fecha y clima arriba del escritorio.
 * Toca la fecha → calendario. Toca el clima → pronóstico.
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
) {
    // Se actualiza solo a medianoche
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            today = LocalDate.now()
        }
    }
    val dateText = remember(today) {
        DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale.getDefault())
            .format(today)
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = dateText,
            style = WallpaperTextStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDateClick)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        if (showWeather) {
            val text = when {
                !hasPermission -> "Toca para ver el clima"
                weather != null -> "${weather.emoji}  ${weather.tempC} °C · ${weather.description}"
                else -> null
            }
            if (text != null) {
                Text(
                    text = text,
                    style = WallpaperTextStyle.copy(fontSize = 15.sp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { if (hasPermission) onWeatherClick() else onRequestPermission() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}
