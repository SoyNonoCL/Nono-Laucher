package cl.nono.launcher.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cl.nono.launcher.LauncherIntents
import cl.nono.launcher.badges.Badges
import cl.nono.launcher.LauncherViewModel
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.DropTarget
import cl.nono.launcher.data.Keys
import cl.nono.launcher.data.Slot
import cl.nono.launcher.ui.drag.DragController
import cl.nono.launcher.ui.drag.dropTarget
import cl.nono.launcher.update.UpdateController
import cl.nono.launcher.update.UpdateState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Junta escritorio, cajón, carpetas, arrastre y diálogos. Define los menús. */
@Composable
fun LauncherScreen(viewModel: LauncherViewModel, homePresses: Int) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<AppInfo?>(null) }
    var openDrawerFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryFor by remember { mutableStateOf<AppInfo?>(null) }
    var iconFor by remember { mutableStateOf<AppInfo?>(null) }
    var galleryFor by remember { mutableStateOf<AppInfo?>(null) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val app = galleryFor
        galleryFor = null
        if (uri != null && app != null) viewModel.setIconFromGallery(app, uri)
    }
    var drawerFolderFor by remember { mutableStateOf<AppInfo?>(null) }
    val grid = viewModel.grid
    val homeStyle = IconStyle.from(viewModel.homeAppearance, onWallpaper = true)
    val drawerStyle = IconStyle.from(viewModel.drawerAppearance, onWallpaper = false)
    val pagerState = rememberPagerState { viewModel.grid.pages }
    val keyboard = LocalSoftwareKeyboardController.current
    val update by UpdateController.state.collectAsState()
    val badgeCounts by Badges.counts.collectAsState()
    var screenWidth by remember { mutableIntStateOf(0) }

    // ----- Arrastrar y soltar -----
    val drag = remember { DragController() }
    drag.onDrop = { key, source, target -> viewModel.drop(key, source, target) }
    /** true mientras arrastras algo que salió del cajón o de una carpeta (se esconden). */
    var overlaysHidden by remember { mutableStateOf(false) }

    // Al soltar, se cierran el cajón/carpeta que estaban escondidos
    LaunchedEffect(drag.isDragging) {
        if (!drag.isDragging && overlaysHidden) {
            overlaysHidden = false
            drawerOpen = false
            openFolderId = null
            openDrawerFolderId = null
        }
    }

    // Si mantienes el ícono en el borde medio segundo, pasa a la pantalla de al lado
    LaunchedEffect(drag.isDragging) {
        val edge = with(density) { 40.dp.toPx() }
        var waited = 0L
        while (drag.isDragging) {
            delay(100)
            val x = drag.position.x
            val dir = when {
                x < edge -> -1
                screenWidth > 0 && x > screenWidth - edge -> 1
                else -> 0
            }
            if (dir == 0) {
                waited = 0
            } else {
                waited += 100
                if (waited >= 500) {
                    val target = (pagerState.currentPage + dir).coerceIn(0, pagerState.pageCount - 1)
                    if (target != pagerState.currentPage) pagerState.animateScrollToPage(target)
                    waited = -300 // pausa antes de pasar otra pantalla
                }
            }
            drag.refresh()
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.refreshWeather(force = true) }

    // Íconos de la barra de estado: blancos sobre el fondo; oscuros en el cajón si el tema es claro
    val view = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    val drawerVisible = drawerOpen && !overlaysHidden
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = drawerVisible && !darkTheme
            isAppearanceLightNavigationBars = drawerVisible && !darkTheme
        }
    }

    fun closeAll() {
        keyboard?.hide()
        drawerOpen = false
        openFolderId = null
        openDrawerFolderId = null
    }

    fun launch(app: AppInfo) {
        viewModel.launch(app)
        closeAll()
    }

    fun tapItem(key: String) {
        when {
            Keys.isSettings(key) -> LauncherIntents.nonoSettings(context)
            Keys.isFolder(key) -> openFolderId = Keys.folderId(key)
            else -> viewModel.appsByKey[key]?.let(::launch)
        }
    }

    // Botón "Inicio": cierra lo abierto o vuelve a la primera pantalla
    LaunchedEffect(homePresses) {
        if (homePresses > 0) {
            if (drawerOpen || openFolderId != null || openDrawerFolderId != null) closeAll()
            else pagerState.animateScrollToPage(0)
        }
    }

    // Botón "Atrás": cierra carpeta/cajón; nunca cierra el launcher
    BackHandler {
        when {
            openFolderId != null -> openFolderId = null
            openDrawerFolderId != null -> openDrawerFolderId = null
            else -> closeAll()
        }
    }

    // ----- Menús (mantener presionado) -----
    val rename = { app: AppInfo -> MenuAction("Cambiar nombre", Icons.Default.Edit) { renaming = app } }
    val changeIcon = { app: AppInfo -> MenuAction("Cambiar ícono", Icons.Default.Face) { iconFor = app } }
    val appInfo = { app: AppInfo -> MenuAction("Info de la app", Icons.Default.Info) { viewModel.openAppInfo(app) } }
    val uninstall = { app: AppInfo -> MenuAction("Desinstalar", Icons.Default.Delete) { viewModel.uninstall(app) } }
    val emptyMenu = remember {
        listOf(
            MenuAction("Fondo de pantalla", Icons.Default.Star) { LauncherIntents.wallpaper(context) },
            MenuAction("Ajustes de Nono", Icons.Default.Settings) { LauncherIntents.nonoSettings(context) },
        )
    }

    fun itemMenu(key: String, slot: Slot): List<MenuAction> {
        val removeLabel = if (slot is Slot.Dock) "Quitar del dock" else "Quitar del escritorio"
        val remove = MenuAction(removeLabel, Icons.Default.Close) { viewModel.removeAt(slot) }
        return when {
            Keys.isSettings(key) -> listOf(remove)
            Keys.isFolder(key) -> listOf(
                MenuAction("Abrir y cambiar nombre", Icons.Default.Edit) { openFolderId = Keys.folderId(key) },
                MenuAction("Eliminar carpeta", Icons.Default.Close) { viewModel.removeAt(slot) },
            )
            else -> viewModel.appsByKey[key]?.let { app ->
                listOf(rename(app),
                        changeIcon(app), remove, appInfo(app), uninstall(app))
            } ?: emptyList()
        }
    }

    CompositionLocalProvider(LocalBadges provides if (viewModel.badgesOn) badgeCounts else emptyMap()) {
    Box(Modifier.fillMaxSize().onSizeChanged { screenWidth = it.width }) {
        HomeScreen(
            pages = viewModel.pages,
            dock = viewModel.dock,
            appsByKey = viewModel.appsByKey,
            folders = viewModel.folders,
            grid = grid,
            style = homeStyle,
            pagerState = pagerState,
            drag = drag,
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
            onTapItem = ::tapItem,
            itemMenu = ::itemMenu,
            emptyMenu = emptyMenu,
            onOpenDrawer = { drawerOpen = true },
            onSearch = { LauncherIntents.search(context) },
            onVoiceSearch = { LauncherIntents.voiceSearch(context) },
        )

        // ----- Cajón de apps -----
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
        ) {
            AppDrawer(
                apps = viewModel.apps,
                folders = viewModel.drawerFolders,
                appsByKey = viewModel.appsByKey,
                columns = viewModel.drawerColumns,
                style = drawerStyle,
                hasWorkProfile = viewModel.hasWorkProfile,
                workPaused = viewModel.workPaused,
                onSetWorkPaused = viewModel::changeWorkPaused,
                onLaunch = ::launch,
                menuFor = { app ->
                    listOf(
                        MenuAction("Añadir al escritorio", Icons.Default.Add) { viewModel.addToHome(app) },
                        MenuAction("Añadir al dock", Icons.Default.Home) { viewModel.addToDock(app) },
                        MenuAction("Agregar a carpeta", Icons.AutoMirrored.Filled.List) { drawerFolderFor = app },
                        MenuAction("Cambiar categoría", Icons.Default.Star) { categoryFor = app },
                        rename(app),
                        changeIcon(app),
                        appInfo(app),
                        uninstall(app),
                    )
                },
                folderMenu = { f ->
                    listOf(
                        MenuAction("Abrir y cambiar nombre", Icons.Default.Edit) { openDrawerFolderId = f.id },
                        MenuAction("Eliminar carpeta", Icons.Default.Close) { viewModel.deleteDrawerFolder(f.id) },
                    )
                },
                onOpenFolder = { openDrawerFolderId = it.id },
                onWebSearch = { q ->
                    LauncherIntents.webSearch(context, q)
                    closeAll()
                },
                onClose = ::closeAll,
                drag = drag,
                onDragStarted = {
                    keyboard?.hide()
                    overlaysHidden = true
                },
                modifier = Modifier.graphicsLayer { alpha = if (overlaysHidden) 0f else 1f },
            )
        }

        // ----- Carpeta abierta -----
        val folder = openFolderId?.let { viewModel.folders[it] }
        AnimatedVisibility(visible = folder != null, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.9f)) {
            if (folder != null) {
                FolderPopup(
                    folder = folder,
                    appsByKey = viewModel.appsByKey,
                    drag = drag,
                    dragSource = DragSource.FromFolder(folder.id),
                    style = drawerStyle,
                    onLaunch = ::launch,
                    appMenu = { app ->
                        listOf(
                            MenuAction("Quitar de la carpeta", Icons.Default.Close) {
                                viewModel.removeFromFolder(folder.id, app.key)
                            },
                            rename(app),
                        changeIcon(app),
                            appInfo(app),
                            uninstall(app),
                        )
                    },
                    onRename = { viewModel.renameFolder(folder.id, it) },
                    onDismiss = { keyboard?.hide(); openFolderId = null },
                    onDragStarted = {
                        keyboard?.hide()
                        overlaysHidden = true
                    },
                    modifier = Modifier.graphicsLayer { alpha = if (overlaysHidden) 0f else 1f },
                )
            }
        }

        // ----- Carpeta del cajón abierta -----
        val drawerFolder = openDrawerFolderId?.let { viewModel.drawerFolders[it] }
        AnimatedVisibility(visible = drawerFolder != null, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.9f)) {
            if (drawerFolder != null) {
                FolderPopup(
                    folder = drawerFolder,
                    appsByKey = viewModel.appsByKey,
                    drag = drag,
                    dragSource = DragSource.FromDrawer,
                    style = drawerStyle,
                    onLaunch = ::launch,
                    appMenu = { app ->
                        listOf(
                            MenuAction("Sacar de la carpeta", Icons.Default.Close) {
                                viewModel.removeFromDrawerFolder(drawerFolder.id, app.key)
                            },
                            MenuAction("Añadir al escritorio", Icons.Default.Add) { viewModel.addToHome(app) },
                            rename(app),
                        changeIcon(app),
                            appInfo(app),
                            uninstall(app),
                        )
                    },
                    onRename = { viewModel.renameDrawerFolder(drawerFolder.id, it) },
                    onDismiss = { keyboard?.hide(); openDrawerFolderId = null },
                    onDragStarted = {
                        keyboard?.hide()
                        overlaysHidden = true
                    },
                    modifier = Modifier.graphicsLayer { alpha = if (overlaysHidden) 0f else 1f },
                )
            }
        }

        // ----- Mientras arrastras: zonas "Quitar" / "Desinstalar" e ícono bajo el dedo -----
        val dragging = drag.item
        if (dragging != null) {
            val source = drag.source
            val canRemove = source is DragSource.FromSlot || source is DragSource.FromFolder
            val canUninstall = Keys.isApp(dragging)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                if (canRemove) DropZoneChip("Quitar", Icons.Default.Close, DropTarget.Remove, drag)
                if (canUninstall) DropZoneChip("Desinstalar", Icons.Default.Delete, DropTarget.Uninstall, drag)
            }

            val box = homeStyle.iconSize + 18.dp
            val half = with(density) { box.toPx() / 2 }
            Box(
                Modifier
                    .offset { IntOffset((drag.position.x - half).roundToInt(), (drag.position.y - half).roundToInt()) }
                    .width(box)
                    .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f; alpha = 0.95f },
            ) {
                ItemVisual(dragging, viewModel.appsByKey, viewModel.folders, homeStyle.noLabel())
            }
        }

        // ----- Aviso pequeño arriba mientras se actualiza sola -----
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

    }

    renaming?.let { app ->
        RenameDialog(
            app = app,
            onDismiss = { renaming = null },
            onSave = { viewModel.rename(app, it); renaming = null },
            onReset = { viewModel.rename(app, null); renaming = null },
        )
    }

    iconFor?.let { app ->
        IconPickerDialog(
            app = app,
            hasCustom = viewModel.hasCustomIcon(app),
            onPickPack = { pack, name -> viewModel.setIconFromPack(app, pack, name); iconFor = null },
            onPickGallery = {
                galleryFor = app
                iconFor = null
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onOriginal = { viewModel.setIconOriginal(app); iconFor = null },
            onReset = { viewModel.resetIcon(app); iconFor = null },
            onDismiss = { iconFor = null },
        )
    }

    categoryFor?.let { app ->
        CategoryDialog(
            app = app,
            onPick = { viewModel.setCategory(app, it); categoryFor = null },
            onDismiss = { categoryFor = null },
        )
    }

    drawerFolderFor?.let { app ->
        DrawerFolderDialog(
            app = app,
            folders = viewModel.drawerFolders.values.sortedBy { it.name.lowercase() },
            onPick = { viewModel.addToDrawerFolder(app, it, null); drawerFolderFor = null },
            onCreate = { viewModel.addToDrawerFolder(app, null, it); drawerFolderFor = null },
            onDismiss = { drawerFolderFor = null },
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

/** Zona de arriba donde sueltas para quitar o desinstalar. */
@Composable
private fun DropZoneChip(text: String, icon: ImageVector, target: DropTarget, drag: DragController) {
    val hovered = drag.hovered == target
    val colors = MaterialTheme.colorScheme
    val fg = if (hovered) colors.onErrorContainer else Color.White
    Row(
        modifier = Modifier
            .dropTarget(drag, target, highlight = false)
            .background(if (hovered) colors.errorContainer else Color.Black.copy(alpha = 0.5f), CircleShape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg)
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}
