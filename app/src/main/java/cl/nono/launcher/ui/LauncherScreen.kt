package cl.nono.launcher.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cl.nono.launcher.LauncherConfig
import cl.nono.launcher.LauncherIntents
import cl.nono.launcher.LauncherViewModel
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.update.UpdateController
import cl.nono.launcher.update.UpdateState

/** Junta el escritorio, el cajón, los diálogos y define los menús. */
@Composable
fun LauncherScreen(viewModel: LauncherViewModel, homePresses: Int) {
    val context = LocalContext.current
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<AppInfo?>(null) }
    val pagerState = rememberPagerState { LauncherConfig.HOME_PAGES }
    val keyboard = LocalSoftwareKeyboardController.current
    val update by UpdateController.state.collectAsState()

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.refreshWeather(force = true) }

    // Íconos de la barra de estado: blancos sobre el fondo; oscuros en el cajón si el tema es claro
    val view = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = drawerOpen && !darkTheme
            isAppearanceLightNavigationBars = drawerOpen && !darkTheme
        }
    }

    fun closeDrawer() {
        keyboard?.hide()
        drawerOpen = false
    }

    fun launch(app: AppInfo) {
        viewModel.launch(app)
        closeDrawer()
    }

    // Botón "Inicio": cierra el cajón o vuelve a la primera pantalla
    LaunchedEffect(homePresses) {
        if (homePresses > 0) {
            if (drawerOpen) closeDrawer() else pagerState.animateScrollToPage(0)
        }
    }

    // Botón "Atrás": en un launcher nunca debe cerrar la app
    BackHandler { closeDrawer() }

    // ----- Menús (mantener presionado) -----
    val rename = { app: AppInfo -> MenuAction("Cambiar nombre", Icons.Default.Edit) { renaming = app } }
    val appInfo = { app: AppInfo -> MenuAction("Info de la app", Icons.Default.Info) { viewModel.openAppInfo(app) } }
    val uninstall = { app: AppInfo -> MenuAction("Desinstalar", Icons.Default.Delete) { viewModel.uninstall(app) } }
    val emptyMenu = remember {
        listOf(
            MenuAction("Fondo de pantalla", Icons.Default.Star) { LauncherIntents.wallpaper(context) },
            MenuAction("Ajustes de Nono", Icons.Default.Settings) { LauncherIntents.nonoSettings(context) },
        )
    }

    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            pages = viewModel.pages,
            dock = viewModel.dock,
            appsByKey = viewModel.appsByKey,
            pagerState = pagerState,
            glance = { modifier ->
                AtAGlance(
                    weather = viewModel.weather,
                    showWeather = viewModel.weatherEnabled,
                    hasPermission = viewModel.hasLocationPermission(),
                    onRequestPermission = { locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                    onDateClick = { LauncherIntents.calendar(context) },
                    onWeatherClick = { LauncherIntents.weather(context) },
                    modifier = modifier,
                )
            },
            onLaunch = ::launch,
            homeMenu = { app, page, index ->
                listOf(
                    rename(app),
                    MenuAction("Quitar del escritorio", Icons.Default.Close) { viewModel.removeFromHome(page, index) },
                    appInfo(app),
                    uninstall(app),
                )
            },
            dockMenu = { app, index ->
                listOf(
                    rename(app),
                    MenuAction("Quitar del dock", Icons.Default.Close) { viewModel.removeFromDock(index) },
                    appInfo(app),
                    uninstall(app),
                )
            },
            emptyMenu = emptyMenu,
            settingsMenu = { index ->
                listOf(
                    MenuAction("Quitar del dock", Icons.Default.Close) { viewModel.removeFromDock(index) },
                )
            },
            onOpenSettings = { LauncherIntents.nonoSettings(context) },
            onOpenDrawer = { drawerOpen = true },
            onSearch = { LauncherIntents.search(context) },
            onVoiceSearch = { LauncherIntents.voiceSearch(context) },
        )

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
        ) {
            AppDrawer(
                apps = viewModel.apps,
                onLaunch = ::launch,
                menuFor = { app ->
                    listOf(
                        MenuAction("Añadir al escritorio", Icons.Default.Add) { viewModel.addToHome(app) },
                        MenuAction("Añadir al dock", Icons.Default.Home) { viewModel.addToDock(app) },
                        rename(app),
                        appInfo(app),
                        uninstall(app),
                    )
                },
                onWebSearch = { q ->
                    LauncherIntents.webSearch(context, q)
                    closeDrawer()
                },
                onClose = ::closeDrawer,
            )
        }

        // Aviso pequeño arriba mientras se actualiza sola
        val progressText = when (val s = update) {
            is UpdateState.Downloading -> "Actualizando Nono… ${(s.progress * 100).toInt()} %"
            is UpdateState.Installing -> "Instalando actualización…"
            else -> null
        }
        AnimatedVisibility(
            visible = progressText != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, tonalElevation = 3.dp) {
                Text(
                    text = progressText.orEmpty(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    renaming?.let { app ->
        RenameDialog(
            app = app,
            onDismiss = { renaming = null },
            onSave = { viewModel.rename(app, it); renaming = null },
            onReset = { viewModel.rename(app, null); renaming = null },
        )
    }

    // Hay versión nueva pero falta el permiso para instalarla
    (update as? UpdateState.NeedsPermission)?.let { pending ->
        AlertDialog(
            onDismissRequest = { UpdateController.dismiss() },
            title = { Text("Hay una versión nueva") },
            text = {
                Text(
                    "${pending.release.name} está disponible. Para que Nono se actualice solo, " +
                        "activa \"Permitir de esta fuente\" en la pantalla que se va a abrir. " +
                        "Es una sola vez.",
                )
            },
            confirmButton = {
                TextButton(onClick = { LauncherIntents.allowInstallUpdates(context) }) { Text("Permitir") }
            },
            dismissButton = {
                TextButton(onClick = { UpdateController.dismiss() }) { Text("Ahora no") }
            },
        )
    }
}
