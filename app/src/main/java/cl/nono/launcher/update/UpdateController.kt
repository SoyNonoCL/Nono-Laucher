package cl.nono.launcher.update

import android.content.Context
import cl.nono.launcher.BuildConfig
import cl.nono.launcher.data.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** En qué va la actualización. La interfaz muestra esto. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class NeedsPermission(val release: Release) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * Coordina las actualizaciones. Es único para toda la app, así el launcher
 * y la pantalla de ajustes ven el mismo estado.
 */
object UpdateController {

    /** Cada cuánto revisar sola (al volver a la pantalla de inicio). */
    private const val AUTO_INTERVAL_MS = 3 * 60 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null

    fun check(context: Context, manual: Boolean) {
        val app = context.applicationContext
        val prefs = UserPrefs(app)
        if (job?.isActive == true) return
        val now = System.currentTimeMillis()
        if (!manual && (!prefs.autoUpdate || now - prefs.lastUpdateCheck < AUTO_INTERVAL_MS)) return

        job = scope.launch {
            _state.value = UpdateState.Checking
            prefs.lastUpdateCheck = now
            try {
                val release = UpdateApi.latest()
                if (release == null || release.versionCode <= BuildConfig.VERSION_CODE) {
                    _state.value = if (manual) UpdateState.UpToDate else UpdateState.Idle
                    return@launch
                }
                if (!app.packageManager.canRequestPackageInstalls()) {
                    _state.value = UpdateState.NeedsPermission(release)
                    return@launch
                }
                downloadAndInstall(app, release)
            } catch (e: Exception) {
                _state.value = if (manual) UpdateState.Error(e.message ?: "Error desconocido") else UpdateState.Idle
            }
        }
    }

    /** Se llama cuando ya diste el permiso de instalar. */
    fun installPending(context: Context) {
        val pending = state.value as? UpdateState.NeedsPermission ?: return
        val app = context.applicationContext
        if (job?.isActive == true || !app.packageManager.canRequestPackageInstalls()) return
        job = scope.launch {
            try {
                downloadAndInstall(app, pending.release)
            } catch (e: Exception) {
                _state.value = UpdateState.Error(e.message ?: "Error desconocido")
            }
        }
    }

    private suspend fun downloadAndInstall(context: Context, release: Release) {
        _state.value = UpdateState.Downloading(release, 0f)
        val apk = UpdateApi.download(context, release) { p ->
            _state.value = UpdateState.Downloading(release, p)
        }
        _state.value = UpdateState.Installing(release)
        withContext(Dispatchers.IO) { UpdateApi.install(context, apk) }
    }

    fun dismiss() {
        _state.value = UpdateState.Idle
    }

    fun onInstallFailed(message: String) {
        _state.value = UpdateState.Error(message)
    }
}
