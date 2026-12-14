package cl.nono.launcher.data

import java.util.Locale

/** Uso de RAM para "De un vistazo". La parte de cálculo no usa Android (tiene pruebas). */
data class RamInfo(
    val usedBytes: Long,
    val totalBytes: Long,
    val level: Level,
    /** RAM Boost (memoria virtual en el almacenamiento): usada y total. 0 si no hay. */
    val swapUsedBytes: Long = 0,
    val swapTotalBytes: Long = 0,
) {
    enum class Level { OK, HIGH, CRITICAL }

    val fraction: Float get() = if (totalBytes <= 0) 0f else (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)

    /** "RAM 5,1 / 8 GB": lo usado con un decimal y el total como lo vende la marca. */
    fun label(): String {
        val gib = 1024.0 * 1024 * 1024
        val used = usedBytes / gib
        return "RAM " + String.format(Locale("es", "CL"), "%.1f", used) + " / ${nominalGb(totalBytes)} GB"
    }

    /** "Boost 2,1 / 16 GB" (RAM Boost de Motorola, o la memoria virtual que tenga el teléfono). */
    fun swapLabel(): String? {
        if (swapTotalBytes <= 0) return null
        val gib = 1024.0 * 1024 * 1024
        val total = Math.round(swapTotalBytes / gib).coerceAtLeast(1)
        return "Boost " + String.format(Locale("es", "CL"), "%.1f", swapUsedBytes / gib) + " / $total GB"
    }

    companion object {
        private val sizes = listOf(1, 2, 3, 4, 6, 8, 10, 12, 16, 18, 24, 32)

        /** Android reporta un poco menos que lo que dice la caja (7,3 en un teléfono de 8): se redondea al tamaño comercial. */
        fun nominalGb(totalBytes: Long): Int {
            val gib = totalBytes / (1024.0 * 1024 * 1024)
            return sizes.firstOrNull { it >= gib } ?: kotlin.math.ceil(gib).toInt()
        }

        /**
         * Rojo: Android dice que está corto de memoria. Naranjo: le queda poco margen.
         * [thresholdBytes] es el punto en que Android empieza a cerrar apps solo.
         */
        /** Lee SwapTotal y SwapFree de /proc/meminfo (en kB). */
        fun parseSwap(meminfo: String): Pair<Long, Long> {
            fun kb(name: String) = Regex("^$name:\\s+(\\d+)", RegexOption.MULTILINE).find(meminfo)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val total = kb("SwapTotal") * 1024
            val free = kb("SwapFree") * 1024
            return (total - free).coerceAtLeast(0) to total
        }

        fun from(totalBytes: Long, availBytes: Long, thresholdBytes: Long, lowMemory: Boolean): RamInfo {
            val used = (totalBytes - availBytes).coerceAtLeast(0)
            val level = when {
                lowMemory || availBytes <= thresholdBytes -> Level.CRITICAL
                availBytes <= thresholdBytes * 2 || used.toDouble() / totalBytes >= 0.9 -> Level.HIGH
                else -> Level.OK
            }
            return RamInfo(used, totalBytes, level)
        }
    }
}
