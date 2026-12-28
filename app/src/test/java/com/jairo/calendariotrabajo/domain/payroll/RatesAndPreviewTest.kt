package com.jairo.calendariotrabajo.domain.payroll

import com.jairo.calendariotrabajo.data.model.Shift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

// Sueldo fijo, tarifas con fecha y vista previa del día.
class RatesAndPreviewTest {

    // 10 €/h la normal y 15 €/h la extra.
    private val hourly = PayRates(
        validFrom = LocalDate.of(2026, 6, 1),
        basis = PayBasis.Hourly(Price(100_000)),
        extraHourPrice = Price(150_000)
    )

    // 1.500 € al mes y 15 €/h la extra.
    private val fixed = hourly.copy(basis = PayBasis.FixedMonthly(Money(150_000)))

    // Subida en enero: 12 €/h la normal y 18 €/h la extra.
    private val raise = PayRates(
        validFrom = LocalDate.of(2027, 1, 1),
        basis = PayBasis.Hourly(Price(120_000)),
        extraHourPrice = Price(180_000)
    )

    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2027, 1)
    private val monday = LocalDate.of(2026, 12, 7)

    // Lunes de la semana que cruza de diciembre a enero.
    private val crossingMonday = LocalDate.of(2026, 12, 28)

    private fun worked(
        date: LocalDate,
        hours: Int = 8,
        shift: Shift = Shift.MANANA,
        paidAsExtra: Boolean = false
    ) = PayrollDay(date, DayType.TRABAJADO, shift, hours * 60, paidAsExtra)

    private fun run(start: LocalDate, count: Int, hours: Int = 8) =
        (0 until count).map { worked(start.plusDays(it.toLong()), hours) }

    // --- Sueldo fijo ---

    @Test
    fun `con sueldo fijo las vacaciones y la baja se cobran igual`() {
        val worked = run(monday, 5)
        val absent = run(monday, 3) +
            PayrollDay(monday.plusDays(3), DayType.VACACIONES) +
            PayrollDay(monday.plusDays(4), DayType.BAJA)

        assertEquals(Money(150_000), calcularNomina(worked, listOf(fixed), december).grossTotal)
        assertEquals(Money(150_000), calcularNomina(absent, listOf(fixed), december).grossTotal)
        // Por horas, en cambio, esos dos días no suman.
        assertEquals(Money(40_000), calcularNomina(worked, listOf(hourly), december).grossTotal)
        assertEquals(Money(24_000), calcularNomina(absent, listOf(hourly), december).grossTotal)
    }

    @Test
    fun `con sueldo fijo se suman las extras y el plus de noche`() {
        val rates = fixed.copy(nightPlus = NightPlus.PerNight(Price(250_000)))
        val days = run(monday, 5) + worked(monday.plusDays(5), shift = Shift.NOCHE)

        val result = calcularNomina(days, listOf(rates), december)

        assertEquals(Money(150_000), result.basePay)
        assertEquals(Money(12_000), result.extraPay) // 8 h x 15 €
        assertEquals(Money(2_500), result.nightPay)
        assertEquals(Money(164_500), result.grossTotal)
    }

    // --- Tarifas con fecha ---

    @Test
    fun `una subida en enero no cambia diciembre`() {
        val days = run(crossingMonday, 4) + worked(LocalDate.of(2027, 1, 4))

        assertEquals(
            calcularNomina(days, listOf(hourly), december),
            calcularNomina(days, listOf(hourly, raise), december)
        )
        assertEquals(
            Money(9_600), // 8 h x 12 €
            calcularNomina(days, listOf(hourly, raise), january).grossTotal
        )
    }

    @Test
    fun `cada dia de una semana partida usa el precio de su mes`() {
        // 36 h en diciembre y 9 h el 2 de enero: 4 normales y 5 extra a precio nuevo.
        val days = run(crossingMonday, 4, hours = 9) + worked(LocalDate.of(2027, 1, 2), 9)
        val rates = listOf(hourly, raise)

        assertEquals(Money(36_000), calcularNomina(days, rates, december).grossTotal)
        assertEquals(Money(4_800 + 9_000), calcularNomina(days, rates, january).grossTotal)
    }

    @Test
    fun `el tope de una semana partida es el vigente el lunes`() {
        // En enero la jornada baja a 30 h, pero esa semana empezó con 40 h.
        val shorter = raise.copy(weeklyMinutes = 30 * 60)
        val rates = listOf(hourly, shorter)
        val crossing = run(crossingMonday, 4) + worked(LocalDate.of(2027, 1, 1))
        val nextWeek = run(LocalDate.of(2027, 1, 4), 5)

        assertEquals(0, calcularNomina(crossing, rates, january).extraMinutes)
        assertEquals(10 * 60, calcularNomina(nextWeek, rates, january).extraMinutes)
    }

    @Test
    fun `se elige la ultima tarifa que ya ha empezado`() {
        val rates = listOf(raise, hourly) // Desordenadas a propósito.

        assertEquals(hourly, rates.validOn(LocalDate.of(2026, 12, 31)))
        assertEquals(raise, rates.validOn(LocalDate.of(2027, 1, 1)))
        // Antes de la primera tarifa se usa la primera.
        assertEquals(hourly, rates.validOn(LocalDate.of(2025, 3, 10)))
    }

    @Test
    fun `sin tarifas no se puede calcular`() {
        assertThrows(IllegalArgumentException::class.java) {
            calcularNomina(run(monday, 1), emptyList(), december)
        }
    }

    // --- Este día suma... ---

    @Test
    fun `un dia normal suma sus horas, y con sueldo fijo cero`() {
        val day = worked(monday)

        assertEquals(Money(8_000), cuantoSumaElDia(day, emptyList(), listOf(hourly)))
        assertEquals(Money.ZERO, cuantoSumaElDia(day, emptyList(), listOf(fixed)))
    }

    @Test
    fun `el sexto dia suma todo como extra`() {
        val day = worked(monday.plusDays(5))

        assertEquals(Money(12_000), cuantoSumaElDia(day, run(monday, 5), listOf(hourly)))
        assertEquals(Money(12_000), cuantoSumaElDia(day, run(monday, 5), listOf(fixed)))
    }

    @Test
    fun `apuntar un lunes tiene en cuenta que el sabado pasa a ser extra`() {
        // De martes a sábado ya hay 40 h. El lunes suma 8 h normales (80 €) y convierte las
        // 8 h del sábado de normales en extra (40 € más).
        val saved = run(monday.plusDays(1), 5)

        assertEquals(Money(12_000), cuantoSumaElDia(worked(monday), saved, listOf(hourly)))
    }

    @Test
    fun `al editar un dia guardado cuenta la version nueva`() {
        val saved = run(monday, 3)

        assertEquals(
            Money(5_000),
            cuantoSumaElDia(worked(monday, hours = 5), saved, listOf(hourly))
        )
    }

    @Test
    fun `la vista previa funciona en una semana entre dos meses`() {
        // El 31 de diciembre suma sus 9 h normales y convierte en extra 5 h del 2 de enero.
        val saved = run(crossingMonday, 3, hours = 9) + worked(LocalDate.of(2027, 1, 2), 9)
        val day = worked(LocalDate.of(2026, 12, 31), 9)

        assertEquals(Money(9_000 + 2_500), cuantoSumaElDia(day, saved, listOf(hourly)))
    }

    @Test
    fun `un dia de vacaciones no suma nada`() {
        val day = PayrollDay(monday, DayType.VACACIONES)

        assertEquals(Money.ZERO, cuantoSumaElDia(day, run(monday, 5), listOf(hourly)))
    }
}
