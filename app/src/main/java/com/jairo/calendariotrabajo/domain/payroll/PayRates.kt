package com.jairo.calendariotrabajo.domain.payroll

import java.time.LocalDate

// Cómo cobra la persona. Al ser "sealed" solo existen estas dos opciones, y cada una
// lleva únicamente su dato: no puede haber un sueldo fijo con precio por hora.
sealed interface PayBasis {
    data class Hourly(val hourPrice: Price) : PayBasis
    data class FixedMonthly(val salary: Money) : PayBasis
}

// Plus de noche: no tiene, una cantidad por noche trabajada o una cantidad por hora.
sealed interface NightPlus {
    data object None : NightPlus
    data class PerNight(val amount: Price) : NightPlus
    data class PerHour(val amount: Price) : NightPlus
}

// Condiciones de cobro a partir de una fecha. Si el sueldo cambia se crea otra PayRates
// con un validFrom nuevo, y los meses anteriores siguen usando la suya.
data class PayRates(
    val validFrom: LocalDate,
    val basis: PayBasis,
    // Precio completo de la hora extra, no lo que se añade a la normal.
    val extraHourPrice: Price,
    val nightPlus: NightPlus = NightPlus.None,
    val weeklyMinutes: Int = 40 * 60,
    val dailyMinutes: Int = 8 * 60,
    // Valor inicial de "Se paga como extra" al apuntar un festivo.
    val holidaysPaidAsExtra: Boolean = true
) {
    // require lanza una excepción si no se cumple: así no puede existir una tarifa incorrecta.
    init {
        require(validFrom.dayOfMonth == 1) { "Una tarifa empieza siempre el día 1 de un mes" }
        require(weeklyMinutes in 1..7 * MINUTES_PER_DAY) { "Horas semanales no válidas" }
        require(dailyMinutes in 1..MINUTES_PER_DAY) { "Horas diarias no válidas" }
    }
}

internal const val MINUTES_PER_DAY = 24 * 60
