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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cl.nono.launcher.LauncherConfig
import cl.nono.launcher.R
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.DropTarget
import cl.nono.launcher.data.Folder
import cl.nono.launcher.data.Keys
import cl.nono.launcher.data.Slot
import cl.nono.launcher.ui.drag.DragController
import cl.nono.launcher.ui.drag.DraggableItem
import cl.nono.launcher.ui.drag.dropTarget

/**
 * Escritorio estilo Pixel:
 * "De un vistazo" arriba (pantalla 1) · grilla · puntos de página · dock · búsqueda.
 * Deslizar hacia arriba abre el cajón.
 */
@Composable
fun HomeScreen(
    pages: List<List<String?>>,
    dock: List<String?>,
    appsByKey: Map<String, AppInfo>,
    folders: Map<String, Folder>,
    pagerState: PagerState,
    drag: DragController,
    glance: @Composable (Modifier) -> Unit,
    onTapItem: (key: String) -> Unit,
    itemMenu: (key: String, slot: Slot) -> List<MenuAction>,
    emptyMenu: List<MenuAction>,
    onOpenDrawer: () -> Unit,
    onSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
) {
    val openDrawer by rememberUpdatedState(onOpenDrawer)

    // Todo lo que necesita una casilla para dibujarse
    val cell = @Composable { key: String?, slot: Slot, showLabel: Boolean, modifier: Modifier ->
        SlotCell(key, slot, appsByKey, folders, drag, onTapItem, itemMenu, emptyMenu, showLabel, modifier)
    }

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
            beyondViewportPageCount = 1,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            Column(Modifier.fillMaxSize().padding(8.dp)) {
                for (row in 0 until LauncherConfig.GRID_ROWS) {
                    if (LauncherConfig.isReserved(page, row * LauncherConfig.GRID_COLUMNS)) {
                        glance(Modifier.weight(1f).fillMaxWidth())
                        continue
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        for (col in 0 until LauncherConfig.GRID_COLUMNS) {
                            val index = row * LauncherConfig.GRID_COLUMNS + col
                            cell(
                                pages[page].getOrNull(index),
                                Slot.Home(page, index),
                                true,
                                Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }

        PageIndicator(count = pages.size, current = pagerState.currentPage)

        // Dock estilo Pixel: sin fondo y sin nombres
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dock.forEachIndexed { index, key ->
                cell(key, Slot.Dock(index), false, Modifier.weight(1f).height(76.dp))
            }
        }

        SearchBar(onSearch = onSearch, onVoiceSearch = onVoiceSearch)
    }
}

/** Una casilla: se puede soltar algo encima, y si tiene algo, se puede tocar/arrastrar. */
@Composable
private fun SlotCell(
    key: String?,
    slot: Slot,
    appsByKey: Map<String, AppInfo>,
    folders: Map<String, Folder>,
    drag: DragController,
    onTapItem: (String) -> Unit,
    itemMenu: (String, Slot) -> List<MenuAction>,
    emptyMenu: List<MenuAction>,
    showLabel: Boolean,
    modifier: Modifier,
) {
    val exists = key != null && when {
        Keys.isSettings(key) -> true
        Keys.isFolder(key) -> Keys.folderId(key) in folders
        else -> key in appsByKey
    }
    Box(modifier.dropTarget(drag, DropTarget.ToSlot(slot)), contentAlignment = Alignment.Center) {
        if (exists && key != null) {
            val source = DragSource.FromSlot(slot)
            // Mientras lo arrastras, el original se esconde (como en Pixel)
            val hidden = drag.isDragging && drag.source == source
            DraggableItem(
                key = key,
                source = source,
                controller = drag,
                menu = itemMenu(key, slot),
                onTap = { onTapItem(key) },
                modifier = Modifier.fillMaxWidth().alpha(if (hidden) 0f else 1f),
            ) {
                ItemVisual(key, appsByKey, folders, showLabel = showLabel)
            }
        } else {
            EmptyCell(menu = emptyMenu, modifier = Modifier.fillMaxSize())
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
