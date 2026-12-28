package com.jairo.calendariotrabajo.domain.payroll

// Resultado del cálculo de un mes. Todo en bruto.
data class PayrollResult(
    val daysWorked: Int,
    val regularMinutes: Int,
    val extraMinutes: Int,
    val nightsWorked: Int,
    // Horas normales, o el sueldo fijo si se cobra al mes.
    val basePay: Money,
    val extraPay: Money,
    val nightPay: Money
) {
    val totalMinutes: Int get() = regularMinutes + extraMinutes

    // Lo que se suma a la base: extras y plus de noche.
    val variablePay: Money get() = extraPay + nightPay

    val grossTotal: Money get() = basePay + variablePay
}
