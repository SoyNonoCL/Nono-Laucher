package cl.nono.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchToolsTest {
    @Test fun cuentas() {
        assertEquals("40", Calculator.evaluate("12*3+4"))
        assertEquals("61,666667", Calculator.evaluate("(200-15)/3"))
        assertEquals("1.024", Calculator.evaluate("2^10"))
        assertEquals("285", Calculator.evaluate("1.500 * 19%"))
        assertEquals("7", Calculator.evaluate("3,5 x 2"))
        assertEquals("-2", Calculator.evaluate("-5+3"))
        assertEquals("2,5", Calculator.evaluate("5 ÷ 2"))
    }

    @Test fun noEsCuenta() {
        assertNull(Calculator.evaluate("whatsapp"))
        assertNull(Calculator.evaluate("123"))
        assertNull(Calculator.evaluate("2+"))
        assertNull(Calculator.evaluate("e-rut"))
    }

    @Test fun conversiones() {
        assertEquals("10 km = 6,213712 millas", UnitConverter.convert("10 km a mi"))
        assertEquals("5 kg = 11,023113 libras", UnitConverter.convert("5 kg en lb"))
        assertEquals("30 °C = 86 °F", UnitConverter.convert("30 c a f"))
        assertEquals("2 litros = 2.000 ml", UnitConverter.convert("2 litros a ml"))
        assertEquals("100 km/h = 62,137119 mph", UnitConverter.convert("100 km/h a mph"))
        assertEquals("1,5 GB = 1.536 MB", UnitConverter.convert("1,5 gb en mb"))
        assertEquals("2 horas = 120 minutos", UnitConverter.convert("2 horas a minutos"))
    }

    @Test fun noEsConversion() {
        assertNull(UnitConverter.convert("10 km a kg"))
        assertNull(UnitConverter.convert("hola"))
        assertNull(UnitConverter.convert("5 kg"))
    }
}
