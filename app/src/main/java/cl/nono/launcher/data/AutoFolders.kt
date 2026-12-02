package cl.nono.launcher.data

/**
 * Carpetas automáticas del cajón, por marca. Se arman solas con las apps instaladas
 * (si hay al menos 2 de esa marca) y se actualizan al instalar o desinstalar.
 */
object AutoFolders {

    private class Brand(val id: String, val name: String, val match: (String) -> Boolean)

    private val brands = listOf(
        Brand("google", "Google") {
            it.startsWith("com.google.") || it == "com.android.chrome" || it == "com.android.vending"
        },
        Brand("microsoft", "Microsoft") {
            it.startsWith("com.microsoft.") || it.startsWith("com.touchtype.") || it.startsWith("com.skype.")
        },
        Brand("motorola", "Motorola") { it.startsWith("com.motorola.") || it.startsWith("com.lenovo.") },
        Brand("meta", "Meta") {
            it.startsWith("com.whatsapp") || it.startsWith("com.instagram.") || it.startsWith("com.facebook.")
        },
    )

    /** [excluded] = apps que sacaste a mano; [inManual] = apps que ya están en tus carpetas. */
    fun build(apps: List<AppInfo>, excluded: Set<String>, inManual: Set<String>): List<Folder> =
        // Una carpeta por marca y por perfil: las de trabajo no se mezclan con las personales
        listOf(false, true).flatMap { work ->
            brands.mapNotNull { b ->
                val keys = apps
                    .filter { it.isWork == work && !it.isShortcut && b.match(it.packageName) && it.key !in excluded && it.key !in inManual }
                    .map { it.key }
                val id = Keys.AUTO_FOLDER_PREFIX + b.id + if (work) WORK_SUFFIX else ""
                if (keys.size >= 2) Folder(id, b.name, keys) else null
            }
        }

    private const val WORK_SUFFIX = ":trabajo"

    /** Para las pruebas. */
    fun brandOf(packageName: String): String? = brands.firstOrNull { it.match(packageName) }?.name
}
