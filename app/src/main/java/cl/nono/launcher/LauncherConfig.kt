package cl.nono.launcher

/**
 * Ajustes fijos del launcher. En etapas siguientes algunos se podrán
 * cambiar desde "Ajustes de Nono".
 */
object LauncherConfig {
    const val GRID_COLUMNS = 5      // íconos por fila en el escritorio
    const val GRID_ROWS = 5         // filas en el escritorio
    const val HOME_PAGES = 3        // cantidad de pantallas (deslizar a los lados)
    const val DOCK_SIZE = 5         // íconos en la barra inferior
    const val DRAWER_COLUMNS = 5    // columnas del cajón de apps (como Pixel)

    const val CELLS_PER_PAGE = GRID_COLUMNS * GRID_ROWS

    /** "App" especial: el ícono de Ajustes de Nono en el dock. */
    const val SETTINGS_KEY = "nono://settings"

    /** La primera fila de la primera pantalla es para "De un vistazo" (como en Pixel). */
    fun isReserved(page: Int, index: Int): Boolean = page == 0 && index < GRID_COLUMNS
}
