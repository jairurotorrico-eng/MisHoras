package com.jairo.calendariotrabajo.domain.payroll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `un precio admite coma, punto y hasta 4 decimales`() {
        assertEquals(Price(94_375), Price.parse("9,4375"))
        assertEquals(Price(94_375), Price.parse("9.4375"))
        assertEquals(Price(145_600), Price.parse("14,56"))
        assertEquals(Price(100_000), Price.parse("10"))
        assertEquals(Price(95_000), Price.parse(" 9,5 € "))
    }

    @Test
    fun `un precio no valido devuelve null`() {
        listOf("", "abc", "-5", "9,", ",5", "9,43751", "1,2,3", "9 5").forEach {
            assertNull("Debería rechazar '$it'", Price.parse(it))
        }
    }

    @Test
    fun `un importe se guarda en centimos`() {
        assertEquals(Money(148_591), Money.parse("1485,91"))
        assertEquals(Money(148_591), Money.parse("1.485,91"))
        assertEquals(Money(148_550), Money.parse("1485.5"))
        assertNull(Money.parse("1485,915"))
    }

    @Test
    fun `el punto con tres cifras es de miles en un sueldo y decimal en un precio`() {
        assertEquals(Money(148_500), Money.parse("1.485"))
        assertEquals(Price(14_850), Price.parse("1.485"))
    }

    @Test
    fun `un precio se escribe con dos decimales como minimo`() {
        assertEquals("9,4375", Price(94_375).toText())
        assertEquals("14,56", Price(145_600).toText())
        assertEquals("10,00", Price(100_000).toText())
        assertEquals("0,05", Price(500).toText())
    }

    @Test
    fun `un importe se escribe en formato espanol`() {
        assertEquals("1.485,91 €", Money(148_591).toText())
        assertEquals("0,05 €", Money(5).toText())
        assertEquals("-12,50 €", Money(-1_250).toText())
        assertEquals("1.234.567,00 €", Money(123_456_700).toText())
    }

    @Test
    fun `lo que se escribe se puede volver a leer`() {
        listOf(Price(94_375), Price(145_600), Price(12_345_600)).forEach {
            assertEquals(it, Price.parse(it.toText()))
        }
        assertEquals(Money(148_591), Money.parse(Money(148_591).toText()))
    }
}
