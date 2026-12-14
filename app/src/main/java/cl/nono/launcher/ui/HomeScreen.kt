package cl.nono.launcher.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.core.graphics.drawable.toBitmap
import cl.nono.launcher.icons.material.CameraAlt
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.animateFloatAsState
import cl.nono.launcher.data.Reorder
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
import cl.nono.launcher.DockBackground
import cl.nono.launcher.Gesture
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import cl.nono.launcher.GridSpec
import cl.nono.launcher.HomeLook
import cl.nono.launcher.PageEffect
import cl.nono.launcher.PageIndicatorStyle
import cl.nono.launcher.SearchBarPosition
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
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
    look: HomeLook = HomeLook(),
    onGesture: (Gesture) -> Unit = { if (it == Gesture.SWIPE_UP) onOpenDrawer() },
    onFolderSwipeUp: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val gesture by rememberUpdatedState(onGesture)
    val measured by rememberUpdatedState(onGridMeasured)
    // Toque suave cada vez que cambias de pantalla (como Pixel)
    val haptics = LocalNonoHaptics.current
    var lastPage by remember { mutableStateOf(pagerState.settledPage) }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != lastPage) { lastPage = pagerState.settledPage; haptics?.tick() }
    }

    // Todo lo que necesita una casilla para dibujarse
    val cell = @Composable { key: String?, slot: Slot, cellStyle: IconStyle, modifier: Modifier ->
        SlotCell(key, slot, appsByKey, folders, drag, onTapItem, itemMenu, emptyMenu, cellStyle, modifier, onEmptyTap,
            onDoubleTap = { gesture(Gesture.DOUBLE_TAP) }, onFolderSwipeUp = onFolderSwipeUp)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .multiTouchGestures { gesture(it) }
            .pointerInput(Unit) {
                // Deslizar hacia arriba / abajo (la acción se elige en Ajustes → Gestos)
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -80.dp.toPx()) gesture(Gesture.SWIPE_UP)
                        else if (total > 80.dp.toPx()) gesture(Gesture.SWIPE_DOWN)
                    },
                ) { _, dragAmount -> total += dragAmount }
            },
    ) {
        if (look.searchBar == SearchBarPosition.TOP) SearchBar(onSearch = onSearch, onVoiceSearch = onVoiceSearch, top = true, pixel = cl.nono.launcher.ui.theme.LocalPixelOptions.current.searchBar)

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            // Cada casilla y cada widget se ubica por posición exacta (los widgets ocupan varias)
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .pageEffect(look.effect, pagerState, page)
                    .padding(horizontal = look.marginH.dp, vertical = look.marginV.dp)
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

        if (look.indicator == PageIndicatorStyle.AUTO) {
            // Como en Pixel: los puntos aparecen solo mientras deslizas
            val shown by animateFloatAsState(if (pagerState.isScrollInProgress) 1f else 0f, label = "dots")
            Box(Modifier.graphicsLayer { alpha = shown }) {
                PageIndicator(count = pages.size, current = pagerState.currentPage, style = PageIndicatorStyle.DOTS, fraction = pagerState.currentPageOffsetFraction)
            }
        } else PageIndicator(count = pages.size, current = pagerState.currentPage, style = look.indicator, fraction = pagerState.currentPageOffsetFraction)

        // Dock estilo Pixel: sin fondo y sin nombres.
        // Al arrastrar al borde de un ícono, los demás se corren para dejar espacio (vista previa).
        var dockSlotWidth by remember { mutableStateOf(0f) }
        val dockShift: Map<Int, Int> = run {
            val hov = drag.hovered
            val item = drag.item
            if (!drag.isDragging || item == null || hov !is DropTarget.ToSlot) return@run emptyMap()
            val slot = hov.slot as? Slot.Dock ?: return@run emptyMap()
            val side = drag.side
            val existing = dock.getOrNull(slot.index)
            if (side == 0 || existing == null || existing == item) return@run emptyMap()
            val from = ((drag.source as? DragSource.FromSlot)?.slot as? Slot.Dock)?.index
            val preview = Reorder.dockInsert(dock, item, slot.index, side, from) ?: return@run emptyMap()
            // Cuánto se corre cada ícono (en casilleros)
            val used = BooleanArray(preview.size)
            buildMap {
                dock.forEachIndexed { i, k ->
                    if (k == null || i == from) return@forEachIndexed
                    val j = preview.indices.firstOrNull { !used[it] && preview[it] == k && !(it == preview.indexOf(item) && k == item) }
                    if (j != null) { used[j] = true; if (j != i) put(i, j - i) }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = (look.marginH + 4).dp)
                .dockBackground(look)
                .onGloballyPositioned { if (dock.isNotEmpty()) dockSlotWidth = it.size.width / dock.size.toFloat() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dock.forEachIndexed { index, key ->
                val shift by animateFloatAsState((dockShift[index] ?: 0) * dockSlotWidth, label = "dockShift")
                // El corrimiento va solo en el ícono: la casilla (donde se suelta) no se mueve
                SlotCell(key, Slot.Dock(index), appsByKey, folders, drag, onTapItem, itemMenu, emptyMenu, style.noLabel(),
                    Modifier.weight(1f).height(style.iconSize + 20.dp), onEmptyTap,
                    onDoubleTap = { gesture(Gesture.DOUBLE_TAP) }, onFolderSwipeUp = onFolderSwipeUp,
                    shiftX = { shift })
            }
        }

        if (look.searchBar == SearchBarPosition.BOTTOM) SearchBar(onSearch = onSearch, onVoiceSearch = onVoiceSearch, pixel = cl.nono.launcher.ui.theme.LocalPixelOptions.current.searchBar)
        else Spacer(Modifier.height(12.dp))
    }
}

/**
 * Gestos con dos dedos: pellizcar, separar, y deslizar arriba/abajo.
 * Se mira antes que los íconos (pase "Initial") para que no los confundan con un toque.
 */
private fun Modifier.multiTouchGestures(onGesture: (Gesture) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var start: List<Offset>? = null
        var fired = false
        val threshold = 70.dp.toPx()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val p = pressed.take(2).map { it.position }
                val s = start ?: p.also { start = it }
                if (!fired) {
                    val d0 = (s[0] - s[1]).getDistance().coerceAtLeast(1f)
                    val d1 = (p[0] - p[1]).getDistance()
                    val dy = (p[0].y + p[1].y) / 2f - (s[0].y + s[1].y) / 2f
                    val g = when {
                        d1 < d0 * 0.65f -> Gesture.PINCH_IN
                        d1 > d0 * 1.5f -> Gesture.PINCH_OUT
                        dy < -threshold && kotlin.math.abs(d1 - d0) < d0 * 0.25f -> Gesture.TWO_UP
                        dy > threshold && kotlin.math.abs(d1 - d0) < d0 * 0.25f -> Gesture.TWO_DOWN
                        else -> null
                    }
                    if (g != null) { fired = true; onGesture(g) }
                }
                // Con dos dedos, ni las pantallas ni los íconos reaccionan
                event.changes.forEach { it.consume() }
            } else if (!fired) {
                start = null
            }
        } while (event.changes.any { it.pressed })
    }
}

/** Fondo del dock elegido en Ajustes. */
@Composable
private fun Modifier.dockBackground(look: HomeLook): Modifier {
    val color = when (look.dockBackground) {
        DockBackground.NONE -> return this
        DockBackground.LIGHT -> Color.White.copy(alpha = 0.22f)
        DockBackground.DARK -> Color.Black.copy(alpha = 0.32f)
        DockBackground.THEME -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
    }
    return this.clip(RoundedCornerShape(look.dockRadius.dp)).background(color).padding(horizontal = 4.dp, vertical = 2.dp)
}

/** Efecto al pasar de pantalla (fundido, cubo, zoom, pila). */
private fun Modifier.pageEffect(effect: PageEffect, state: PagerState, page: Int): Modifier =
    if (effect == PageEffect.NORMAL) this else graphicsLayer {
        val o = (state.currentPage - page) + state.currentPageOffsetFraction
        val a = kotlin.math.abs(o).coerceIn(0f, 1f)
        when (effect) {
            PageEffect.FADE -> alpha = 1f - a
            PageEffect.ZOOM -> {
                scaleX = 1f - 0.15f * a; scaleY = 1f - 0.15f * a; alpha = 1f - 0.5f * a
            }
            PageEffect.CUBE -> {
                cameraDistance = 12f * density
                transformOrigin = TransformOrigin(if (o > 0) 1f else 0f, 0.5f)
                rotationY = -90f * o.coerceIn(-1f, 1f)
            }
            PageEffect.STACK -> if (o < 0) {
                // La pantalla que entra aparece "desde atrás"
                translationX = o * size.width
                val s = 0.85f + 0.15f * (1f - a)
                scaleX = s; scaleY = s; alpha = 1f - a
            }
            PageEffect.NORMAL -> Unit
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
    onDoubleTap: () -> Unit,
    onFolderSwipeUp: ((String) -> Unit)?,
    shiftX: () -> Float = { 0f },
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
                onSwipeUp = if (onFolderSwipeUp != null && Keys.isFolder(key)) ({ onFolderSwipeUp(key) }) else null,
                modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = shiftX() }.alpha(if (hidden) 0f else 1f),
            ) {
                ItemVisual(key, appsByKey, folders, style)
            }
        } else {
            EmptyCell(menu = emptyMenu, modifier = Modifier.fillMaxSize(), onTap = onEmptyTap, onDoubleTap = onDoubleTap)
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int, style: PageIndicatorStyle = PageIndicatorStyle.DOTS, fraction: Float = 0f) {
    if (count <= 1 || style == PageIndicatorStyle.NONE) { Spacer(Modifier.height(18.dp)); return }
    if (style == PageIndicatorStyle.NUMBER) {
        Text(
            "${current + 1} / $count",
            style = WallpaperTextStyle.copy(fontSize = 12.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        )
        return
    }
    if (style == PageIndicatorStyle.LINE) {
        val track = 72.dp
        val seg = track / count
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(track, 3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                Box(
                    Modifier
                        .offset(x = seg * (current + fraction).coerceIn(0f, (count - 1).toFloat()))
                        .size(seg, 3.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
        return
    }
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
private fun SearchBar(onSearch: () -> Unit, onVoiceSearch: () -> Unit, top: Boolean = false, pixel: Boolean = false) {
    if (pixel) { PixelSearchBar(onSearch, onVoiceSearch, top); return }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = if (top) 8.dp else 4.dp, bottom = if (top) 4.dp else 12.dp)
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

/**
 * Barra de búsqueda como la de los Pixel: píldora con la "G" de la app de Google
 * (se toma del ícono de la app instalada), micrófono y Lens.
 */
@Composable
private fun PixelSearchBar(onSearch: () -> Unit, onVoiceSearch: () -> Unit, top: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val colors = MaterialTheme.colorScheme
    val gIcon = remember {
        runCatching {
            context.packageManager.getApplicationIcon("com.google.android.googlequicksearchbox")
                .toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = if (top) 8.dp else 6.dp, bottom = if (top) 4.dp else 14.dp)
            .height(56.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .clickable(onClick = onSearch)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (gIcon != null) Image(gIcon, contentDescription = "Google", modifier = Modifier.size(32.dp).clip(CircleShape))
        else Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onVoiceSearch) {
            Icon(painterResource(R.drawable.ic_mic), contentDescription = "Búsqueda por voz", tint = colors.onSurfaceVariant)
        }
        IconButton(onClick = { cl.nono.launcher.LauncherIntents.lens(context) }) {
            Icon(Icons.Filled.CameraAlt, contentDescription = "Google Lens", tint = colors.onSurfaceVariant)
        }
    }
}
