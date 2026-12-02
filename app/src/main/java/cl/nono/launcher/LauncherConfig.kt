package cl.nono.launcher

/** Valores fijos y límites de lo que se puede configurar. */
object LauncherConfig {
    /** "App" especial: el ícono de Ajustes de Nono. */
    const val SETTINGS_KEY = "nono://settings"

    val COLUMNS_RANGE = 2..8
    val ROWS_RANGE = 2..10
    val PAGES_RANGE = 1..7
    val DOCK_RANGE = 3..7
    val DRAWER_COLUMNS_RANGE = 3..8
    val ICON_SIZE_RANGE = 36..80      // dp
    val LABEL_SIZE_RANGE = 9..18      // sp
}

/**
 * Distribución del escritorio (la eliges en Ajustes de Nono).
 * La primera fila de la primera pantalla es para "De un vistazo" (como en Pixel).
 */
data class GridSpec(
    val columns: Int = 5,
    val rows: Int = 5,
    val pages: Int = 3,
    val dockSize: Int = 5,
) {
    val cellsPerPage: Int get() = columns * rows
    fun isReserved(page: Int, index: Int): Boolean = page == 0 && index < columns
}

/** Cómo se ven los íconos (por separado para escritorio y cajón). */
data class Appearance(
    val iconSize: Int = 54,
    val labelSize: Int = 12,
    val showLabels: Boolean = true,
    val shadow: Boolean = true,
    val twoLines: Boolean = false,
)
