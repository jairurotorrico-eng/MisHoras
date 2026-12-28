package com.jairo.calendariotrabajo.data.db

import com.jairo.calendariotrabajo.data.db.entity.toDomain
import com.jairo.calendariotrabajo.data.db.entity.toEntity
import com.jairo.calendariotrabajo.domain.payroll.Money
import com.jairo.calendariotrabajo.domain.payroll.NightPlus
import com.jairo.calendariotrabajo.domain.payroll.PayBasis
import com.jairo.calendariotrabajo.domain.payroll.PayRates
import com.jairo.calendariotrabajo.domain.payroll.Price
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PayRatesStorageTest {

    private val hourly = PayRates(
        validFrom = LocalDate.of(2026, 12, 1),
        basis = PayBasis.Hourly(Price(94_375)),
        extraHourPrice = Price(150_000),
        nightPlus = NightPlus.PerHour(Price(15_000)),
        weeklyMinutes = 2250,
        dailyMinutes = 450,
        holidaysPaidAsExtra = false
    )
    private val fixed = hourly.copy(
        basis = PayBasis.FixedMonthly(Money(150_000)),
        nightPlus = NightPlus.PerNight(Price(250_000))
    )

    @Test
    fun `una tarifa guardada se recupera igual`() {
        val cases = listOf(hourly, fixed, hourly.copy(nightPlus = NightPlus.None))

        cases.forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    @Test
    fun `solo se rellena el importe de la forma de cobro elegida`() {
        assertEquals(94_375L, hourly.toEntity().hourPrice)
        assertNull(hourly.toEntity().monthlySalaryCents)

        assertNull(fixed.toEntity().hourPrice)
        assertEquals(150_000L, fixed.toEntity().monthlySalaryCents)
    }

    // Si la tabla que crea la migración no es idéntica a la que Room espera, la app se
    // cierra al abrir. Room exporta la que espera en app/schemas: aquí las comparamos.
    @Test
    fun `la migracion 2 a 3 crea la misma tabla que espera Room`() {
        val schema = File("schemas/com.jairo.calendariotrabajo.data.db.AppDatabase/3.json").readText()
        val expected = CREATE_PAY_RATES.replace("`pay_rates`", "`\${TABLE_NAME}`")

        assertTrue("La migración no coincide con el esquema", schema.contains(expected))
    }
}
