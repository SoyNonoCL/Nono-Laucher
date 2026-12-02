package cl.nono.launcher.data

import cl.nono.launcher.GridSpec

/**
 * Reacomoda el escritorio cuando cambias la grilla (por ejemplo, de 5×5 a 4×6).
 * - Cada ícono se queda en la misma fila/columna si todavía existe.
 * - Los que quedan fuera pasan, en orden, a la primera casilla libre
 *   (misma pantalla primero, después las siguientes).
 * - Con el dock pasa lo mismo: si achicas el dock, los que sobran van al escritorio.
 */
object GridReflow {

    fun reflow(
        oldPages: List<List<String?>>,
        oldColumns: Int,
        oldDock: List<String?>,
        spec: GridSpec,
    ): Pair<List<List<String?>>, List<String?>> {
        val pages = List(spec.pages) { MutableList<String?>(spec.cellsPerPage) { null } }
        // (página de origen, key) de lo que no cupo en su lugar
        val overflow = mutableListOf<Pair<Int, String>>()

        oldPages.forEachIndexed { p, cells ->
            cells.forEachIndexed { i, key ->
                if (key == null) return@forEachIndexed
                val row = i / oldColumns
                val col = i % oldColumns
                val newIndex = row * spec.columns + col
                val fits = p < spec.pages && row < spec.rows && col < spec.columns &&
                    !spec.isReserved(p, newIndex) && pages[p][newIndex] == null
                if (fits) pages[p][newIndex] = key else overflow += p to key
            }
        }

        val dock = MutableList<String?>(spec.dockSize) { null }
        oldDock.forEachIndexed { i, key ->
            if (key == null) return@forEachIndexed
            if (i < spec.dockSize) dock[i] = key else overflow += 0 to key
        }

        for ((fromPage, key) in overflow) {
            val order = (fromPage.coerceAtMost(spec.pages - 1) until spec.pages) + (0 until spec.pages)
            val spot = order.firstNotNullOfOrNull { p ->
                pages[p].indices.firstOrNull { pages[p][it] == null && !spec.isReserved(p, it) }?.let { p to it }
            }
            if (spot != null) {
                pages[spot.first][spot.second] = key
            } else {
                // Último recurso: un espacio libre del dock. Si no hay, la app sigue en el cajón.
                val free = dock.indexOfFirst { it == null }
                if (free >= 0) dock[free] = key
            }
        }
        return pages to dock
    }
}
