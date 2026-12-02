package cl.nono.launcher.settings

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.ui.Alignment
import cl.nono.launcher.Appearance
import cl.nono.launcher.GridSpec
import cl.nono.launcher.LauncherConfig
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.nono.launcher.BuildConfig
import cl.nono.launcher.LauncherIntents
import cl.nono.launcher.icons.IconPack
import cl.nono.launcher.icons.IconPackManager
import cl.nono.launcher.icons.ThemedIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import cl.nono.launcher.badges.Badges
import cl.nono.launcher.data.UserPrefs
import cl.nono.launcher.ui.theme.NonoTheme
import cl.nono.launcher.update.UpdateController
import cl.nono.launcher.update.UpdateState
import cl.nono.launcher.weather.WeatherRepository

/** "Ajustes de Nono": se abre manteniendo presionado un espacio vacío del escritorio. */
class SettingsActivity : ComponentActivity() {

    /** Sube cada vez que vuelves a esta pantalla (para re-leer permisos). */
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NonoTheme {
                SettingsScreen(resumeTick = resumeTick, onBack = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(resumeTick: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { UserPrefs(context) }
    var autoUpdate by remember { mutableStateOf(prefs.autoUpdate) }
    var weatherOn by remember { mutableStateOf(prefs.weatherEnabled) }
    var badgesOn by remember { mutableStateOf(prefs.badgesEnabled) }
    var iconPack by remember { mutableStateOf(prefs.iconPack) }
    var themed by remember { mutableStateOf(prefs.themedIcons) }
    var choosingPack by remember { mutableStateOf(false) }
    var confirmIconReset by remember { mutableStateOf(false) }
    val packs by produceState<List<IconPack>>(emptyList()) {
        value = withContext(Dispatchers.IO) { IconPackManager.installed(context) }
    }
    val badgeAccess = remember(resumeTick) { Badges.hasPermission(context) }
    var confirmReset by remember { mutableStateOf(false) }
    var grid by remember { mutableStateOf(prefs.gridSpec) }
    var drawerCols by remember { mutableIntStateOf(prefs.drawerColumns) }
    var home by remember { mutableStateOf(prefs.appearance(UserPrefs.HOME)) }
    var drawer by remember { mutableStateOf(prefs.appearance(UserPrefs.DRAWER)) }
    fun saveGrid(g: GridSpec) { grid = g; prefs.gridSpec = g }
    fun saveHome(a: Appearance) { home = a; prefs.setAppearance(UserPrefs.HOME, a) }
    fun saveDrawer(a: Appearance) { drawer = a; prefs.setAppearance(UserPrefs.DRAWER, a) }
    val canInstall = remember(resumeTick) { context.packageManager.canRequestPackageInstalls() }
    val update by UpdateController.state.collectAsState()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    // Si había una actualización esperando el permiso y ya lo diste, se instala
    LaunchedEffect(canInstall, update) {
        if (canInstall && update is UpdateState.NeedsPermission) UpdateController.installPending(context)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Ajustes de Nono") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            // Acceso directo a los ajustes de Android
            ListItem(
                headlineContent = { Text("Ajustes del teléfono") },
                supportingContent = { Text("Wi-Fi, pantalla, batería, apps y más") },
                leadingContent = {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { LauncherIntents.phoneSettings(context) },
            )

            SectionTitle("Actualizaciones")
            ListItem(
                headlineContent = { Text("Buscar actualizaciones") },
                supportingContent = { Text(updateText(update)) },
                leadingContent = { Icon(Icons.Default.Refresh, contentDescription = null) },
                modifier = Modifier.clickable { UpdateController.check(context, manual = true) },
            )
            ListItem(
                headlineContent = { Text("Actualizar automáticamente") },
                supportingContent = { Text("Revisa cada 3 horas al volver al inicio") },
                trailingContent = {
                    Switch(checked = autoUpdate, onCheckedChange = { autoUpdate = it; prefs.autoUpdate = it })
                },
            )
            if (!canInstall) {
                ListItem(
                    headlineContent = { Text("Permitir instalar actualizaciones") },
                    supportingContent = { Text("Necesario para que Nono se actualice solo. Toca para activarlo") },
                    leadingContent = {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.clickable { LauncherIntents.allowInstallUpdates(context) },
                )
            }

            SectionTitle("Íconos")
            ListItem(
                headlineContent = { Text("Pack de íconos") },
                supportingContent = {
                    Text(packs.firstOrNull { it.packageName == iconPack }?.label ?: if (iconPack == null) "Ninguno (originales)" else "Pack no encontrado")
                },
                leadingContent = { Icon(Icons.Default.Face, contentDescription = null) },
                modifier = Modifier.clickable { choosingPack = true },
            )
            SwitchSetting(
                "Íconos temáticos",
                themed && ThemedIcons.supported,
                if (ThemedIcons.supported) "Como en Pixel: toman los colores de tu fondo. Solo apps compatibles"
                else "Necesita Android 13 o superior",
            ) {
                if (ThemedIcons.supported) { themed = it; prefs.themedIcons = it }
            }
            ListItem(
                headlineContent = { Text("Restablecer íconos elegidos a mano") },
                supportingContent = { Text("Los que cambiaste app por app (pack o galería)") },
                leadingContent = { Icon(Icons.Default.Refresh, contentDescription = null) },
                modifier = Modifier.clickable { confirmIconReset = true },
            )

            SectionTitle("Notificaciones")
            SwitchSetting("Globitos con número", badgesOn, "Muestra cuántas notificaciones tiene cada app") {
                badgesOn = it
                prefs.badgesEnabled = it
                if (it && !badgeAccess) LauncherIntents.notificationAccess(context)
            }
            if (badgesOn && !badgeAccess) {
                ListItem(
                    headlineContent = { Text("Dar acceso a notificaciones") },
                    supportingContent = { Text("Activa \"Nono Launcher\". Solo cuenta cuántas hay, no lee su contenido") },
                    leadingContent = {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.clickable { LauncherIntents.notificationAccess(context) },
                )
            }

            SectionTitle("Distribución del escritorio")
            SliderSetting("Columnas", grid.columns, LauncherConfig.COLUMNS_RANGE) { saveGrid(grid.copy(columns = it)) }
            SliderSetting("Filas", grid.rows, LauncherConfig.ROWS_RANGE) { saveGrid(grid.copy(rows = it)) }
            SliderSetting("Pantallas", grid.pages, LauncherConfig.PAGES_RANGE) { saveGrid(grid.copy(pages = it)) }
            SliderSetting("Íconos en el dock", grid.dockSize, LauncherConfig.DOCK_RANGE) { saveGrid(grid.copy(dockSize = it)) }
            Text(
                "Si achicas la grilla, los íconos que no caben pasan a la primera casilla libre.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            SectionTitle("Íconos del escritorio")
            AppearanceSettings(home, ::saveHome)

            SectionTitle("Cajón de apps")
            SliderSetting("Columnas", drawerCols, LauncherConfig.DRAWER_COLUMNS_RANGE) {
                drawerCols = it
                prefs.drawerColumns = it
            }
            AppearanceSettings(drawer, ::saveDrawer)

            SectionTitle("Pantalla de inicio")
            ListItem(
                headlineContent = { Text("Mostrar clima") },
                supportingContent = { Text("En \"De un vistazo\". Usa tu ubicación aproximada") },
                leadingContent = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                trailingContent = {
                    Switch(checked = weatherOn, onCheckedChange = {
                        weatherOn = it
                        prefs.weatherEnabled = it
                        if (it && !WeatherRepository.hasPermission(context)) {
                            locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    })
                },
            )
            ListItem(
                headlineContent = { Text("Fondo de pantalla") },
                leadingContent = { Icon(Icons.Default.Star, contentDescription = null) },
                modifier = Modifier.clickable { LauncherIntents.wallpaper(context) },
            )
            ListItem(
                headlineContent = { Text("Ícono de ajustes en el dock") },
                supportingContent = { Text("Vuelve a ponerlo si lo quitaste (necesita un espacio libre)") },
                leadingContent = { Icon(Icons.Default.Home, contentDescription = null) },
                modifier = Modifier.clickable {
                    prefs.settingsIconAdded = false
                    onBack()   // al volver al inicio aparece en el dock
                },
            )
            ListItem(
                headlineContent = { Text("Restablecer nombres de apps") },
                supportingContent = { Text("Vuelve todas las apps a su nombre original") },
                leadingContent = { Icon(Icons.Default.Edit, contentDescription = null) },
                modifier = Modifier.clickable { confirmReset = true },
            )

            SectionTitle("Acerca de")
            ListItem(
                headlineContent = { Text("Nono Launcher") },
                supportingContent = { Text("Versión ${BuildConfig.VERSION_NAME}") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
            )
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
        AlertDialog(
            onDismissRequest = { confirmIconReset = false },
            title = { Text("¿Restablecer íconos?") },
            text = { Text("Las apps a las que les cambiaste el ícono vuelven al pack general, al tema o al original.") },
            confirmButton = {
                TextButton(onClick = { prefs.clearIconOverrides(); confirmIconReset = false }) { Text("Restablecer") }
            },
            dismissButton = { TextButton(onClick = { confirmIconReset = false }) { Text("Cancelar") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("¿Restablecer nombres?") },
            text = { Text("Todas las apps que renombraste volverán a su nombre original.") },
            confirmButton = {
                TextButton(onClick = { prefs.clearCustomLabels(); confirmReset = false }) { Text("Restablecer") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                "$value$suffix",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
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
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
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
