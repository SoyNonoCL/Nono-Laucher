package cl.nono.launcher.settings

import cl.nono.launcher.icons.material.Tune
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.OutlinedTextField
import cl.nono.launcher.icons.material.Style
import cl.nono.launcher.icons.material.FolderOpen
import cl.nono.launcher.icons.material.EventRepeat
import cl.nono.launcher.icons.material.SettingsBackupRestore
import cl.nono.launcher.icons.material.Save
import cl.nono.launcher.icons.material.VisibilityOff
import cl.nono.launcher.icons.material.Restore
import cl.nono.launcher.icons.material.RestartAlt
import cl.nono.launcher.icons.material.DriveFileRenameOutline
import cl.nono.launcher.icons.material.Dock
import cl.nono.launcher.icons.material.SystemUpdate
import cl.nono.launcher.icons.material.Backup
import cl.nono.launcher.icons.material.Wallpaper
import cl.nono.launcher.icons.material.NotificationsActive
import cl.nono.launcher.icons.material.Swipe
import cl.nono.launcher.icons.material.Link
import cl.nono.launcher.icons.material.Folder
import cl.nono.launcher.icons.material.Apps
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import cl.nono.launcher.ui.BadgeForPreview
import androidx.compose.foundation.layout.width
import cl.nono.launcher.BadgeColor
import cl.nono.launcher.BadgeCorner
import cl.nono.launcher.BadgeKind
import cl.nono.launcher.BadgeLook
import cl.nono.launcher.BadgeSize
import cl.nono.launcher.DrawerLayout
import cl.nono.launcher.DrawerOptions
import cl.nono.launcher.FolderBackground
import cl.nono.launcher.FolderIconStyle
import cl.nono.launcher.FolderLook
import cl.nono.launcher.FolderMode
import cl.nono.launcher.Gesture
import cl.nono.launcher.GestureAction
import cl.nono.launcher.MenuStyle
import cl.nono.launcher.SearchTap
import cl.nono.launcher.gestures.NonoAccessibilityService
import cl.nono.launcher.gestures.SystemActions
import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.nono.launcher.Appearance
import cl.nono.launcher.BuildConfig
import cl.nono.launcher.GlanceStyle
import cl.nono.launcher.DockBackground
import cl.nono.launcher.HomeLook
import cl.nono.launcher.PageEffect
import cl.nono.launcher.PageIndicatorStyle
import cl.nono.launcher.SearchBarPosition
import cl.nono.launcher.GridSpec
import cl.nono.launcher.LauncherConfig
import cl.nono.launcher.LauncherIntents
import cl.nono.launcher.badges.Badges
import cl.nono.launcher.data.UserPrefs
import cl.nono.launcher.icons.IconPack
import cl.nono.launcher.icons.IconPackManager
import cl.nono.launcher.icons.IconShape
import cl.nono.launcher.icons.ThemedIcons
import cl.nono.launcher.ui.theme.NonoTheme
import cl.nono.launcher.update.UpdateController
import cl.nono.launcher.update.UpdateState
import cl.nono.launcher.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** "Ajustes de Nono": menú principal con submenús (Escritorio, Íconos, Cajón). */
class SettingsActivity : ComponentActivity() {

    /** Sube cada vez que vuelves a esta pantalla (para re-leer permisos). */
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NonoTheme(pixel = remember { UserPrefs(this).pixelOptions }) {
                SettingsRoot(
                    resumeTick = resumeTick,
                    startPage = intent.getStringExtra(EXTRA_PAGE),
                    onExit = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    companion object {
        const val EXTRA_PAGE = "page"
    }
}

private enum class Page(val title: String) {
    MAIN("Ajustes de Nono"),
    HOME("Escritorio"),
    ICONS("Íconos"),
    DRAWER("Cajón de apps"),
    HIDDEN("Apps ocultas"),
    BACKUP("Copia de seguridad y restaurar"),
    MENU("Menú y globitos"),
    GESTURES("Gestos"),
    FOLDERS("Carpetas"),
    LINKS("Accesos directos"),
    BADGE_APPS("Apps con globito"),
    WALLPAPERS("Fondos de Nono"),
    PIXEL("Estilo Pixel"),
    PERFORMANCE("Rendimiento"),
}

/** Lo que encuentra el buscador de Ajustes. */
private data class SettingEntry(val title: String, val where: String, val page: Page, val keywords: String = "")

private val SETTINGS_INDEX = listOf(
    SettingEntry("Columnas y filas", "Escritorio › Distribución", Page.HOME, "grilla cuadricula distribucion"),
    SettingEntry("Pantallas", "Escritorio › Distribución", Page.HOME, "paginas"),
    SettingEntry("Íconos en el dock", "Escritorio › Distribución", Page.HOME, "dock barra inferior"),
    SettingEntry("Reloj y diseño de \"De un vistazo\"", "Escritorio", Page.HOME, "reloj hora fecha glance analogico"),
    SettingEntry("Mostrar clima", "Escritorio", Page.HOME, "tiempo temperatura"),
    SettingEntry("Tamaño de íconos y texto del escritorio", "Escritorio", Page.HOME, "icono texto sombra lineas nombres"),
    SettingEntry("Márgenes", "Escritorio › Detalles", Page.HOME, "margen bordes"),
    SettingEntry("Fondo del dock", "Escritorio › Detalles", Page.HOME, "dock fondo"),
    SettingEntry("Barra de búsqueda", "Escritorio › Detalles", Page.HOME, "buscar google"),
    SettingEntry("Parallax del fondo de pantalla", "Escritorio › Detalles", Page.HOME, "fondo desplazamiento"),
    SettingEntry("Efecto al cambiar de pantalla", "Escritorio › Detalles", Page.HOME, "cubo zoom fundido pila animacion"),
    SettingEntry("Indicador de páginas", "Escritorio › Detalles", Page.HOME, "puntos linea numero"),
    SettingEntry("Esquinas de los widgets", "Escritorio › Detalles", Page.HOME, "widget radio redondeado"),
    SettingEntry("Rotación de la pantalla de inicio", "Escritorio › Detalles", Page.HOME, "girar horizontal"),
    SettingEntry("Apps nuevas al escritorio", "Escritorio › Detalles", Page.HOME, "instalar nuevas"),
    SettingEntry("Forma de los íconos", "Íconos", Page.ICONS, "circulo cuadrado squircle lagrima hoja"),
    SettingEntry("Pack de íconos", "Íconos", Page.ICONS, "pack linex"),
    SettingEntry("Íconos temáticos", "Íconos", Page.ICONS, "material you monocromo"),
    SettingEntry("Restablecer íconos elegidos a mano", "Íconos", Page.ICONS),
    SettingEntry("Columnas del cajón", "Cajón de apps", Page.DRAWER, "cajon grilla"),
    SettingEntry("Carpetas automáticas por marca", "Cajón de apps", Page.DRAWER, "google microsoft motorola meta"),
    SettingEntry("Recientes y más usadas", "Cajón de apps", Page.DRAWER, "frecuentes"),
    SettingEntry("Tamaño de íconos del cajón", "Cajón de apps", Page.DRAWER),
    SettingEntry("Apps ocultas", "Cajón de apps", Page.HIDDEN, "ocultar esconder"),
    SettingEntry("Crear copia de seguridad", "Copia de seguridad", Page.BACKUP, "respaldo exportar guardar"),
    SettingEntry("Restaurar copia", "Copia de seguridad", Page.BACKUP, "importar recuperar"),
    SettingEntry("Copia automática semanal", "Copia de seguridad", Page.BACKUP, "automatica"),
    SettingEntry("Restablecer todo", "Copia de seguridad", Page.BACKUP, "borrar reiniciar fabrica"),
    SettingEntry("Globitos de notificaciones", "Ajustes de Nono", Page.MAIN, "insignias badges numero"),
    SettingEntry("Acceso directo a un sitio web", "Accesos directos", Page.LINKS, "web pagina url link enlace"),
    SettingEntry("Acceso directo a un ajuste del teléfono", "Accesos directos", Page.LINKS, "wifi bluetooth bateria ajustes atajo"),
    SettingEntry("Control multimedia", "Escritorio", Page.HOME, "musica spotify youtube reproductor pausa"),
    SettingEntry("Estilo Pixel", "Estilo Pixel", Page.PIXEL, "pixel google android puro stock google sans letra"),
    SettingEntry("Pantalla fluida 120 Hz", "Rendimiento", Page.PERFORMANCE, "hz refresco fluidez"),
    SettingEntry("Vibraciones", "Rendimiento", Page.PERFORMANCE, "haptica vibrar"),
    SettingEntry("RAM Boost", "Rendimiento", Page.PERFORMANCE, "swap memoria virtual motorola"),
    SettingEntry("Uso de RAM en De un vistazo", "Escritorio", Page.HOME, "memoria ram indicador recientes"),
    SettingEntry("Apps con globito", "Menú y globitos", Page.BADGE_APPS, "notificaciones filtrar spotify netflix promociones"),
    SettingEntry("Estilo de los globitos", "Menú y globitos", Page.MENU, "badges punto numero esquina color tamaño"),
    SettingEntry("Atajos de la app en el menú", "Menú y globitos", Page.MENU, "shortcuts mantener presionado"),
    SettingEntry("Estilo del menú", "Menú y globitos", Page.MENU, "lista iconos popup"),
    SettingEntry("Deslizar hacia abajo", "Gestos", Page.GESTURES, "notificaciones gesto"),
    SettingEntry("Doble toque para apagar la pantalla", "Gestos", Page.GESTURES, "bloquear gesto"),
    SettingEntry("Gestos con dos dedos y pellizcar", "Gestos", Page.GESTURES, "pinch ajustes rapidos"),
    SettingEntry("Botón Inicio otra vez", "Gestos", Page.GESTURES, "home buscar"),
    SettingEntry("Accesibilidad de Nono", "Gestos", Page.GESTURES, "servicio recientes"),
    SettingEntry("Qué abre la barra de búsqueda", "Escritorio › Barra de búsqueda", Page.HOME, "google nono buscador calculadora"),
    SettingEntry("Carpeta JW", "Cajón de apps", Page.DRAWER, "jw testigos jehova jworg biblioteca wol hub stream"),
    SettingEntry("Barra A–Z", "Cajón de apps", Page.DRAWER, "letras alfabeto"),
    SettingEntry("Cajón por páginas", "Cajón de apps", Page.DRAWER, "horizontal paginas"),
    SettingEntry("Categorías como pestañas", "Cajón de apps", Page.DRAWER, "filtros tabs"),
    SettingEntry("Abrir teclado al abrir el cajón", "Cajón de apps", Page.DRAWER, "buscar teclado"),
    SettingEntry("Carpetas: un toque abre la primera app", "Carpetas", Page.FOLDERS, "portada cover"),
    SettingEntry("Estilo del ícono de carpeta", "Carpetas", Page.FOLDERS, "pila cuadricula"),
    SettingEntry("Fondo y columnas de la carpeta", "Carpetas", Page.FOLDERS, "ventana esquinas"),
    SettingEntry("Buscar actualizaciones", "Ajustes de Nono", Page.MAIN, "version actualizar"),
    SettingEntry("Ajustes del teléfono", "Ajustes de Nono", Page.MAIN, "android sistema"),
    SettingEntry("Fondo de pantalla", "Fondos de Nono", Page.WALLPAPERS, "wallpaper fotos nasa espacio"),
    SettingEntry("Fondo del día", "Fondos de Nono", Page.WALLPAPERS, "cambiar automatico diario wallpaper"),
    SettingEntry("Restablecer nombres de apps", "Ajustes de Nono", Page.MAIN, "renombrar"),
)

private fun normalize(t: String) =
    java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

@Composable
private fun SettingsRoot(resumeTick: Int, startPage: String?, onExit: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { UserPrefs(context) }
    val first = remember { Page.entries.firstOrNull { it.name == startPage } ?: Page.MAIN }
    var page by rememberSaveable { mutableStateOf(first) }
    BackHandler(enabled = page != Page.MAIN && first == Page.MAIN) { page = Page.MAIN }
    // Si entraste directo a un submenú (desde el cajón), "atrás" vuelve al cajón
    val back = { if (page == Page.MAIN || first != Page.MAIN) onExit() else page = Page.MAIN }

    when (page) {
        Page.MAIN -> MainPage(prefs, resumeTick, onBack = back, open = { page = it })
        Page.HOME -> HomePage(prefs, onBack = back)
        Page.ICONS -> IconsPage(prefs, onBack = back)
        Page.DRAWER -> DrawerPage(prefs, onBack = back, open = { page = it })
        Page.HIDDEN -> HiddenAppsPage(prefs, onBack = { if (first == Page.HIDDEN) onExit() else page = Page.DRAWER })
        Page.BACKUP -> BackupPage(prefs, onBack = back)
        Page.MENU -> MenuBadgesPage(prefs, onBack = back, onOpenApps = { page = Page.BADGE_APPS })
        Page.WALLPAPERS -> WallpapersPage(prefs, onBack = back)
        Page.PIXEL -> PixelStylePage(prefs, onBack = back)
        Page.PERFORMANCE -> PerformancePage(prefs, onBack = back)
        Page.BADGE_APPS -> BadgeAppsPage(prefs, onBack = { if (first == Page.BADGE_APPS) onExit() else page = Page.MENU })
        Page.GESTURES -> GesturesPage(prefs, onBack = back)
        Page.FOLDERS -> FoldersPage(prefs, onBack = back)
        Page.LINKS -> LinksPage(prefs, onBack = back)
    }
}

// =====================================================================
//  Menú principal
// =====================================================================

@Composable
private fun MainPage(prefs: UserPrefs, resumeTick: Int, onBack: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    var autoUpdate by remember { mutableStateOf(prefs.autoUpdate) }
    var badgesOn by remember { mutableStateOf(prefs.badgesEnabled) }
    var confirmReset by remember { mutableStateOf(false) }
    val badgeAccess = remember(resumeTick) { Badges.hasPermission(context) }
    val canInstall = remember(resumeTick) { context.packageManager.canRequestPackageInstalls() }
    val update by UpdateController.state.collectAsState()

    // Si había una actualización esperando el permiso y ya lo diste, se instala
    LaunchedEffect(canInstall, update) {
        if (canInstall && update is UpdateState.NeedsPermission) UpdateController.installPending(context)
    }

    var query by rememberSaveable { mutableStateOf("") }
    PageScaffold(Page.MAIN.title, onBack, preview = null) {
        androidx.compose.material3.TextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Buscar en ajustes") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "Borrar") } },
            shape = CircleShape,
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (query.isNotBlank()) {
            val q = normalize(query.trim())
            val results = SETTINGS_INDEX.filter { normalize(it.title + " " + it.keywords + " " + it.where).contains(q) }
            if (results.isEmpty()) Hint("No encontré ajustes con \"$query\"")
            results.forEach { r ->
                NavItem(r.title, r.where, Icons.Default.Search) {
                    query = ""
                    if (r.page != Page.MAIN) open(r.page)
                }
            }
            return@PageScaffold
        }
        NavItem("Ajustes del teléfono", "Wi-Fi, pantalla, batería, apps y más", Icons.Default.Settings) {
            LauncherIntents.phoneSettings(context)
        }
        SectionTitle("Personalizar")
        NavItem("Estilo Pixel", "Letra, buscador, De un vistazo, íconos, cajón y menú como en un Pixel", Icons.Filled.Style) { open(Page.PIXEL) }
        NavItem("Escritorio", "Distribución, \"De un vistazo\" con reloj, tamaño de íconos", Icons.Default.Home) { open(Page.HOME) }
        NavItem("Íconos", "Forma, pack de íconos, íconos temáticos", Icons.Default.Face) { open(Page.ICONS) }
        NavItem("Cajón de apps", "Columnas, barra A–Z, por páginas, pestañas", Icons.Filled.Apps) { open(Page.DRAWER) }
        NavItem("Carpetas", "Un toque abre la primera app, estilo del ícono y de la ventana", Icons.Filled.Folder) { open(Page.FOLDERS) }
        NavItem("Accesos directos", "Sitios web y ajustes del teléfono en el escritorio", Icons.Filled.Link) { open(Page.LINKS) }
        NavItem("Gestos", "Deslizar, doble toque, dos dedos, pellizcar, botón Inicio", Icons.Filled.Swipe) { open(Page.GESTURES) }
        NavItem("Menú y globitos", "Atajos de cada app, estilo del menú y de los globitos", Icons.Filled.NotificationsActive) { open(Page.MENU) }
        NavItem("Fondo de pantalla", "Fotos libres, espacio (NASA), fondos creados por Nono y fondo del día", Icons.Filled.Wallpaper) { open(Page.WALLPAPERS) }
        NavItem("Rendimiento", "120 Hz, vibraciones y RAM Boost", Icons.Filled.Tune) { open(Page.PERFORMANCE) }
        NavItem("Copia de seguridad y restaurar", "Guarda, comparte o recupera toda tu configuración", Icons.Filled.Backup) { open(Page.BACKUP) }

        SectionTitle("Notificaciones")
        SwitchSetting("Globitos con número", badgesOn, "Muestra cuántas notificaciones tiene cada app") {
            badgesOn = it
            prefs.badgesEnabled = it
            if (it && !badgeAccess) LauncherIntents.notificationAccess(context)
        }
        if (badgesOn && !badgeAccess) {
            WarningItem("Dar acceso a notificaciones", "Activa \"Nono Launcher\". Solo cuenta cuántas hay, no lee su contenido") {
                LauncherIntents.notificationAccess(context)
            }
        }

        SectionTitle("Actualizaciones")
        ListItem(
            headlineContent = { Text("Buscar actualizaciones") },
            supportingContent = { Text(updateText(update)) },
            leadingContent = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable { UpdateController.check(context, manual = true) },
        )
        SwitchSetting("Actualizar automáticamente", autoUpdate, "Revisa cada 3 horas al volver al inicio") {
            autoUpdate = it; prefs.autoUpdate = it
        }
        if (!canInstall) {
            WarningItem("Permitir instalar actualizaciones", "Necesario para que Nono se actualice solo. Toca para activarlo") {
                LauncherIntents.allowInstallUpdates(context)
            }
        }

        SectionTitle("Otros")
        NavItem("Ícono de ajustes en el dock", "Vuelve a ponerlo si lo quitaste (necesita un espacio libre)", Icons.Filled.Dock) {
            prefs.settingsIconAdded = false
            onBack()
        }
        NavItem("Restablecer nombres de apps", "Vuelve todas las apps a su nombre original", Icons.Filled.DriveFileRenameOutline) {
            confirmReset = true
        }
        ListItem(
            headlineContent = { Text("Nono Launcher") },
            supportingContent = { Text("Versión ${BuildConfig.VERSION_NAME}") },
            leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            "¿Restablecer nombres?", "Todas las apps que renombraste volverán a su nombre original.",
            onConfirm = { prefs.clearCustomLabels(); confirmReset = false },
            onDismiss = { confirmReset = false },
        )
    }
}

// =====================================================================
//  Escritorio (con vista previa)
// =====================================================================

@Composable
private fun HomePage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var grid by remember { mutableStateOf(prefs.gridSpec) }
    var home by remember { mutableStateOf(prefs.appearance(UserPrefs.HOME)) }
    var style by remember { mutableStateOf(prefs.glanceStyle) }
    var clock by remember { mutableStateOf(prefs.showClock) }
    var weatherOn by remember { mutableStateOf(prefs.weatherEnabled) }
    val shape = remember { prefs.iconShape }
    val icons = rememberPreviewIcons(shape)
    var look by remember { mutableStateOf(prefs.homeLook) }
    var rotation by remember { mutableStateOf(prefs.allowRotation) }
    var newApps by remember { mutableStateOf(prefs.addNewApps) }
    fun saveLook(l: HomeLook) { look = l; prefs.homeLook = l }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun saveGrid(g: GridSpec) { grid = g; prefs.gridSpec = g }
    fun saveHome(a: Appearance) { home = a; prefs.setAppearance(UserPrefs.HOME, a) }

    PageScaffold(
        Page.HOME.title, onBack,
        preview = {
            PhoneFrame(widthFraction = 0.42f, transparent = true) {
                HomePreview(grid, home, style, clock, weatherOn, icons, shape, look)
            }
        },
    ) {
        SectionTitle("Distribución")
        SliderSetting("Columnas", grid.columns, LauncherConfig.COLUMNS_RANGE) { saveGrid(grid.copy(columns = it)) }
        SliderSetting("Filas", grid.rows, LauncherConfig.ROWS_RANGE) { saveGrid(grid.copy(rows = it)) }
        SliderSetting("Pantallas", grid.pages, LauncherConfig.PAGES_RANGE) { saveGrid(grid.copy(pages = it)) }
        SliderSetting("Íconos en el dock", grid.dockSize, LauncherConfig.DOCK_RANGE) { saveGrid(grid.copy(dockSize = it)) }
        Hint("Si achicas la grilla, los íconos que no caben pasan a la primera casilla libre.")

        SectionTitle("\"De un vistazo\"")
        SwitchSetting("Mostrar reloj", clock) { clock = it; prefs.showClock = it }
        var media by remember { mutableStateOf(prefs.showMedia) }
        SwitchSetting("Control multimedia", media, "Muestra lo que suena (Spotify, YouTube…) con botones. Usa el permiso de notificaciones de los globitos") {
            media = it; prefs.showMedia = it
        }
        var ram by remember { mutableStateOf(prefs.showRam) }
        SwitchSetting("Uso de RAM", ram, "Arriba a la derecha. Tócalo para abrir Recientes") { ram = it; prefs.showRam = it }
        if (clock) {
            Text("Diseño", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlanceStyle.entries.forEach { s ->
                    FilterChip(selected = style == s, onClick = { style = s; prefs.glanceStyle = s }, label = { Text(s.label) })
                }
            }
        }
        Text("Alto", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "1 fila", 2 to "2 filas").forEach { (n, label) ->
                FilterChip(selected = grid.glanceRows == n, onClick = { saveGrid(grid.copy(glanceRows = n)) }, label = { Text(label) })
            }
        }
        SwitchSetting("Mostrar clima", weatherOn, "Usa tu ubicación aproximada") {
            weatherOn = it
            prefs.weatherEnabled = it
            if (it && !WeatherRepository.hasPermission(context)) {
                locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }

        SectionTitle("Íconos del escritorio")
        AppearanceSettings(home, ::saveHome)

        SectionTitle("Márgenes")
        SliderSetting("Margen lateral", look.marginH, 0..40, step = 2, suffix = " dp") { saveLook(look.copy(marginH = it)) }
        SliderSetting("Margen arriba y abajo", look.marginV, 0..40, step = 2, suffix = " dp") { saveLook(look.copy(marginV = it)) }

        SectionTitle("Dock")
        ChoiceRow("Fondo", DockBackground.entries, look.dockBackground, { it.label }) { saveLook(look.copy(dockBackground = it)) }
        if (look.dockBackground != DockBackground.NONE) {
            SliderSetting("Curvatura de esquinas", look.dockRadius, 0..40, step = 2, suffix = " dp") { saveLook(look.copy(dockRadius = it)) }
        }

        SectionTitle("Barra de búsqueda")
        ChoiceRow("Posición", SearchBarPosition.entries, look.searchBar, { it.label }) { saveLook(look.copy(searchBar = it)) }
        var tap by remember { mutableStateOf(prefs.searchTap) }
        ChoiceRow("Al tocarla abre", SearchTap.entries, tap, { it.label }) { tap = it; prefs.searchTap = it }
        Hint("La de Nono busca apps, carpetas y accesos, calcula y convierte unidades. El micrófono siempre abre Google.")

        SectionTitle("Pantallas")
        ChoiceRow("Efecto al cambiar de pantalla", PageEffect.entries, look.effect, { it.label }) { saveLook(look.copy(effect = it)) }
        ChoiceRow("Indicador de páginas", PageIndicatorStyle.entries, look.indicator, { it.label }) { saveLook(look.copy(indicator = it)) }
        SwitchSetting("Parallax del fondo de pantalla", look.parallax, "El fondo se mueve un poco al cambiar de pantalla (si tu fondo es más ancho que la pantalla)") {
            saveLook(look.copy(parallax = it))
        }

        SectionTitle("Widgets")
        SliderSetting("Esquinas redondeadas", look.widgetRadius, 0..32, step = 2, suffix = " dp") { saveLook(look.copy(widgetRadius = it)) }

        SectionTitle("General")
        SwitchSetting("Agregar apps nuevas al escritorio", newApps, "Las apps que instales aparecen solas en el primer espacio libre") {
            newApps = it; prefs.addNewApps = it
        }
        SwitchSetting("Permitir rotación", rotation, "Girar la pantalla de inicio al poner el teléfono horizontal") {
            rotation = it; prefs.allowRotation = it
        }
    }
}

/** Fila de opciones para elegir una (chips que se desplazan). */
@Composable
private fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onPick(o) }, label = { Text(label(o)) }) }
    }
}

// =====================================================================
//  Íconos (forma, pack, temáticos)
// =====================================================================

@Composable
private fun IconsPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var shape by remember { mutableStateOf(prefs.iconShape) }
    var iconPack by remember { mutableStateOf(prefs.iconPack) }
    var themed by remember { mutableStateOf(prefs.themedIcons) }
    var choosingPack by remember { mutableStateOf(false) }
    var confirmIconReset by remember { mutableStateOf(false) }
    val packs by produceState<List<IconPack>>(emptyList()) {
        value = withContext(Dispatchers.IO) { IconPackManager.installed(context) }
    }
    val icons = rememberPreviewIcons(shape)
    val grid = remember { prefs.gridSpec }
    val home = remember { prefs.appearance(UserPrefs.HOME) }

    PageScaffold(
        Page.ICONS.title, onBack,
        preview = {
            PhoneFrame(widthFraction = 0.42f, transparent = true) {
                HomePreview(grid, home, prefs.glanceStyle, prefs.showClock, prefs.weatherEnabled, icons, shape)
            }
        },
    ) {
        SectionTitle("Forma")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconShape.entries.forEach { s ->
                ShapeSample(s, selected = shape == s) { shape = s; prefs.iconShape = s }
            }
        }
        Hint("Se aplica a todos los íconos (escritorio, dock, cajón y carpetas). Los íconos de packs mantienen su propio diseño.")

        SectionTitle("Estilo")
        NavItem(
            "Pack de íconos",
            packs.firstOrNull { it.packageName == iconPack }?.label ?: if (iconPack == null) "Ninguno (originales)" else "Pack no encontrado",
            Icons.Filled.Style,
        ) { choosingPack = true }
        SwitchSetting(
            "Íconos temáticos",
            themed && ThemedIcons.supported,
            if (ThemedIcons.supported) "Como en Pixel: toman los colores de tu fondo. Solo apps compatibles"
            else "Necesita Android 13 o superior",
        ) {
            if (ThemedIcons.supported) { themed = it; prefs.themedIcons = it }
        }
        NavItem("Restablecer íconos elegidos a mano", "Los que cambiaste app por app (pack o galería)", Icons.Filled.RestartAlt) {
            confirmIconReset = true
        }
    }

    if (choosingPack) {
        AlertDialog(
            onDismissRequest = { choosingPack = false },
            title = { Text("Pack de íconos") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PackRow("Ninguno (originales)", null, iconPack == null) {
                        iconPack = null; prefs.iconPack = null; choosingPack = false
                    }
                    packs.forEach { p ->
                        PackRow(p.label, p, iconPack == p.packageName) {
                            iconPack = p.packageName; prefs.iconPack = p.packageName; choosingPack = false
                        }
                    }
                    if (packs.isEmpty()) {
                        Text(
                            "No encontré packs instalados. Busca \"icon pack\" en Play Store.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingPack = false }) { Text("Cerrar") } },
        )
    }
    if (confirmIconReset) {
        ConfirmDialog(
            "¿Restablecer íconos?",
            "Las apps a las que les cambiaste el ícono vuelven al pack general, al tema o al original.",
            onConfirm = { prefs.clearIconOverrides(); confirmIconReset = false },
            onDismiss = { confirmIconReset = false },
        )
    }
}

// =====================================================================
//  Cajón de apps (con vista previa)
// =====================================================================

@Composable
private fun DrawerPage(prefs: UserPrefs, onBack: () -> Unit, open: (Page) -> Unit) {
    var cols by remember { mutableIntStateOf(prefs.drawerColumns) }
    var drawer by remember { mutableStateOf(prefs.appearance(UserPrefs.DRAWER)) }
    var autoFolders by remember { mutableStateOf(prefs.autoFolders) }
    var suggestions by remember { mutableStateOf(prefs.showSuggestions) }
    val icons = rememberPreviewIcons(remember { prefs.iconShape })

    PageScaffold(
        Page.DRAWER.title, onBack,
        preview = {
            PhoneFrame(widthFraction = 0.42f, transparent = false) { DrawerPreview(cols, drawer, icons) }
        },
    ) {
        SectionTitle("Distribución")
        SliderSetting("Columnas", cols, LauncherConfig.DRAWER_COLUMNS_RANGE) { cols = it; prefs.drawerColumns = it }
        var opts by remember { mutableStateOf(prefs.drawerOptions) }
        fun saveOpts(o: DrawerOptions) { opts = o; prefs.drawerOptions = o }
        ChoiceRow("Diseño", DrawerLayout.entries, opts.layout, { it.label }) { saveOpts(opts.copy(layout = it)) }
        if (opts.layout == DrawerLayout.VERTICAL) {
            SwitchSetting("Barra A–Z", opts.azBar, "Letras al costado para saltar rápido") { saveOpts(opts.copy(azBar = it)) }
        }
        SwitchSetting("Categorías a la vista", opts.showChips, "Si lo apagas, quedan en el menú ⋮ del cajón (como Pixel)") { saveOpts(opts.copy(showChips = it)) }
        if (opts.showChips) SwitchSetting("Categorías como pestañas", opts.filtersAsTabs, "En vez de chips") { saveOpts(opts.copy(filtersAsTabs = it)) }
        SwitchSetting("Carpetas primero", opts.foldersFirst, "Si lo apagas, se mezclan por nombre con las apps") { saveOpts(opts.copy(foldersFirst = it)) }
        SwitchSetting("Abrir el teclado", opts.showKeyboard, "Al abrir el cajón, listo para buscar") { saveOpts(opts.copy(showKeyboard = it)) }
        SectionTitle("Organización")
        var jw by remember { mutableStateOf(prefs.jwFolder) }
        SwitchSetting("Carpeta JW", jw, "Sitios oficiales (JW.ORG, Biblioteca en línea, Videos, Hub, Stream, Donaciones) y tus apps JW y de estudio") {
            jw = it; prefs.jwFolder = it
        }
        SwitchSetting("Carpetas automáticas por marca", autoFolders, "Google, Microsoft, Motorola y Meta") {
            autoFolders = it; prefs.autoFolders = it
        }
        SwitchSetting("Recientes y más usadas", suggestions, "Arriba del cajón, según lo que abres desde Nono") {
            suggestions = it; prefs.showSuggestions = it
        }
        if (prefs.autoFolderExcluded.isNotEmpty()) {
            NavItem("Devolver apps a las carpetas automáticas", "Las que sacaste a mano vuelven a su carpeta", Icons.Filled.Restore) {
                prefs.autoFolderExcluded = emptySet()
            }
        }
        NavItem("Apps ocultas", "${prefs.hiddenApps.size} ocultas · no salen en el cajón ni en la búsqueda", Icons.Filled.VisibilityOff) {
            open(Page.HIDDEN)
        }
        SectionTitle("Íconos del cajón")
        AppearanceSettings(drawer) { drawer = it; prefs.setAppearance(UserPrefs.DRAWER, it) }
    }
}

// =====================================================================
//  Piezas comunes
// =====================================================================

/**
 * Pantalla con barra superior, vista previa fija arriba (opcional) y opciones que se desplazan.
 * Alrededor de la vista previa se pinta el fondo; dentro queda transparente para ver tu fondo de pantalla.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    preview: (@Composable () -> Unit)?,
    content: @Composable () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = surface),
        )
        if (preview != null) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).fillMaxHeight().background(surface))
                preview()
                Box(Modifier.weight(1f).fillMaxHeight().background(surface))
            }
            Spacer(Modifier.fillMaxWidth().height(12.dp).background(surface))
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(surface)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) { content() }
    }
}

@Composable
private fun NavItem(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun WarningItem(title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun ConfirmDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Restablecer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Tamaño de íconos y texto, nombres, sombra y líneas. */
@Composable
private fun AppearanceSettings(a: Appearance, onChange: (Appearance) -> Unit) {
    SliderSetting("Tamaño de íconos", a.iconSize, LauncherConfig.ICON_SIZE_RANGE, step = 2, suffix = " dp") {
        onChange(a.copy(iconSize = it))
    }
    SwitchSetting("Mostrar nombres", a.showLabels) { onChange(a.copy(showLabels = it)) }
    if (a.showLabels) {
        SliderSetting("Tamaño del texto", a.labelSize, LauncherConfig.LABEL_SIZE_RANGE, suffix = " sp") {
            onChange(a.copy(labelSize = it))
        }
        SwitchSetting("Texto con sombra", a.shadow) { onChange(a.copy(shadow = it)) }
        SwitchSetting("Nombres en dos líneas", a.twoLines, "Para nombres largos") { onChange(a.copy(twoLines = it)) }
    }
}

@Composable
private fun SliderSetting(
    title: String,
    value: Int,
    range: IntRange,
    step: Int = 1,
    suffix: String = "",
    onChange: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text("$value$suffix", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { v ->
                val snapped = (range.first + ((v - range.first) / step).roundToInt() * step).coerceIn(range)
                if (snapped != value) onChange(snapped)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        )
    }
}

@Composable
private fun SwitchSetting(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
private fun PackRow(label: String, pack: IconPack?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        pack?.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(32.dp).padding(end = 8.dp)) }
        Text(label)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

private fun updateText(state: UpdateState): String = when (state) {
    UpdateState.Idle -> "Toca para revisar si hay una versión nueva"
    UpdateState.Checking -> "Buscando…"
    UpdateState.UpToDate -> "Tienes la última versión ✓"
    is UpdateState.Downloading -> "Descargando ${state.release.name}: ${(state.progress * 100).toInt()} %"
    is UpdateState.Installing -> "Instalando ${state.release.name}…"
    is UpdateState.NeedsPermission -> "Hay una versión nueva (${state.release.name}). Falta el permiso de instalar"
    is UpdateState.Error -> "No se pudo: ${state.message}"
}

// =====================================================================
//  Copia de seguridad y restaurar
// =====================================================================

/** Reinicia Nono para que cargue la configuración nueva. */
private fun restartNono(context: android.content.Context) {
    context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
        context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }
    Runtime.getRuntime().exit(0)
}

@Composable
private fun BackupPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var folder by remember { mutableStateOf(prefs.autoBackupFolder) }
    var last by remember { mutableStateOf(prefs.lastAutoBackup) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            status = if (cl.nono.launcher.data.BackupManager.writeTo(context, uri)) "Copia guardada ✓" else "No se pudo guardar la copia"
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = cl.nono.launcher.data.BackupManager.readFrom(context, uri)
            if (text == null) status = "No se pudo leer el archivo" else pendingRestore = text
        }
    }
    val chooseFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            prefs.autoBackupFolder = uri.toString()
            folder = uri.toString()
            scope.launch {
                val ok = cl.nono.launcher.data.BackupManager.autoBackupIfDue(context, prefs, force = true)
                last = prefs.lastAutoBackup
                status = if (ok) "Copia semanal activada. Ya se hizo la primera ✓" else "No se pudo escribir en esa carpeta"
            }
        }
    }

    PageScaffold(Page.BACKUP.title, onBack, preview = null) {
        status?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
        SectionTitle("Copia manual")
        NavItem("Crear copia de seguridad", "Guarda un archivo con toda tu configuración", Icons.Filled.Save) {
            create.launch(cl.nono.launcher.data.BackupManager.fileName())
        }
        NavItem("Compartir copia", "Envíala por WhatsApp, correo o guárdala en Drive", Icons.Default.Share) {
            val file = cl.nono.launcher.data.BackupManager.shareFile(context)
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("application/json")
                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(android.content.Intent.createChooser(send, "Compartir copia de Nono"))
        }
        NavItem("Restaurar copia", "Elige un archivo de copia; reemplaza la configuración actual", Icons.Filled.SettingsBackupRestore) {
            pick.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
        }

        SectionTitle("Copia automática semanal")
        if (folder == null) {
            NavItem("Activar copia semanal", "Elige una carpeta (Descargas, Drive…). Se guardan las últimas 4", Icons.Filled.EventRepeat) {
                chooseFolder.launch(null)
            }
        } else {
            val name = remember(folder) {
                runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, android.net.Uri.parse(folder))?.name }.getOrNull()
            }
            val date = if (last > 0) java.text.SimpleDateFormat("d 'de' MMMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(last)) else "nunca"
            ListItem(
                headlineContent = { Text("Carpeta: ${name ?: "elegida"}") },
                supportingContent = { Text("Última copia: $date") },
                leadingContent = { Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.primary) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            NavItem("Hacer una copia ahora", null, Icons.Filled.Backup) {
                scope.launch {
                    val ok = cl.nono.launcher.data.BackupManager.autoBackupIfDue(context, prefs, force = true)
                    last = prefs.lastAutoBackup
                    status = if (ok) "Copia guardada ✓" else "No se pudo escribir en la carpeta"
                }
            }
            NavItem("Cambiar carpeta", null, Icons.Filled.FolderOpen) { chooseFolder.launch(null) }
            NavItem("Desactivar copia semanal", null, Icons.Default.Close) {
                prefs.autoBackupFolder = null
                folder = null
            }
        }
        Hint("La copia incluye escritorio, dock, carpetas, nombres, categorías, íconos (también los de galería) y todos los ajustes. Los widgets no se pueden copiar: hay que volver a agregarlos.")

        SectionTitle("Empezar de cero")
        WarningItem("Restablecer todo", "Borra tu configuración y deja Nono como recién instalado") { confirmReset = true }
    }

    pendingRestore?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("¿Restaurar esta copia?") },
            text = { Text("Se reemplaza tu configuración actual por la de la copia. Nono se va a reiniciar.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    runCatching { cl.nono.launcher.data.BackupManager.restore(context, json) }
                        .onSuccess { restartNono(context) }
                        .onFailure { status = it.message ?: "No se pudo restaurar" }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancelar") } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("¿Restablecer todo?") },
            text = { Text("Se borran tu escritorio, carpetas, nombres, íconos y ajustes. Te recomiendo crear una copia antes. Nono se va a reiniciar.") },
            confirmButton = {
                TextButton(onClick = {
                    cl.nono.launcher.data.BackupManager.reset(context)
                    restartNono(context)
                }) { Text("Restablecer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }
}

// =====================================================================
//  Apps ocultas
// =====================================================================

@Composable
private fun HiddenAppsPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var hidden by remember { mutableStateOf(prefs.hiddenApps) }
    val apps by produceState<List<cl.nono.launcher.data.AppInfo>?>(null) {
        value = cl.nono.launcher.data.AppRepository(context, prefs).loadApps().let { list ->
            val labels = prefs.customLabels()
            list.map { it.copy(label = labels[it.key] ?: it.originalLabel) }.sortedBy { it.label.lowercase() }
        }
    }
    PageScaffold(Page.HIDDEN.title, onBack, preview = null) {
        Hint("Las apps ocultas no aparecen en el cajón ni en la búsqueda. Si ya estaban en el escritorio, ahí se quedan.")
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator()
            }
        } else {
            // Primero las ocultas
            list.sortedBy { it.key !in hidden }.forEach { app ->
                val isHidden = app.key in hidden
                ListItem(
                    headlineContent = { Text(app.label + if (app.isWork) " (trabajo)" else "") },
                    leadingContent = { Image(app.icon, null, Modifier.size(36.dp)) },
                    trailingContent = {
                        Switch(checked = isHidden, onCheckedChange = {
                            hidden = if (it) hidden + app.key else hidden - app.key
                            prefs.hiddenApps = hidden
                        })
                    },
                    supportingContent = if (isHidden) ({ Text("Oculta") }) else null,
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }
    }
}

// =====================================================================
//  Menú y globitos (paquete F)
// =====================================================================

@Composable
private fun MenuBadgesPage(prefs: UserPrefs, onBack: () -> Unit, onOpenApps: () -> Unit = {}) {
    var style by remember { mutableStateOf(prefs.menuStyle) }
    var shortcuts by remember { mutableStateOf(prefs.showAppShortcuts) }
    var badge by remember { mutableStateOf(prefs.badgeLook) }
    fun saveBadge(b: BadgeLook) { badge = b; prefs.badgeLook = b }
    PageScaffold(Page.MENU.title, onBack, preview = { BadgePreview(badge, prefs) }) {
        SectionTitle("Menú al mantener presionado")
        SwitchSetting("Atajos de la app", shortcuts, "Por ejemplo \"Nuevo chat\". Con el + lo pones en el escritorio") {
            shortcuts = it; prefs.showAppShortcuts = it
        }
        ChoiceRow("Estilo de las opciones", MenuStyle.entries, style, { it.label }) { style = it; prefs.menuStyle = it }
        SectionTitle("Globitos de notificaciones")
        NavItem(
            "Apps con globito",
            "Mensajería, llamadas, correo, calendario y tareas. Toca para sumar o quitar apps",
            Icons.Default.Notifications,
        ) { onOpenApps() }
        ChoiceRow("Tipo", BadgeKind.entries, badge.kind, { it.label }) { saveBadge(badge.copy(kind = it)) }
        ChoiceRow("Esquina", BadgeCorner.entries, badge.corner, { it.label }) { saveBadge(badge.copy(corner = it)) }
        ChoiceRow("Tamaño", BadgeSize.entries, badge.size, { it.label }) { saveBadge(badge.copy(size = it)) }
        ChoiceRow("Color", BadgeColor.entries, badge.color, { it.label }) { saveBadge(badge.copy(color = it)) }
        SwitchSetting("Borde blanco", badge.outline, "Se ve mejor sobre íconos del mismo color") { saveBadge(badge.copy(outline = it)) }
        Hint("Los globitos se activan en Ajustes de Nono › Notificaciones.")
    }
}

@Composable
private fun BadgePreview(look: BadgeLook, prefs: UserPrefs) {
    val icons = rememberPreviewIcons(remember { prefs.iconShape }).map { it.second }
    Row(
        Modifier.padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        icons.take(3).forEachIndexed { i, icon ->
            androidx.compose.runtime.CompositionLocalProvider(cl.nono.launcher.ui.LocalBadgeLook provides look) {
                Box {
                    Image(icon, null, Modifier.size(52.dp))
                    BadgeForPreview(listOf(3, 12, 1)[i], 52.dp)
                }
            }
        }
    }
}

// =====================================================================
//  Gestos (paquete G)
// =====================================================================

@Composable
private fun GesturesPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var values by remember { mutableStateOf(Gesture.entries.associateWith { prefs.gesture(it) }) }
    var choosingFor by remember { mutableStateOf<Gesture?>(null) }
    var appFor by remember { mutableStateOf<Gesture?>(null) }
    val apps by produceState<List<cl.nono.launcher.data.AppInfo>?>(null) {
        value = cl.nono.launcher.data.AppRepository(context, prefs).loadApps().let { list ->
            val labels = prefs.customLabels()
            list.map { it.copy(label = labels[it.key] ?: it.originalLabel) }.sortedBy { it.label.lowercase() }
        }
    }
    fun set(g: Gesture, v: String) {
        prefs.setGesture(g, v)
        values = values + (g to v)
        val (a, _) = GestureAction.parse(v)
        if (a.needsAccessibility && !NonoAccessibilityService.isEnabled(context)) SystemActions.askForAccessibility(context)
    }
    fun describe(v: String): String {
        val (a, key) = GestureAction.parse(v)
        return if (a == GestureAction.APP) "Abrir " + (apps?.firstOrNull { it.key == key }?.label ?: "una app") else a.label
    }

    PageScaffold(Page.GESTURES.title, onBack, preview = null) {
        Hint("Los gestos funcionan en el escritorio, en un espacio sin íconos.")
        Gesture.entries.forEach { g ->
            ListItem(
                headlineContent = { Text(g.label) },
                supportingContent = { Text(describe(values[g] ?: g.novaDefault)) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { choosingFor = g },
            )
        }
        SectionTitle("Accesibilidad")
        val on = remember { NonoAccessibilityService.isEnabled(context) }
        NavItem(
            if (on) "Servicio de gestos activo" else "Servicio de gestos apagado",
            "Solo se usa para \"Apagar la pantalla\" y \"Apps recientes\". Nono no lee tu pantalla.",
            Icons.Default.Settings,
        ) { SystemActions.askForAccessibility(context) }
        NavItem("Volver a los gestos de Nova", "Deja todos los gestos como vienen", Icons.Filled.RestartAlt) {
            Gesture.entries.forEach { prefs.setGesture(it, it.novaDefault) }
            values = Gesture.entries.associateWith { it.novaDefault }
        }
    }

    choosingFor?.let { g ->
        AlertDialog(
            onDismissRequest = { choosingFor = null },
            title = { Text(g.label) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    GestureAction.entries.forEach { a ->
                        val current = GestureAction.parse(values[g]).first == a
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                choosingFor = null
                                if (a == GestureAction.APP) appFor = g else set(g, a.name)
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(selected = current, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(a.label + if (a.needsAccessibility) " ♿" else "")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingFor = null }) { Text("Cerrar") } },
        )
    }

    appFor?.let { g ->
        AlertDialog(
            onDismissRequest = { appFor = null },
            title = { Text("Elige una app") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (apps ?: emptyList()).forEach { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable { appFor = null; set(g, "APP:" + app.key) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(app.icon, null, Modifier.size(32.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { appFor = null }) { Text("Cancelar") } },
        )
    }
}

// =====================================================================
//  Carpetas (paquete I)
// =====================================================================

@Composable
private fun FoldersPage(prefs: UserPrefs, onBack: () -> Unit) {
    var look by remember { mutableStateOf(prefs.folderLook) }
    fun save(l: FolderLook) { look = l; prefs.folderLook = l }
    PageScaffold(Page.FOLDERS.title, onBack, preview = null) {
        SectionTitle("Al tocar una carpeta")
        ChoiceRow("Comportamiento", FolderMode.entries, look.mode, { it.label }) { save(look.copy(mode = it)) }
        if (look.mode == FolderMode.COVER) Hint("Toca para abrir la primera app. Desliza hacia arriba sobre la carpeta para ver las demás.")
        SectionTitle("Ícono de la carpeta")
        ChoiceRow("Estilo", FolderIconStyle.entries, look.iconStyle, { it.label }) { save(look.copy(iconStyle = it)) }
        SectionTitle("Ventana de la carpeta")
        ChoiceRow("Fondo", FolderBackground.entries, look.background, { it.label }) { save(look.copy(background = it)) }
        SliderSetting("Esquinas", look.radius, 0..40, step = 4, suffix = " dp") { save(look.copy(radius = it)) }
        SliderSetting("Columnas", look.columns, 3..6) { save(look.copy(columns = it)) }
        SwitchSetting("Mostrar el nombre", look.showName) { save(look.copy(showName = it)) }
    }
}

// =====================================================================
//  Accesos directos (sitios web y ajustes)
// =====================================================================

@Composable
private fun LinksPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val linkStore = remember { cl.nono.launcher.data.CustomLinkStore(context) }
    val layout = remember { cl.nono.launcher.data.HomeLayoutStore(context) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var links by remember { mutableStateOf(linkStore.all()) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<cl.nono.launcher.data.CustomLink?>(null) }

    fun add(link: cl.nono.launcher.data.CustomLink) {
        linkStore.add(link)
        layout.addPendingPin(link.key)    // al volver al escritorio aparece en un espacio libre
        links = linkStore.all()
        android.widget.Toast.makeText(context, "\"${link.label}\" se agregará al escritorio", android.widget.Toast.LENGTH_SHORT).show()
    }

    PageScaffold(Page.LINKS.title, onBack, preview = null) {
        Hint("Accesos a sitios web y a ajustes del teléfono. Al crear uno, aparece en el primer espacio libre del escritorio.")
        NavItem("Agregar acceso directo", "Sitio web o ajuste del teléfono", Icons.Default.Add) { adding = true }
        if (links.isNotEmpty()) SectionTitle("Tus accesos directos")
        links.forEach { link ->
            val icon = remember(link.id) { link.iconPng?.let { cl.nono.launcher.data.LinkIcons.fromBase64(it)?.asImageBitmap() } }
            ListItem(
                headlineContent = { Text(link.label) },
                supportingContent = {
                    Text(
                        if (link.kind == cl.nono.launcher.data.CustomLink.Kind.WEB) link.target.removePrefix("https://").removePrefix("http://")
                        else "Ajuste del teléfono",
                        maxLines = 1,
                    )
                },
                leadingContent = { icon?.let { Image(it, null, Modifier.size(36.dp)) } },
                trailingContent = {
                    Row {
                        IconButton(onClick = {
                            layout.addPendingPin(link.key)
                            android.widget.Toast.makeText(context, "Se pondrá en el escritorio si no está", android.widget.Toast.LENGTH_SHORT).show()
                        }) { Icon(Icons.Default.Home, contentDescription = "Poner en el escritorio") }
                        IconButton(onClick = { deleting = link }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar") }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }

    if (adding) {
        cl.nono.launcher.ui.AddLinkDialog(
            onCreateWeb = { label, url, done ->
                scope.launch { add(cl.nono.launcher.data.LinkFactory.web(label, url)); done() }
            },
            onCreateSetting = { add(cl.nono.launcher.data.LinkFactory.setting(it)) },
            onDismiss = { adding = false },
        )
    }
    deleting?.let { link ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Eliminar \"${link.label}\"?") },
            text = { Text("Se quita del escritorio y de las carpetas.") },
            confirmButton = { TextButton(onClick = { linkStore.remove(link.id); links = linkStore.all(); deleting = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

// =====================================================================
//  Apps con globito
// =====================================================================

@Composable
private fun BadgeAppsPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(prefs.badgeForcedOn) }
    var off by remember { mutableStateOf(prefs.badgeForcedOff) }
    var query by remember { mutableStateOf("") }
    // Una fila por app (si está en ambos perfiles, una sola: el ajuste es por app)
    val apps by produceState<List<cl.nono.launcher.data.AppInfo>?>(null) {
        value = cl.nono.launcher.data.AppRepository(context, prefs).loadApps().let { list ->
            val labels = prefs.customLabels()
            val cats = prefs.categoryOverrides()
            list.filter { !it.isWork || list.none { p -> !p.isWork && p.packageName == it.packageName } }
                .distinctBy { it.packageName }
                .map { it.copy(label = labels[it.key] ?: it.originalLabel, category = cats[it.key] ?: it.autoCategory) }
                .sortedBy { it.label.lowercase() }
        }
    }
    fun isOn(a: cl.nono.launcher.data.AppInfo) =
        cl.nono.launcher.badges.BadgeFilter.allowed(a.packageName, a.category, on, off)
    fun set(a: cl.nono.launcher.data.AppInfo, value: Boolean) {
        val auto = cl.nono.launcher.badges.BadgeFilter.allowedByDefault(a.packageName, a.category)
        on = if (value && !auto) on + a.packageName else on - a.packageName
        off = if (!value && auto) off + a.packageName else off - a.packageName
        prefs.badgeForcedOn = on
        prefs.badgeForcedOff = off
    }

    PageScaffold(Page.BADGE_APPS.title, onBack, preview = null) {
        Hint("Por defecto llevan globito las apps de mensajería, llamadas, SMS, correo, calendario y tareas. Los avisos de promociones, recomendaciones, música y descargas nunca cuentan.")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text("Buscar app") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (on.isNotEmpty() || off.isNotEmpty()) {
            NavItem("Volver a lo automático", "Borra los cambios que hiciste app por app", Icons.Filled.RestartAlt) {
                on = emptySet(); off = emptySet()
                prefs.badgeForcedOn = on; prefs.badgeForcedOff = off
            }
        }
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator()
            }
        } else {
            val q = query.trim().lowercase()
            val shown = list.filter { q.isEmpty() || it.label.lowercase().contains(q) }
            val (withBadge, without) = shown.partition { isOn(it) }
            listOf("Con globito (${withBadge.size})" to withBadge, "Sin globito (${without.size})" to without).forEach { (title, group) ->
                if (group.isEmpty()) return@forEach
                SectionTitle(title)
                group.forEach { app ->
                    val manual = app.packageName in on || app.packageName in off
                    ListItem(
                        headlineContent = { Text(app.label) },
                        supportingContent = { Text(app.category + if (manual) " · elegido por ti" else " · automático") },
                        leadingContent = { Image(app.icon, null, Modifier.size(36.dp)) },
                        trailingContent = { Switch(checked = isOn(app), onCheckedChange = { set(app, it) }) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        }
    }
}

// =====================================================================
//  Fondos de Nono
// =====================================================================

private sealed interface WallChoice {
    data class Online(val w: cl.nono.launcher.wallpapers.OnlineWallpaper) : WallChoice
    data class Nono(val spec: cl.nono.launcher.wallpapers.GeneratedWallpapers.Spec) : WallChoice
}

@Composable
private fun WallpapersPage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(0) }
    var chosen by remember { mutableStateOf<WallChoice?>(null) }
    val (sw, sh) = remember { cl.nono.launcher.wallpapers.WallpaperApplier.screenSize(context) }

    // Fotos y espacio: se cargan por páginas
    val photos = remember { androidx.compose.runtime.mutableStateListOf<cl.nono.launcher.wallpapers.OnlineWallpaper>() }
    val space = remember { androidx.compose.runtime.mutableStateListOf<cl.nono.launcher.wallpapers.OnlineWallpaper>() }
    var photoPage by remember { mutableStateOf((1..25).random()) }
    var spaceTopic by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var nonoBatch by remember { mutableStateOf(0) }

    fun loadMore() {
        if (loading) return
        loading = true; error = null
        scope.launch {
            runCatching {
                if (tab == 0) { photos += cl.nono.launcher.wallpapers.OnlineWallpapers.photos(photoPage, sw, sh); photoPage = photoPage % 33 + 1 }
                else if (tab == 1) {
                    val topics = cl.nono.launcher.wallpapers.OnlineWallpapers.spaceTopics
                    space += cl.nono.launcher.wallpapers.OnlineWallpapers.space(topics[spaceTopic % topics.size], 1 + spaceTopic / topics.size)
                    spaceTopic++
                }
            }.onFailure { error = "No se pudo cargar. Revisa tu conexión a internet." }
            loading = false
        }
    }
    LaunchedEffect(tab) { if ((tab == 0 && photos.isEmpty()) || (tab == 1 && space.isEmpty())) loadMore() }
    DisposableEffect(Unit) { onDispose { cl.nono.launcher.wallpapers.OnlineWallpapers.freeMemory() } }

    PageScaffold(Page.WALLPAPERS.title, onBack, preview = null) {
        // ----- Fondo del día -----
        var daily by remember { mutableStateOf(prefs.dailyWallpaper) }
        SwitchSetting("Fondo del día", daily, "Cambia el fondo cada mañana, la primera vez que vuelves al inicio") {
            daily = it; prefs.dailyWallpaper = it
        }
        if (daily) {
            var src by remember { mutableStateOf(prefs.dailyWallpaperSource) }
            ChoiceRow("De dónde", cl.nono.launcher.wallpapers.DailySource.entries, src, { it.label }) { src = it; prefs.dailyWallpaperSource = it }
            var target by remember { mutableStateOf(prefs.dailyWallpaperTarget) }
            ChoiceRow("Dónde se pone", cl.nono.launcher.wallpapers.WallpaperTarget.entries, target, { it.label }) { target = it; prefs.dailyWallpaperTarget = it }
            if (src != cl.nono.launcher.wallpapers.DailySource.NONO) {
                var wifi by remember { mutableStateOf(prefs.dailyWallpaperWifiOnly) }
                SwitchSetting("Solo con Wi-Fi", wifi, "Para no gastar datos móviles (una foto pesa 1–5 MB)") { wifi = it; prefs.dailyWallpaperWifiOnly = it }
            }
        }

        // ----- Galería -----
        SectionTitle("Elegir un fondo")
        androidx.compose.material3.TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            listOf("Fotos", "Espacio", "Creados por Nono").forEachIndexed { i, t ->
                androidx.compose.material3.Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        Spacer(Modifier.height(8.dp))
        val license = when (tab) {
            0 -> cl.nono.launcher.wallpapers.OnlineWallpaper.Source.PHOTOS.license
            1 -> cl.nono.launcher.wallpapers.OnlineWallpaper.Source.SPACE.license
            else -> "Dibujados en tu teléfono: sin internet y sin derechos de nadie. La primera paleta usa tus colores."
        }
        Hint(license)

        val tiles: List<WallChoice> = when (tab) {
            0 -> photos.map { WallChoice.Online(it) }
            1 -> space.map { WallChoice.Online(it) }
            else -> (0..nonoBatch).flatMap { cl.nono.launcher.wallpapers.GeneratedWallpapers.catalog(context, it) }.map { WallChoice.Nono(it) }
        }
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    Box(
                        Modifier.weight(1f).aspectRatio(9f / 19f).padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { chosen = t },
                    ) { WallThumb(t) }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        error?.let { Hint(it) }
        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            if (loading) androidx.compose.material3.CircularProgressIndicator()
            else androidx.compose.material3.OutlinedButton(onClick = { if (tab == 2) nonoBatch++ else loadMore() }) {
                Text(if (tab == 2) "Crear más" else "Cargar más")
            }
        }
        NavItem("Otros fondos del teléfono", "Abre el selector de fondos de Android", Icons.Filled.Wallpaper) { LauncherIntents.wallpaper(context) }
    }

    chosen?.let { c -> WallPreviewDialog(c, onDismiss = { chosen = null }) }
}

@Composable
private fun WallThumb(t: WallChoice) {
    val context = LocalContext.current
    val img by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        (t as? WallChoice.Online)?.let { cl.nono.launcher.wallpapers.OnlineWallpapers.cachedThumb(it.w.thumbUrl) }, t,
    ) {
        if (value != null) return@produceState
        value = when (t) {
            is WallChoice.Online -> cl.nono.launcher.wallpapers.OnlineWallpapers.thumb(t.w.thumbUrl)
            is WallChoice.Nono -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                cl.nono.launcher.wallpapers.GeneratedWallpapers.render(context, t.spec, 180, 380).asImageBitmap()
            }
        }
    }
    img?.let { Image(it, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
}

@Composable
private fun WallPreviewDialog(c: WallChoice, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val (sw, sh) = remember { cl.nono.launcher.wallpapers.WallpaperApplier.screenSize(context) }
    var full by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var askWhere by remember { mutableStateOf(false) }
    LaunchedEffect(c) {
        full = runCatching {
            when (c) {
                is WallChoice.Online -> cl.nono.launcher.wallpapers.OnlineWallpapers.full(c.w.fullUrl, sh)
                is WallChoice.Nono -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    cl.nono.launcher.wallpapers.GeneratedWallpapers.render(context, c.spec, sw, sh)
                }
            }
        }.getOrNull()
        failed = full == null
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val bmp = full
            if (bmp != null) {
                val ib = remember(bmp) { bmp.asImageBitmap() }
                Image(ib, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else if (!failed) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            } else {
                Text("No se pudo bajar la imagen", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            // Créditos
            Column(
                Modifier.align(Alignment.TopStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f))
                    .statusBarsPadding().padding(16.dp),
            ) {
                when (c) {
                    is WallChoice.Online -> {
                        Text(c.w.title, color = Color.White, maxLines = 2, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(c.w.credit, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    is WallChoice.Nono -> {
                        Text(c.spec.style.label + " · " + cl.nono.launcher.wallpapers.GeneratedWallpapers.paletteName(c.spec.palette, context), color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text("Creado por Nono", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                androidx.compose.material3.OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cerrar", color = Color.White) }
                androidx.compose.material3.Button(
                    onClick = { askWhere = true },
                    enabled = bmp != null && !applying,
                    modifier = Modifier.weight(1f),
                ) { Text(if (applying) "Aplicando…" else "Aplicar") }
            }
        }
    }
    if (askWhere) {
        AlertDialog(
            onDismissRequest = { askWhere = false },
            title = { Text("¿Dónde lo pongo?") },
            text = {
                Column {
                    cl.nono.launcher.wallpapers.WallpaperTarget.entries.forEach { t ->
                        Text(
                            t.label,
                            modifier = Modifier.fillMaxWidth().clickable {
                                askWhere = false
                                val bmp = full ?: return@clickable
                                applying = true
                                scope.launch {
                                    val ok = cl.nono.launcher.wallpapers.WallpaperApplier.apply(context, bmp, t)
                                    applying = false
                                    android.widget.Toast.makeText(context, if (ok) "Fondo aplicado" else "No se pudo aplicar el fondo", android.widget.Toast.LENGTH_SHORT).show()
                                    if (ok) onDismiss()
                                }
                            }.padding(vertical = 14.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { askWhere = false }) { Text("Cancelar") } },
        )
    }
}

// =====================================================================
//  Estilo Pixel (por partes)
// =====================================================================

@Composable
private fun PixelStylePage(prefs: UserPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val ps = cl.nono.launcher.data.PixelStyle
    var opts by remember { mutableStateOf(prefs.pixelOptions) }
    var round by remember { mutableStateOf(prefs.iconShape == cl.nono.launcher.icons.IconShape.CIRCLE) }
    var glance by remember { mutableStateOf(!prefs.showClock) }
    var dots by remember { mutableStateOf(prefs.homeLook.indicator == cl.nono.launcher.PageIndicatorStyle.AUTO) }
    var menu by remember { mutableStateOf(prefs.menuStyle == MenuStyle.ICONS) }
    var confirmOff by remember { mutableStateOf(false) }
    fun restart() = (context as? android.app.Activity)?.recreate()
    fun saveOpts(o: cl.nono.launcher.PixelOptions) { ps.ensureBackup(prefs); opts = o; prefs.pixelOptions = o }
    val saved = remember { ps.saved(prefs) }

    PageScaffold(Page.PIXEL.title, onBack, preview = null) {
        Hint("Elige qué partes de Nono se ven como en un Google Pixel. La primera vez que cambias algo, Nono guarda tu estilo actual para que puedas volver.")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.Button(onClick = { ps.apply(prefs); restart() }, modifier = Modifier.weight(1f)) { Text("Activar todo") }
            androidx.compose.material3.OutlinedButton(
                onClick = { confirmOff = true },
                enabled = prefs.pixelStyle,
                modifier = Modifier.weight(1f),
            ) { Text("Volver a mi estilo") }
        }

        SectionTitle("Aspecto")
        SwitchSetting("Letra Google Sans", opts.font, "La tipografía de los Pixel en todo Nono") {
            saveOpts(opts.copy(font = it)); restart()
        }
        SwitchSetting("Íconos redondos", round, "Forma circular, como Pixel") {
            ps.ensureBackup(prefs); round = it
            prefs.iconShape = if (it) cl.nono.launcher.icons.IconShape.CIRCLE else cl.nono.launcher.icons.IconShape.from(saved.optString("shape", "SYSTEM")).let { s -> if (s == cl.nono.launcher.icons.IconShape.CIRCLE) cl.nono.launcher.icons.IconShape.SYSTEM else s }
        }

        SectionTitle("Escritorio")
        SwitchSetting("Barra de búsqueda Pixel", opts.searchBar, "G de Google, micrófono y Lens") { saveOpts(opts.copy(searchBar = it)) }
        SwitchSetting("De un vistazo como Pixel", glance, "Fecha y clima, sin reloj grande") {
            ps.ensureBackup(prefs); glance = it; prefs.showClock = !it
        }
        SwitchSetting("Puntos solo al deslizar", dots, "Los puntos de página aparecen mientras cambias de pantalla") {
            ps.ensureBackup(prefs); dots = it
            prefs.homeLook = prefs.homeLook.copy(
                indicator = if (it) cl.nono.launcher.PageIndicatorStyle.AUTO
                else cl.nono.launcher.PageIndicatorStyle.entries.firstOrNull { e -> e.name == saved.optString("indicator") && e != cl.nono.launcher.PageIndicatorStyle.AUTO }
                    ?: cl.nono.launcher.PageIndicatorStyle.DOTS,
            )
        }
        SwitchSetting("Efecto al abrir el cajón", opts.depth, "El escritorio se aleja un poco, como Pixel") { saveOpts(opts.copy(depth = it)) }

        SectionTitle("Cajón y menús")
        SwitchSetting("Cajón como Pixel", opts.drawer, "Una fila de sugeridas y categorías en el menú ⋮") {
            saveOpts(opts.copy(drawer = it))
            prefs.drawerOptions = prefs.drawerOptions.copy(showChips = !it)
        }
        SwitchSetting("Menú con íconos", menu, "Al mantener presionado, las acciones van como íconos") {
            ps.ensureBackup(prefs); menu = it
            prefs.menuStyle = if (it) MenuStyle.ICONS else MenuStyle.entries.firstOrNull { e -> e.name == saved.optString("menu") && e != MenuStyle.ICONS } ?: MenuStyle.LIST
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("¿Volver a tu estilo?") },
            text = { Text("Se restauran los ajustes que tenías antes del Estilo Pixel (letra, forma de íconos, reloj, barra de búsqueda, cajón, carpetas y menú).") },
            confirmButton = { TextButton(onClick = { confirmOff = false; ps.restore(prefs); restart() }) { Text("Volver") } },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Cancelar") } },
        )
    }
}

// =====================================================================
//  Rendimiento (Android 17 y tu teléfono)
// =====================================================================

@Composable
private fun PerformancePage(prefs: UserPrefs, onBack: () -> Unit) {
    var hz by remember { mutableStateOf(prefs.highRefresh) }
    var hap by remember { mutableStateOf(prefs.haptics) }
    var swap by remember { mutableStateOf(prefs.showSwap) }
    PageScaffold(Page.PERFORMANCE.title, onBack, preview = null) {
        SwitchSetting("Pantalla fluida (120 Hz)", hz, "Usa la frecuencia más alta de tu pantalla mientras Nono está a la vista. Gasta un poco más de batería") {
            hz = it; prefs.highRefresh = it
        }
        SwitchSetting("Vibraciones como Pixel", hap, "Toques suaves al cambiar de pantalla, abrir el cajón, soltar íconos y volver atrás") {
            hap = it; prefs.haptics = it
        }
        SwitchSetting("Mostrar RAM Boost", swap, "En el indicador de RAM: cuánta memoria virtual del almacenamiento se está usando") {
            swap = it; prefs.showSwap = it
        }
        Hint("Nono está hecho para Android 17: menos tirones al animar, vista previa al volver atrás y menos memoria (APK compacto con R8).")
    }
}
