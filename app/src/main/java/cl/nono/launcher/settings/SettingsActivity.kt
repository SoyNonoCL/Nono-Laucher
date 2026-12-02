package cl.nono.launcher.settings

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

/** "Ajustes de Nono": menú principal con submenús (Escritorio, Íconos, Cajón). */
class SettingsActivity : ComponentActivity() {

    /** Sube cada vez que vuelves a esta pantalla (para re-leer permisos). */
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NonoTheme {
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
}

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
        Page.DRAWER -> DrawerPage(prefs, onBack = back)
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

    PageScaffold(Page.MAIN.title, onBack, preview = null) {
        NavItem("Ajustes del teléfono", "Wi-Fi, pantalla, batería, apps y más", Icons.Default.Settings) {
            LauncherIntents.phoneSettings(context)
        }
        SectionTitle("Personalizar")
        NavItem("Escritorio", "Distribución, \"De un vistazo\" con reloj, tamaño de íconos", Icons.Default.Home) { open(Page.HOME) }
        NavItem("Íconos", "Forma, pack de íconos, íconos temáticos", Icons.Default.Face) { open(Page.ICONS) }
        NavItem("Cajón de apps", "Columnas y tamaño de íconos", Icons.AutoMirrored.Filled.List) { open(Page.DRAWER) }
        NavItem("Fondo de pantalla", null, Icons.Default.Star) { LauncherIntents.wallpaper(context) }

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
            leadingContent = { Icon(Icons.Default.Refresh, contentDescription = null) },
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
        NavItem("Ícono de ajustes en el dock", "Vuelve a ponerlo si lo quitaste (necesita un espacio libre)", Icons.Default.Home) {
            prefs.settingsIconAdded = false
            onBack()
        }
        NavItem("Restablecer nombres de apps", "Vuelve todas las apps a su nombre original", Icons.Default.Edit) {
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
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun saveGrid(g: GridSpec) { grid = g; prefs.gridSpec = g }
    fun saveHome(a: Appearance) { home = a; prefs.setAppearance(UserPrefs.HOME, a) }

    PageScaffold(
        Page.HOME.title, onBack,
        preview = {
            PhoneFrame(widthFraction = 0.42f, transparent = true) {
                HomePreview(grid, home, style, clock, weatherOn, icons, shape)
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
            Icons.Default.Face,
        ) { choosingPack = true }
        SwitchSetting(
            "Íconos temáticos",
            themed && ThemedIcons.supported,
            if (ThemedIcons.supported) "Como en Pixel: toman los colores de tu fondo. Solo apps compatibles"
            else "Necesita Android 13 o superior",
        ) {
            if (ThemedIcons.supported) { themed = it; prefs.themedIcons = it }
        }
        NavItem("Restablecer íconos elegidos a mano", "Los que cambiaste app por app (pack o galería)", Icons.Default.Refresh) {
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
private fun DrawerPage(prefs: UserPrefs, onBack: () -> Unit) {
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
        SectionTitle("Organización")
        SwitchSetting("Carpetas automáticas por marca", autoFolders, "Google, Microsoft, Motorola y Meta") {
            autoFolders = it; prefs.autoFolders = it
        }
        SwitchSetting("Recientes y más usadas", suggestions, "Arriba del cajón, según lo que abres desde Nono") {
            suggestions = it; prefs.showSuggestions = it
        }
        if (prefs.autoFolderExcluded.isNotEmpty()) {
            NavItem("Devolver apps a las carpetas automáticas", "Las que sacaste a mano vuelven a su carpeta", Icons.Default.Refresh) {
                prefs.autoFolderExcluded = emptySet()
            }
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
