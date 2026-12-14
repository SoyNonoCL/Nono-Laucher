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
    /** Filas que ocupa "De un vistazo" en la pantalla 1 (1 o 2). */
    val glanceRows: Int = 1,
) {
    val cellsPerPage: Int get() = columns * rows
    /** Filas de "De un vistazo", sin pasarse del alto de la grilla. */
    val reservedRows: Int get() = glanceRows.coerceIn(1, (rows - 1).coerceAtLeast(1))
    fun isReserved(page: Int, index: Int): Boolean = page == 0 && index < columns * reservedRows
}

/** Fondo del dock. */
enum class DockBackground(val label: String) { NONE("Sin fondo"), LIGHT("Translúcido claro"), DARK("Translúcido oscuro"), THEME("Color del tema") }

/** Dónde va la barra de búsqueda. */
enum class SearchBarPosition(val label: String) { BOTTOM("Bajo el dock"), TOP("Arriba"), HIDDEN("Oculta") }

/** Indicador de pantallas. */
enum class PageIndicatorStyle(val label: String) { DOTS("Puntos"), AUTO("Puntos al deslizar"), LINE("Línea"), NUMBER("Número"), NONE("Ninguno") }

/** Efecto al pasar de una pantalla a otra. */
enum class PageEffect(val label: String) { NORMAL("Normal"), FADE("Fundido"), CUBE("Cubo"), ZOOM("Zoom"), STACK("Pila") }

/** Detalles del escritorio (paquete K). */
data class HomeLook(
    val marginH: Int = 8,
    val marginV: Int = 8,
    val dockBackground: DockBackground = DockBackground.NONE,
    val dockRadius: Int = 28,
    val searchBar: SearchBarPosition = SearchBarPosition.BOTTOM,
    val indicator: PageIndicatorStyle = PageIndicatorStyle.DOTS,
    val effect: PageEffect = PageEffect.NORMAL,
    val parallax: Boolean = true,
    val widgetRadius: Int = 0,
)

/** Diseños del reloj de "De un vistazo". */
enum class GlanceStyle(val label: String) {
    PIXEL("Pixel clásico"),
    CENTERED("Centrado grande"),
    ANALOG("Analógico"),
    MINIMAL("Minimalista");

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: PIXEL
    }
}

/** Cómo se ven los íconos (por separado para escritorio y cajón). */
data class Appearance(
    val iconSize: Int = 54,
    val labelSize: Int = 12,
    val showLabels: Boolean = true,
    val shadow: Boolean = true,
    val twoLines: Boolean = false,
)
