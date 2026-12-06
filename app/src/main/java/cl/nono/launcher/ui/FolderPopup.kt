package cl.nono.launcher.ui

import cl.nono.launcher.data.Reorder
import cl.nono.launcher.data.DropTarget
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import cl.nono.launcher.FolderBackground
import cl.nono.launcher.FolderLook
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.Folder
import cl.nono.launcher.ui.drag.DragController
import cl.nono.launcher.ui.drag.DraggableItem

/**
 * Carpeta abierta: nombre editable (tócalo para cambiarlo) y sus apps.
 * Mantén presionada una app y muévela dentro para cambiarla de lugar (las demás se corren);
 * sácala de la ventana para ponerla en el escritorio.
 */
@Composable
fun FolderPopup(
    folder: Folder,
    appsByKey: Map<String, AppInfo>,
    drag: DragController,
    dragSource: DragSource,
    style: IconStyle,
    onLaunch: (AppInfo) -> Unit,
    appMenu: (AppInfo) -> List<MenuAction>,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
    onDragStarted: () -> Unit,
    modifier: Modifier = Modifier,
    editableName: Boolean = true,
    look: FolderLook = FolderLook(),
    /** Guarda el nuevo orden (las apps visibles, en orden). */
    onReorder: ((List<String>) -> Unit)? = null,
    /** Botón "A–Z". */
    onSortAZ: (() -> Unit)? = null,
    /** Sacaste el ícono fuera de la ventana: se esconde para que lo sueltes en el escritorio. */
    onLeave: () -> Unit = {},
    /** true mientras la ventana está escondida (arrastrando hacia el escritorio). */
    hidden: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val cols = look.columns.coerceIn(3, 6)
    val (panel, onPanel) = when (look.background) {
        FolderBackground.THEME -> colors.surfaceContainer to colors.onSurface
        FolderBackground.LIGHT -> Color(0xFFF4F4F4) to Color(0xFF1B1B1B)
        FolderBackground.DARK -> Color(0xFF1E1E1E) to Color.White
        FolderBackground.GLASS -> Color.White.copy(alpha = 0.18f) to Color.White
    }
    val focus = LocalFocusManager.current
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    val nameFocus = remember { FocusRequester() }
    val apps = folder.apps.mapNotNull { appsByKey[it] }
    val baseKeys = apps.map { it.key }

    // ----- Reordenar arrastrando -----
    val myTarget = remember(folder.id) { DropTarget.InFolder(folder.id) }
    val draggedKey = drag.item
    val draggingMine = onReorder != null && !hidden && drag.isDragging && draggedKey != null && draggedKey in baseKeys
    var panelRect by remember { mutableStateOf(Rect.Zero) }
    val cellRects = remember { mutableStateMapOf<Int, Rect>() }
    var hoverIndex by remember { mutableStateOf<Int?>(null) }
    val order = if (draggingMine && hoverIndex != null) Reorder.move(baseKeys, draggedKey!!, hoverIndex!!) else baseKeys
    val latestOrder by rememberUpdatedState(order)
    val leave by rememberUpdatedState(onLeave)
    val reorder by rememberUpdatedState(onReorder)

    LaunchedEffect(draggingMine, drag.position) {
        if (!draggingMine) { hoverIndex = null; return@LaunchedEffect }
        val pos = drag.position
        if (panelRect != Rect.Zero && !panelRect.contains(pos)) {
            hoverIndex = null
            leave()
            return@LaunchedEffect
        }
        cellRects.entries.firstOrNull { it.value.contains(pos) }?.key?.let { hoverIndex = it }
    }
    DisposableEffect(myTarget) {
        drag.setHandler(myTarget) { key -> if (key in latestOrder) reorder?.invoke(latestOrder) }
        onDispose {
            drag.setHandler(myTarget, null)
            drag.unregister(myTarget)
        }
    }
    LaunchedEffect(hidden) { if (hidden) drag.unregister(myTarget) }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .fillMaxWidth()
                .onGloballyPositioned {
                    panelRect = it.boundsInRoot()
                    if (!hidden && onReorder != null) drag.register(myTarget, panelRect)
                }
                .clip(RoundedCornerShape(look.radius.dp))
                .background(panel)
                .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } } // no cerrar al tocar dentro
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
            // Nombre editable con un lápiz chico al lado
            if (look.showName) Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val titleStyle = MaterialTheme.typography.titleLarge
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val density = androidx.compose.ui.platform.LocalDensity.current
                val nameWidth = with(density) {
                    measurer.measure(name.ifEmpty { "Carpeta" }, titleStyle).size.width.toDp() + 8.dp
                }
                BasicTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onRename(it.ifBlank { "Carpeta" })
                    },
                    singleLine = true,
                    readOnly = !editableName,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = onPanel,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier
                        .width(nameWidth.coerceIn(40.dp, 260.dp))
                        .focusRequester(nameFocus),
                )
                if (editableName) Spacer(Modifier.width(6.dp))
                if (editableName) Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Cambiar nombre",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { nameFocus.requestFocus() },
                )
            }
            // Ordenar alfabéticamente
            if (onSortAZ != null && apps.size > 1) {
                androidx.compose.material3.TextButton(
                    onClick = onSortAZ,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                ) { Text("A–Z", color = onPanel.copy(alpha = 0.8f), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) }
            }
            }
            if (look.showName || onSortAZ != null) Spacer(Modifier.height(12.dp))
            val appStyle = style.copy(onWallpaper = look.background == FolderBackground.GLASS || look.background == FolderBackground.DARK)

            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                // Grilla propia: al reordenar, cada ícono conserva su estado (el que arrastras no se suelta)
                Layout(
                    content = {
                        order.forEachIndexed { index, k ->
                            val app = appsByKey[k] ?: return@forEachIndexed
                            key(k) {
                                DraggableItem(
                                    key = app.key,
                                    source = dragSource,
                                    controller = drag,
                                    menu = appMenu(app),
                                    onTap = { onLaunch(app) },
                                    onDragStarted = onDragStarted,
                                    modifier = Modifier
                                        .onGloballyPositioned { cellRects[index] = it.boundsInRoot() }
                                        .alpha(if (draggingMine && k == draggedKey) 0f else 1f),
                                ) {
                                    AppVisual(app, appStyle)
                                }
                            }
                        }
                    },
                ) { measurables, constraints ->
                    val w = constraints.maxWidth / cols
                    val placeables = measurables.map { it.measure(Constraints.fixedWidth(w)) }
                    val rowHeights = placeables.chunked(cols).map { r -> r.maxOf { it.height } }
                    layout(constraints.maxWidth, rowHeights.sum()) {
                        var y = 0
                        placeables.chunked(cols).forEachIndexed { r, row ->
                            row.forEachIndexed { c, p -> p.place(c * w, y) }
                            y += rowHeights[r]
                        }
                    }
                }
            }
        }
    }
}
