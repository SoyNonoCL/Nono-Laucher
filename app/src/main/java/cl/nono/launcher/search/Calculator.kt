package cl.nono.launcher.search

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

/**
 * Calculadora de la búsqueda: "12*3+4", "(200-15)/3", "2^10", "1.500 * 19%", "3,5 x 2".
 * Números al estilo chileno: coma decimal y punto de miles (también acepta punto decimal).
 */
object Calculator {

    /** Resultado formateado, o null si no es una cuenta. */
    fun evaluate(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.none { it in "+-*/x×÷^%" }) return null
        if (text.any { it.isLetter() && it != 'x' }) return null
        val value = runCatching { Parser(normalize(text)).parse() }.getOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return format(value)
    }

    /** Deja la cuenta con punto decimal y sin separador de miles. */
    internal fun normalize(t: String): String {
        var s = t.replace('×', '*').replace('x', '*').replace('÷', '/').replace(" ", "")
        s = if (',' in s) s.replace(".", "").replace(',', '.')
        else s.replace(Regex("(?<=\\d)\\.(?=\\d{3}(\\D|$))"), "") // "1.500" → "1500"
        return s
    }

    fun format(v: Double): String {
        val sym = DecimalFormatSymbols(Locale("es", "CL")).apply { decimalSeparator = ','; groupingSeparator = '.' }
        val pattern = if (abs(v) >= 1e15 || (abs(v) < 1e-6 && v != 0.0)) "0.######E0" else "#,##0.######"
        return DecimalFormat(pattern, sym).format(v)
    }

    private class Parser(val s: String) {
        var i = 0

        fun parse(): Double {
            val v = expr()
            require(i == s.length) { "sobra texto" }
            return v
        }

        // expr = term (('+'|'-') term)*
        fun expr(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]
                val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        // term = power (('*'|'/') power)*
        fun term(): Double {
            var v = power()
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]
                val r = power()
                v = if (op == '*') v * r else v / r
            }
            return v
        }

        // power = unary ('^' power)?
        fun power(): Double {
            val b = unary()
            if (i < s.length && s[i] == '^') { i++; return b.pow(power()) }
            return b
        }

        fun unary(): Double {
            if (i < s.length && s[i] == '-') { i++; return -unary() }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            var v = atom()
            while (i < s.length && s[i] == '%') { i++; v /= 100.0 }
            return v
        }

        fun atom(): Double {
            require(i < s.length)
            if (s[i] == '(') {
                i++
                val v = expr()
                require(i < s.length && s[i] == ')')
                i++
                return v
            }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start)
            return s.substring(start, i).toDouble()
        }
    }
}
