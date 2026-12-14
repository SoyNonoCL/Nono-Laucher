package cl.nono.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Share
import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import cl.nono.launcher.FolderMode
import cl.nono.launcher.Gesture
import cl.nono.launcher.GestureAction
import cl.nono.launcher.SearchTap
import cl.nono.launcher.gestures.SystemActions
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cl.nono.launcher.LauncherIntents
import cl.nono.launcher.MainActivity
import cl.nono.launcher.widgets.NonoWidgetHostView
import cl.nono.launcher.widgets.WidgetHub
import cl.nono.launcher.widgets.WidgetItem
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.launch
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
fun LauncherScreen(viewModel: LauncherViewModel, homePresses: Int, homeWasVisible: () -> Boolean = { false }) {
    val context = LocalContext.current
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberNonoHaptics(viewModel.haptics)
    val density = LocalDensity.current
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<AppInfo?>(null) }
    var openDrawerFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    // Perfil desde donde abriste la carpeta del cajón (para mostrar solo esas apps)
    var openDrawerFolderWork by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var categoryFor by remember { mutableStateOf<AppInfo?>(null) }
    var creatingFolder by remember { mutableStateOf(false) }
    var addingLink by remember { mutableStateOf(false) }
    var creatingCategory by remember { mutableStateOf(false) }
    var renamingCategory by remember { mutableStateOf<String?>(null) }
    val allDrawerFolders = viewModel.drawerFolders + viewModel.autoFolders.associateBy { it.id }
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
    val nowPlaying by cl.nono.launcher.media.MediaHub.nowPlaying.collectAsState()
    var screenWidth by remember { mutableIntStateOf(0) }

    // ----- Widgets -----
    val scope = rememberCoroutineScope()
    val activity = context as? MainActivity
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var pickerHidden by remember { mutableStateOf(false) }
    var widgetDrag by remember { mutableStateOf<WidgetDrag?>(null) }
    var editingWidget by remember { mutableStateOf<Int?>(null) }
    var widgetMenuFor by remember { mutableStateOf<Int?>(null) }
    val metrics = remember { GridMetrics() }

    fun toast(msg: String) = android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()

    fun span(info: AppWidgetProviderInfo) =
        WidgetHub.defaultSpan(info, metrics.cellW, metrics.cellH, grid.columns, grid.rows)

    fun snap(d: WidgetDrag): WidgetPreview? {
        if (metrics.cellW <= 0f || metrics.cellH <= 0f) return null
        val col = ((d.pointer.x - d.grab.x - metrics.origin.x) / metrics.cellW).roundToInt()
            .coerceIn(0, (grid.columns - d.spanX).coerceAtLeast(0))
        val row = ((d.pointer.y - d.grab.y - metrics.origin.y) / metrics.cellH).roundToInt()
            .coerceIn(0, (grid.rows - d.spanY).coerceAtLeast(0))
        val page = pagerState.currentPage
        return WidgetPreview(page, col, row, d.spanX, d.spanY, viewModel.canPlaceWidget(page, col, row, d.spanX, d.spanY, d.widgetId))
    }

    // Agregar: pedir permiso (si hace falta) → configurar (si el widget lo pide) → poner
    var pendingAdd by remember { mutableStateOf<Pair<Int, WidgetPreview>?>(null) }
    fun place(p: Pair<Int, WidgetPreview>) {
        val (id, at) = p
        viewModel.addWidget(WidgetItem(id, at.page, at.col, at.row, at.spanX, at.spanY))
        pendingAdd = null
    }
    fun configureOrPlace(p: Pair<Int, WidgetPreview>) {
        if (activity != null && WidgetHub.needsConfigure(context, p.first)) {
            activity.onWidgetConfigured = { ok ->
                if (ok) place(p) else { WidgetHub.delete(context, p.first); pendingAdd = null }
            }
            if (!WidgetHub.startConfigure(activity, p.first, WidgetHub.REQUEST_CONFIGURE)) {
                activity.onWidgetConfigured = null
                place(p)
            }
        } else {
            place(p)
        }
    }
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val p = pendingAdd ?: return@rememberLauncherForActivityResult
        if (res.resultCode == Activity.RESULT_OK) configureOrPlace(p)
        else { WidgetHub.delete(context, p.first); pendingAdd = null }
    }
    fun startAdd(info: AppWidgetProviderInfo, at: WidgetPreview) {
        val id = WidgetHub.allocate(context)
        val p = id to at
        pendingAdd = p
        if (WidgetHub.bindIfAllowed(context, id, info)) configureOrPlace(p)
        else runCatching { bindLauncher.launch(WidgetHub.bindIntent(id, info)) }.onFailure {
            WidgetHub.delete(context, id); pendingAdd = null; toast("No se pudo agregar el widget")
        }
    }
    fun tapAddWidget(info: AppWidgetProviderInfo) {
        val (sx, sy) = span(info)
        val spot = viewModel.freeWidgetSpot(sx, sy, pagerState.currentPage)
        if (spot == null) { toast("No hay espacio para ese widget"); return }
        pickerOpen = false
        startAdd(info, WidgetPreview(spot.page, spot.col, spot.row, sx, sy, true))
        scope.launch { pagerState.animateScrollToPage(spot.page) }
    }
    fun endWidgetDrag(cancelled: Boolean) {
        val d = widgetDrag ?: return
        val at = if (cancelled) null else snap(d)
        widgetDrag = null
        if (pickerHidden) { pickerHidden = false; pickerOpen = false }
        when {
            at == null -> Unit
            !at.valid -> toast("No cabe ahí")
            d.widgetId != null -> viewModel.moveWidget(d.widgetId, at.page, at.col, at.row)
            d.info != null -> startAdd(d.info, at)
        }
    }

    // Arrastrando un widget al borde: pasa a la pantalla de al lado
    LaunchedEffect(widgetDrag != null) {
        val edge = with(density) { 40.dp.toPx() }
        var waited = 0L
        while (widgetDrag != null) {
            delay(100)
            val x = widgetDrag?.pointer?.x ?: break
            val dir = when {
                x < edge -> -1
                screenWidth > 0 && x > screenWidth - edge -> 1
                else -> 0
            }
            if (dir == 0) waited = 0 else {
                waited += 100
                if (waited >= 500) {
                    val target = (pagerState.currentPage + dir).coerceIn(0, pagerState.pageCount - 1)
                    if (target != pagerState.currentPage) pagerState.animateScrollToPage(target)
                    waited = -300
                }
            }
        }
    }

    // ----- Arrastrar y soltar -----
    val drag = remember { DragController() }
    drag.onDrop = { key, source, target, side -> haptics.confirm(); viewModel.drop(key, source, target, side) }
    // Vibración suave al abrir el cajón
    LaunchedEffect(drawerOpen) { if (drawerOpen) haptics.gestureStart() }
    /** true mientras arrastras algo que salió del cajón o de una carpeta (se esconden). */
    var overlaysHidden by remember { mutableStateOf(false) }

    LaunchedEffect(drag.isDragging, drawerOpen, pickerOpen) {
        if (drag.isDragging || drawerOpen || pickerOpen) editingWidget = null
    }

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
            // Con una carpeta abierta (reordenando) no se cambia de pantalla
            val folderShowing = (openFolderId != null || openDrawerFolderId != null) && !overlaysHidden
            val dir = if (folderShowing) 0 else when {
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
    val drawerVisible = (drawerOpen && !overlaysHidden) || (pickerOpen && !pickerHidden) || searchOpen
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = drawerVisible && !darkTheme
            isAppearanceLightNavigationBars = drawerVisible && !darkTheme
        }
    }

    fun closeAll() {
        keyboard?.hide()
        searchOpen = false
        drawerOpen = false
        openFolderId = null
        openDrawerFolderId = null
    }

    fun launch(app: AppInfo) {
        viewModel.launch(app)
        closeAll()
    }

    // ----- Gestos (Ajustes → Gestos) -----
    fun perform(g: Gesture) {
        val (action, arg) = viewModel.gestureAction(g)
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.DRAWER -> drawerOpen = true
            GestureAction.NOTIFICATIONS -> SystemActions.notifications(context)
            GestureAction.QUICK_SETTINGS -> SystemActions.quickSettings(context)
            GestureAction.SEARCH -> searchOpen = true
            GestureAction.GOOGLE -> LauncherIntents.search(context)
            GestureAction.VOICE -> LauncherIntents.voiceSearch(context)
            GestureAction.LOCK_SCREEN -> SystemActions.lockScreen(context)
            GestureAction.RECENTS -> SystemActions.recents(context)
            GestureAction.FLASHLIGHT -> SystemActions.flashlight(context)
            GestureAction.WIDGETS -> pickerOpen = true
            GestureAction.NONO_SETTINGS -> LauncherIntents.nonoSettings(context)
            GestureAction.PHONE_SETTINGS -> LauncherIntents.phoneSettings(context)
            GestureAction.APP -> arg?.let { viewModel.appsByKey[it] }?.let(::launch)
                ?: toast("La app del gesto ya no está instalada")
        }
    }

    val folderLook = viewModel.folderLook

    fun tapItem(key: String) {
        when {
            Keys.isSettings(key) -> LauncherIntents.nonoSettings(context)
            // Modo "portada": un toque abre la primera app; deslizar hacia arriba abre la carpeta
            Keys.isFolder(key) && folderLook.mode == FolderMode.COVER ->
                viewModel.folders[Keys.folderId(key)]?.apps?.firstNotNullOfOrNull { viewModel.appsByKey[it] }?.let(::launch)
                    ?: run { openFolderId = Keys.folderId(key) }
            Keys.isFolder(key) -> openFolderId = Keys.folderId(key)
            else -> viewModel.appsByKey[key]?.let(::launch)
        }
    }

    // Parallax: el fondo de pantalla se mueve un poco al cambiar de pantalla
    val wallpaperManager = remember { android.app.WallpaperManager.getInstance(context) }
    val parallax = viewModel.homeLook.parallax
    LaunchedEffect(parallax) {
        androidx.compose.runtime.snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction to pagerState.pageCount }
            .collect { (pos, n) ->
                val token = view.windowToken ?: return@collect
                val x = if (!parallax || n <= 1) 0.5f else (pos / (n - 1)).coerceIn(0f, 1f)
                runCatching {
                    wallpaperManager.setWallpaperOffsetSteps(if (n > 1) 1f / (n - 1) else 1f, 1f)
                    wallpaperManager.setWallpaperOffsets(token, x, 0.5f)
                }
            }
    }

    // Botón "Inicio": cierra lo abierto o vuelve a la primera pantalla
    LaunchedEffect(homePresses) {
        if (homePresses > 0) {
            editingWidget = null
            pickerOpen = false
            if (searchOpen || drawerOpen || openFolderId != null || openDrawerFolderId != null) closeAll()
            else if (pagerState.currentPage == 0 && homeWasVisible()) perform(Gesture.HOME_AGAIN)
            else pagerState.animateScrollToPage(0)
        }
    }

    // Botón "Atrás": cierra carpeta/cajón; nunca cierra el launcher
    // ----- Volver atrás con vista previa (Android 14+): lo que está arriba se achica siguiendo tu dedo -----
    var backProgress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var backFromLeft by remember { mutableStateOf(true) }
    fun doBack() {
        when {
            editingWidget != null -> editingWidget = null
            pickerOpen -> pickerOpen = false
            searchOpen -> searchOpen = false
            openFolderId != null -> openFolderId = null
            openDrawerFolderId != null -> openDrawerFolderId = null
            else -> closeAll()
        }
    }
    androidx.activity.compose.PredictiveBackHandler { events ->
        try {
            events.collect { e ->
                backProgress = e.progress
                backFromLeft = e.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT
            }
            haptics.tick()
            doBack()
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } finally {
            backProgress = 0f
        }
    }
    // Qué capa recibe la vista previa (la de más arriba)
    val backTop = when {
        searchOpen -> "search"
        openFolderId != null || openDrawerFolderId != null -> "folder"
        drawerOpen -> "drawer"
        else -> null
    }
    fun Modifier.backPreview(layer: String): Modifier = if (backTop != layer) this else graphicsLayer {
        val p = backProgress
        val s = 1f - 0.1f * p
        scaleX = s; scaleY = s
        translationX = (if (backFromLeft) 1f else -1f) * 16.dp.toPx() * p
        shape = androidx.compose.foundation.shape.RoundedCornerShape((32 * p).dp)
        clip = p > 0f
    }

    // ----- Menús (mantener presionado) -----
    val rename = { app: AppInfo -> MenuAction("Cambiar nombre", Icons.Default.Edit) { renaming = app } }
    val changeIcon = { app: AppInfo -> MenuAction("Cambiar ícono", Icons.Default.Face) { iconFor = app } }
    val appInfo = { app: AppInfo -> MenuAction("Info de la app", Icons.Default.Info) { viewModel.openAppInfo(app) } }
    val uninstall = { app: AppInfo -> MenuAction("Desinstalar", Icons.Default.Delete) { viewModel.uninstall(app) } }
    val emptyMenu = remember {
        listOf(
            MenuAction("Widgets", Icons.Default.Add) { pickerOpen = true },
            MenuAction("Acceso directo", Icons.Default.Share) { addingLink = true },
            MenuAction("Fondo de pantalla", Icons.Default.Star) { LauncherIntents.wallpaper(context) },
            MenuAction("Ajustes de Nono", Icons.Default.Settings) { LauncherIntents.nonoSettings(context) },
        )
    }

    fun itemMenu(key: String, slot: Slot): List<MenuAction> {
        val removeLabel = if (slot is Slot.Dock) "Quitar del dock" else "Quitar del escritorio"
        val remove = MenuAction(removeLabel, Icons.Default.Close) { viewModel.removeAt(slot) }
        return when {
            Keys.isSettings(key) -> listOf(changeIcon(viewModel.settingsAsApp), remove)
            Keys.isFolder(key) -> listOf(
                MenuAction("Abrir y cambiar nombre", Icons.Default.Edit) { openFolderId = Keys.folderId(key) },
                MenuAction("Eliminar carpeta", Icons.Default.Close) { viewModel.removeAt(slot) },
            )
            else -> viewModel.appsByKey[key]?.let { app ->
                if (app.isLink) listOf(rename(app), changeIcon(app), remove,
                    MenuAction("Eliminar acceso directo", Icons.Default.Delete) { viewModel.deleteLink(app) })
                else if (app.isShortcut) listOf(rename(app), changeIcon(app), remove, appInfo(app))
                else listOf(rename(app), changeIcon(app), remove, appInfo(app), uninstall(app))
            } ?: emptyList()
        }
    }

    CompositionLocalProvider(
        LocalBadges provides remember(badgeCounts, viewModel.badgeAllowed, viewModel.badgesOn) {
            if (!viewModel.badgesOn) emptyMap()
            // Solo las apps con globito (las carpetas suman solo esas)
            else badgeCounts.filterKeys { it.substringBefore('#') in viewModel.badgeAllowed }
        },
        LocalIconShape provides viewModel.iconShape,
        LocalBadgeLook provides viewModel.badgeLook,
        LocalSettingsIcon provides viewModel.settingsIcon,
        LocalNonoHaptics provides haptics,
        LocalFolderIconStyle provides viewModel.folderLook.iconStyle,
        LocalMenuExtras provides MenuExtras(
            style = viewModel.menuStyle,
            showShortcuts = viewModel.showAppShortcuts,
            appFor = { k -> viewModel.appsByKey[k]?.takeIf { !it.isShortcut } },
            load = { viewModel.appShortcuts(it) },
            onLaunch = { closeAll(); viewModel.launchAppShortcut(it) },
            onPin = { viewModel.pinAppShortcutToHome(it) },
        ),
    ) {
    // Pixel: el escritorio se aleja un poco mientras se abre el cajón
    val homeDepth by androidx.compose.animation.core.animateFloatAsState(
        if (viewModel.pixelOptions.depth && drawerOpen && !overlaysHidden) 1f else 0f, label = "depth",
    )
    Box(Modifier.fillMaxSize().onSizeChanged { screenWidth = it.width }) {
        HomeScreen(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.06f * homeDepth
                scaleX = s; scaleY = s; alpha = 1f - 0.6f * homeDepth
            },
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
                    style = viewModel.glanceStyle,
                    showClock = viewModel.showClock,
                    onClockClick = { LauncherIntents.clock(context) },
                    showRam = viewModel.showRam,
                    showSwap = viewModel.showSwap,
                    media = if (viewModel.showMedia) nowPlaying else null,
                    mediaAppIcon = nowPlaying?.packageName?.let { p -> viewModel.apps.firstOrNull { it.packageName == p && !it.isWork }?.icon },
                    onRamClick = { cl.nono.launcher.gestures.SystemActions.recents(context) },
                )
            },
            onTapItem = ::tapItem,
            itemMenu = ::itemMenu,
            emptyMenu = emptyMenu,
            onOpenDrawer = { drawerOpen = true },
            onGesture = ::perform,
            onFolderSwipeUp = if (folderLook.mode == FolderMode.COVER) ({ k: String -> openFolderId = Keys.folderId(k) }) else null,
            onSearch = { if (viewModel.searchTap == SearchTap.GOOGLE) LauncherIntents.search(context) else searchOpen = true },
            onVoiceSearch = { LauncherIntents.voiceSearch(context) },
            widgets = viewModel.widgets,
            widgetContent = { item, modifier, w, h ->
                WidgetBox(
                    radius = viewModel.homeLook.widgetRadius,
                    item = item,
                    dimmed = widgetDrag?.widgetId == item.id,
                    menuOpen = widgetMenuFor == item.id,
                    onMenuDismiss = { widgetMenuFor = null },
                    menu = buildList {
                        add(MenuAction("Cambiar tamaño", Icons.Default.Edit) { editingWidget = item.id })
                        if (WidgetHub.canReconfigure(context, item.id)) {
                            add(MenuAction("Configurar", Icons.Default.Settings) {
                                activity?.let { WidgetHub.startConfigure(it, item.id, WidgetHub.REQUEST_RECONFIGURE) }
                            })
                        }
                        add(MenuAction("Quitar", Icons.Default.Close) { viewModel.removeWidget(item.id) })
                    },
                    width = w,
                    height = h,
                    modifier = modifier,
                    listener = { topLeft ->
                        object : NonoWidgetHostView.Listener {
                            // Mantener presionado → menú (Cambiar tamaño, Configurar, Quitar)
                            override fun onLongPress() { editingWidget = null; widgetMenuFor = item.id }
                            override fun onLongPressRelease() {}
                            override fun onDragStart(rawX: Float, rawY: Float) {
                                editingWidget = null
                                widgetMenuFor = null
                                val start = Offset(rawX, rawY)
                                widgetDrag = WidgetDrag(item.id, null, item.spanX, item.spanY, start - topLeft(), start)
                            }
                            override fun onDragMove(rawX: Float, rawY: Float) {
                                widgetDrag?.pointer = Offset(rawX, rawY)
                            }
                            override fun onDragEnd(cancelled: Boolean) = endWidgetDrag(cancelled)
                            override fun onPageDrag(dx: Float) { pagerState.dispatchRawDelta(-dx) }
                            override fun onPageDragEnd(velocityX: Float) {
                                val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                val target = when {
                                    velocityX < -800f -> kotlin.math.ceil(pos).toInt()
                                    velocityX > 800f -> kotlin.math.floor(pos).toInt()
                                    else -> pos.roundToInt()
                                }.coerceIn(0, pagerState.pageCount - 1)
                                scope.launch { pagerState.animateScrollToPage(target) }
                            }
                        }
                    },
                )
            },
            widgetPreview = widgetDrag?.let { snap(it) },
            editingWidget = editingWidget,
            editOverlay = { item, cellW, cellH ->
                WidgetEditOverlay(
                    item = item,
                    cellW = cellW,
                    cellH = cellH,
                    columns = grid.columns,
                    rows = grid.rows,
                    reservedRows = grid.reservedRows,
                    limits = remember(item.id, metrics.cellW) { WidgetHub.limits(context, item.id, metrics.cellW, metrics.cellH) },
                    onResize = { c, r, sx, sy -> viewModel.resizeWidget(item.id, c, r, sx, sy) },
                    onDone = { editingWidget = null },
                )
            },
            onGridMeasured = { origin, w, h -> metrics.origin = origin; metrics.cellW = w; metrics.cellH = h },
            onEmptyTap = { editingWidget = null },
            look = viewModel.homeLook,
        )

        // ----- Cajón de apps -----
        AnimatedVisibility(
            modifier = Modifier.backPreview("drawer"),
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
        ) {
            AppDrawer(
                apps = viewModel.apps,
                folders = allDrawerFolders,
                recentKeys = viewModel.recentKeys,
                topKeys = viewModel.topKeys,
                showSuggestions = viewModel.showSuggestions,
                customCategories = viewModel.customCategories,
                categoryMenu = { c ->
                    listOf(
                        MenuAction("Cambiar nombre", Icons.Default.Edit) { renamingCategory = c },
                        MenuAction("Eliminar categoría", Icons.Default.Delete) { viewModel.deleteCategory(c) },
                    )
                },
                options = viewModel.drawerOptions,
                drawerMenu = listOf(
                    MenuAction("Nueva carpeta", Icons.Default.Add) { creatingFolder = true },
                    MenuAction("Acceso directo (web o ajuste)", Icons.Default.Share) { addingLink = true },
                    MenuAction("Nueva categoría", Icons.Default.Star) { creatingCategory = true },
                    MenuAction("Ajustes del cajón", Icons.Default.Settings) { LauncherIntents.drawerSettings(context) },
                ),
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
                        MenuAction("Ocultar app", Icons.Default.Close) { viewModel.hideApp(app) },
                        rename(app),
                        changeIcon(app),
                        appInfo(app),
                        uninstall(app),
                    )
                },
                folderMenu = { f ->
                    if (Keys.isAutoFolder(f.id)) listOf(
                        MenuAction("Abrir", Icons.Default.Edit) { openDrawerFolderWork = f.apps.firstOrNull()?.let { viewModel.appsByKey[it]?.isWork }; openDrawerFolderId = f.id },
                        MenuAction("Desactivar carpetas automáticas", Icons.Default.Close) { viewModel.disableAutoFolders() },
                    ) else listOf(
                        MenuAction("Abrir y cambiar nombre", Icons.Default.Edit) { openDrawerFolderWork = f.apps.firstOrNull()?.let { viewModel.appsByKey[it]?.isWork }; openDrawerFolderId = f.id },
                        MenuAction("Eliminar carpeta", Icons.Default.Close) { viewModel.deleteDrawerFolder(f.id) },
                    )
                },
                onOpenFolder = { f ->
                    openDrawerFolderWork = f.apps.firstOrNull()?.let { viewModel.appsByKey[it]?.isWork }
                    openDrawerFolderId = f.id
                },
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

        // ----- Búsqueda de Nono -----
        AnimatedVisibility(
            modifier = Modifier.backPreview("search"),
            visible = searchOpen,
            enter = slideInVertically(initialOffsetY = { -it / 6 }) + fadeIn(),
            exit = fadeOut(),
        ) {
            SearchScreen(
                apps = viewModel.apps,
                shortcuts = viewModel.pinnedShortcuts(),
                folders = viewModel.folders.values.toList() + allDrawerFolders.values.toList(),
                appsByKey = viewModel.appsByKey,
                onLaunch = ::launch,
                onOpenFolder = { f ->
                    keyboard?.hide()
                    searchOpen = false
                    if (viewModel.folders.containsKey(f.id)) openFolderId = f.id else { openDrawerFolderWork = null; openDrawerFolderId = f.id }
                },
                onClose = { keyboard?.hide(); searchOpen = false },
            )
        }

        // ----- Carpeta abierta -----
        val folder = openFolderId?.let { viewModel.folders[it] }
        AnimatedVisibility(modifier = Modifier.backPreview("folder"), visible = folder != null, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.9f)) {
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
                        ) + if (app.isLink || app.isShortcut) emptyList() else listOf(appInfo(app), uninstall(app))
                    },
                    onRename = { viewModel.renameFolder(folder.id, it) },
                    look = folderLook,
                    onDismiss = { keyboard?.hide(); openFolderId = null },
                    onDragStarted = { keyboard?.hide() },
                    onReorder = { viewModel.reorderFolder(folder.id, it) },
                    onSortAZ = { viewModel.sortFolderAZ(folder.id) },
                    onLeave = { overlaysHidden = true },
                    hidden = overlaysHidden,
                    modifier = Modifier.graphicsLayer { alpha = if (overlaysHidden) 0f else 1f },
                )
            }
        }

        // ----- Carpeta del cajón abierta -----
        val drawerFolder = openDrawerFolderId?.let { allDrawerFolders[it] }?.let { f ->
            val work = openDrawerFolderWork
            if (work == null) f else f.copy(apps = f.apps.filter { viewModel.appsByKey[it]?.isWork == work })
        }
        AnimatedVisibility(modifier = Modifier.backPreview("folder"), visible = drawerFolder != null, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.9f)) {
            if (drawerFolder != null) {
                FolderPopup(
                    folder = drawerFolder,
                    appsByKey = viewModel.appsByKey,
                    drag = drag,
                    dragSource = DragSource.FromDrawer,
                    style = drawerStyle,
                    onLaunch = ::launch,
                    editableName = !Keys.isAutoFolder(drawerFolder.id),
                    appMenu = { app ->
                        listOf(
                            MenuAction("Sacar de la carpeta", Icons.Default.Close) {
                                if (Keys.isAutoFolder(drawerFolder.id)) viewModel.excludeFromAutoFolder(app.key)
                                else viewModel.removeFromDrawerFolder(drawerFolder.id, app.key)
                            },
                            MenuAction("Añadir al escritorio", Icons.Default.Add) { viewModel.addToHome(app) },
                            rename(app),
                        changeIcon(app),
                        ) + if (app.isLink || app.isShortcut) emptyList() else listOf(appInfo(app), uninstall(app))
                    },
                    onRename = { viewModel.renameDrawerFolder(drawerFolder.id, it) },
                    look = folderLook,
                    onDismiss = { keyboard?.hide(); openDrawerFolderId = null },
                    onDragStarted = { keyboard?.hide() },
                    onReorder = { viewModel.reorderDrawerFolder(drawerFolder.id, it) },
                    onSortAZ = { viewModel.sortDrawerFolderAZ(drawerFolder.id, drawerFolder.apps) },
                    onLeave = { overlaysHidden = true },
                    hidden = overlaysHidden,
                    modifier = Modifier.graphicsLayer { alpha = if (overlaysHidden) 0f else 1f },
                )
            }
        }

        // ----- Lista de widgets -----
        AnimatedVisibility(
            visible = pickerOpen,
            enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
        ) {
            WidgetPicker(
                spanLabel = { info -> span(info).let { (x, y) -> "$x × $y" } },
                onTapAdd = ::tapAddWidget,
                onDragStart = { info, pos ->
                    val (sx, sy) = span(info)
                    pickerHidden = true
                    widgetDrag = WidgetDrag(null, info, sx, sy, Offset(sx * metrics.cellW / 2, sy * metrics.cellH / 2), pos)
                },
                onDrag = { delta -> widgetDrag?.let { it.pointer = it.pointer + delta } },
                onDragEnd = ::endWidgetDrag,
                onClose = { pickerOpen = false },
                modifier = Modifier.graphicsLayer { alpha = if (pickerHidden) 0f else 1f },
            )
        }

        // ----- Widget que estás arrastrando (bajo el dedo) -----
        widgetDrag?.let { d ->
            val w = with(density) { (d.spanX * metrics.cellW).toDp() }
            val h = with(density) { (d.spanY * metrics.cellH).toDp() }
            Box(
                Modifier
                    .offset { IntOffset((d.pointer.x - d.grab.x).roundToInt(), (d.pointer.y - d.grab.y).roundToInt()) }
                    .size(w, h)
                    .padding(4.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.info?.loadLabel(context.packageManager) ?: "Mover widget",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelLarge,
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

        // ----- Barra "Deshacer" (al quitar algo) -----
        val undo = viewModel.undoAction
        AnimatedVisibility(
            visible = undo != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 150.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, tonalElevation = 6.dp) {
                Row(Modifier.padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        undo?.message.orEmpty(),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { viewModel.undo() }) {
                        Text("DESHACER", color = MaterialTheme.colorScheme.inversePrimary)
                    }
                }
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
        val isSettings = Keys.isSettings(app.key)
        IconPickerDialog(
            headerIcon = if (isSettings) ({ SettingsIconTile(viewModel.settingsIcon, 72.dp) }) else null,
            originalLabel = if (isSettings) "Engranaje de Nono" to "El ícono de siempre" else "Ícono original" to "El que trae la app",
            extra = if (!isSettings) null else ({
                // Galería de íconos de Nono
                Text(
                    "Íconos de Nono",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SettingsPresets.all.size) { i ->
                        val p = SettingsPresets.all[i]
                        Column(
                            Modifier.width(72.dp).clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.setSettingsPreset(p.id); iconFor = null }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PresetTile(p, 52.dp)
                            Text(p.label, fontSize = 11.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 13.sp)
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }),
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
            customCategories = viewModel.customCategories,
            onPick = { viewModel.setCategory(app, it); categoryFor = null },
            onDismiss = { categoryFor = null },
        )
    }

    if (addingLink) {
        AddLinkDialog(
            onCreateWeb = { label, url, done -> viewModel.createWebLink(label, url, done) },
            onCreateSetting = { viewModel.createSettingLink(it) },
            onDismiss = { addingLink = false },
        )
    }
    if (creatingFolder) {
        AppMultiPickerDialog(
            title = "Nueva carpeta",
            nameLabel = "Nombre de la carpeta",
            apps = viewModel.apps,
            confirm = "Crear",
            onConfirm = { name, keys -> viewModel.createDrawerFolder(name, keys); creatingFolder = false },
            onDismiss = { creatingFolder = false },
        )
    }
    if (creatingCategory) {
        AppMultiPickerDialog(
            title = "Nueva categoría",
            nameLabel = "Nombre de la categoría",
            apps = viewModel.apps,
            confirm = "Crear",
            onConfirm = { name, keys -> viewModel.createCategory(name, keys); creatingCategory = false },
            onDismiss = { creatingCategory = false },
        )
    }
    renamingCategory?.let { c ->
        NameDialog(
            title = "Cambiar nombre de la categoría",
            initial = c,
            confirm = "Guardar",
            onConfirm = { viewModel.renameCategory(c, it); renamingCategory = null },
            onDismiss = { renamingCategory = null },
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

/** Un widget que estás arrastrando (de la lista o uno que ya estaba puesto). */
class WidgetDrag(
    val widgetId: Int?,
    val info: AppWidgetProviderInfo?,
    val spanX: Int,
    val spanY: Int,
    /** Dónde lo agarraste, medido desde su esquina superior izquierda. */
    val grab: Offset,
    start: Offset,
) {
    var pointer by mutableStateOf(start)
}

/** Posición y tamaño de las casillas de la pantalla actual (en píxeles). */
class GridMetrics {
    var origin = Offset.Zero
    var cellW = 0f
    var cellH = 0f
}

private class TopLeft { var value = Offset.Zero }

/** Muestra el widget de Android dentro de Compose. */
@Composable
private fun WidgetBox(
    radius: Int,
    item: WidgetItem,
    dimmed: Boolean,
    menuOpen: Boolean,
    onMenuDismiss: () -> Unit,
    menu: List<MenuAction>,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    listener: (topLeft: () -> Offset) -> NonoWidgetHostView.Listener,
) {
    val topLeft = remember(item.id) { TopLeft() }
    Box(modifier.onGloballyPositioned { topLeft.value = it.positionInRoot() }) {
    androidx.compose.runtime.key(item.id) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                WidgetHub.view(ctx, item.id) ?: android.widget.TextView(ctx).apply {
                    text = "Widget no disponible"
                    gravity = android.view.Gravity.CENTER
                    setTextColor(android.graphics.Color.WHITE)
                }
            },
            update = { v -> (v as? NonoWidgetHostView)?.listener = listener { topLeft.value } },
            modifier = Modifier
                .fillMaxSize()
                .then(if (radius > 0) Modifier.clip(RoundedCornerShape(radius.dp)) else Modifier)
                .graphicsLayer { alpha = if (dimmed) 0.35f else 1f },
        )
    }
    ActionMenu(expanded = menuOpen, onDismiss = onMenuDismiss, actions = menu)
    }
    LaunchedEffect(item.id, width, height) { WidgetHub.updateSize(item.id, width.value, height.value) }
}
