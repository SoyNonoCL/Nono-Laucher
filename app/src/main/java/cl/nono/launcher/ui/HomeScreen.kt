package cl.nono.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cl.nono.launcher.LauncherConfig
import cl.nono.launcher.R
import cl.nono.launcher.data.AppInfo

/**
 * Escritorio estilo Pixel:
 * "De un vistazo" arriba (pantalla 1) · grilla de íconos · puntos de página ·
 * dock · barra de búsqueda. Deslizar hacia arriba abre el cajón.
 */
@Composable
fun HomeScreen(
    pages: List<List<String?>>,
    dock: List<String?>,
    appsByKey: Map<String, AppInfo>,
    pagerState: PagerState,
    glance: @Composable (Modifier) -> Unit,
    onLaunch: (AppInfo) -> Unit,
    homeMenu: (app: AppInfo, page: Int, index: Int) -> List<MenuAction>,
    dockMenu: (app: AppInfo, index: Int) -> List<MenuAction>,
    emptyMenu: List<MenuAction>,
    settingsMenu: (index: Int) -> List<MenuAction>,
    onOpenSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
) {
    val openDrawer by rememberUpdatedState(onOpenDrawer)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .pointerInput(Unit) {
                // Gesto: deslizar hacia arriba = abrir cajón
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -80.dp.toPx()) openDrawer() },
                ) { _, dragAmount -> total += dragAmount }
            },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            HomeGrid(
                page = page,
                cells = pages[page],
                appsByKey = appsByKey,
                glance = glance,
                onLaunch = onLaunch,
                menuFor = { app, index -> homeMenu(app, page, index) },
                emptyMenu = emptyMenu,
            )
        }

        PageIndicator(count = pages.size, current = pagerState.currentPage)

        Dock(
            dock = dock,
            appsByKey = appsByKey,
            onLaunch = onLaunch,
            menuFor = dockMenu,
            emptyMenu = emptyMenu,
            settingsMenu = settingsMenu,
            onOpenSettings = onOpenSettings,
        )

        SearchBar(onSearch = onSearch, onVoiceSearch = onVoiceSearch)
    }
}

@Composable
private fun HomeGrid(
    page: Int,
    cells: List<String?>,
    appsByKey: Map<String, AppInfo>,
    glance: @Composable (Modifier) -> Unit,
    onLaunch: (AppInfo) -> Unit,
    menuFor: (AppInfo, Int) -> List<MenuAction>,
    emptyMenu: List<MenuAction>,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp)) {
        for (row in 0 until LauncherConfig.GRID_ROWS) {
            if (LauncherConfig.isReserved(page, row * LauncherConfig.GRID_COLUMNS)) {
                glance(Modifier.weight(1f).fillMaxWidth())
                continue
            }
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (col in 0 until LauncherConfig.GRID_COLUMNS) {
                    val index = row * LauncherConfig.GRID_COLUMNS + col
                    val app = cells.getOrNull(index)?.let { appsByKey[it] }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (app != null) {
                            AppIcon(app = app, menu = menuFor(app, index), onClick = { onLaunch(app) })
                        } else {
                            EmptyCell(menu = emptyMenu, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (i == current) 0.95f else 0.4f)),
            )
        }
    }
}

/** Dock estilo Pixel: sin fondo y sin nombres. */
@Composable
private fun Dock(
    dock: List<String?>,
    appsByKey: Map<String, AppInfo>,
    onLaunch: (AppInfo) -> Unit,
    menuFor: (AppInfo, Int) -> List<MenuAction>,
    emptyMenu: List<MenuAction>,
    settingsMenu: (Int) -> List<MenuAction>,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dock.forEachIndexed { index, key ->
            val app = key?.let { appsByKey[it] }
            Box(Modifier.weight(1f).height(72.dp), contentAlignment = Alignment.Center) {
                if (key == LauncherConfig.SETTINGS_KEY) {
                    SettingsShortcutIcon(onClick = onOpenSettings, menu = settingsMenu(index))
                } else if (app != null) {
                    AppIcon(app = app, menu = menuFor(app, index), onClick = { onLaunch(app) }, showLabel = false)
                } else {
                    EmptyCell(menu = emptyMenu, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** Barra de búsqueda de abajo (abre la búsqueda de Google). */
@Composable
private fun SearchBar(onSearch: () -> Unit, onVoiceSearch: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            .height(54.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f))
            .clickable(onClick = onSearch)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Buscar",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onVoiceSearch) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = "Búsqueda por voz",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
