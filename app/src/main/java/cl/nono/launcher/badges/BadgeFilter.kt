package cl.nono.launcher.badges

import android.app.Notification
import cl.nono.launcher.data.AppCategories

/** Qué apps y qué avisos llevan globito. Sin Android para poder probarlo. */
object BadgeFilter {

    /** Además de "Comunicación": calendario, tareas, recordatorios y chats de trabajo. */
    private val extraKeywords = listOf(
        "calendar", "tasks", "todo", "todoist", "ticktick", "reminder", "teams", "slack", "zoom",
        "android.apps.meetings", "deskclock",
    )

    /** ¿Esta app lleva globito si no la cambiaste a mano? */
    fun allowedByDefault(packageName: String, category: String): Boolean {
        if (category == AppCategories.COMMUNICATION) return true
        val p = packageName.lowercase()
        return extraKeywords.any { p.contains(it) }
    }

    /** Lo que elegiste en Ajustes manda sobre lo automático. */
    fun allowed(packageName: String, category: String, forcedOn: Set<String>, forcedOff: Set<String>): Boolean = when {
        packageName in forcedOn -> true
        packageName in forcedOff -> false
        else -> allowedByDefault(packageName, category)
    }

    /** Avisos que nunca cuentan: promociones, recomendaciones, música, descargas, estado del sistema. */
    val ignoredCategories = setOf(
        Notification.CATEGORY_PROMO,
        Notification.CATEGORY_RECOMMENDATION,
        Notification.CATEGORY_TRANSPORT,
        Notification.CATEGORY_PROGRESS,
        Notification.CATEGORY_SERVICE,
        Notification.CATEGORY_SYSTEM,
        Notification.CATEGORY_STATUS,
    )
}
