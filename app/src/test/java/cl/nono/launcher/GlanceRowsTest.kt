package cl.nono.launcher

import cl.nono.launcher.data.GridReflow
import cl.nono.launcher.widgets.WidgetItem
import cl.nono.launcher.widgets.WidgetSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlanceRowsTest {

    @Test fun dosFilasReservadas() {
        val g = GridSpec(5, 5, 3, 5, glanceRows = 2)
        assertTrue(g.isReserved(0, 9))     // fila 2
        assertFalse(g.isReserved(0, 10))   // fila 3
        assertFalse(g.isReserved(1, 0))    // pantalla 2 libre
    }

    @Test fun nuncaReservaTodaLaPantalla() {
        val g = GridSpec(4, 2, 1, 5, glanceRows = 2)
        assertEquals(1, g.reservedRows)
    }

    @Test fun pasarADosFilasMueveIconos() {
        val old = List(3) { MutableList<String?>(25) { null } }.also { it[0][7] = "app" } // fila 2
        val (p, _) = GridReflow.reflow(old, 5, emptyList(), GridSpec(5, 5, 3, 5, glanceRows = 2))
        assertEquals(null, p[0][7])
        assertEquals(listOf("app"), p.flatten().filterNotNull())
    }

    @Test fun widgetsBajanSiCreceElReloj() {
        val (placed, dropped) = WidgetSpace.fit(GridSpec(5, 5, 3, 5, glanceRows = 2), listOf(WidgetItem(1, 0, 0, 1, 4, 2)))
        assertTrue(dropped.isEmpty())
        assertTrue(placed.single().row >= 2)
    }
}
