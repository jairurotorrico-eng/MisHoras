package com.jairo.calendariotrabajo.domain.payroll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class PayrollModelTest {

    private val basis = PayBasis.Hourly(Price(100_000))
    private val extra = Price(150_000)
    private val firstOfMonth = LocalDate.of(2026, 12, 1)

    @Test
    fun `los valores por defecto son 40 h semanales, 8 h diarias y festivos como extra`() {
        val rates = PayRates(firstOfMonth, basis, extra)

        assertEquals(2400, rates.weeklyMinutes)
        assertEquals(480, rates.dailyMinutes)
        assertEquals(true, rates.holidaysPaidAsExtra)
        assertEquals(NightPlus.None, rates.nightPlus)
    }

    @Test
    fun `una tarifa solo puede empezar el dia 1`() {
        assertThrows(IllegalArgumentException::class.java) {
            PayRates(LocalDate.of(2026, 12, 15), basis, extra)
        }
    }

    @Test
    fun `un dia de vacaciones no puede tener horas`() {
        assertThrows(IllegalArgumentException::class.java) {
            PayrollDay(firstOfMonth, DayType.VACACIONES, minutes = 480)
        }
    }

    @Test
    fun `un dia no puede tener mas de 24 horas`() {
        assertThrows(IllegalArgumentException::class.java) {
            PayrollDay(firstOfMonth, DayType.TRABAJADO, minutes = 1441)
        }
    }

    @Test
    fun `el bruto es la base mas lo variable`() {
        val result = PayrollResult(
            daysWorked = 1,
            regularMinutes = 240,
            extraMinutes = 300,
            nightsWorked = 0,
            basePay = Money(4_000),
            extraPay = Money(7_500),
            nightPay = Money.ZERO
        )

        assertEquals(540, result.totalMinutes)
        assertEquals(Money(7_500), result.variablePay)
        assertEquals(Money(11_500), result.grossTotal)
    }
}
