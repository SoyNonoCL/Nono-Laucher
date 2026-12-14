package cl.nono.launcher

import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import cl.nono.launcher.ui.LauncherScreen
import cl.nono.launcher.widgets.WidgetHub
import cl.nono.launcher.ui.theme.NonoTheme

/** Pantalla principal: es la que Android muestra al apretar "Inicio". */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    /** Cuenta las veces que se aprieta "Inicio" estando ya en el launcher. */
    private var homePresses by mutableIntStateOf(0)

    /** true si Nono ya estaba a la vista cuando apretaste Inicio (para el gesto "Inicio otra vez"). */
    private var homeWasVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Barras del sistema transparentes con íconos blancos (sobre el fondo de pantalla)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            NonoTheme(pixel = viewModel.pixelOptions) {
                LauncherScreen(viewModel = viewModel, homePresses = homePresses, homeWasVisible = { homeWasVisible })
            }
        }
    }

    /** Se llama cuando termina la configuración de un widget nuevo (true = aceptó). */
    var onWidgetConfigured: ((Boolean) -> Unit)? = null

    override fun onStart() {
        super.onStart()
        WidgetHub.startListening(this)   // para que los widgets se actualicen
        viewModel.setVisible(true)
        cl.nono.launcher.media.MediaHub.start(this)   // solo escucha lo que suena mientras Nono está a la vista
        // Fondo del día (si está activado y aún no se cambió hoy)
        lifecycleScope.launch { cl.nono.launcher.wallpapers.WallpaperApplier.maybeDaily(applicationContext) }
    }

    override fun onStop() {
        super.onStop()
        WidgetHub.stopListening(this)
        viewModel.setVisible(false)
        cl.nono.launcher.media.MediaHub.stop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
    }

    override fun onDestroy() {
        super.onDestroy()
        WidgetHub.clearViews()
    }

    @Deprecated("Los widgets usan el sistema antiguo de resultados")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WidgetHub.REQUEST_CONFIGURE) {
            onWidgetConfigured?.invoke(resultCode == RESULT_OK)
            onWidgetConfigured = null
        }
    }

    override fun onResume() {
        super.onResume()
        // Rotación de la pantalla de inicio (Ajustes de Nono → Escritorio)
        requestedOrientation = if (cl.nono.launcher.data.UserPrefs(this).allowRotation)
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER
        else
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        applyRefreshRate(cl.nono.launcher.data.UserPrefs(this).highRefresh)
        viewModel.onResume()
    }

    /**
     * Pantalla fluida: pide el modo de pantalla con más Hz (120 en tu Moto) a la misma resolución.
     * Apagado: Android decide (puede bajar a 60 Hz para ahorrar).
     */
    private fun applyRefreshRate(high: Boolean) {
        runCatching {
            val d = if (android.os.Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val current = d?.mode ?: return
            val best = d.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
            val attrs = window.attributes
            attrs.preferredDisplayModeId = if (high && best != null) best.modeId else 0
            window.attributes = attrs
            // Android 15+: que el sistema no baje los Hz por su cuenta mientras Nono está a la vista
            if (android.os.Build.VERSION.SDK_INT >= 35) window.isFrameRatePowerSavingsBalanced = !high
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeWasVisible = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            homePresses++
        }
    }
}
