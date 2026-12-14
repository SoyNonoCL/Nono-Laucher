package cl.nono.launcher.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Vibraciones suaves como en Pixel (usan el motor de vibración del sistema,
 * así respetan tu ajuste de "vibración al tocar").
 */
class NonoHaptics(private val view: View, private val enabled: Boolean) {
    private fun play(constant: Int) {
        if (enabled) view.performHapticFeedback(constant)
    }

    /** Toque mínimo: cambiar de pantalla, volver atrás. */
    fun tick() = play(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK)

    /** Mantener presionado un ícono. */
    fun longPress() = play(HapticFeedbackConstants.LONG_PRESS)

    /** Gesto que empieza (abrir el cajón). */
    fun gestureStart() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.GESTURE_START else HapticFeedbackConstants.VIRTUAL_KEY)

    /** Algo que encaja (soltar un ícono en su lugar). */
    fun confirm() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
}

@Composable
fun rememberNonoHaptics(enabled: Boolean): NonoHaptics {
    val view = LocalView.current
    return remember(view, enabled) { NonoHaptics(view, enabled) }
}

/** Para que el escritorio vibre al cambiar de pantalla. */
val LocalNonoHaptics = androidx.compose.runtime.staticCompositionLocalOf<NonoHaptics?> { null }
