package cl.nono.launcher

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.AppRepository
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.DropTarget
import cl.nono.launcher.data.Folder
import cl.nono.launcher.data.HomeLayoutStore
import cl.nono.launcher.data.Keys
import cl.nono.launcher.data.Slot
import cl.nono.launcher.data.UserPrefs
import cl.nono.launcher.update.UpdateController
import cl.nono.launcher.update.UpdateState
import cl.nono.launcher.weather.Weather
import cl.nono.launcher.weather.WeatherRepository
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import java.util.UUID

/**
 * El "cerebro" del launcher: guarda el estado (apps, escritorio, dock, carpetas, clima)
 * y las acciones que se pueden hacer. La interfaz solo lee de aquí.
 */
class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppRepository(app)
    private val store = HomeLayoutStore(app)
    private val prefs = UserPrefs(app)
    private val collator = Collator.getInstance(Locale.getDefault())

    /** Apps tal como vienen del sistema (sin nombres personalizados). */
    private var rawApps: List<AppInfo> = emptyList()

    /** Todas las apps (para el cajón), con tus nombres y en orden alfabético. */
    var apps by mutableStateOf<List<AppInfo>>(emptyList())
        private set

    var appsByKey by mutableStateOf<Map<String, AppInfo>>(emptyMap())
        private set

    var pages by mutableStateOf(store.loadPages())
        private set

    var dock by mutableStateOf(store.loadDock())
        private set

    /** id de carpeta → carpeta. */
    var folders by mutableStateOf(store.loadFolders())
        private set

    var weather by mutableStateOf<Weather?>(null)
        private set

    var weatherEnabled by mutableStateOf(prefs.weatherEnabled)
        private set

    private var lastWeatherFetch = 0L

    private val changesCallback = repo.registerChanges { refreshApps() }

    init {
        freeReservedRow()
        refreshApps()
    }

    /** Cada vez que vuelves a la pantalla de inicio. */
    fun onResume() {
        weatherEnabled = prefs.weatherEnabled
        applyLabels()
        addSettingsIconOnce()   // por si lo pediste de nuevo desde Ajustes de Nono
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

    fun refreshApps() {
        viewModelScope.launch {
            rawApps = repo.loadApps()
            applyLabels()

            // Primera vez que se abre: armar el dock con las apps básicas
            if (!store.isInitialized() && rawApps.isNotEmpty()) {
                dock = repo.defaultDock(rawApps, LauncherConfig.DOCK_SIZE)
                store.saveDock(dock)
                store.setInitialized()
            }
            addSettingsIconOnce()
            removeUninstalled()
        }
    }

    private fun applyLabels() {
        val labels = prefs.customLabels()
        apps = rawApps
            .map { it.copy(label = labels[it.key] ?: it.originalLabel) }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
        appsByKey = apps.associateBy { it.key }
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
            is Slot.Home -> p[slot.page][slot.index]
            is Slot.Dock -> d[slot.index]
        }

        operator fun set(slot: Slot, value: String?) {
            when (slot) {
                is Slot.Home -> p[slot.page][slot.index] = value
                is Slot.Dock -> d[slot.index] = value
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
        if (l.p != pages) { pages = l.p; store.savePages(l.p) }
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
    fun drop(key: String, source: DragSource, target: DropTarget) {
        when (target) {
            DropTarget.Uninstall -> appsByKey[key]?.let { uninstall(it) }

            DropTarget.Remove -> edit {
                when (source) {
                    is DragSource.FromSlot -> {
                        this[source.slot] = null
                        if (Keys.isFolder(key)) f.remove(Keys.folderId(key))
                    }
                    is DragSource.FromFolder -> takeOutOfFolder(source.folderId, key)
                    DragSource.FromDrawer -> Unit
                }
            }

            is DropTarget.ToSlot -> edit {
                val slot = target.slot
                if (slot is Slot.Home && LauncherConfig.isReserved(slot.page, slot.index)) return@edit
                if (source is DragSource.FromSlot && source.slot == slot) return@edit
                val existing = this[slot]

                fun removeFromSource() {
                    when (source) {
                        is DragSource.FromSlot -> this[source.slot] = null
                        is DragSource.FromFolder -> takeOutOfFolder(source.folderId, key)
                        DragSource.FromDrawer -> Unit
                    }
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
                        // si sacarlo de su carpeta movió cosas, volvemos a leer la casilla
                        val stillThere = this[slot] ?: run { this[slot] = key; return@edit }
                        this[slot] = newFolder(listOf(stillThere, key)).key
                    }
                    source is DragSource.FromSlot -> {
                        // Intercambiar lugares
                        this[source.slot] = existing
                        this[slot] = key
                    }
                    else -> Unit
                }
            }
        }
    }

    /** Quitar lo que hay en una casilla (desde el menú). Si es carpeta, se elimina. */
    fun removeAt(slot: Slot) = edit {
        val key = this[slot] ?: return@edit
        this[slot] = null
        if (Keys.isFolder(key)) f.remove(Keys.folderId(key))
    }

    fun removeFromFolder(folderId: String, appKey: String) = edit { takeOutOfFolder(folderId, appKey) }

    fun renameFolder(folderId: String, name: String) = edit {
        val folder = f[folderId] ?: return@edit
        f[folderId] = folder.copy(name = name)
    }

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
        if (appsByKey.isEmpty()) return
        val valid = appsByKey.keys
        edit {
            for (folder in f.values.toList()) {
                val ok = folder.apps.filter { it in valid }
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
                else -> k in valid
            }
            for (page in p) for (i in page.indices) page[i]?.let { if (!keep(it)) page[i] = null }
            for (i in d.indices) d[i]?.let { if (!keep(it)) d[i] = null }
            // carpetas que ya no están en ninguna casilla
            f.keys.retainAll { id -> slotOf(Keys.FOLDER_PREFIX + id) != null }
        }
    }

    /**
     * La fila de arriba de la primera pantalla es para "De un vistazo".
     * Si tenías íconos ahí (versión anterior), se mueven a una casilla libre.
     */
    private fun freeReservedRow() {
        val grid = pages.map { it.toMutableList() }
        var changed = false
        for (i in 0 until LauncherConfig.GRID_COLUMNS) {
            val key = grid[0][i] ?: continue
            grid[0][i] = null
            changed = true
            findFreeCell(grid)?.let { (p, idx) -> grid[p][idx] = key }
        }
        if (changed) {
            pages = grid
            store.savePages(grid)
        }
    }

    private fun findFreeCell(grid: List<List<String?>>): Pair<Int, Int>? {
        for ((p, page) in grid.withIndex()) {
            val idx = page.indices.firstOrNull { page[it] == null && !LauncherConfig.isReserved(p, it) }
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
        if (!force && weather != null && now - lastWeatherFetch < 30 * 60 * 1000) return
        lastWeatherFetch = now
        viewModelScope.launch {
            WeatherRepository.fetch(getApplication())?.let { weather = it }
        }
    }

    // ---------- Acciones sobre apps ----------

    fun launch(app: AppInfo) = repo.launch(app)
    fun openAppInfo(app: AppInfo) = repo.openAppInfo(app)
    fun uninstall(app: AppInfo) = repo.uninstall(app)

    /** Cambia el nombre que se muestra. null o vacío = nombre original. */
    fun rename(app: AppInfo, newLabel: String?) {
        val clean = newLabel?.trim()?.takeIf { it.isNotEmpty() && it != app.originalLabel }
        prefs.setCustomLabel(app.key, clean)
        applyLabels()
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
        repo.unregister(changesCallback)
    }
}
