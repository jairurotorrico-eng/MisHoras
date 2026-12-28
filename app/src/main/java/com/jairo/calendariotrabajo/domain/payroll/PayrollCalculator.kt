package com.jairo.calendariotrabajo.domain.payroll

import com.jairo.calendariotrabajo.data.model.Shift
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

// Calcula el bruto de un mes. Es una función pura: mismo resultado con los mismos datos,
// sin leer la base de datos ni la fecha de hoy.
//
// [days] debe incluir los días de daysNeededFor(month), no solo los del mes: las horas
// extra de los primeros días dependen de lo trabajado antes en esa misma semana.
fun calcularNomina(
    days: List<PayrollDay>,
    rates: PayRates,
    month: YearMonth
): PayrollResult {
    val monthDays = splitByWeek(days, rates.weeklyMinutes)
        .filter { YearMonth.from(it.day.date) == month }

    val regularMinutes = monthDays.sumOf { it.regularMinutes }
    val extraMinutes = monthDays.sumOf { it.extraMinutes }

    // El plus de noche va aparte: se cobra igual en una noche normal, extra o festiva.
    val nights = monthDays.filter { it.day.shift == Shift.NOCHE }
    val nightMinutes = nights.sumOf { it.day.minutes }

    return PayrollResult(
        daysWorked = monthDays.size,
        regularMinutes = regularMinutes,
        extraMinutes = extraMinutes,
        nightsWorked = nights.size,
        basePay = when (val basis = rates.basis) {
            is PayBasis.Hourly -> payForMinutes(regularMinutes, basis.hourPrice)
            is PayBasis.FixedMonthly -> basis.salary
        },
        extraPay = payForMinutes(extraMinutes, rates.extraHourPrice),
        nightPay = when (val plus = rates.nightPlus) {
            NightPlus.None -> Money.ZERO
            is NightPlus.PerNight -> payForUnits(nights.size, plus.amount)
            is NightPlus.PerHour -> payForMinutes(nightMinutes, plus.amount)
        }
    )
}

// Días que hay que cargar para calcular un mes: desde el lunes de la semana del día 1.
// Los posteriores a fin de mes no hacen falta: las horas se acumulan en orden, así que
// lo que se trabaje después no cambia lo anterior.
fun daysNeededFor(month: YearMonth): ClosedRange<LocalDate> =
    mondayOf(month.atDay(1))..month.atEndOfMonth()

// Un día trabajado con sus horas ya repartidas.
private data class DaySplit(
    val day: PayrollDay,
    val regularMinutes: Int,
    val extraMinutes: Int
)

private fun splitByWeek(days: List<PayrollDay>, weeklyMinutes: Int): List<DaySplit> =
    days.filter { it.type == DayType.TRABAJADO && it.minutes > 0 }
        .groupBy { mondayOf(it.date) }
        .values
        .flatMap { week -> splitWeek(week, weeklyMinutes) }

// Recorre la semana en orden: las horas son normales hasta agotar el tope y extra después.
private fun splitWeek(week: List<PayrollDay>, weeklyMinutes: Int): List<DaySplit> {
    var remaining = weeklyMinutes
    return week.sortedBy { it.date }.map { day ->
        // Un día "pagado como extra" no gasta tope.
        val regular = if (day.paidAsExtra) 0 else minOf(day.minutes, remaining)
        remaining -= regular
        DaySplit(day, regularMinutes = regular, extraMinutes = day.minutes - regular)
    }
}

private fun mondayOf(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

// El precio es por hora (60 min) y va en diezmilésimas (100 por céntimo). Multiplicamos
// primero y dividimos una sola vez al final, para redondear solo ahí.
private fun payForMinutes(minutes: Int, hourPrice: Price): Money =
    Money(divideRounding(minutes * hourPrice.tenThousandths, 60 * 100))

private fun payForUnits(units: Int, unitPrice: Price): Money =
    Money(divideRounding(units * unitPrice.tenThousandths, 100))

// La división entre enteros descarta los decimales; sumando la mitad del divisor, redondea.
private fun divideRounding(value: Long, divisor: Long): Long = (value + divisor / 2) / divisor
