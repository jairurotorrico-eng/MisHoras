package com.jairo.calendariotrabajo.domain.payroll

// Las horas se escriben con decimales ("37,5") pero se guardan en minutos (2250).

// Devuelve null si el texto no es válido. Reutiliza Price porque el formato es el mismo:
// un número con coma o punto y hasta 4 decimales.
fun parseHours(text: String): Int? {
    val value = Price.parse(text)?.tenThousandths ?: return null
    val minutes = (value * 60 + 5_000) / 10_000
    return if (minutes <= Int.MAX_VALUE) minutes.toInt() else null
}

// 2400 -> "40"   2250 -> "37,5"
fun hoursText(minutes: Int): String {
    val value = (minutes * 10_000L + 30) / 60
    val decimals = (value % 10_000).toString().padStart(4, '0').trimEnd('0')
    return if (decimals.isEmpty()) "${value / 10_000}" else "${value / 10_000},$decimals"
}
