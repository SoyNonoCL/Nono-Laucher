package cl.nono.launcher.gestures

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Servicio de accesibilidad de Nono. Solo se usa para acciones que Android
 * no permite de otra forma (apagar la pantalla, apps recientes).
 * No lee el contenido de la pantalla: canRetrieveWindowContent = false.
 */
class NonoAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var instance: NonoAccessibilityService? = null

        fun isEnabled(context: Context): Boolean =
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?.contains(context.packageName + "/") == true

        fun perform(action: Int): Boolean = instance?.performGlobalAction(action) ?: false
    }
}
