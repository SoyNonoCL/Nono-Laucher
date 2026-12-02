package cl.nono.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.nono.launcher.data.AppCategories
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.Folder
import cl.nono.launcher.ui.drag.DragController
import cl.nono.launcher.ui.drag.DraggableItem
import java.text.Normalizer

/**
 * Cajón de apps estilo Pixel:
 * buscador (busca en ambos perfiles) · pestañas Personal/Trabajo · filtros por categoría ·
 * tus carpetas arriba · apps en orden alfabético.
 */
@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    folders: Map<String, Folder>,
    appsByKey: Map<String, AppInfo>,
    columns: Int,
    style: IconStyle,
    hasWorkProfile: Boolean,
    workPaused: Boolean,
    onSetWorkPaused: (Boolean) -> Unit,
    onLaunch: (AppInfo) -> Unit,
    menuFor: (AppInfo) -> List<MenuAction>,
    folderMenu: (Folder) -> List<MenuAction>,
    onOpenFolder: (Folder) -> Unit,
    onWebSearch: (String) -> Unit,
    onClose: () -> Unit,
    drag: DragController,
    onDragStarted: () -> Unit,
    modifier: Modifier = Modifier,
    recentKeys: List<String> = emptyList(),
    topKeys: List<String> = emptyList(),
    showSuggestions: Boolean = true,
    customCategories: List<String> = emptyList(),
    categoryMenu: (String) -> List<MenuAction> = { emptyList() },
    drawerMenu: List<MenuAction> = emptyList(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var workTab by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val close by rememberUpdatedState(onClose)
    val colors = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()

    if (!hasWorkProfile) workTab = false
    LaunchedEffect(workTab, category) { gridState.scrollToItem(0) }

    val searching = query.isNotBlank()
    val tabApps = remember(apps, workTab) { apps.filter { it.isWork == workTab } }
    val categories = remember(tabApps) {
        val present = tabApps.map { it.category }.toSet()
        AppCategories.ALL.filter { it in present } + (present - AppCategories.ALL.toSet()).sorted()
    }
    if (category != null && category !in categories) category = null

    // Carpetas del cajón que tienen apps de esta pestaña
    val tabFolders = remember(folders, tabApps) {
        val keys = tabApps.map { it.key }.toSet()
        folders.values
            .map { it.copy(apps = it.apps.filter { k -> k in keys }) }
            .filter { it.apps.isNotEmpty() }
            .sortedBy { it.name.lowercase() }
    }
    val inFolders = remember(tabFolders) { tabFolders.flatMap { it.apps }.toSet() }

    val shownApps = remember(apps, tabApps, query, category, inFolders) {
        when {
            // La búsqueda encuentra apps de ambos perfiles, incluso dentro de carpetas
            searching -> {
                val q = normalize(query.trim())
                apps.filter { normalize(it.label).contains(q) }
            }
            category != null -> tabApps.filter { it.category == category }
            else -> tabApps.filter { it.key !in inFolders }
        }
    }
    val shownFolders = if (!searching && category == null) tabFolders else emptyList()

    // Si la lista ya está arriba del todo y sigues tirando hacia abajo, se cierra
    val pullToClose = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 250f) { pulled = 0f; close() }
                } else {
                    pulled = 0f
                }
                return Offset.Zero
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .systemBarsPadding()
            .imePadding(),
    ) {
        // Manilla superior: deslizar hacia abajo para cerrar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 60.dp.toPx()) close() },
                    ) { _, dy -> total += dy }
                }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.onSurfaceVariant.copy(alpha = 0.4f)),
            )
        }

        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Buscar apps") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Borrar búsqueda")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                val first = shownApps.firstOrNull()
                if (first != null) onLaunch(first) else if (searching) onWebSearch(query)
            }),
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHigh,
                unfocusedContainerColor = colors.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        )
            // Menú ⋮: nueva carpeta, nueva categoría, ajustes del cajón
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Opciones del cajón") }
                ActionMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, actions = drawerMenu)
            }
        }

        if (!searching) {
            // Pestañas Personal / Trabajo (solo si hay perfil de trabajo)
            if (hasWorkProfile) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .padding(4.dp),
                ) {
                    Tab("Personal", selected = !workTab, Modifier.weight(1f)) { workTab = false; category = null }
                    Tab("Trabajo", selected = workTab, Modifier.weight(1f)) { workTab = true; category = null }
                }
            }

            // Interruptor de las apps de trabajo
            if (workTab) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (workPaused) colors.errorContainer else colors.surfaceContainer)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (workPaused) "Apps de trabajo en pausa" else "Apps de trabajo activas",
                        color = if (workPaused) colors.onErrorContainer else colors.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = !workPaused, onCheckedChange = { onSetWorkPaused(!it) })
                }
            }

            // Filtros por categoría
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                item {
                    CategoryChip("Todas", selected = category == null, menu = emptyList()) { category = null }
                }
                items(categories) { c ->
                    // Las categorías tuyas se pueden renombrar o eliminar manteniéndolas presionadas
                    CategoryChip(c, selected = category == c, menu = if (c in customCategories) categoryMenu(c) else emptyList()) {
                        category = if (category == c) null else c
                    }
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .alpha(if (workTab && workPaused && !searching) 0.5f else 1f)
                .nestedScroll(pullToClose),
        ) {
            // Recientes y más usadas (solo en "Todas", sin buscar)
            if (showSuggestions && !searching && category == null) {
                val tabKeys = tabApps.associateBy { it.key }
                val recent = recentKeys.mapNotNull { tabKeys[it] }.take(columns)
                val top = topKeys.mapNotNull { tabKeys[it] }.filter { it !in recent }.take(columns)
                listOf("Recientes" to recent, "Más usadas" to top).forEach { (title, list) ->
                    if (list.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "h:$title") {
                            Text(
                                title,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
                            )
                        }
                        items(list, key = { "$title:" + it.key }) { app ->
                            DraggableItem(
                                key = app.key,
                                source = DragSource.FromDrawer,
                                controller = drag,
                                menu = menuFor(app),
                                onTap = { onLaunch(app) },
                                onDragStarted = onDragStarted,
                                modifier = Modifier.padding(vertical = 4.dp),
                            ) { AppVisual(app, style) }
                        }
                    }
                }
                if (recent.isNotEmpty() || top.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h:todas") {
                        Text(
                            "Todas las apps",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 2.dp),
                        )
                    }
                }
            }

            // Tus carpetas primero
            items(shownFolders, key = { "dfolder:" + it.id }) { folder ->
                TapMenuItem(
                    menu = folderMenu(folder),
                    onTap = { onOpenFolder(folder) },
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    FolderVisual(folder, appsByKey, style)
                }
            }
            items(shownApps, key = { it.key }) { app ->
                // Mantener presionado y arrastrar → el cajón se esconde y la pones en el escritorio
                DraggableItem(
                    key = app.key,
                    source = DragSource.FromDrawer,
                    controller = drag,
                    menu = menuFor(app),
                    onTap = { onLaunch(app) },
                    onDragStarted = onDragStarted,
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    AppVisual(app, style)
                }
            }
            if (!searching && shownApps.isEmpty() && shownFolders.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "No hay apps aquí",
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }
            // Como en Pixel: opción para buscar en la web lo que escribiste
            if (searching) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceContainer)
                            .clickable { onWebSearch(query) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Buscar \"$query\" en Google", color = colors.onSurface)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** Chip de categoría; si tiene menú, se abre manteniéndolo presionado. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(text: String, selected: Boolean, menu: List<MenuAction>, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                .then(
                    if (selected) Modifier
                    else Modifier.border(1.dp, colors.outline, RoundedCornerShape(8.dp)),
                )
                .combinedClickable(onClick = onClick, onLongClick = { if (menu.isNotEmpty()) open = true })
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            )
        }
        ActionMenu(expanded = open, onDismiss = { open = false }, actions = menu)
    }
}

@Composable
private fun Tab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private val accents = Regex("\\p{Mn}+")

private fun normalize(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, "").lowercase()
