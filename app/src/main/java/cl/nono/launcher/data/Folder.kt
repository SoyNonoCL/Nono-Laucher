package cl.nono.launcher.data

import cl.nono.launcher.LauncherConfig

/** Una carpeta del escritorio o del dock. */
data class Folder(
    val id: String,
    val name: String,
    /** keys de las apps que contiene, en orden. */
    val apps: List<String>,
) {
    val key: String get() = Keys.FOLDER_PREFIX + id
}

/** Qué es cada "key" guardada en una casilla. */
object Keys {
    const val FOLDER_PREFIX = "folder:"

    fun isFolder(key: String) = key.startsWith(FOLDER_PREFIX)
    fun folderId(key: String) = key.removePrefix(FOLDER_PREFIX)
    fun isSettings(key: String) = key == LauncherConfig.SETTINGS_KEY
    fun isApp(key: String) = !isFolder(key) && !isSettings(key)

    /** Accesos directos fijados (por ejemplo, una página web desde Chrome). */
    const val SHORTCUT_PREFIX = "shortcut:"
    fun isShortcut(key: String) = key.startsWith(SHORTCUT_PREFIX)
    fun shortcutKey(packageName: String, id: String, userSerial: Long) = "$SHORTCUT_PREFIX$packageName|$id|$userSerial"

    /** Carpetas automáticas del cajón (Google, Microsoft…). */
    /** Accesos directos creados en Nono (sitios web y Ajustes del teléfono). */
    const val LINK_PREFIX = "link:"
    fun isLink(key: String) = key.startsWith(LINK_PREFIX)

    const val AUTO_FOLDER_PREFIX = "auto:"
    fun isAutoFolder(id: String) = id.startsWith(AUTO_FOLDER_PREFIX)
}

/** Una casilla del escritorio o del dock. */
sealed interface Slot {
    data class Home(val page: Int, val index: Int) : Slot
    data class Dock(val index: Int) : Slot
}

/** De dónde viene lo que estás arrastrando. */
sealed interface DragSource {
    data class FromSlot(val slot: Slot) : DragSource
    data object FromDrawer : DragSource
    data class FromFolder(val folderId: String) : DragSource
}

/** Dónde lo soltaste. */
sealed interface DropTarget {
    data class ToSlot(val slot: Slot) : DropTarget
    data object Remove : DropTarget
    data object Uninstall : DropTarget
    /** Dentro de una carpeta abierta (para reordenar sus íconos). */
    data class InFolder(val folderId: String) : DropTarget
}
