package com.jairo.calendariotrabajo.domain.payroll

import com.jairo.calendariotrabajo.data.model.Shift
import java.time.LocalDate

enum class DayType { TRABAJADO, LIBRE, VACACIONES, BAJA }

// Un día tal y como lo necesita el cálculo. No es la entidad de Room: así el cálculo
// no depende de cómo se guarden los datos.
data class PayrollDay(
    // En una noche que cruza la medianoche, el día en que empieza.
    val date: LocalDate,
    val type: DayType,
    val shift: Shift? = null,
    val minutes: Int = 0,
    // Todas sus horas se pagan como extra y no cuentan para el tope semanal.
    val paidAsExtra: Boolean = false
) {
    init {
        require(minutes in 0..MINUTES_PER_DAY) { "Un día tiene entre 0 y 24 horas" }
        require(type == DayType.TRABAJADO || minutes == 0) { "Un día no trabajado tiene 0 horas" }
    }
}
