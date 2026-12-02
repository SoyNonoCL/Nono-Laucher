package cl.nono.launcher.data

import cl.nono.launcher.GridSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridReflowTest {

    private fun grid(cols: Int, rows: Int, pages: Int, vararg items: Pair<Pair<Int, Int>, String>): List<List<String?>> {
        val g = List(pages) { MutableList<String?>(cols * rows) { null } }
        items.forEach { (pos, key) -> g[pos.first][pos.second] = key }
        return g
    }

    private fun allKeys(pages: List<List<String?>>, dock: List<String?>) =
        (pages.flatten() + dock).filterNotNull().sorted()

    @Test fun mismaGrillaNoCambiaNada() {
        val old = grid(5, 5, 3, (0 to 7) to "a", (1 to 24) to "b")
        val (p, d) = GridReflow.reflow(old, 5, listOf("x", null, null, null, "s"), GridSpec(5, 5, 3, 5))
        assertEquals(old, p)
        assertEquals(listOf("x", null, null, null, "s"), d)
    }

    @Test fun filaReservadaSeLibera() {
        val old = grid(5, 5, 3, (0 to 2) to "a")
        val (p, _) = GridReflow.reflow(old, 5, emptyList(), GridSpec())
        assertNull(p[0][2])
        assertEquals(listOf("a"), p.flatten().filterNotNull())
    }

    @Test fun achicarColumnasNoPierdeIconos() {
        // "e" está en la columna 5 (índice 4) de la fila 2
        val old = grid(5, 5, 3, (0 to 9) to "e", (0 to 5) to "a")
        val (p, d) = GridReflow.reflow(old, 5, listOf("x", "y", "z", "w", "s"), GridSpec(4, 5, 3, 3))
        assertEquals(listOf("a", "e", "s", "w", "x", "y", "z"), allKeys(p, d))
        assertEquals("a", p[0][4]) // fila 1, col 0 en grilla de 4
        assertEquals(listOf("x", "y", "z"), d)
    }

    @Test fun agrandarMantienePosiciones() {
        val old = grid(4, 5, 2, (1 to 6) to "a") // fila 1, col 2
        val (p, _) = GridReflow.reflow(old, 4, emptyList(), GridSpec(6, 7, 3, 5))
        assertEquals("a", p[1][1 * 6 + 2])
        assertEquals(3, p.size)
        assertEquals(42, p[0].size)
    }

    @Test fun menosPantallasMueveLoDeLaUltima() {
        val old = grid(5, 5, 3, (2 to 12) to "a")
        val (p, _) = GridReflow.reflow(old, 5, emptyList(), GridSpec(5, 5, 1, 5))
        assertEquals(listOf("a"), p.flatten().filterNotNull())
        assertNull(p[0].take(5).firstOrNull { it != null }) // no cae en la fila de "De un vistazo"
    }
}
