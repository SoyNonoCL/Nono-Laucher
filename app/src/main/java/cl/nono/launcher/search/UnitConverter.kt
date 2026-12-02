package cl.nono.launcher.search

import java.text.Normalizer

/**
 * Conversor de unidades de la búsqueda: "10 km a mi", "5 kg en lb", "30 c a f",
 * "2 l a ml", "100 km/h a mph", "1,5 gb en mb".
 */
object UnitConverter {

    private class Unit(val category: String, val factor: Double, val label: String)

    private val units = HashMap<String, Unit>().apply {
        fun add(cat: String, factor: Double, label: String, vararg names: String) = names.forEach { put(it, Unit(cat, factor, label)) }
        // Largo (base: metro)
        add("largo", 0.001, "mm", "mm", "milimetro", "milimetros")
        add("largo", 0.01, "cm", "cm", "centimetro", "centimetros")
        add("largo", 1.0, "m", "m", "metro", "metros")
        add("largo", 1000.0, "km", "km", "kilometro", "kilometros")
        add("largo", 0.0254, "pulgadas", "in", "pulgada", "pulgadas", "\"")
        add("largo", 0.3048, "pies", "ft", "pie", "pies")
        add("largo", 0.9144, "yardas", "yd", "yarda", "yardas")
        add("largo", 1609.344, "millas", "mi", "milla", "millas")
        // Peso (base: gramo)
        add("peso", 0.001, "mg", "mg", "miligramo", "miligramos")
        add("peso", 1.0, "g", "g", "gr", "gramo", "gramos")
        add("peso", 1000.0, "kg", "kg", "kilo", "kilos", "kilogramo", "kilogramos")
        add("peso", 1_000_000.0, "toneladas", "t", "ton", "tonelada", "toneladas")
        add("peso", 28.349523125, "onzas", "oz", "onza", "onzas")
        add("peso", 453.59237, "libras", "lb", "lbs", "libra", "libras")
        // Volumen (base: litro)
        add("volumen", 0.001, "ml", "ml", "mililitro", "mililitros", "cc")
        add("volumen", 1.0, "litros", "l", "lt", "litro", "litros")
        add("volumen", 3.785411784, "galones", "gal", "galon", "galones")
        add("volumen", 0.24, "tazas", "taza", "tazas")
        add("volumen", 1000.0, "m³", "m3")
        // Velocidad (base: m/s)
        add("velocidad", 1.0, "m/s", "m/s", "ms")
        add("velocidad", 1 / 3.6, "km/h", "km/h", "kmh", "kph")
        add("velocidad", 0.44704, "mph", "mph")
        add("velocidad", 0.514444, "nudos", "nudo", "nudos", "kn")
        // Datos (base: byte)
        add("datos", 1.0, "B", "b", "byte", "bytes")
        add("datos", 1024.0, "KB", "kb")
        add("datos", 1024.0 * 1024, "MB", "mb")
        add("datos", 1024.0 * 1024 * 1024, "GB", "gb")
        add("datos", 1024.0 * 1024 * 1024 * 1024, "TB", "tb")
        // Tiempo (base: segundo)
        add("tiempo", 1.0, "segundos", "s", "seg", "segundo", "segundos")
        add("tiempo", 60.0, "minutos", "min", "minuto", "minutos")
        add("tiempo", 3600.0, "horas", "h", "hr", "hora", "horas")
        add("tiempo", 86400.0, "días", "d", "dia", "dias")
        add("tiempo", 604800.0, "semanas", "sem", "semana", "semanas")
        // Superficie (base: m²)
        add("superficie", 1.0, "m²", "m2")
        add("superficie", 10_000.0, "hectáreas", "ha", "hectarea", "hectareas")
        add("superficie", 1_000_000.0, "km²", "km2")
        // Temperatura (especial)
        add("temperatura", 0.0, "°C", "c", "°c", "celsius", "grados")
        add("temperatura", 0.0, "°F", "f", "°f", "fahrenheit")
        add("temperatura", 0.0, "K", "k", "kelvin")
    }

    private val pattern = Regex("""^\s*(-?[\d.,]+)\s*([^\d\s][^\s]*(?:\s[^\s]+)?)\s+(?:a|en|to|->|=)\s+(.+?)\s*$""")

    /** "10 km = 6,21 millas", o null si no es una conversión. */
    fun convert(input: String): String? {
        val m = pattern.find(norm(input)) ?: return null
        val number = parseNumber(m.groupValues[1]) ?: return null
        val from = units[m.groupValues[2].trim()] ?: return null
        val to = units[m.groupValues[3].trim()] ?: return null
        if (from.category != to.category) return null
        val result = if (from.category == "temperatura") temperature(number, from.label, to.label) else number * from.factor / to.factor
        return "${Calculator.format(number)} ${from.label} = ${Calculator.format(result)} ${to.label}"
    }

    private fun temperature(v: Double, from: String, to: String): Double {
        val c = when (from) { "°F" -> (v - 32) * 5 / 9; "K" -> v - 273.15; else -> v }
        return when (to) { "°F" -> c * 9 / 5 + 32; "K" -> c + 273.15; else -> c }
    }

    private fun parseNumber(s: String): Double? =
        (if (',' in s) s.replace(".", "").replace(',', '.') else s).toDoubleOrNull()

    private val accents = Regex("\\p{Mn}+")
    private fun norm(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).replace(accents, "").lowercase()
}
