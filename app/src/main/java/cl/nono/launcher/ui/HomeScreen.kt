package cl.nono.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import cl.nono.launcher.widgets.WidgetItem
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
import cl.nono.launcher.GridSpec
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
    grid: GridSpec,
    style: IconStyle,
    pagerState: PagerState,
    drag: DragController,
    glance: @Composable (Modifier) -> Unit,
    onTapItem: (key: String) -> Unit,
    itemMenu: (key: String, slot: Slot) -> List<MenuAction>,
    emptyMenu: List<MenuAction>,
    onOpenDrawer: () -> Unit,
    onSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    widgets: List<WidgetItem> = emptyList(),
    widgetContent: @Composable (item: WidgetItem, modifier: Modifier, width: Dp, height: Dp) -> Unit = { _, _, _, _ -> },
    widgetPreview: WidgetPreview? = null,
    editingWidget: Int? = null,
    editOverlay: @Composable (item: WidgetItem, cellW: Dp, cellH: Dp) -> Unit = { _, _, _ -> },
    onGridMeasured: (origin: Offset, cellWpx: Float, cellHpx: Float) -> Unit = { _, _, _ -> },
    onEmptyTap: () -> Unit = {},
) {
    val openDrawer by rememberUpdatedState(onOpenDrawer)
    val measured by rememberUpdatedState(onGridMeasured)

    // Todo lo que necesita una casilla para dibujarse
    val cell = @Composable { key: String?, slot: Slot, cellStyle: IconStyle, modifier: Modifier ->
        SlotCell(key, slot, appsByKey, folders, drag, onTapItem, itemMenu, emptyMenu, cellStyle, modifier, onEmptyTap)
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
            // Cada casilla y cada widget se ubica por posición exacta (los widgets ocupan varias)
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .onGloballyPositioned {
                        if (page == pagerState.currentPage) {
                            measured(it.positionInRoot(), it.size.width / grid.columns.toFloat(), it.size.height / grid.rows.toFloat())
                        }
                    },
            ) {
                val cellW = maxWidth / grid.columns
                val cellH = maxHeight / grid.rows
                val pageWidgets = widgets.filter { it.page == page }

                if (page == 0) glance(Modifier.size(maxWidth, cellH * grid.reservedRows))

                for (index in 0 until grid.cellsPerPage) {
                    if (grid.isReserved(page, index)) continue
                    if (pageWidgets.any { it.covers(page, index, grid.columns) }) continue
                    val row = index / grid.columns
                    val col = index % grid.columns
                    cell(
                        pages.getOrNull(page)?.getOrNull(index),
                        Slot.Home(page, index),
                        style,
                        Modifier.offset(cellW * col, cellH * row).size(cellW, cellH),
                    )
                }

                pageWidgets.forEach { w ->
                    widgetContent(
                        w,
                        Modifier.offset(cellW * w.col, cellH * w.row).size(cellW * w.spanX, cellH * w.spanY).padding(4.dp),
                        cellW * w.spanX - 8.dp,
                        cellH * w.spanY - 8.dp,
                    )
                }

                // Dónde caería el widget que estás arrastrando (blanco = cabe, rojo = no cabe)
                widgetPreview?.takeIf { it.page == page }?.let { p ->
                    val c = if (p.valid) Color.White else MaterialTheme.colorScheme.error
                    Box(
                        Modifier
                            .offset(cellW * p.col, cellH * p.row)
                            .size(cellW * p.spanX, cellH * p.spanY)
                            .padding(4.dp)
                            .background(c.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                            .border(2.dp, c, RoundedCornerShape(20.dp)),
                    )
                }

                pageWidgets.firstOrNull { it.id == editingWidget }?.let { editOverlay(it, cellW, cellH) }
            }
        }

        PageIndicator(count = pages.size, current = pagerState.currentPage)

        // Dock estilo Pixel: sin fondo y sin nombres
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dock.forEachIndexed { index, key ->
                cell(key, Slot.Dock(index), style.noLabel(), Modifier.weight(1f).height(style.iconSize + 20.dp))
            }
        }

        SearchBar(onSearch = onSearch, onVoiceSearch = onVoiceSearch)
    }
}

/** Lugar donde caería un widget mientras lo arrastras. */
data class WidgetPreview(val page: Int, val col: Int, val row: Int, val spanX: Int, val spanY: Int, val valid: Boolean)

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
    style: IconStyle,
    modifier: Modifier,
    onEmptyTap: () -> Unit,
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
                ItemVisual(key, appsByKey, folders, style)
            }
        } else {
            EmptyCell(menu = emptyMenu, modifier = Modifier.fillMaxSize(), onTap = onEmptyTap)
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
