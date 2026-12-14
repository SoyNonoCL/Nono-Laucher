package cl.nono.launcher.badges

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cuenta cuántas notificaciones tiene cada app, para los globitos sobre los íconos.
 * Solo mira cuántas hay por app: nunca lee el texto de las notificaciones.
 */
class BadgeService : NotificationListenerService() {

    override fun onListenerConnected() = recount()
    // Android avisa muchas veces seguidas (por ejemplo, al llegar varios mensajes):
    // se cuenta una sola vez, 400 ms después del último aviso.
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val recountTask = Runnable { recount() }
    private fun scheduleRecount() {
        handler.removeCallbacks(recountTask)
        handler.postDelayed(recountTask, 400)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = scheduleRecount()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = scheduleRecount()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = scheduleRecount()

    override fun onListenerDisconnected() {
        handler.removeCallbacks(recountTask)
        Badges.update(emptyMap())
    }

    private fun recount() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val ranking = runCatching { currentRanking }.getOrNull()
        val userManager = getSystemService(UserManager::class.java)
        val counts = HashMap<String, Int>()

        for (sbn in active) {
            val n = sbn.notification
            // Aviso de reproducción: se guarda su imagen por si la app no manda carátula
            if (n.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) {
                cl.nono.launcher.media.MediaHub.onMediaNotification(this, sbn.packageName, sbn.postTime, n.getLargeIcon())
            }
            // Fijas (música, descargas) y resúmenes de grupo no cuentan
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) continue
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) continue
            // Promociones, recomendaciones, música, descargas: no cuentan aunque la app tenga globito
            if (n.category != null && n.category in BadgeFilter.ignoredCategories) continue
            // La app o el canal pueden pedir no mostrar globito
            if (ranking != null) {
                val r = Ranking()
                if (ranking.getRanking(sbn.key, r)) {
                    if (!r.canShowBadge()) continue
                    // Avisos "mínimos" (ni siquiera aparecen en la barra): no cuentan
                    if (r.importance in 1..android.app.NotificationManager.IMPORTANCE_MIN) continue
                }
            }
            val serial = runCatching { userManager.getSerialNumberForUser(sbn.user) }.getOrDefault(0L)
            val key = Badges.key(sbn.packageName, if (sbn.user == android.os.Process.myUserHandle()) null else serial)
            counts[key] = (counts[key] ?: 0) + (if (n.number > 0) n.number else 1)
        }
        Badges.update(counts)
    }
}

/** Lo que leen los íconos: app → cantidad de notificaciones. */
object Badges {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()

    fun update(map: Map<String, Int>) { _counts.value = map }

    /** Paquete para el perfil personal; paquete#perfil para el de trabajo. */
    fun key(packageName: String, workSerial: Long?) =
        if (workSerial == null) packageName else "$packageName#$workSerial"

    fun hasPermission(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun component(context: Context) = ComponentName(context, BadgeService::class.java)

    /** Pide a Android que vuelva a conectar el servicio (por ejemplo, después de dar el permiso). */
    fun reconnect(context: Context) {
        if (hasPermission(context)) runCatching { NotificationListenerService.requestRebind(component(context)) }
    }
}
