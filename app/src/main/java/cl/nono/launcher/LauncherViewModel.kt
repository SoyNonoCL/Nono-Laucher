package cl.nono.launcher

import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import cl.nono.launcher.data.Reorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.nono.launcher.badges.Badges
import cl.nono.launcher.data.AppCategories
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.AppRepository
import cl.nono.launcher.data.AutoFolders
import cl.nono.launcher.data.BackupManager
import cl.nono.launcher.data.ORIGINAL_ICON
import cl.nono.launcher.icons.CustomIcons
import cl.nono.launcher.icons.IconPackManager
import cl.nono.launcher.icons.ThemedIcons
import cl.nono.launcher.widgets.WidgetHub
import cl.nono.launcher.widgets.WidgetItem
import cl.nono.launcher.widgets.WidgetSpace
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.DropTarget
import cl.nono.launcher.data.Folder
import cl.nono.launcher.data.GridReflow
import cl.nono.launcher.data.HomeLayoutStore
import cl.nono.launcher.data.Keys
import cl.nono.launcher.data.Slot
import cl.nono.launcher.data.UserPrefs
import cl.nono.launcher.update.UpdateController
import cl.nono.launcher.update.UpdateState
import cl.nono.launcher.weather.Weather
import cl.nono.launcher.weather.WeatherRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import java.util.UUID

/**
 * El "cerebro" del launcher: guarda el estado (apps, escritorio, dock, carpetas,
 * apariencia, perfil de trabajo, clima) y las acciones. La interfaz solo lee de aquí.
 */
class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = UserPrefs(app)
    private val repo = AppRepository(app, prefs)
    private val store = HomeLayoutStore(app)
    private val collator = Collator.getInstance(Locale.getDefault())

    /** Una sola carga a la vez: dos cargas juntas dibujaban los mismos íconos al mismo tiempo y a veces salían vacíos. */
    private val refreshMutex = kotlinx.coroutines.sync.Mutex()
    @Volatile private var refreshQueued = false

    /** Apps tal como vienen del sistema (sin nombres ni categorías personalizadas). */
    private var rawApps: List<AppInfo> = emptyList()

    /** Todas las apps (ambos perfiles), con tus nombres y en orden alfabético. */
    var apps by mutableStateOf<List<AppInfo>>(emptyList())
        private set

    var appsByKey by mutableStateOf<Map<String, AppInfo>>(emptyMap())
        private set

    // ---------- Distribución y apariencia ----------

    var grid by mutableStateOf(prefs.gridSpec)
        private set
    var drawerColumns by mutableStateOf(prefs.drawerColumns)
        private set
    var homeAppearance by mutableStateOf(prefs.appearance(UserPrefs.HOME))
        private set
    var drawerAppearance by mutableStateOf(prefs.appearance(UserPrefs.DRAWER))
        private set

    var pages by mutableStateOf<List<List<String?>>>(emptyList())
        private set
    var dock by mutableStateOf<List<String?>>(emptyList())
        private set

    /** Carpetas del escritorio/dock: id → carpeta. */
    var folders by mutableStateOf(store.loadFolders())
        private set

    /** Widgets del escritorio. */
    var widgets by mutableStateOf(store.loadWidgets())
        private set

    /** Carpetas del cajón: id → carpeta. */
    var drawerFolders by mutableStateOf(store.loadFolders(drawer = true))
        private set

    /** Carpetas automáticas por marca (Google, Microsoft, Motorola, Meta). */
    var autoFolders by mutableStateOf<List<Folder>>(emptyList())
        private set

    /** Accesos directos fijados (páginas web, etc.). Están en appsByKey pero no en el cajón. */
    private var shortcuts: List<AppInfo> = emptyList()
    private var rawShortcuts: List<AppInfo> = emptyList()
    private var links: List<AppInfo> = emptyList()
    private var linkSignature = 0
    private val linkStore = cl.nono.launcher.data.CustomLinkStore(app)

    /** Categorías que creaste tú. */
    var customCategories by mutableStateOf(prefs.customCategories)
        private set

    /** Apps abiertas hace poco y las que más abres (desde Nono). */
    var recentKeys by mutableStateOf<List<String>>(emptyList())
        private set
    var topKeys by mutableStateOf<List<String>>(emptyList())
        private set
    var showSuggestions by mutableStateOf(prefs.showSuggestions)
        private set

    // ---------- Perfil de trabajo ----------

    var hasWorkProfile by mutableStateOf(false)
        private set
    var workPaused by mutableStateOf(false)
        private set

    // ---------- Clima ----------

    var weather by mutableStateOf<Weather?>(null)
        private set
    var weatherEnabled by mutableStateOf(prefs.weatherEnabled)
        private set

    var glanceStyle by mutableStateOf(prefs.glanceStyle)
        private set
    var showClock by mutableStateOf(prefs.showClock)
        private set
    var iconShape by mutableStateOf(prefs.iconShape)
        private set

    /** Globitos de notificaciones activados (y con permiso). */
    var badgesOn by mutableStateOf(false)
        private set
    private var lastWeatherFetch = 0L

    // Si se instala/actualiza algo (también un pack de íconos), se vuelve a leer todo
    /** Apps recién instaladas que hay que poner en el escritorio. */
    private val newlyInstalled = mutableListOf<Pair<String, android.os.UserHandle>>()

    private val unregisterChanges = repo.registerChanges(
        onChange = { pkgs ->
            pkgs.forEach(repo::invalidatePackage)
            // Solo si se actualizó el pack de íconos hay que volver a leerlo
            if (prefs.iconPack != null && prefs.iconPack in pkgs) { IconPackManager.clearCache(); repo.invalidateAllIcons() }
            scheduleRefresh()
        },
        onAdded = { pkg, user -> if (prefs.addNewApps) newlyInstalled += pkg to user },
    )

    // ---------- Detalles del escritorio ----------

    var homeLook by mutableStateOf(prefs.homeLook)
        private set

    // ---------- F, G, H, I ----------

    var menuStyle by mutableStateOf(prefs.menuStyle)
        private set
    var showAppShortcuts by mutableStateOf(prefs.showAppShortcuts)
        private set
    var badgeLook by mutableStateOf(prefs.badgeLook)
        private set

    /** Paquetes que llevan globito (mensajería, correo, calendario… o los que elegiste). */
    var showRam by mutableStateOf(prefs.showRam)
        private set
    var showMedia by mutableStateOf(prefs.showMedia)
        private set
    var pixelOptions by mutableStateOf(prefs.pixelOptions)
        private set
    var haptics by mutableStateOf(prefs.haptics)
        private set
    var showSwap by mutableStateOf(prefs.showSwap)
        private set

    var badgeAllowed by mutableStateOf<Set<String>>(emptySet())
        private set
    var searchTap by mutableStateOf(prefs.searchTap)
        private set
    var drawerOptions by mutableStateOf(prefs.drawerOptions)
        private set
    var folderLook by mutableStateOf(prefs.folderLook)
        private set

    /** Qué hace cada gesto (se lee en cada uso, por si lo cambiaste en Ajustes). */
    fun gestureAction(g: Gesture): Pair<GestureAction, String?> = GestureAction.parse(prefs.gesture(g))

    /** Accesos directos fijados (para la búsqueda). */
    fun pinnedShortcuts(): List<AppInfo> = shortcuts + links.mapNotNull { appsByKey[it.key] }

    // ---------- Accesos directos creados en Nono ----------

    /** Crea un acceso a un sitio web (baja el logo del sitio) y lo pone en el escritorio. */
    fun createWebLink(label: String, url: String, onDone: () -> Unit) {
        viewModelScope.launch {
            addLink(cl.nono.launcher.data.LinkFactory.web(label, url))
            onDone()
        }
    }

    fun createSettingLink(option: cl.nono.launcher.data.SettingOption) = addLink(cl.nono.launcher.data.LinkFactory.setting(option))

    private fun addLink(link: cl.nono.launcher.data.CustomLink) {
        linkStore.add(link)
        store.addPendingPin(link.key)
        toast("\"${link.label}\" se agregó al escritorio")
        refreshApps()
    }

    /** Borra un acceso creado en Nono (sale del escritorio y de las carpetas). */
    fun deleteLink(app: AppInfo) {
        val id = app.link?.id ?: return
        linkStore.remove(id)
        refreshApps()
    }

    suspend fun appShortcuts(app: AppInfo) = repo.appShortcuts(app)

    fun launchAppShortcut(s: cl.nono.launcher.data.AppShortcut) {
        repo.launchAppShortcut(s)
        prefs.recordLaunch(s.app.key)
        refreshUsage()
    }

    /** Pone un atajo de app en el escritorio (con el 📌 del menú). */
    fun pinAppShortcutToHome(s: cl.nono.launcher.data.AppShortcut) {
        val key = repo.pinAppShortcut(s)
        if (key == null) { toast("No se pudo fijar el atajo"); return }
        store.addPendingPin(key)
        toast("\"${s.label}\" se agregó al escritorio")
        refreshApps()
    }

    // ---------- Deshacer ----------

    /** Lo último que quitaste (se puede deshacer por unos segundos). */
    data class UndoAction(val message: String, val undo: () -> Unit, val onExpire: () -> Unit)

    var undoAction by mutableStateOf<UndoAction?>(null)
        private set
    private var undoJob: kotlinx.coroutines.Job? = null

    private fun offerUndo(message: String, undo: () -> Unit, onExpire: () -> Unit = {}) {
        undoJob?.cancel()
        undoAction?.onExpire?.invoke()
        undoAction = UndoAction(message, undo, onExpire)
        undoJob = viewModelScope.launch {
            delay(5000)
            val a = undoAction
            undoAction = null
            a?.onExpire?.invoke()
        }
    }

    fun undo() {
        val a = undoAction ?: return
        undoJob?.cancel()
        undoAction = null
        a.undo()
    }

    /** Foto del escritorio para volver atrás. */
    private fun layoutSnapshot(): () -> Unit {
        val p0 = pages
        val d0 = dock
        val f0 = folders
        return {
            pages = p0; dock = d0; folders = f0
            store.savePages(p0, grid.columns, grid.rows)
            store.saveDock(d0)
            store.saveFolders(f0)
        }
    }

    /** Suelta los accesos directos que ya no están en el escritorio (cuando ya no se puede deshacer). */
    private fun syncPinned() {
        if (shortcuts.isNotEmpty()) repo.keepPinned(shortcuts, shortcutKeys(Layout()))
    }

    private fun labelOf(key: String): String = when {
        Keys.isSettings(key) -> "Ajustes"
        Keys.isFolder(key) -> folders[Keys.folderId(key)]?.name ?: "Carpeta"
        else -> appsByKey[key]?.label ?: "App"
    }

    /** Para saber si cambió algo de los íconos (pack, temáticos, colores, elegidos a mano). */
    private var iconSignature = iconSignatureNow()

    private fun iconSignatureNow(): String {
        val app = getApplication<Application>()
        return listOf(
            prefs.iconPack.orEmpty(),
            prefs.iconShape.name,
            prefs.themedIcons.toString(),
            if (prefs.themedIcons) ThemedIcons.signature(app) else "",
            prefs.iconOverrides().hashCode().toString(),
            maxOf(prefs.appearance(UserPrefs.HOME).iconSize, prefs.appearance(UserPrefs.DRAWER).iconSize).toString(),
        ).joinToString("|")
    }


    /** Cada vez que vuelves a la pantalla de inicio. */
    fun onResume() {
        ensureJwLinks()
        weatherEnabled = prefs.weatherEnabled
        glanceStyle = prefs.glanceStyle
        showClock = prefs.showClock
        showRam = prefs.showRam
        showMedia = prefs.showMedia
        pixelOptions = prefs.pixelOptions
        haptics = prefs.haptics
        showSwap = prefs.showSwap
        iconShape = prefs.iconShape
        badgesOn = prefs.badgesEnabled && Badges.hasPermission(getApplication())
        if (badgesOn) Badges.reconnect(getApplication())
        homeAppearance = prefs.appearance(UserPrefs.HOME)
        drawerAppearance = prefs.appearance(UserPrefs.DRAWER)
        drawerColumns = prefs.drawerColumns
        applyGridIfChanged()
        showSuggestions = prefs.showSuggestions
        homeLook = prefs.homeLook
        menuStyle = prefs.menuStyle
        showAppShortcuts = prefs.showAppShortcuts
        badgeLook = prefs.badgeLook
        searchTap = prefs.searchTap
        drawerOptions = prefs.drawerOptions
        folderLook = prefs.folderLook
        viewModelScope.launch { BackupManager.autoBackupIfDue(getApplication(), prefs) }
        applyCustomizations()
        refreshUsage()
        // Accesos directos nuevos (de Chrome, Brave, etc., o creados en Ajustes de Nono) → al escritorio
        if (store.hasPendingPins() || linkStore.signature() != linkSignature) refreshApps()
        // Cambiaste el pack, los temáticos o el fondo → volver a pintar los íconos
        val sig = iconSignatureNow()
        if (sig != iconSignature) {
            iconSignature = sig
            refreshApps()
        }
        addSettingsIconOnce()   // por si lo pediste de nuevo desde Ajustes de Nono
        refreshWorkState()
        refreshWeather(force = false)
        val app = getApplication<Application>()
        if (UpdateController.state.value is UpdateState.NeedsPermission &&
            app.packageManager.canRequestPackageInstalls()
        ) {
            UpdateController.installPending(app)
        } else {
            UpdateController.check(app, manual = false)
        }
    }

    /** Si cambiaste la grilla en Ajustes de Nono, reacomoda los íconos. */
    private fun applyGridIfChanged() {
        val spec = prefs.gridSpec
        if (spec == grid) return
        val (p, d) = GridReflow.reflow(pages, grid.columns, dock, spec)
        grid = spec
        pages = p
        dock = d
        store.savePages(p, spec.columns, spec.rows)
        store.saveDock(d)
        fitWidgets()
    }

    // ---------- Ahorro: no trabajar cuando Nono no está a la vista ----------

    private var visible = false
    private var pendingRefresh = false
    private var refreshJob: kotlinx.coroutines.Job? = null

    /** Lo llama la pantalla principal al aparecer (onStart) y al esconderse (onStop). */
    fun setVisible(v: Boolean) {
        visible = v
        if (v && pendingRefresh) { pendingRefresh = false; refreshApps() }
    }

    /**
     * Una app se instaló o actualizó. Si Nono está escondido (por ejemplo, Play Store actualizando
     * de noche), se espera a que vuelvas al inicio; si está a la vista, se juntan los cambios seguidos.
     */
    private fun scheduleRefresh() {
        if (!visible) { pendingRefresh = true; return }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch { delay(600); refreshApps() }
    }

    private fun updateBadgeAllowed() {
        val on = prefs.badgeForcedOn
        val off = prefs.badgeForcedOff
        val cats = prefs.categoryOverrides()
        badgeAllowed = rawApps.filter {
            cl.nono.launcher.badges.BadgeFilter.allowed(it.packageName, cats[it.key] ?: it.autoCategory, on, off)
        }.mapTo(HashSet()) { it.packageName }
    }

    /** Android pide memoria: se sueltan las cachés que se pueden volver a armar. */
    fun onTrimMemory(level: Int) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) IconPackManager.trimCache()
    }


    fun refreshApps() {
        viewModelScope.launch {
            // Si ya hay una carga en curso y otra esperando, esta sobra
            if (refreshMutex.isLocked && refreshQueued) return@launch
            refreshQueued = refreshMutex.isLocked
            refreshMutex.lock()
            refreshQueued = false
            try { doRefreshApps() } finally { refreshMutex.unlock() }
        }
    }


    private suspend fun doRefreshApps() {
        run {
            rawApps = repo.loadApps()
            rawShortcuts = repo.loadShortcuts()
            linkSignature = linkStore.signature()
            links = withContext(Dispatchers.Default) { repo.loadLinks() }
            applyCustomizations()
            refreshWorkState()
            placePendingPins()
            placeNewlyInstalled()

            // Primera vez que se abre: armar el dock con las apps básicas
            if (!store.isInitialized() && rawApps.isNotEmpty()) {
                edit {
                    val defaults = repo.defaultDock(rawApps, grid.dockSize)
                    for (i in d.indices) d[i] = defaults.getOrNull(i)
                }
                store.setInitialized()
            }
            addSettingsIconOnce()
            removeUninstalled()
            removeDeadWidgets()
        }
    }

    /** Aplica tus nombres y categorías, y ordena alfabéticamente. */
    private fun applyCustomizations() {
        reloadSettingsIcon()
        updateBadgeAllowed()
        val labels = prefs.customLabels()
        val categories = prefs.categoryOverrides()
        val valid = AppCategories.ALL.toSet() + prefs.customCategories
        val hidden = prefs.hiddenApps
        val all = rawApps
            .map { it.copy(label = labels[it.key] ?: it.originalLabel, category = categories[it.key]?.takeIf { c -> c in valid } ?: it.autoCategory) }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
        // Las apps ocultas no salen en el cajón ni en la búsqueda (sí en el escritorio, si las dejaste ahí)
        apps = all.filter { it.key !in hidden }
        shortcuts = rawShortcuts.map { it.copy(label = labels[it.key] ?: it.originalLabel) }
        val myLinks = links.map { it.copy(label = labels[it.key] ?: it.originalLabel) }
        appsByKey = (all + shortcuts + myLinks).associateBy { it.key }
        customCategories = prefs.customCategories
        rebuildAutoFolders()
    }

    private fun rebuildAutoFolders() {
        val inManual = drawerFolders.values.flatMap { it.apps }.toSet()
        val excluded = prefs.autoFolderExcluded
        // Carpeta JW: va primero y no depende de las carpetas por marca
        val jw = if (!prefs.jwFolder) null else cl.nono.launcher.data.JwFolder.build(
            apps, cl.nono.launcher.data.JwFolder.linkKeys(getApplication()).filter { it in appsByKey }, excluded, inManual,
        )
        val brands = if (!prefs.autoFolders) emptyList()
        else AutoFolders.build(apps.filterNot { jw != null && it.key in jw.apps }, excluded, inManual)
        autoFolders = (listOfNotNull(jw) + brands)
            .map { it.copy(apps = Reorder.applyOrder(it.apps, prefs.autoFolderOrder(it.id))) }
    }

    /** Crea (una vez) los accesos a los sitios de la carpeta JW. */
    private fun ensureJwLinks() {
        if (!prefs.jwFolder) return
        viewModelScope.launch {
            if (cl.nono.launcher.data.JwFolder.ensureLinks(getApplication())) refreshApps()
        }
    }

    /** Pone en el escritorio los accesos directos que llegaron mientras estabas en otra app. */
    private fun placePendingPins() {
        val pending = store.takePendingPins()
        if (pending.isEmpty()) return
        edit {
            for (key in pending) {
                if (slotOf(key) != null) continue
                findFreeCell(p)?.let { (pg, i) -> p[pg][i] = key }
            }
        }
    }

    /** Como Pixel: una app recién instalada aparece sola en el escritorio. */
    private fun placeNewlyInstalled() {
        if (newlyInstalled.isEmpty()) return
        val wanted = newlyInstalled.toList()
        newlyInstalled.clear()
        if (!prefs.addNewApps) return
        edit {
            for ((pkg, user) in wanted) {
                apps.filter { it.packageName == pkg && it.user == user && !it.isShortcut }
                    .filter { slotOf(it.key) == null }
                    .forEach { app -> findFreeCell(p)?.let { (pg, i) -> p[pg][i] = app.key } }
            }
        }
    }

    private fun refreshUsage() {
        val (counts, times) = prefs.usageStats()
        recentKeys = times.entries.sortedByDescending { it.value }.map { it.key }.take(12)
        topKeys = counts.entries.sortedByDescending { it.value }.map { it.key }.take(12)
    }

    private fun refreshWorkState() {
        hasWorkProfile = repo.workProfile() != null
        workPaused = repo.isWorkPaused()
    }

    fun changeWorkPaused(paused: Boolean) {
        if (!repo.setWorkPaused(paused)) {
            toast("No se pudo. Nono debe ser tu pantalla de inicio predeterminada")
            return
        }
        viewModelScope.launch {
            delay(800)
            refreshWorkState()
            refreshApps()
        }
    }

    // =====================================================================
    //  Edición del escritorio: todos los cambios pasan por edit { ... }
    // =====================================================================

    /** Copia editable del escritorio, dock y carpetas. */
    private inner class Layout {
        val p: List<MutableList<String?>> = pages.map { it.toMutableList() }
        val d: MutableList<String?> = dock.toMutableList()
        val f: MutableMap<String, Folder> = folders.toMutableMap()

        operator fun get(slot: Slot): String? = when (slot) {
            is Slot.Home -> p.getOrNull(slot.page)?.getOrNull(slot.index)
            is Slot.Dock -> d.getOrNull(slot.index)
        }

        operator fun set(slot: Slot, value: String?) {
            when (slot) {
                is Slot.Home -> if (slot.page in p.indices && slot.index in p[slot.page].indices) p[slot.page][slot.index] = value
                is Slot.Dock -> if (slot.index in d.indices) d[slot.index] = value
            }
        }

        fun slotOf(key: String): Slot? {
            for ((page, cells) in p.withIndex()) {
                val i = cells.indexOf(key)
                if (i >= 0) return Slot.Home(page, i)
            }
            val i = d.indexOf(key)
            return if (i >= 0) Slot.Dock(i) else null
        }

        /** Saca una app de una carpeta. Si queda con 1 app, la carpeta se deshace. */
        fun takeOutOfFolder(folderId: String, appKey: String) {
            val folder = f[folderId] ?: return
            val rest = folder.apps - appKey
            if (rest.size >= 2) {
                f[folderId] = folder.copy(apps = rest)
            } else {
                f.remove(folderId)
                slotOf(folder.key)?.let { this[it] = rest.firstOrNull() }
            }
        }

        fun newFolder(apps: List<String>): Folder {
            val folder = Folder(UUID.randomUUID().toString().take(8), "Carpeta", apps)
            f[folder.id] = folder
            return folder
        }
    }

    private fun edit(block: Layout.() -> Unit) {
        val l = Layout()
        l.block()
        // Los accesos directos quitados se sueltan cuando vence el "Deshacer" (ver syncPinned)
        if (l.p != pages) { pages = l.p; store.savePages(l.p, grid.columns, grid.rows) }
        if (l.d != dock) { dock = l.d; store.saveDock(l.d) }
        if (l.f != folders) { folders = l.f.toMap(); store.saveFolders(folders) }
    }

    /**
     * Soltaste algo arrastrado. Reglas (como en Pixel):
     * - espacio vacío → se mueve ahí
     * - app sobre app → se crea una carpeta
     * - app sobre carpeta → entra a la carpeta
     * - carpeta/ajustes sobre algo ocupado → intercambian lugar
     */
    fun drop(key: String, source: DragSource, target: DropTarget, side: Int = 0) {
        when (target) {
            is DropTarget.InFolder -> Unit   // lo maneja la carpeta abierta
            DropTarget.Uninstall -> appsByKey[key]?.let { uninstall(it) }

            DropTarget.Remove -> {
                val restore = layoutSnapshot()
                edit {
                when (source) {
                    is DragSource.FromSlot -> {
                        this[source.slot] = null
                        if (Keys.isFolder(key)) f.remove(Keys.folderId(key))
                    }
                    is DragSource.FromFolder -> takeOutOfFolder(source.folderId, key)
                    DragSource.FromDrawer -> Unit
                }
                }
                if (source !is DragSource.FromDrawer) offerUndo("Se quitó ${labelOf(key)}", restore, ::syncPinned)
            }

            is DropTarget.ToSlot -> edit {
                val slot = target.slot
                if (slot is Slot.Home && grid.isReserved(slot.page, slot.index)) return@edit
                if (slot is Slot.Home && isCovered(slot.page, slot.index)) return@edit
                if (source is DragSource.FromSlot && source.slot == slot) return@edit
                val existing = this[slot]

                fun removeFromSource() {
                    when (source) {
                        is DragSource.FromSlot -> this[source.slot] = null
                        is DragSource.FromFolder -> takeOutOfFolder(source.folderId, key)
                        DragSource.FromDrawer -> Unit
                    }
                }

                // Dock: soltar en el borde de un ícono = meterlo entre medio (los demás se corren)
                if (slot is Slot.Dock && side != 0 && existing != null && existing != key) {
                    val fromDock = (source as? DragSource.FromSlot)?.slot as? Slot.Dock
                    val newDock = Reorder.dockInsert(d, key, slot.index, side, fromDock?.index)
                    if (newDock == null) {
                        toast("El dock está lleno: suéltala al centro de un ícono para hacer una carpeta")
                        return@edit
                    }
                    if (fromDock == null) removeFromSource()
                    for (i in d.indices) d[i] = newDock[i]
                    return@edit
                }

                when {
                    existing == null -> {
                        removeFromSource()
                        this[slot] = key
                    }
                    Keys.isApp(key) && Keys.isFolder(existing) -> {
                        val folderId = Keys.folderId(existing)
                        if (source is DragSource.FromFolder && source.folderId == folderId) return@edit
                        val folder = f[folderId] ?: return@edit
                        removeFromSource()
                        f[folderId] = folder.copy(apps = folder.apps + key)
                    }
                    Keys.isApp(key) && Keys.isApp(existing) -> {
                        if (existing == key) return@edit
                        removeFromSource()
                        val stillThere = this[slot] ?: run { this[slot] = key; return@edit }
                        this[slot] = newFolder(listOf(stillThere, key)).key
                    }
                    source is DragSource.FromSlot -> {
                        this[source.slot] = existing
                        this[slot] = key
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun shortcutKeys(l: Layout): Set<String> =
        (l.p.flatten() + l.d + l.f.values.flatMap { it.apps }).filterNotNull().filter { Keys.isShortcut(it) }.toSet()

    /** Quitar lo que hay en una casilla (desde el menú). Si es carpeta, se elimina. */
    fun removeAt(slot: Slot) {
        val key = Layout()[slot] ?: return
        val label = labelOf(key)
        val restore = layoutSnapshot()
        edit {
            this[slot] = null
            if (Keys.isFolder(key)) f.remove(Keys.folderId(key))
        }
        offerUndo("Se quitó $label", restore, ::syncPinned)
    }

    fun removeFromFolder(folderId: String, appKey: String) = edit { takeOutOfFolder(folderId, appKey) }

    // ---------- Ordenar dentro de las carpetas ----------

    /** Nuevo orden de una carpeta del escritorio. */
    fun reorderFolder(folderId: String, order: List<String>) = edit {
        val folder = f[folderId] ?: return@edit
        f[folderId] = folder.copy(apps = Reorder.mergeSubset(folder.apps, order))
    }

    fun sortFolderAZ(folderId: String) {
        val folder = folders[folderId] ?: return
        reorderFolder(folderId, Reorder.alphabetical(folder.apps, ::labelOf))
    }

    /** Nuevo orden de una carpeta del cajón (propia o automática). [order] puede ser solo las de una pestaña. */
    fun reorderDrawerFolder(folderId: String, order: List<String>) {
        if (Keys.isAutoFolder(folderId)) {
            val current = autoFolders.firstOrNull { it.id == folderId } ?: return
            prefs.setAutoFolderOrder(folderId, Reorder.mergeSubset(current.apps, order))
            rebuildAutoFolders()
        } else editDrawerFolders {
            val folder = this[folderId] ?: return@editDrawerFolders
            this[folderId] = folder.copy(apps = Reorder.mergeSubset(folder.apps, order))
        }
    }

    fun sortDrawerFolderAZ(folderId: String, visible: List<String>) =
        reorderDrawerFolder(folderId, Reorder.alphabetical(visible, ::labelOf))

    fun renameFolder(folderId: String, name: String) = edit {
        val folder = f[folderId] ?: return@edit
        f[folderId] = folder.copy(name = name)
    }

    // =====================================================================
    //  Widgets
    // =====================================================================

    private fun isCovered(page: Int, index: Int) = widgets.any { it.covers(page, index, grid.columns) }

    private fun saveWidgets(list: List<WidgetItem>) {
        widgets = list
        store.saveWidgets(list)
    }

    /** ¿Cabe un widget de ese tamaño ahí? */
    fun canPlaceWidget(page: Int, col: Int, row: Int, spanX: Int, spanY: Int, ignoreId: Int? = null) =
        WidgetSpace.isFree(grid, pages, widgets, WidgetItem(-1, page, col, row, spanX, spanY), ignoreId)

    /** Pone un widget nuevo. Si ahí no cabe, busca otro lugar. false = no hay espacio. */
    fun addWidget(item: WidgetItem): Boolean {
        val spot = if (WidgetSpace.isFree(grid, pages, widgets, item)) item
        else WidgetSpace.findFree(grid, pages, widgets, item.spanX, item.spanY, item.page)?.copy(id = item.id)
        if (spot == null) {
            WidgetHub.delete(getApplication(), item.id)
            toast("No hay espacio para ese widget. Haz espacio o achica la grilla")
            return false
        }
        saveWidgets(widgets + spot)
        if (spot.page != item.page) toast("Se agregó en la pantalla ${spot.page + 1}")
        return true
    }

    /** Primer lugar libre para un widget (para agregarlo con un toque). */
    fun freeWidgetSpot(spanX: Int, spanY: Int, preferPage: Int): WidgetItem? =
        WidgetSpace.findFree(grid, pages, widgets, spanX, spanY, preferPage)

    fun moveWidget(id: Int, page: Int, col: Int, row: Int): Boolean {
        val w = widgets.firstOrNull { it.id == id } ?: return false
        val moved = w.copy(page = page, col = col, row = row)
        if (!WidgetSpace.isFree(grid, pages, widgets, moved, ignoreId = id)) return false
        saveWidgets(widgets.map { if (it.id == id) moved else it })
        return true
    }

    fun resizeWidget(id: Int, col: Int, row: Int, spanX: Int, spanY: Int): Boolean {
        val w = widgets.firstOrNull { it.id == id } ?: return false
        val resized = w.copy(col = col, row = row, spanX = spanX, spanY = spanY)
        if (!WidgetSpace.isFree(grid, pages, widgets, resized, ignoreId = id)) {
            toast("No cabe: hay íconos u otro widget en el camino")
            return false
        }
        saveWidgets(widgets.map { if (it.id == id) resized else it })
        return true
    }

    fun removeWidget(id: Int) {
        val w = widgets.firstOrNull { it.id == id } ?: return
        saveWidgets(widgets.filter { it.id != id })
        // El widget se borra de verdad cuando vence el "Deshacer"
        offerUndo(
            "Se quitó el widget",
            undo = { if (widgets.none { it.id == id }) saveWidgets(widgets + w) },
            onExpire = { if (widgets.none { it.id == id }) WidgetHub.delete(getApplication(), id) },
        )
    }

    /** Si desinstalaste la app de un widget, se quita. */
    private fun removeDeadWidgets() {
        val dead = widgets.filter { WidgetHub.info(getApplication(), it.id) == null }
        if (dead.isEmpty()) return
        dead.forEach { WidgetHub.delete(getApplication(), it.id) }
        saveWidgets(widgets - dead.toSet())
    }

    /** Después de cambiar la grilla: acomoda los widgets y saca íconos que quedaron debajo. */
    private fun fitWidgets() {
        if (widgets.isEmpty()) return
        val (placed, dropped) = WidgetSpace.fit(grid, widgets)
        dropped.forEach { WidgetHub.delete(getApplication(), it.id) }
        if (dropped.isNotEmpty()) toast("Un widget no cupo en la grilla nueva y se quitó")
        if (placed != widgets) saveWidgets(placed)
        edit {
            val under = mutableListOf<String>()
            for (w in widgets) for (i in w.cells(grid.columns)) {
                p.getOrNull(w.page)?.getOrNull(i)?.let { under += it; p[w.page][i] = null }
            }
            for (key in under) {
                val spot = p.withIndex().firstNotNullOfOrNull { (pg, cells) ->
                    cells.indices.firstOrNull { cells[it] == null && !grid.isReserved(pg, it) && !isCovered(pg, it) }?.let { pg to it }
                }
                if (spot != null) p[spot.first][spot.second] = key
                else d.indexOfFirst { it == null }.takeIf { it >= 0 }?.let { d[it] = key }
            }
        }
    }

    // =====================================================================
    //  Carpetas del cajón
    // =====================================================================

    private fun editDrawerFolders(block: MutableMap<String, Folder>.() -> Unit) {
        val m = drawerFolders.toMutableMap()
        m.block()
        // Una app vive en una sola carpeta del cajón; carpetas vacías se borran
        m.values.removeAll { it.apps.isEmpty() }
        if (m != drawerFolders) {
            drawerFolders = m.toMap()
            store.saveFolders(drawerFolders, drawer = true)
        }
        rebuildAutoFolders()
    }

    /** Mete la app en una carpeta del cajón (existente o nueva). */
    fun addToDrawerFolder(app: AppInfo, folderId: String?, newName: String?) = editDrawerFolders {
        for ((id, f) in toMap()) if (app.key in f.apps) this[id] = f.copy(apps = f.apps - app.key)
        if (folderId != null) {
            val f = this[folderId] ?: return@editDrawerFolders
            this[folderId] = f.copy(apps = f.apps + app.key)
        } else {
            val id = UUID.randomUUID().toString().take(8)
            this[id] = Folder(id, newName?.trim().takeUnless { it.isNullOrEmpty() } ?: "Carpeta", listOf(app.key))
        }
    }

    fun removeFromDrawerFolder(folderId: String, appKey: String) = editDrawerFolders {
        val f = this[folderId] ?: return@editDrawerFolders
        this[folderId] = f.copy(apps = f.apps - appKey)
    }

    fun renameDrawerFolder(folderId: String, name: String) = editDrawerFolders {
        val f = this[folderId] ?: return@editDrawerFolders
        this[folderId] = f.copy(name = name)
    }

    fun deleteDrawerFolder(folderId: String) {
        val f = drawerFolders[folderId] ?: return
        editDrawerFolders { remove(folderId) }
        offerUndo("Se eliminó la carpeta ${f.name}", undo = { editDrawerFolders { this[folderId] = f } })
    }

    // ---------- Apps ocultas ----------

    fun hideApp(app: AppInfo) {
        prefs.hiddenApps = prefs.hiddenApps + app.key
        applyCustomizations()
        offerUndo("${app.label} está oculta", undo = {
            prefs.hiddenApps = prefs.hiddenApps - app.key
            applyCustomizations()
        })
    }

    // =====================================================================

    /**
     * Pone el ícono de ajustes en el último espacio libre del dock (solo una vez:
     * si lo quitas, no vuelve solo; se recupera desde Ajustes de Nono).
     */
    private fun addSettingsIconOnce() {
        if (prefs.settingsIconAdded || rawApps.isEmpty()) return
        prefs.settingsIconAdded = true
        edit {
            if (slotOf(LauncherConfig.SETTINGS_KEY) != null) return@edit
            val free = d.indexOfLast { it == null }
            if (free >= 0) d[free] = LauncherConfig.SETTINGS_KEY
        }
    }

    /** Si desinstalaste una app, desaparece del escritorio, del dock y de las carpetas. */
    private fun removeUninstalled() {
        // Si Android entregó la lista vacía (pasa al arrancar o con poca memoria), no se borra nada
        if (rawApps.isEmpty() || appsByKey.isEmpty()) return
        val valid = appsByKey.keys
        // Si el perfil de trabajo está en pausa, sus apps pueden no aparecer: no las borramos
        val shortcutsVisible = repo.canUseShortcuts()
        fun gone(k: String) = k !in valid && !(workPaused && k.contains('#')) &&
            !(Keys.isShortcut(k) && !shortcutsVisible)
        edit {
            for (folder in f.values.toList()) {
                val ok = folder.apps.filterNot { gone(it) }
                if (ok == folder.apps) continue
                if (ok.size >= 2) {
                    f[folder.id] = folder.copy(apps = ok)
                } else {
                    f.remove(folder.id)
                    slotOf(folder.key)?.let { this[it] = ok.firstOrNull() }
                }
            }
            fun keep(k: String) = when {
                Keys.isSettings(k) -> true
                Keys.isFolder(k) -> Keys.folderId(k) in f
                else -> !gone(k)
            }
            for (page in p) for (i in page.indices) page[i]?.let { if (!keep(it)) page[i] = null }
            for (i in d.indices) d[i]?.let { if (!keep(it)) d[i] = null }
            f.keys.retainAll { id -> slotOf(Keys.FOLDER_PREFIX + id) != null }
        }
        editDrawerFolders {
            for ((id, f) in toMap()) this[id] = f.copy(apps = f.apps.filterNot { gone(it) })
        }
    }

    private fun findFreeCell(grid: List<List<String?>>): Pair<Int, Int>? {
        for ((p, page) in grid.withIndex()) {
            val idx = page.indices.firstOrNull { page[it] == null && !this.grid.isReserved(p, it) && !isCovered(p, it) }
            if (idx != null) return p to idx
        }
        return null
    }

    // ---------- Clima ----------

    fun hasLocationPermission() = WeatherRepository.hasPermission(getApplication())

    fun refreshWeather(force: Boolean) {
        if (!weatherEnabled) { weather = null; return }
        if (!hasLocationPermission()) return
        val now = System.currentTimeMillis()
        // El clima se pide como mucho una vez por hora (ahorra ubicación e internet)
        if (!force && weather != null && now - lastWeatherFetch < 60 * 60 * 1000) return
        lastWeatherFetch = now
        viewModelScope.launch {
            WeatherRepository.fetch(getApplication())?.let { weather = it }
        }
    }

    // ---------- Acciones sobre apps ----------

    fun launch(app: AppInfo) {
        repo.launch(app)
        prefs.recordLaunch(app.key)
        refreshUsage()
    }
    fun openAppInfo(app: AppInfo) = repo.openAppInfo(app)
    fun uninstall(app: AppInfo) = repo.uninstall(app)

    /** Cambia el nombre que se muestra. null o vacío = nombre original. */
    fun rename(app: AppInfo, newLabel: String?) {
        val clean = newLabel?.trim()?.takeIf { it.isNotEmpty() && it != app.originalLabel }
        prefs.setCustomLabel(app.key, clean)
        applyCustomizations()
    }

    // ---------- Íconos ----------

    /** Ícono de un pack. */
    fun setIconFromPack(app: AppInfo, pack: String, name: String) =
        setIconOverride(app, "pack:$pack|$name")

    /** Ícono original de la app (aunque haya pack general o temáticos). */
    fun setIconOriginal(app: AppInfo) = setIconOverride(app, ORIGINAL_ICON)

    /** Vuelve a lo automático (pack general / temáticos / original). */
    fun resetIcon(app: AppInfo) = setIconOverride(app, null)

    fun hasCustomIcon(app: AppInfo) = app.key in prefs.iconOverrides()

    fun setIconFromGallery(app: AppInfo, uri: android.net.Uri) {
        viewModelScope.launch {
            val path = CustomIcons.saveFromGallery(getApplication(), uri, app.key)
            if (path == null) toast("No se pudo usar esa imagen") else setIconOverride(app, "file:$path")
        }
    }

    // ---------- Ícono de Ajustes de Nono (dock) ----------

    var settingsIcon by mutableStateOf<cl.nono.launcher.ui.SettingsIconSpec>(cl.nono.launcher.ui.SettingsIconSpec.Preset(cl.nono.launcher.ui.SettingsPresets.DEFAULT))
        private set

    /** Para usar la pantalla "Cambiar ícono": se presenta como la app Ajustes (así los packs sugieren su ícono). */
    val settingsAsApp: AppInfo by lazy {
        AppInfo(
            key = LauncherConfig.SETTINGS_KEY, label = "Ajustes de Nono", originalLabel = "Ajustes de Nono",
            packageName = "com.android.settings",
            component = android.content.ComponentName("com.android.settings", "com.android.settings.Settings"),
            user = android.os.Process.myUserHandle(),
            icon = androidx.compose.ui.graphics.ImageBitmap(1, 1),
        )
    }

    fun setSettingsPreset(id: String) = setIconOverride(settingsAsApp, "preset:$id")

    fun reloadSettingsIcon() {
        val v = prefs.iconOverrides()[LauncherConfig.SETTINGS_KEY]
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            settingsIcon = withContext(Dispatchers.IO) {
                val px = (56 * ctx.resources.displayMetrics.density).toInt()
                val bmp: android.graphics.Bitmap? = when {
                    v == null || v == ORIGINAL_ICON -> null
                    v.startsWith("preset:") -> null
                    v.startsWith("file:") -> CustomIcons.load(v.removePrefix("file:"))?.let {
                        cl.nono.launcher.icons.IconRenderer.mask(android.graphics.Bitmap.createScaledBitmap(it, px, px, true), prefs.iconShape)
                    }
                    v.startsWith("pack:") -> v.removePrefix("pack:").split('|', limit = 2).let { x ->
                        runCatching { cl.nono.launcher.icons.IconPackManager.loadDrawable(ctx, x[0], x.getOrElse(1) { "" })?.toBitmap(px, px) }.getOrNull()
                    }
                    else -> null
                }
                when {
                    bmp != null -> cl.nono.launcher.ui.SettingsIconSpec.Picture(bmp.asImageBitmap())
                    v?.startsWith("preset:") == true -> cl.nono.launcher.ui.SettingsIconSpec.Preset(v.removePrefix("preset:"))
                    else -> cl.nono.launcher.ui.SettingsIconSpec.Preset(cl.nono.launcher.ui.SettingsPresets.DEFAULT)
                }
            }
        }
    }

    private fun setIconOverride(app: AppInfo, value: String?) {
        // Si había una imagen de galería, se borra el archivo viejo
        prefs.iconOverrides()[app.key]?.takeIf { it.startsWith("file:") && it != value }
            ?.let { CustomIcons.delete(it.removePrefix("file:")) }
        prefs.setIconOverride(app.key, value)
        if (app.key == LauncherConfig.SETTINGS_KEY) { reloadSettingsIcon(); return }
        iconSignature = iconSignatureNow()
        refreshApps()
    }

    // ---------- Categorías propias ----------

    fun createCategory(name: String, keys: Collection<String>) {
        val clean = name.trim().takeIf { it.isNotEmpty() } ?: return
        prefs.customCategories = prefs.customCategories + clean
        keys.forEach { prefs.setCategory(it, clean) }
        applyCustomizations()
    }

    fun renameCategory(old: String, new: String) {
        val clean = new.trim().takeIf { it.isNotEmpty() && it != old } ?: return
        prefs.categoryOverrides().filterValues { it == old }.keys.forEach { prefs.setCategory(it, clean) }
        prefs.customCategories = prefs.customCategories.map { if (it == old) clean else it }
        applyCustomizations()
    }

    fun deleteCategory(name: String) {
        prefs.categoryOverrides().filterValues { it == name }.keys.forEach { prefs.setCategory(it, null) }
        prefs.customCategories = prefs.customCategories - name
        applyCustomizations()
    }

    // ---------- Carpetas del cajón: nuevas y automáticas ----------

    fun createDrawerFolder(name: String, keys: Collection<String>) {
        if (keys.isEmpty()) return
        val id = UUID.randomUUID().toString().take(8)
        editDrawerFolders {
            for ((fid, f) in toMap()) this[fid] = f.copy(apps = f.apps.filterNot { it in keys })
            this[id] = Folder(id, name.trim().ifEmpty { "Carpeta" }, keys.toList())
        }
        rebuildAutoFolders()
    }

    /** Saca una app de una carpeta automática (no vuelve a entrar sola). */
    fun excludeFromAutoFolder(appKey: String) {
        prefs.autoFolderExcluded = prefs.autoFolderExcluded + appKey
        rebuildAutoFolders()
    }

    fun disableAutoFolders() {
        prefs.autoFolders = false
        rebuildAutoFolders()
    }

    /** Cambia la categoría. null = automática. */
    fun setCategory(app: AppInfo, category: String?) {
        prefs.setCategory(app.key, category?.takeIf { it != app.autoCategory })
        if (category != null && category !in AppCategories.ALL) prefs.customCategories = prefs.customCategories + category
        applyCustomizations()
    }

    // ---------- Añadir desde el menú del cajón ----------

    fun addToHome(app: AppInfo) {
        if (pages.any { app.key in it }) {
            toast("${app.label} ya está en el escritorio")
            return
        }
        val free = findFreeCell(pages)
        if (free == null) {
            toast("El escritorio está lleno")
            return
        }
        val (p, idx) = free
        edit { this[Slot.Home(p, idx)] = app.key }
        toast("${app.label} agregada a la pantalla ${p + 1}")
    }

    fun addToDock(app: AppInfo) {
        if (app.key in dock) {
            toast("${app.label} ya está en el dock")
            return
        }
        val free = dock.indexOfFirst { it == null }
        if (free < 0) {
            toast("El dock está lleno. Quita una app primero")
            return
        }
        edit { d[free] = app.key }
        toast("${app.label} agregada al dock")
    }

    private fun toast(msg: String) {
        Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
    }

    override fun onCleared() {
        unregisterChanges()
    }

    // Va al final: así todo lo de arriba ya existe cuando se cargan las apps
    init {
        ensureJwLinks()
        // Carga el escritorio y lo ajusta a la grilla elegida (también mueve
        // lo que hubiera en la fila de "De un vistazo")
        val (cols, _) = store.savedDims()
        val (p, d) = GridReflow.reflow(store.loadPages(), cols, store.loadDock(), grid)
        pages = p
        dock = d
        store.savePages(p, grid.columns, grid.rows)
        store.saveDock(d)
        fitWidgets()
        refreshApps()
    }
}
