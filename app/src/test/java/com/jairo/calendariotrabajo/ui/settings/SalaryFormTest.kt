package com.jairo.calendariotrabajo.ui.settings

import com.jairo.calendariotrabajo.data.db.entity.NightPlusMode
import com.jairo.calendariotrabajo.data.db.entity.PayMode
import com.jairo.calendariotrabajo.domain.payroll.Money
import com.jairo.calendariotrabajo.domain.payroll.NightPlus
import com.jairo.calendariotrabajo.domain.payroll.PayBasis
import com.jairo.calendariotrabajo.domain.payroll.Price
import com.jairo.calendariotrabajo.domain.payroll.hoursText
import com.jairo.calendariotrabajo.domain.payroll.parseHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SalaryFormTest {

    private val hourly = SalaryForm(hourPrice = "9,4375", extraPrice = "15")
    private val december = LocalDate.of(2026, 12, 1)

    @Test
    fun `las horas se leen y se escriben con decimales`() {
        assertEquals(2400, parseHours("40"))
        assertEquals(2250, parseHours("37,5"))
        assertEquals(465, parseHours("7.75"))
        assertNull(parseHours("ocho"))
        listOf(2400, 2250, 465, 440, 1).forEach { assertEquals(it, parseHours(hoursText(it))) }
        assertEquals("40", hoursText(2400))
        assertEquals("37,5", hoursText(2250))
    }

    @Test
    fun `un formulario vacio pide precio por hora y hora extra`() {
        assertEquals(
            setOf(SalaryField.HOUR_PRICE, SalaryField.EXTRA_PRICE),
            SalaryForm().errors().keys
        )
        assertNull(SalaryForm().toRates(december))
    }

    @Test
    fun `solo se revisan los campos que se ven`() {
        // El precio por hora está mal, pero en sueldo fijo no se ve.
        val form = SalaryForm(
            payMode = PayMode.SUELDO_FIJO,
            hourPrice = "abc",
            monthlySalary = "1.500",
            extraPrice = "15",
            nightAmount = "abc"
        )

        assertTrue(form.errors().isEmpty())
        assertEquals(
            PayBasis.FixedMonthly(Money(150_000)),
            form.toRates(december)?.basis
        )
    }

    @Test
    fun `el plus de noche pide importe si se tiene`() {
        val form = hourly.copy(nightMode = NightPlusMode.POR_NOCHE)

        assertEquals(setOf(SalaryField.NIGHT_AMOUNT), form.errors().keys)
        assertEquals(
            NightPlus.PerNight(Price(250_000)),
            form.copy(nightAmount = "25").toRates(december)?.nightPlus
        )
    }

    @Test
    fun `no se aceptan ceros ni jornadas imposibles`() {
        assertTrue(SalaryField.HOUR_PRICE in hourly.copy(hourPrice = "0").errors())
        assertTrue(SalaryField.WEEKLY_HOURS in hourly.copy(weeklyHours = "169").errors())
        assertTrue(SalaryField.WEEKLY_HOURS in hourly.copy(weeklyHours = "").errors())
        assertTrue(SalaryField.DAILY_HOURS in hourly.copy(dailyHours = "25").errors())
        assertTrue(SalaryField.DAILY_HOURS in hourly.copy(dailyHours = "0").errors())
    }

    @Test
    fun `avisa si la hora extra es mas barata, pero deja guardar`() {
        val cheap = hourly.copy(extraPrice = "5")

        assertTrue(cheap.extraCheaperThanNormal)
        assertTrue(cheap.errors().isEmpty())
        assertFalse(hourly.extraCheaperThanNormal)
    }

    @Test
    fun `una tarifa guardada se vuelve a mostrar igual`() {
        val forms = listOf(
            hourly.copy(nightMode = NightPlusMode.POR_HORA, nightAmount = "1,5", weeklyHours = "37,5"),
            SalaryForm(PayMode.SUELDO_FIJO, monthlySalary = "1485,91", extraPrice = "14,56")
        )

        forms.forEach { form ->
            val rates = form.toRates(december)!!
            assertEquals(rates, SalaryForm.from(rates).toRates(december))
        }
    }

    @Test
    fun `un cambio puede empezar en meses pasados si solo hay una tarifa`() {
        val first = hourly.toRates(FIRST_RATES_DATE)!!
        val range = changeMonths(first, YearMonth.of(2026, 12))

        assertEquals(YearMonth.of(2024, 12), range.start)
        assertEquals(YearMonth.of(2027, 12), range.endInclusive)
    }

    @Test
    fun `un cambio siempre empieza despues de la ultima tarifa`() {
        val future = hourly.toRates(LocalDate.of(2027, 1, 1))!!
        assertEquals(YearMonth.of(2027, 2), changeMonths(future, YearMonth.of(2026, 12)).start)

        // Aunque la última empiece en el límite, queda al menos un mes que elegir.
        val limit = hourly.toRates(LocalDate.of(2027, 12, 1))!!
        val range = changeMonths(limit, YearMonth.of(2026, 12))
        assertEquals(YearMonth.of(2028, 1), range.start)
        assertEquals(range.start, range.endInclusive)
    }
}
