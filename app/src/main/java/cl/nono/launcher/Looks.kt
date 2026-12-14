package cl.nono.launcher

// Opciones de apariencia y comportamiento de los paquetes F, G, H e I.

// ---------- F: menú emergente y globitos ----------

/** Partes del Estilo Pixel que no tienen otro ajuste propio. */
data class PixelOptions(
    val font: Boolean = false,
    val searchBar: Boolean = false,
    val depth: Boolean = false,
    val drawer: Boolean = false,
)

enum class MenuStyle(val label: String) { LIST("Lista"), ICONS("Íconos") }

enum class BadgeKind(val label: String) { NUMBER("Número"), DOT("Punto") }
enum class BadgeCorner(val label: String) { TOP_END("Arriba derecha"), TOP_START("Arriba izquierda"), BOTTOM_END("Abajo derecha"), BOTTOM_START("Abajo izquierda") }
enum class BadgeSize(val label: String, val factor: Float) { SMALL("Pequeño", 0.3f), MEDIUM("Mediano", 0.38f), LARGE("Grande", 0.46f) }
enum class BadgeColor(val label: String) { RED("Rojo"), THEME("Color del tema"), ORANGE("Naranjo"), BLUE("Azul") }

data class BadgeLook(
    val kind: BadgeKind = BadgeKind.NUMBER,
    val corner: BadgeCorner = BadgeCorner.TOP_END,
    val size: BadgeSize = BadgeSize.MEDIUM,
    val color: BadgeColor = BadgeColor.RED,
    val outline: Boolean = false,
)

// ---------- G: gestos ----------

/** Gestos del escritorio. */
enum class Gesture(val label: String, val novaDefault: String) {
    SWIPE_UP("Deslizar hacia arriba", "DRAWER"),
    SWIPE_DOWN("Deslizar hacia abajo", "NOTIFICATIONS"),
    DOUBLE_TAP("Doble toque", "LOCK_SCREEN"),
    TWO_UP("Deslizar hacia arriba (dos dedos)", "NONE"),
    TWO_DOWN("Deslizar hacia abajo (dos dedos)", "QUICK_SETTINGS"),
    PINCH_IN("Pellizcar", "NONO_SETTINGS"),
    PINCH_OUT("Separar los dedos", "NONE"),
    HOME_AGAIN("Botón Inicio (en la pantalla 1)", "SEARCH"),
}

/** Qué hace un gesto. "APP:<key>" abre una app. */
enum class GestureAction(val label: String, val needsAccessibility: Boolean = false) {
    NONE("Nada"),
    DRAWER("Abrir el cajón de apps"),
    NOTIFICATIONS("Bajar las notificaciones"),
    QUICK_SETTINGS("Ajustes rápidos"),
    SEARCH("Búsqueda de Nono"),
    GOOGLE("Búsqueda de Google"),
    VOICE("Búsqueda por voz"),
    LOCK_SCREEN("Apagar la pantalla", needsAccessibility = true),
    RECENTS("Apps recientes", needsAccessibility = true),
    FLASHLIGHT("Linterna"),
    WIDGETS("Lista de widgets"),
    NONO_SETTINGS("Ajustes de Nono"),
    PHONE_SETTINGS("Ajustes del teléfono"),
    APP("Abrir una app…");

    companion object {
        fun parse(value: String?): Pair<GestureAction, String?> {
            if (value == null) return NONE to null
            if (value.startsWith("APP:")) return APP to value.removePrefix("APP:")
            return (entries.firstOrNull { it.name == value } ?: NONE) to null
        }
    }
}

// ---------- H: búsqueda ----------

enum class SearchTap(val label: String) { NONO("Búsqueda de Nono"), GOOGLE("Google") }

// ---------- I: cajón y carpetas ----------

enum class DrawerLayout(val label: String) { VERTICAL("Vertical"), PAGED("Horizontal por páginas") }

enum class FolderMode(val label: String) { WINDOW("Ventana"), COVER("Un toque abre la primera app") }
enum class FolderIconStyle(val label: String) { GRID("Cuadrícula"), STACK("Pila"), FIRST_APP("Primera app") }
enum class FolderBackground(val label: String) { THEME("Color del tema"), LIGHT("Claro"), DARK("Oscuro"), GLASS("Translúcido") }

data class FolderLook(
    val mode: FolderMode = FolderMode.WINDOW,
    val iconStyle: FolderIconStyle = FolderIconStyle.GRID,
    val background: FolderBackground = FolderBackground.THEME,
    val radius: Int = 32,
    val columns: Int = 4,
    val showName: Boolean = true,
)

data class DrawerOptions(
    val layout: DrawerLayout = DrawerLayout.VERTICAL,
    val filtersAsTabs: Boolean = false,
    val foldersFirst: Boolean = true,
    val azBar: Boolean = true,
    val showKeyboard: Boolean = false,
    /** Chips de categorías a la vista (si no, están en el menú ⋮). */
    val showChips: Boolean = true,
)
