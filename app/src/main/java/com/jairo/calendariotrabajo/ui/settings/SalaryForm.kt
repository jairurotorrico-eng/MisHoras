package com.jairo.calendariotrabajo.ui.settings

import com.jairo.calendariotrabajo.data.db.entity.NightPlusMode
import com.jairo.calendariotrabajo.data.db.entity.PayMode
import com.jairo.calendariotrabajo.domain.payroll.Money
import com.jairo.calendariotrabajo.domain.payroll.NightPlus
import com.jairo.calendariotrabajo.domain.payroll.PayBasis
import com.jairo.calendariotrabajo.domain.payroll.PayRates
import com.jairo.calendariotrabajo.domain.payroll.Price
import com.jairo.calendariotrabajo.domain.payroll.hoursText
import com.jairo.calendariotrabajo.domain.payroll.parseHours
import java.time.LocalDate
import java.time.YearMonth

enum class SalaryField { HOUR_PRICE, MONTHLY_SALARY, EXTRA_PRICE, NIGHT_AMOUNT, WEEKLY_HOURS, DAILY_HOURS }

// Lo que hay escrito en la pantalla. Son textos, porque mientras se escribe pueden estar
// a medias ("9,"). Solo se convierten en una PayRates al guardar.
//
// No depende de Android, así que la validación se comprueba con tests normales.
data class SalaryForm(
    val payMode: PayMode = PayMode.POR_HORAS,
    val hourPrice: String = "",
    val monthlySalary: String = "",
    val extraPrice: String = "",
    val nightMode: NightPlusMode = NightPlusMode.NINGUNO,
    val nightAmount: String = "",
    val weeklyHours: String = "40",
    val dailyHours: String = "8",
    val holidaysPaidAsExtra: Boolean = true
) {

    fun with(field: SalaryField, value: String): SalaryForm = when (field) {
        SalaryField.HOUR_PRICE -> copy(hourPrice = value)
        SalaryField.MONTHLY_SALARY -> copy(monthlySalary = value)
        SalaryField.EXTRA_PRICE -> copy(extraPrice = value)
        SalaryField.NIGHT_AMOUNT -> copy(nightAmount = value)
        SalaryField.WEEKLY_HOURS -> copy(weeklyHours = value)
        SalaryField.DAILY_HOURS -> copy(dailyHours = value)
    }

    // Un mensaje por cada campo incorrecto. Los campos que no se ven no se revisan.
    fun errors(): Map<SalaryField, String> = buildMap {
        when (payMode) {
            PayMode.POR_HORAS ->
                if (positivePrice(hourPrice) == null) put(SalaryField.HOUR_PRICE, PRICE_ERROR)
            PayMode.SUELDO_FIJO ->
                if (positiveMoney(monthlySalary) == null) put(SalaryField.MONTHLY_SALARY, SALARY_ERROR)
        }
        if (positivePrice(extraPrice) == null) put(SalaryField.EXTRA_PRICE, PRICE_ERROR)
        if (nightMode != NightPlusMode.NINGUNO && positivePrice(nightAmount) == null) {
            put(SalaryField.NIGHT_AMOUNT, PRICE_ERROR)
        }
        if (parseHours(weeklyHours) !in 1..7 * 24 * 60) put(SalaryField.WEEKLY_HOURS, WEEKLY_ERROR)
        if (parseHours(dailyHours) !in 1..24 * 60) put(SalaryField.DAILY_HOURS, DAILY_ERROR)
    }

    // Raro, pero posible: se avisa y se deja guardar.
    val extraCheaperThanNormal: Boolean
        get() {
            if (payMode != PayMode.POR_HORAS) return false
            val normal = positivePrice(hourPrice) ?: return false
            val extra = positivePrice(extraPrice) ?: return false
            return extra < normal
        }

    // Null si algún campo no es válido.
    fun toRates(validFrom: LocalDate): PayRates? {
        if (errors().isNotEmpty()) return null
        return PayRates(
            validFrom = validFrom,
            basis = when (payMode) {
                PayMode.POR_HORAS -> PayBasis.Hourly(positivePrice(hourPrice) ?: return null)
                PayMode.SUELDO_FIJO ->
                    PayBasis.FixedMonthly(positiveMoney(monthlySalary) ?: return null)
            },
            extraHourPrice = positivePrice(extraPrice) ?: return null,
            nightPlus = when (nightMode) {
                NightPlusMode.NINGUNO -> NightPlus.None
                NightPlusMode.POR_NOCHE ->
                    NightPlus.PerNight(positivePrice(nightAmount) ?: return null)
                NightPlusMode.POR_HORA ->
                    NightPlus.PerHour(positivePrice(nightAmount) ?: return null)
            },
            weeklyMinutes = parseHours(weeklyHours) ?: return null,
            dailyMinutes = parseHours(dailyHours) ?: return null,
            holidaysPaidAsExtra = holidaysPaidAsExtra
        )
    }

    companion object {
        private const val PRICE_ERROR = "Escribe un precio, por ejemplo 12,50"
        private const val SALARY_ERROR = "Escribe un importe, por ejemplo 1.400"
        private const val WEEKLY_ERROR = "Escribe las horas, por ejemplo 40 o 37,5"
        private const val DAILY_ERROR = "Escribe entre 0 y 24 horas, por ejemplo 8"

        fun from(rates: PayRates): SalaryForm {
            val basis = rates.basis
            val plus = rates.nightPlus
            return SalaryForm(
                payMode = when (basis) {
                    is PayBasis.Hourly -> PayMode.POR_HORAS
                    is PayBasis.FixedMonthly -> PayMode.SUELDO_FIJO
                },
                hourPrice = (basis as? PayBasis.Hourly)?.hourPrice?.toText().orEmpty(),
                monthlySalary = (basis as? PayBasis.FixedMonthly)?.salary?.toText()
                    ?.removeSuffix(" €").orEmpty(),
                extraPrice = rates.extraHourPrice.toText(),
                nightMode = when (plus) {
                    NightPlus.None -> NightPlusMode.NINGUNO
                    is NightPlus.PerNight -> NightPlusMode.POR_NOCHE
                    is NightPlus.PerHour -> NightPlusMode.POR_HORA
                },
                nightAmount = when (plus) {
                    NightPlus.None -> ""
                    is NightPlus.PerNight -> plus.amount.toText()
                    is NightPlus.PerHour -> plus.amount.toText()
                },
                weeklyHours = hoursText(rates.weeklyMinutes),
                dailyHours = hoursText(rates.dailyMinutes),
                holidaysPaidAsExtra = rates.holidaysPaidAsExtra
            )
        }

        private fun positivePrice(text: String) = Price.parse(text)?.takeIf { it > Price.ZERO }
        private fun positiveMoney(text: String) = Money.parse(text)?.takeIf { it.cents > 0 }
    }
}

// La primera tarifa vale "desde siempre": se guarda con una fecha muy antigua. Así una
// subida posterior puede empezar en cualquier mes, también en uno ya pasado.
val FIRST_RATES_DATE: LocalDate = LocalDate.of(2000, 1, 1)

// Meses que se pueden elegir en "Ha cambiado mi sueldo". Siempre después de la última
// tarifa, como mucho dos años atrás y uno hacia delante.
fun changeMonths(latest: PayRates, today: YearMonth): ClosedRange<YearMonth> {
    val min = maxOf(YearMonth.from(latest.validFrom).plusMonths(1), today.minusMonths(24))
    return min..maxOf(today.plusMonths(12), min)
}
