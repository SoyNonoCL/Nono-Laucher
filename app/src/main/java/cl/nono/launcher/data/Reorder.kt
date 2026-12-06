package cl.nono.launcher.data

/** Cálculos para reordenar íconos en carpetas y en el dock (sin Android, con pruebas). */
object Reorder {

    /** Mueve [item] a la posición [to] (los demás se corren). */
    fun move(list: List<String>, item: String, to: Int): List<String> {
        if (item !in list) return list
        val rest = list.filterNot { it == item }.toMutableList()
        rest.add(to.coerceIn(0, rest.size), item)
        return rest
    }

    /** Orden alfabético según el nombre que se ve (sin importar tildes ni mayúsculas). */
    fun alphabetical(list: List<String>, labelOf: (String) -> String): List<String> {
        val c = java.text.Collator.getInstance(java.util.Locale("es", "CL")).apply { strength = java.text.Collator.PRIMARY }
        return list.sortedWith { a, b -> c.compare(labelOf(a), labelOf(b)) }
    }

    /**
     * Si reordenaste solo una parte de la carpeta (por ejemplo, las apps personales),
     * pone ese nuevo orden en los mismos lugares de la lista completa.
     */
    fun mergeSubset(full: List<String>, newSubset: List<String>): List<String> {
        val set = newSubset.toSet()
        val next = newSubset.iterator()
        return full.map { k -> if (k in set && next.hasNext()) next.next() else k }
    }

    /** Aplica un orden guardado; lo que no estaba guardado va al final, en su orden actual. */
    fun applyOrder(list: List<String>, saved: List<String>): List<String> {
        if (saved.isEmpty()) return list
        val pos = saved.withIndex().associate { it.value to it.index }
        return list.withIndex().sortedWith(compareBy({ pos[it.value] ?: Int.MAX_VALUE }, { it.index })).map { it.value }
    }

    /**
     * Mete [key] en el dock junto al casillero [target], corriendo los demás hacia el espacio libre
     * más cercano. [side] = -1 (a la izquierda del ícono) o 1 (a la derecha).
     * [from] = posición en el dock si ya estaba ahí. Devuelve null si el dock está lleno.
     */
    fun dockInsert(dock: List<String?>, key: String, target: Int, side: Int, from: Int?): List<String?>? {
        val d = dock.toMutableList()
        if (from != null && from in d.indices) d[from] = null
        if (target !in d.indices) return null
        if (d[target] == null) { d[target] = key; return d }
        // Posición "entre íconos": antes del casillero (izquierda) o después (derecha)
        val gap = if (side < 0) target else target + 1
        val empties = d.indices.filter { d[it] == null }
        if (empties.isEmpty()) return null
        // El espacio libre más cercano a ese hueco (si empata, a la derecha)
        val e = empties.minWith(compareBy({ if (it < gap) gap - 1 - it else it - gap }, { if (it >= gap) 0 else 1 }))
        if (e >= gap) {
            // Los de gap..e-1 se corren una a la derecha
            for (i in e downTo gap + 1) d[i] = d[i - 1]
            d[gap] = key
        } else {
            // Los de e+1..gap-1 se corren una a la izquierda
            for (i in e until gap - 1) d[i] = d[i + 1]
            d[gap - 1] = key
        }
        return d
    }
}
