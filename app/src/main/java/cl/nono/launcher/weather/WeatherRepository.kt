package cl.nono.launcher.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** Clima actual para "De un vistazo". */
data class Weather(val tempC: Int, val code: Int, val isDay: Boolean) {

    val emoji: String
        get() = when (code) {
            0 -> if (isDay) "☀️" else "🌙"
            1, 2 -> if (isDay) "🌤️" else "☁️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            in 51..57 -> "🌦️"
            in 61..67, in 80..82 -> "🌧️"
            in 71..77, 85, 86 -> "🌨️"
            in 95..99 -> "⛈️"
            else -> "🌡️"
        }

    val description: String
        get() = when (code) {
            0 -> "Despejado"
            1 -> "Mayormente despejado"
            2 -> "Parcial nublado"
            3 -> "Nublado"
            45, 48 -> "Neblina"
            in 51..57 -> "Llovizna"
            in 61..67, in 80..82 -> "Lluvia"
            in 71..77, 85, 86 -> "Nieve"
            in 95..99 -> "Tormenta"
            else -> ""
        }
}

/**
 * Pide el clima a Open-Meteo (gratis, sin cuenta) usando tu ubicación aproximada.
 */
object WeatherRepository {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun fetch(context: Context): Weather? {
        if (!hasPermission(context)) return null
        val location = getLocation(context) ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f" +
                        "&current=temperature_2m,weather_code,is_day&timezone=auto",
                    location.latitude, location.longitude,
                )
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                }
                try {
                    val current = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        .getJSONObject("current")
                    Weather(
                        tempC = current.getDouble("temperature_2m").roundToInt(),
                        code = current.getInt("weather_code"),
                        isDay = current.optInt("is_day", 1) == 1,
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLocation(context: Context): Location? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val last = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

        // Si la última ubicación conocida es de hace menos de 1 hora, sirve
        if (last != null && System.currentTimeMillis() - last.time < 60 * 60 * 1000) return last

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        ) {
            val fresh = withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, context.mainExecutor) {
                        if (cont.isActive) cont.resume(it)
                    }
                }
            }
            if (fresh != null) return fresh
        }
        return last
    }
}
