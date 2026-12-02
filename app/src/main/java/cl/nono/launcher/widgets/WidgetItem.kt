package cl.nono.launcher.widgets

import cl.nono.launcher.GridSpec

/**
 * Un widget en el escritorio: ocupa un rectángulo de casillas.
 * [id] es el número que le da Android al widget (appWidgetId).
 */
data class WidgetItem(
    val id: Int,
    val page: Int,
    val col: Int,
    val row: Int,
    val spanX: Int,
    val spanY: Int,
) {
    fun covers(page: Int, index: Int, columns: Int): Boolean {
        if (page != this.page) return false
        val r = index / columns
        val c = index % columns
        return r in row until row + spanY && c in col until col + spanX
    }

    fun overlaps(o: WidgetItem): Boolean =
        page == o.page &&
            col < o.col + o.spanX && o.col < col + spanX &&
            row < o.row + o.spanY && o.row < row + spanY

    /** Casillas (índices) que tapa. */
    fun cells(columns: Int): List<Int> =
        (row until row + spanY).flatMap { r -> (col until col + spanX).map { c -> r * columns + c } }
}

/** Lógica de espacio libre, separada para poder probarla. */
object WidgetSpace {

    /** ¿Cabe un rectángulo ahí? (sin salirse, sin tapar "De un vistazo", ni otros widgets, ni íconos). */
    fun isFree(
        spec: GridSpec,
        pages: List<List<String?>>,
        widgets: List<WidgetItem>,
        candidate: WidgetItem,
        ignoreId: Int? = null,
        ignoreIcons: Boolean = false,
    ): Boolean {
        val (_, page, col, row, sx, sy) = candidate
        if (page !in 0 until spec.pages || col < 0 || row < 0 || sx < 1 || sy < 1) return false
        if (col + sx > spec.columns || row + sy > spec.rows) return false
        if (widgets.any { it.id != ignoreId && it.overlaps(candidate) }) return false
        for (index in candidate.cells(spec.columns)) {
            if (spec.isReserved(page, index)) return false
            if (!ignoreIcons && pages.getOrNull(page)?.getOrNull(index) != null) return false
        }
        return true
    }

    /** Primer lugar libre para un widget de ese tamaño (empezando por [preferPage]). */
    fun findFree(
        spec: GridSpec,
        pages: List<List<String?>>,
        widgets: List<WidgetItem>,
        spanX: Int,
        spanY: Int,
        preferPage: Int,
        ignoreIcons: Boolean = false,
    ): WidgetItem? {
        val order = listOf(preferPage.coerceIn(0, spec.pages - 1)) + (0 until spec.pages).filter { it != preferPage }
        for (p in order) for (r in 0..spec.rows - spanY) for (c in 0..spec.columns - spanX) {
            val cand = WidgetItem(-1, p, c, r, spanX, spanY)
            if (isFree(spec, pages, widgets, cand, ignoreIcons = ignoreIcons)) return cand
        }
        return null
    }

    /**
     * Después de cambiar la grilla: achica/mueve los widgets para que quepan.
     * Si alguno ya no cabe en ninguna parte, se devuelve en la segunda lista (para borrarlo).
     */
    fun fit(spec: GridSpec, widgets: List<WidgetItem>): Pair<List<WidgetItem>, List<WidgetItem>> {
        val placed = mutableListOf<WidgetItem>()
        val dropped = mutableListOf<WidgetItem>()
        val noIcons = List(spec.pages) { List<String?>(spec.cellsPerPage) { null } }
        for (w in widgets) {
            val page = w.page.coerceIn(0, spec.pages - 1)
            val maxRows = if (page == 0) spec.rows - spec.reservedRows else spec.rows
            val sx = w.spanX.coerceIn(1, spec.columns)
            val sy = w.spanY.coerceIn(1, maxRows.coerceAtLeast(1))
            val col = w.col.coerceIn(0, spec.columns - sx)
            var row = w.row.coerceIn(0, spec.rows - sy)
            if (page == 0 && row < spec.reservedRows) row = spec.reservedRows.coerceAtMost(spec.rows - sy)
            val cand = WidgetItem(w.id, page, col, row, sx, sy)
            val ok = isFree(spec, noIcons, placed, cand, ignoreIcons = true)
            val final = if (ok) cand else findFree(spec, noIcons, placed, sx, sy, page, ignoreIcons = true)?.copy(id = w.id)
            if (final != null) placed += final else dropped += w
        }
        return placed to dropped
    }
}
