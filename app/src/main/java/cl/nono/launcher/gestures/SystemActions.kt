package cl.nono.launcher.gestures

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast

/** Acciones del sistema para los gestos. */
object SystemActions {

    private fun statusBar(context: Context, method: String): Boolean = runCatching {
        @Suppress("WrongConstant")
        val sb = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod(method).invoke(sb)
        true
    }.getOrDefault(false)

    fun notifications(context: Context) {
        if (!statusBar(context, "expandNotificationsPanel")) {
            NonoAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }
    }

    fun quickSettings(context: Context) {
        if (!statusBar(context, "expandSettingsPanel")) {
            NonoAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        }
    }

    fun lockScreen(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            NonoAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        ) return
        askForAccessibility(context)
    }

    fun recents(context: Context) {
        if (!NonoAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_RECENTS)) askForAccessibility(context)
    }

    /** Lleva a Ajustes → Accesibilidad para activar "Nono Launcher (gestos)". */
    fun askForAccessibility(context: Context) {
        Toast.makeText(context, "Activa \"Nono Launcher (gestos)\" en Accesibilidad", Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // ---------- Linterna ----------

    private var torchOn = false
    private var torchListening = false

    fun flashlight(context: Context) {
        val cm = context.getSystemService(CameraManager::class.java) ?: return
        if (!torchListening) {
            torchListening = true
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torchOn = enabled }
            }, null)
        }
        val id = runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
        if (id == null) {
            Toast.makeText(context, "Este teléfono no tiene linterna", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { cm.setTorchMode(id, !torchOn) }
    }
}
