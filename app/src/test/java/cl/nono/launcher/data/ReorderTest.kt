package cl.nono.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderTest {
    @Test fun move() {
        assertEquals(listOf("b", "c", "a", "d"), Reorder.move(listOf("a", "b", "c", "d"), "a", 2))
        assertEquals(listOf("d", "a", "b", "c"), Reorder.move(listOf("a", "b", "c", "d"), "d", 0))
        assertEquals(listOf("a", "b", "c", "d"), Reorder.move(listOf("a", "b", "c", "d"), "d", 99))
    }

    @Test fun alphabetical() {
        val labels = mapOf("1" to "Zoom", "2" to "árbol", "3" to "Banco")
        assertEquals(listOf("2", "3", "1"), Reorder.alphabetical(listOf("1", "2", "3")) { labels.getValue(it) })
    }

    @Test fun mergeSubset() {
        // p1, w1, p2, w2 → reordenaste solo las personales (p2, p1)
        assertEquals(listOf("p2", "w1", "p1", "w2"), Reorder.mergeSubset(listOf("p1", "w1", "p2", "w2"), listOf("p2", "p1")))
    }

    @Test fun applyOrder() {
        assertEquals(listOf("c", "a", "b", "z"), Reorder.applyOrder(listOf("a", "b", "z", "c"), listOf("c", "a", "b")))
    }

    @Test fun dockInsertShiftsTowardEmpty() {
        // [A, B, _, C, D]: suelto X a la izquierda de B → [A, X, B, C, D]
        assertEquals(listOf("A", "X", "B", "C", "D"), Reorder.dockInsert(listOf("A", "B", null, "C", "D"), "X", 1, -1, null))
        // a la derecha de C → [A, B, C, X, D]
        assertEquals(listOf("A", "B", "C", "X", "D"), Reorder.dockInsert(listOf("A", "B", null, "C", "D"), "X", 3, 1, null))
    }

    @Test fun dockReorderInside() {
        assertEquals(listOf("D", "A", "B", "C", "E"), Reorder.dockInsert(listOf("A", "B", "C", "D", "E"), "D", 0, -1, 3))
        assertEquals(listOf("B", "A", "C", "D", "E"), Reorder.dockInsert(listOf("A", "B", "C", "D", "E"), "A", 1, 1, 0))
    }

    @Test fun dockFull() {
        assertNull(Reorder.dockInsert(listOf("A", "B", "C"), "X", 1, -1, null))
    }

    @Test fun dockEmptyTarget() {
        assertEquals(listOf("A", "X", null), Reorder.dockInsert(listOf("A", null, null), "X", 1, -1, null))
    }
}
