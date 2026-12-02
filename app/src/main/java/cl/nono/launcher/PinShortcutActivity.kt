package cl.nono.launcher

import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import cl.nono.launcher.data.HomeLayoutStore
import cl.nono.launcher.data.Keys

/**
 * Android abre esta pantalla (invisible) cuando una app pide poner un acceso directo
 * en el escritorio: por ejemplo "Agregar a pantalla de inicio" en Chrome, Brave, Firefox o Edge.
 * Lo aceptamos y queda en la lista de pendientes; al volver al inicio aparece en el escritorio.
 */
class PinShortcutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = runCatching { launcherApps.getPinItemRequest(intent) }.getOrNull()
        val shortcut = request?.shortcutInfo
        if (request != null && request.isValid &&
            request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT && shortcut != null
        ) {
            if (runCatching { request.accept() }.getOrDefault(false)) {
                val serial = getSystemService(UserManager::class.java).getSerialNumberForUser(shortcut.userHandle)
                HomeLayoutStore(this).addPendingPin(Keys.shortcutKey(shortcut.`package`, shortcut.id, serial))
                Toast.makeText(this, "\"${shortcut.shortLabel}\" se agregó al escritorio", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
