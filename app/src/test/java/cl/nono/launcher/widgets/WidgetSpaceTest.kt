package cl.nono.launcher.widgets

import cl.nono.launcher.GridSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSpaceTest {
    private val spec = GridSpec(5, 5, 3, 5)
    private fun empty() = List(spec.pages) { MutableList<String?>(spec.cellsPerPage) { null } }

    @Test fun noTapaDeUnVistazo() {
        assertFalse(WidgetSpace.isFree(spec, empty(), emptyList(), WidgetItem(1, 0, 0, 0, 2, 2)))
        assertTrue(WidgetSpace.isFree(spec, empty(), emptyList(), WidgetItem(1, 0, 0, 1, 2, 2)))
        assertTrue(WidgetSpace.isFree(spec, empty(), emptyList(), WidgetItem(1, 1, 0, 0, 5, 5)))
    }

    @Test fun noTapaIconosNiOtrosWidgets() {
        val pages = empty().also { it[1][6] = "app" } // fila 1, col 1
        assertFalse(WidgetSpace.isFree(spec, pages, emptyList(), WidgetItem(1, 1, 0, 0, 2, 2)))
        val other = WidgetItem(9, 2, 1, 1, 2, 2)
        assertFalse(WidgetSpace.isFree(spec, empty(), listOf(other), WidgetItem(1, 2, 2, 2, 2, 2)))
        assertTrue(WidgetSpace.isFree(spec, empty(), listOf(other), WidgetItem(9, 2, 2, 2, 2, 2), ignoreId = 9))
    }

    @Test fun noSeSaleDeLaGrilla() {
        assertFalse(WidgetSpace.isFree(spec, empty(), emptyList(), WidgetItem(1, 1, 4, 0, 2, 1)))
        assertFalse(WidgetSpace.isFree(spec, empty(), emptyList(), WidgetItem(1, 3, 0, 0, 1, 1)))
    }

    @Test fun encuentraLugarLibre() {
        val spot = WidgetSpace.findFree(spec, empty(), emptyList(), 4, 2, 0)
        assertNotNull(spot)
        assertEquals(0, spot!!.page)
        assertEquals(1, spot.row)
    }

    @Test fun ajustaAGrillaMasChica() {
        val (placed, dropped) = WidgetSpace.fit(GridSpec(4, 4, 2, 5), listOf(WidgetItem(1, 2, 3, 3, 5, 2)))
        assertTrue(dropped.isEmpty())
        val w = placed.single()
        assertEquals(1, w.page)
        assertEquals(4, w.spanX)
        assertEquals(0, w.col)
        assertTrue(w.row + w.spanY <= 4)
    }
}
