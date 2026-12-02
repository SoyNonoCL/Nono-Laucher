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
    var confirmReset by remember { mutableStateOf(false) }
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
