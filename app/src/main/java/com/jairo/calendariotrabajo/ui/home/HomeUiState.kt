package com.jairo.calendariotrabajo.ui.home

import com.jairo.calendariotrabajo.data.model.Shift
import com.jairo.calendariotrabajo.domain.calculator.SalaryBreakdown
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HomeUiState(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val hoursThisMonth: Double,
    val expectedMonthlyHours: Double,
    val daysWorked: Int,
    val extrasPay: Double,
    val daysByShift: Map<Shift, Int>,
    // true si el día de hoy ya tiene registro (trabajado o "no trabajé")
    val todayLogged: Boolean,
    val salaryBreakdown: SalaryBreakdown?,
    val loading: Boolean = false
) {
    companion object {
        fun loading(date: LocalDate) = HomeUiState(
            year = date.year,
            month = date.monthValue,
            monthLabel = formatMonthLabel(date),
            hoursThisMonth = 0.0,
            expectedMonthlyHours = 0.0,
            daysWorked = 0,
            extrasPay = 0.0,
            daysByShift = emptyMap(),
            todayLogged = false,
            salaryBreakdown = null,
            loading = true
        )
    }
}

internal fun formatMonthLabel(date: LocalDate): String {
    val locale = Locale.forLanguageTag("es-ES")
    val formatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    return date.format(formatter).replaceFirstChar { it.titlecase(locale) }
}
