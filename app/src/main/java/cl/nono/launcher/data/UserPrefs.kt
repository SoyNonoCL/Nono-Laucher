package cl.nono.launcher.data

import android.content.Context

/** Preferencias del usuario y nombres personalizados de las apps. */
class UserPrefs(context: Context) {

    private val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val labels = context.getSharedPreferences("labels", Context.MODE_PRIVATE)

    var autoUpdate: Boolean
        get() = settings.getBoolean("auto_update", true)
        set(value) = settings.edit().putBoolean("auto_update", value).apply()

    var weatherEnabled: Boolean
        get() = settings.getBoolean("weather", true)
        set(value) = settings.edit().putBoolean("weather", value).apply()

    var settingsIconAdded: Boolean
        get() = settings.getBoolean("settings_icon_added", false)
        set(value) = settings.edit().putBoolean("settings_icon_added", value).apply()

    var lastUpdateCheck: Long
        get() = settings.getLong("last_update_check", 0L)
        set(value) = settings.edit().putLong("last_update_check", value).apply()

    /** key de la app → nombre que le pusiste. */
    fun customLabels(): Map<String, String> =
        labels.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()

    /** null = volver al nombre original. */
    fun setCustomLabel(key: String, label: String?) {
        labels.edit().apply {
            if (label == null) remove(key) else putString(key, label)
        }.apply()
    }

    fun clearCustomLabels() = labels.edit().clear().apply()
}
