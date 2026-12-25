package dev.ruka.keyline.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuickCalculatorTest {
    @Test
    fun evaluatesBasicArithmeticAndPrecedence() {
        assertEquals("292.8", QuickCalculator.evaluate("240*1.22")?.formatted)
        assertEquals("15", QuickCalculator.evaluate("(15+30)/3")?.formatted)
        assertEquals("14", QuickCalculator.evaluate("2 + 3 * 4")?.formatted)
        assertEquals("1024", QuickCalculator.evaluate("2^10")?.formatted)
        assertEquals("14", QuickCalculator.evaluate("2(3+4)")?.formatted)
        assertEquals("-7", QuickCalculator.evaluate("-3 + -4")?.formatted)
        assertEquals("292.8", QuickCalculator.evaluate("240×1,22")?.formatted)
    }

    @Test
    fun evaluatesPercentages() {
        assertEquals("48", QuickCalculator.evaluate("15% of 320")?.formatted)
        assertEquals("230", QuickCalculator.evaluate("200 + 15%")?.formatted)
        assertEquals("170", QuickCalculator.evaluate("200 - 15%")?.formatted)
    }

    @Test
    fun evaluatesOfflineUnitConversions() {
        val km = QuickCalculator.evaluate("100 km to mi")
        assertNotNull(km)
        assertEquals("62.137119 mi", km!!.formatted)

        val temp = QuickCalculator.evaluate("72 f to c")
        assertNotNull(temp)
        assertEquals("22.222222 °C", temp!!.formatted)

        assertEquals("32 °F", QuickCalculator.evaluate("0 c to f")?.formatted)
        assertEquals("2048 MB", QuickCalculator.evaluate("2 gb to mb")?.formatted)
        assertEquals("0.5 L", QuickCalculator.evaluate("500 ml to l")?.formatted)
        assertEquals("1000 g", QuickCalculator.evaluate("1 kg to g")?.formatted)
    }

    @Test
    fun rejectsNonExpressionsAndUnsafeInput() {
        assertNull(QuickCalculator.evaluate(""))
        assertNull(QuickCalculator.evaluate("42"))
        assertNull(QuickCalculator.evaluate("Chrome"))
        assertNull(QuickCalculator.evaluate("10 / 0"))
        assertNull(QuickCalculator.evaluate("100 km to kg"))
        assertNull(QuickCalculator.evaluate("(1+2"))
        assertNull(QuickCalculator.evaluate("2^999999"))
    }
}
