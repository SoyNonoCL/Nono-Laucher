package cl.nono.launcher.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap

/** Una app instalada que se puede abrir desde el launcher. */
data class AppInfo(
    /** Identificador único (actividad + perfil). Es lo que se guarda en el escritorio. */
    val key: String,
    /** Nombre que se muestra (el tuyo, si lo cambiaste). */
    val label: String,
    /** Nombre original de la app. */
    val originalLabel: String,
    val packageName: String,
    val component: ComponentName,
    val user: UserHandle,
    val icon: ImageBitmap,
    /** true si es del perfil de trabajo. */
    val isWork: Boolean = false,
    /** Categoría para los filtros del cajón (automática o elegida por ti). */
    val category: String = AppCategories.OTHER,
    /** Categoría automática (para volver a ella). */
    val autoCategory: String = AppCategories.OTHER,
    /** Si no es null, es un acceso directo fijado (no una app). */
    val shortcutId: String? = null,
    /** Si no es null, es un acceso directo creado en Nono (sitio web o ajuste). */
    val link: CustomLink? = null,
) {
    val isLink: Boolean get() = link != null
    val isShortcut: Boolean get() = shortcutId != null

    val isRenamed: Boolean get() = label != originalLabel

    /** Para buscar su cantidad de notificaciones (ver Badges). */
    val badgeKey: String
        get() = when {
            isShortcut -> ""    // los accesos directos no llevan globito
            '#' in key -> packageName + "#" + key.substringAfterLast('#')
            else -> packageName
        }
}
