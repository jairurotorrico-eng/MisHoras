package com.jairo.calendariotrabajo.domain.payroll

import com.jairo.calendariotrabajo.data.model.Shift
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HourlyPayrollTest {

    // 10 €/h la normal y 15 €/h la extra.
    private val rates = PayRates(
        validFrom = LocalDate.of(2026, 1, 1),
        basis = PayBasis.Hourly(Price(100_000)),
        extraHourPrice = Price(150_000)
    )

    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2027, 1)

    private fun calculate(days: List<PayrollDay>, rates: PayRates, month: YearMonth) =
        calcularNomina(days, listOf(rates), month)

    // Lunes de una semana que cae entera en diciembre.
    private val monday = LocalDate.of(2026, 12, 7)

    private fun worked(
        date: LocalDate,
        hours: Double = 8.0,
        shift: Shift = Shift.MANANA,
        paidAsExtra: Boolean = false
    ) = PayrollDay(date, DayType.TRABAJADO, shift, (hours * 60).toInt(), paidAsExtra)

    // [count] días seguidos desde [start].
    private fun run(start: LocalDate, count: Int, hours: Double = 8.0) =
        (0 until count).map { worked(start.plusDays(it.toLong()), hours) }

    @Test
    fun `sin dias trabajados no se cobra nada`() {
        val days = listOf(
            PayrollDay(monday, DayType.LIBRE),
            PayrollDay(monday.plusDays(1), DayType.VACACIONES),
            PayrollDay(monday.plusDays(2), DayType.BAJA)
        )

        val result = calculate(days, rates, december)

        assertEquals(0, result.daysWorked)
        assertEquals(Money.ZERO, result.grossTotal)
    }

    @Test
    fun `una semana de 40 h es toda normal`() {
        val result = calculate(run(monday, 5), rates, december)

        assertEquals(40 * 60, result.regularMinutes)
        assertEquals(0, result.extraMinutes)
        assertEquals(Money(40_000), result.grossTotal)
    }

    @Test
    fun `en una semana de 48 h hay 8 extra`() {
        val result = calculate(run(monday, 6), rates, december)

        assertEquals(40 * 60, result.regularMinutes)
        assertEquals(8 * 60, result.extraMinutes)
        assertEquals(Money(40_000), result.basePay)
        assertEquals(Money(12_000), result.extraPay)
    }

    @Test
    fun `cada semana tiene su propio tope`() {
        // 45 h y 35 h: suman 80, pero la primera semana tiene 5 extra.
        val days = run(monday, 5, hours = 9.0) + run(monday.plusWeeks(1), 5, hours = 7.0)

        val result = calculate(days, rates, december)

        assertEquals(75 * 60, result.regularMinutes)
        assertEquals(5 * 60, result.extraMinutes)
    }

    @Test
    fun `una semana entre dos meses paga cada hora en su mes`() {
        // Del lunes 28 al jueves 31 de diciembre 9 h al día, y el sábado 2 de enero 9 h más.
        val days = run(LocalDate.of(2026, 12, 28), 4, hours = 9.0) +
            worked(LocalDate.of(2027, 1, 2), hours = 9.0)

        val dec = calculate(days, rates, december)
        val jan = calculate(days, rates, january)

        assertEquals(Money(36_000), dec.grossTotal)
        assertEquals(0, dec.extraMinutes)
        // El sábado: 4 h normales hasta llegar a 40 y 5 h extra.
        assertEquals(Money(4_000), jan.basePay)
        assertEquals(Money(7_500), jan.extraPay)
        assertEquals(Money(11_500), jan.grossTotal)
        assertEquals(1, jan.daysWorked)
    }

    @Test
    fun `los dias necesarios empiezan el lunes de la semana del dia 1`() {
        val range = daysNeededFor(january)

        assertEquals(LocalDate.of(2026, 12, 28), range.start)
        assertEquals(LocalDate.of(2027, 1, 31), range.endInclusive)
    }

    @Test
    fun `un dia pagado como extra no gasta horas del tope`() {
        val days = listOf(worked(monday, paidAsExtra = true)) + run(monday.plusDays(1), 5)

        val result = calculate(days, rates, december)

        assertEquals(40 * 60, result.regularMinutes)
        assertEquals(8 * 60, result.extraMinutes)
    }

    @Test
    fun `una noche festiva cobra las horas extra y el plus`() {
        val days = listOf(worked(monday, shift = Shift.NOCHE, paidAsExtra = true))
        val perHour = rates.copy(nightPlus = NightPlus.PerHour(Price(20_000)))
        val perNight = rates.copy(nightPlus = NightPlus.PerNight(Price(250_000)))

        val hourResult = calculate(days, perHour, december)
        val nightResult = calculate(days, perNight, december)

        assertEquals(Money(12_000), hourResult.extraPay)
        assertEquals(Money(1_600), hourResult.nightPay) // 8 h x 2 €
        assertEquals(Money(13_600), hourResult.grossTotal)
        assertEquals(Money(2_500), nightResult.nightPay) // 1 noche x 25 €
        assertEquals(1, nightResult.nightsWorked)
    }

    @Test
    fun `el plus de noche solo se suma al turno de noche`() {
        val withPlus = rates.copy(nightPlus = NightPlus.PerNight(Price(250_000)))

        val result = calculate(run(monday, 3), withPlus, december)

        assertEquals(Money.ZERO, result.nightPay)
    }

    @Test
    fun `admite jornadas de 37,5 h`() {
        val result = calculate(run(monday, 5), rates.copy(weeklyMinutes = 2250), december)

        assertEquals(2250, result.regularMinutes)
        assertEquals(150, result.extraMinutes)
        assertEquals(Money(37_500 + 3_750), result.grossTotal)
    }

    @Test
    fun `se redondea al final y no en cada dia`() {
        // 3 x 20 min son 1 h exacta: 10 €. Redondeando cada día saldrían 9,99 €.
        val days = (0..2).map {
            PayrollDay(monday.plusDays(it.toLong()), DayType.TRABAJADO, Shift.MANANA, minutes = 20)
        }

        assertEquals(Money(1_000), calculate(days, rates, december).grossTotal)
    }

    @Test
    fun `da igual el orden en que lleguen los dias`() {
        val days = run(monday, 6, hours = 7.5)

        assertEquals(
            calculate(days, rates, december),
            calculate(days.reversed(), rates, december)
        )
    }
}
