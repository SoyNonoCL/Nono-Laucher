package cl.nono.launcher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import cl.nono.launcher.R

/** Google Sans (licencia SIL OFL 1.1, ver assets/licenses/GoogleSans-OFL.txt), recortada a letras latinas. */
val GoogleSans = FontFamily(
    Font(R.font.google_sans_regular, FontWeight.Normal),
    Font(R.font.google_sans_medium, FontWeight.Medium),
    Font(R.font.google_sans_medium, FontWeight.SemiBold),
    Font(R.font.google_sans_bold, FontWeight.Bold),
)

/** Letra de Nono: Google Sans con el Estilo Pixel, la del sistema si no. */
val LocalNonoFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

/** Partes del Estilo Pixel activas (buscador, cajón, efecto al abrir el cajón). */
val LocalPixelOptions = staticCompositionLocalOf { cl.nono.launcher.PixelOptions() }

private fun Typography.withFont(f: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = f)
    return Typography(
        displayLarge.f(), displayMedium.f(), displaySmall.f(),
        headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(),
        bodyLarge.f(), bodyMedium.f(), bodySmall.f(),
        labelLarge.f(), labelMedium.f(), labelSmall.f(),
    )
}

/**
 * Material You: en Android 12+ los colores salen de tu fondo de pantalla,
 * igual que en los Pixel. Sigue el modo claro/oscuro del sistema.
 */
@Composable
fun NonoTheme(pixel: cl.nono.launcher.PixelOptions = cl.nono.launcher.PixelOptions(), content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    val font = if (pixel.font) GoogleSans else FontFamily.Default
    val typography = if (pixel.font) Typography().withFont(GoogleSans) else Typography()
    CompositionLocalProvider(LocalNonoFont provides font, LocalPixelOptions provides pixel) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}
