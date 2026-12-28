package com.jairo.calendariotrabajo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jairo.calendariotrabajo.domain.payroll.Money
import com.jairo.calendariotrabajo.domain.payroll.NightPlus
import com.jairo.calendariotrabajo.domain.payroll.PayBasis
import com.jairo.calendariotrabajo.domain.payroll.PayRates
import com.jairo.calendariotrabajo.domain.payroll.Price
import java.time.LocalDate

enum class PayMode { POR_HORAS, SUELDO_FIJO }

enum class NightPlusMode { NINGUNO, POR_NOCHE, POR_HORA }

// Una fila por cada "vigente desde". La fecha es la clave primaria: no puede haber dos
// tarifas que empiecen el mismo mes, y guardar otra con la misma fecha la corrige.
//
// Room no sabe guardar una sealed interface, así que cada una se "aplana" en dos columnas:
// qué opción es y su importe.
@Entity(tableName = "pay_rates")
data class PayRatesEntity(
    @PrimaryKey val validFrom: LocalDate,
    val payMode: PayMode,
    val hourPrice: Long?,            // Diezmilésimas. Solo en POR_HORAS.
    val monthlySalaryCents: Long?,   // Céntimos. Solo en SUELDO_FIJO.
    val extraHourPrice: Long,        // Diezmilésimas.
    val nightPlusMode: NightPlusMode,
    val nightPlusAmount: Long?,      // Diezmilésimas. Null si es NINGUNO.
    val weeklyMinutes: Int,
    val dailyMinutes: Int,
    val holidaysPaidAsExtra: Boolean
)

// Fila de la tabla -> tarifa del cálculo.
fun PayRatesEntity.toDomain() = PayRates(
    validFrom = validFrom,
    basis = when (payMode) {
        PayMode.POR_HORAS -> PayBasis.Hourly(Price(requireNotNull(hourPrice)))
        PayMode.SUELDO_FIJO -> PayBasis.FixedMonthly(Money(requireNotNull(monthlySalaryCents)))
    },
    extraHourPrice = Price(extraHourPrice),
    nightPlus = when (nightPlusMode) {
        NightPlusMode.NINGUNO -> NightPlus.None
        NightPlusMode.POR_NOCHE -> NightPlus.PerNight(Price(requireNotNull(nightPlusAmount)))
        NightPlusMode.POR_HORA -> NightPlus.PerHour(Price(requireNotNull(nightPlusAmount)))
    },
    weeklyMinutes = weeklyMinutes,
    dailyMinutes = dailyMinutes,
    holidaysPaidAsExtra = holidaysPaidAsExtra
)

// Tarifa del cálculo -> fila de la tabla.
fun PayRates.toEntity(): PayRatesEntity {
    // Copia local: así el compilador puede deducir el tipo concreto dentro de cada rama.
    val basis = basis
    val plus = nightPlus
    return PayRatesEntity(
        validFrom = validFrom,
        payMode = when (basis) {
            is PayBasis.Hourly -> PayMode.POR_HORAS
            is PayBasis.FixedMonthly -> PayMode.SUELDO_FIJO
        },
        hourPrice = (basis as? PayBasis.Hourly)?.hourPrice?.tenThousandths,
        monthlySalaryCents = (basis as? PayBasis.FixedMonthly)?.salary?.cents,
        extraHourPrice = extraHourPrice.tenThousandths,
        nightPlusMode = when (plus) {
            NightPlus.None -> NightPlusMode.NINGUNO
            is NightPlus.PerNight -> NightPlusMode.POR_NOCHE
            is NightPlus.PerHour -> NightPlusMode.POR_HORA
        },
        nightPlusAmount = when (plus) {
            NightPlus.None -> null
            is NightPlus.PerNight -> plus.amount.tenThousandths
            is NightPlus.PerHour -> plus.amount.tenThousandths
        },
        weeklyMinutes = weeklyMinutes,
        dailyMinutes = dailyMinutes,
        holidaysPaidAsExtra = holidaysPaidAsExtra
    )
}
