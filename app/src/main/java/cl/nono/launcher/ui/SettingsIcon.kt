package cl.nono.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import cl.nono.launcher.R
import cl.nono.launcher.icons.material.Apps
import cl.nono.launcher.icons.material.Palette
import cl.nono.launcher.icons.material.Tune
import cl.nono.launcher.icons.material.Widgets

/** Cómo se ve el ícono de Ajustes de Nono (en el dock). */
sealed interface SettingsIconSpec {
    data class Preset(val id: String) : SettingsIconSpec
    /** Imagen de la galería o de un pack. */
    data class Picture(val bitmap: ImageBitmap) : SettingsIconSpec
}

val LocalSettingsIcon = staticCompositionLocalOf<SettingsIconSpec> { SettingsIconSpec.Preset(SettingsPresets.DEFAULT) }

internal enum class Tone { PRIMARY, SECONDARY, TERTIARY, DARK, LIGHT, NONO }

/** Galería de íconos de Nono para el botón de Ajustes. */
object SettingsPresets {
    const val DEFAULT = "gear"

    class Preset internal constructor(val id: String, val label: String, internal val vector: ImageVector?, internal val tone: Tone)

    val all = listOf(
        Preset(DEFAULT, "Engranaje", Icons.Default.Settings, Tone.PRIMARY),
        Preset("gear_dark", "Engranaje oscuro", Icons.Default.Settings, Tone.DARK),
        Preset("gear_light", "Engranaje claro", Icons.Default.Settings, Tone.LIGHT),
        Preset("nono", "Logo de Nono", null, Tone.NONO),
        Preset("tune", "Controles", Icons.Filled.Tune, Tone.SECONDARY),
        Preset("wrench", "Llave", Icons.Default.Build, Tone.TERTIARY),
        Preset("apps", "Cuadrícula", Icons.Filled.Apps, Tone.SECONDARY),
        Preset("widgets", "Bloques", Icons.Filled.Widgets, Tone.TERTIARY),
        Preset("palette", "Paleta", Icons.Filled.Palette, Tone.PRIMARY),
        Preset("home", "Casa", Icons.Default.Home, Tone.DARK),
        Preset("star", "Estrella", Icons.Default.Star, Tone.TERTIARY),
    )

    fun find(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

/** Dibuja el ícono de Ajustes con la forma de íconos elegida. */
@Composable
fun SettingsIconTile(spec: SettingsIconSpec, size: Dp, modifier: Modifier = Modifier) {
    when (spec) {
        is SettingsIconSpec.Picture -> Image(spec.bitmap, contentDescription = "Ajustes de Nono", modifier = modifier.size(size))
        is SettingsIconSpec.Preset -> PresetTile(SettingsPresets.find(spec.id), size, modifier)
    }
}

@Composable
fun PresetTile(p: SettingsPresets.Preset, size: Dp, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (p.tone) {
        Tone.PRIMARY -> c.primaryContainer to c.onPrimaryContainer
        Tone.SECONDARY -> c.secondaryContainer to c.onSecondaryContainer
        Tone.TERTIARY -> c.tertiaryContainer to c.onTertiaryContainer
        Tone.DARK -> Color(0xFF1F1F1F) to Color.White
        Tone.LIGHT -> Color.White to Color(0xFF3C4043)
        Tone.NONO -> Color(0xFF1E3A8A) to Color.White
    }
    Box(
        modifier.size(size).clip(LocalIconShape.current.composeShape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (p.vector != null) {
            Icon(p.vector, contentDescription = p.label, tint = fg, modifier = Modifier.size(size * 0.5f))
        } else {
            // El logo ocupa el área segura del ícono adaptable (108 → 72)
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = p.label, modifier = Modifier.size(size * 1.5f))
        }
    }
}
