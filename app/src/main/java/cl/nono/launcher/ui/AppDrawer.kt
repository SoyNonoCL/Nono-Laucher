package cl.nono.launcher.ui

import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.foundation.verticalScroll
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
import cl.nono.launcher.DrawerLayout
import cl.nono.launcher.DrawerOptions
import cl.nono.launcher.data.AppCategories
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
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
    options: DrawerOptions = DrawerOptions(),
) {
    val searchFocus = remember { FocusRequester() }
    // Abrir el teclado al abrir el cajón (opcional)
    LaunchedEffect(options.showKeyboard) { if (options.showKeyboard) runCatching { searchFocus.requestFocus() } }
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

    // Sugerencias (se calculan acá para saber cuántos elementos van antes de la lista A–Z)
    val tabKeysMap = remember(tabApps) { tabApps.associateBy { it.key } }
    val showSugg = showSuggestions && !searching && category == null
    val recent = if (showSugg) recentKeys.mapNotNull { tabKeysMap[it] }.take(columns) else emptyList()
    val top = if (showSugg) topKeys.mapNotNull { tabKeysMap[it] }.filter { it !in recent }.take(columns) else emptyList()

    // Lista principal: carpetas primero, o mezcladas por nombre con las apps
    val mainEntries: List<Any> = remember(shownFolders, shownApps, options.foldersFirst) {
        if (options.foldersFirst) shownFolders + shownApps
        else (shownFolders + shownApps).sortedBy { normalize(if (it is Folder) it.name else (it as AppInfo).label) }
    }
    val pixel = cl.nono.launcher.ui.theme.LocalPixelOptions.current.drawer
    // Pixel: una sola fila de sugeridas, sin títulos, y una línea antes de la lista A–Z
    val pixelSuggested = if (pixel && showSugg) (recent + top).distinctBy { it.key }.take(columns) else emptyList()
    val prefixCount = if (pixel) (if (pixelSuggested.isNotEmpty()) pixelSuggested.size + 1 else 0)
    else (if (recent.isNotEmpty()) 1 + recent.size else 0) +
        (if (top.isNotEmpty()) 1 + top.size else 0) +
        (if (recent.isNotEmpty() || top.isNotEmpty()) 1 else 0)
    var categoryPicker by remember { mutableStateOf(false) }
    val paged = options.layout == DrawerLayout.PAGED && !searching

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
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp).focusRequester(searchFocus),
        )
            // Menú ⋮: nueva carpeta, nueva categoría, ajustes del cajón
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Opciones del cajón") }
                ActionMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    // Si los chips están escondidos, las categorías quedan aquí
                    actions = if (options.showChips || categories.isEmpty()) drawerMenu
                    else listOf(MenuAction(if (category == null) "Categorías" else "Categoría: $category", Icons.AutoMirrored.Filled.List) { categoryPicker = true }) + drawerMenu,
                )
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
            if (options.showChips) LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                item {
                    CategoryChip("Todas", selected = category == null, menu = emptyList(), asTab = options.filtersAsTabs) { category = null }
                }
                items(categories) { c ->
                    // Las categorías tuyas se pueden renombrar o eliminar manteniéndolas presionadas
                    CategoryChip(c, selected = category == c, menu = if (c in customCategories) categoryMenu(c) else emptyList(), asTab = options.filtersAsTabs) {
                        category = if (category == c) null else c
                    }
                }
            }
        }

        if (paged) {
            PagedDrawer(
                entries = mainEntries,
                columns = columns,
                appsByKey = appsByKey,
                style = style,
                drag = drag,
                menuFor = menuFor,
                folderMenu = folderMenu,
                onLaunch = onLaunch,
                onOpenFolder = onOpenFolder,
                onDragStarted = onDragStarted,
                modifier = Modifier.weight(1f).fillMaxWidth().alpha(if (workTab && workPaused) 0.5f else 1f),
            )
            return@Column
        }

        val scope = rememberCoroutineScope()
        Row(Modifier.weight(1f).fillMaxWidth()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .alpha(if (workTab && workPaused && !searching) 0.5f else 1f)
                .nestedScroll(pullToClose),
        ) {
            // Recientes y más usadas (solo en "Todas", sin buscar)
            if (pixel) {
                items(pixelSuggested, key = { "sug:" + it.key }) { app ->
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
                if (pixelSuggested.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h:linea") {
                        androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = colors.outlineVariant)
                    }
                }
            } else if (showSugg) {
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

            // Tus carpetas (primero o mezcladas) y las apps
            items(mainEntries, key = { if (it is Folder) "dfolder:" + it.id else (it as AppInfo).key }) { entry ->
                if (entry is Folder) {
                    TapMenuItem(
                        menu = folderMenu(entry),
                        onTap = { onOpenFolder(entry) },
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        FolderVisual(entry, appsByKey, style)
                    }
                    return@items
                }
                val app = entry as AppInfo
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
            // Barra A–Z al costado (toca o desliza para saltar a una letra)
            if (options.azBar && !searching && mainEntries.size > 20) {
                val letters = remember(mainEntries) {
                    mainEntries.map { firstLetter(if (it is Folder) it.name else (it as AppInfo).label) }.distinct()
                }
                AzBar(letters) { letter ->
                    val idx = mainEntries.indexOfFirst { firstLetter(if (it is Folder) it.name else (it as AppInfo).label) == letter }
                    if (idx >= 0) scope.launch { gridState.scrollToItem(prefixCount + idx) }
                }
            }
        }
    }
    if (categoryPicker) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { categoryPicker = false },
            title = { Text("Categorías") },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    (listOf<String?>(null) + categories).forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { category = c; categoryPicker = false }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(selected = category == c, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(c ?: "Todas")
                        }
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { categoryPicker = false }) { Text("Cerrar") } },
        )
    }
}

private fun firstLetter(label: String): String {
    val c = normalize(label).firstOrNull() ?: return "#"
    return if (c.isLetter()) c.uppercaseChar().toString() else "#"
}

/** Barra de letras A–Z. */
@Composable
private fun AzBar(letters: List<String>, onLetter: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var active by remember { mutableStateOf<String?>(null) }
    val current by rememberUpdatedState(letters)
    var height by remember { mutableStateOf(1) }
    fun pick(y: Float) {
        val list = current
        if (list.isEmpty()) return
        val i = ((y / height) * list.size).toInt().coerceIn(0, list.size - 1)
        if (active != list[i]) { active = list[i]; onLetter(list[i]) }
    }
    Box(Modifier.fillMaxHeight().width(28.dp)) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(28.dp)
                .padding(vertical = 8.dp)
                .onSizeChanged { height = it.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        pick(down.position.y)
                        do {
                            val e = awaitPointerEvent()
                            e.changes.forEach { if (it.pressed) { pick(it.position.y); it.consume() } }
                        } while (e.changes.any { it.pressed })
                        active = null
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { l ->
                Text(
                    l,
                    fontSize = 11.sp,
                    fontWeight = if (l == active) FontWeight.Bold else FontWeight.Normal,
                    color = if (l == active) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
    // Letra grande mientras deslizas
    active?.let { l ->
        androidx.compose.ui.window.Popup(alignment = Alignment.Center) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Text(l, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer) }
        }
    }
}

/** Cajón por páginas (como el del Nova "horizontal"). */
@Composable
private fun PagedDrawer(
    entries: List<Any>,
    columns: Int,
    appsByKey: Map<String, AppInfo>,
    style: IconStyle,
    drag: DragController,
    menuFor: (AppInfo) -> List<MenuAction>,
    folderMenu: (Folder) -> List<MenuAction>,
    onLaunch: (AppInfo) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onDragStarted: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier) {
        val cellH = style.iconSize + (if (style.showLabels) 34.dp else 14.dp) + 8.dp
        val rows = ((maxHeight - 40.dp) / cellH).toInt().coerceAtLeast(2)
        val perPage = rows * columns
        val pages = entries.chunked(perPage).ifEmpty { listOf(emptyList()) }
        val pager = rememberPagerState { pages.size }
        Column(Modifier.fillMaxSize()) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    pages[page].chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth().height(cellH)) {
                            row.forEach { entry ->
                                Box(Modifier.weight(1f)) {
                                    if (entry is Folder) {
                                        TapMenuItem(menu = folderMenu(entry), onTap = { onOpenFolder(entry) }) {
                                            FolderVisual(entry, appsByKey, style)
                                        }
                                    } else {
                                        val app = entry as AppInfo
                                        DraggableItem(
                                            key = app.key,
                                            source = DragSource.FromDrawer,
                                            controller = drag,
                                            menu = menuFor(app),
                                            onTap = { onLaunch(app) },
                                            onDragStarted = onDragStarted,
                                        ) { AppVisual(app, style) }
                                    }
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            // Puntitos de página
            Row(Modifier.fillMaxWidth().height(32.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                repeat(pages.size) { i ->
                    Box(
                        Modifier.padding(3.dp).size(if (i == pager.currentPage) 8.dp else 6.dp).clip(CircleShape)
                            .background(if (i == pager.currentPage) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.4f)),
                    )
                }
            }
        }
    }
}

/** Chip de categoría; si tiene menú, se abre manteniéndolo presionado. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(text: String, selected: Boolean, menu: List<MenuAction>, asTab: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    if (asTab) {
        // Estilo "pestañas": texto con una línea debajo de la elegida
        Box {
            Column(
                Modifier
                    .combinedClickable(onClick = onClick, onLongClick = if (menu.isNotEmpty()) ({ open = true }) else null)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(4.dp))
                Box(Modifier.height(3.dp).width(if (selected) 28.dp else 0.dp).clip(CircleShape).background(colors.primary))
            }
            ActionMenu(expanded = open, onDismiss = { open = false }, actions = menu)
        }
        return
    }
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
