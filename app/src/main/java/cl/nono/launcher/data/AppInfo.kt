package cl.nono.launcher.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap

/** Una app instalada que se puede abrir desde el launcher. */
data class AppInfo(
    /** Identificador único (paquete/actividad). Es lo que se guarda en el escritorio. */
    val key: String,
    /** Nombre que se muestra (el tuyo, si lo cambiaste). */
    val label: String,
    /** Nombre original de la app. */
    val originalLabel: String,
    val packageName: String,
    val component: ComponentName,
    val user: UserHandle,
    val icon: ImageBitmap,
) {
    val isRenamed: Boolean get() = label != originalLabel
}
