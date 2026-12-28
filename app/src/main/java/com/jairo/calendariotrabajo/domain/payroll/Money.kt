package com.jairo.calendariotrabajo.domain.payroll

import java.math.BigDecimal

// Dinero SIEMPRE en números enteros. Con Double, 0.1 + 0.2 da 0.30000000000000004,
// y esos restos se van acumulando al sumar muchos días.
//
// "value class": en el código son tipos distintos (el compilador no deja mezclarlos),
// pero al ejecutar son un simple Long, así que no cuestan memoria.

// Un importe final, en céntimos: 1485,91 € -> 148591
@JvmInline
value class Money(val cents: Long) {

    operator fun plus(other: Money) = Money(cents + other.cents)
    operator fun minus(other: Money) = Money(cents - other.cents)

    // 148591 -> "1.485,91 €"
    fun toText(): String {
        val sign = if (cents < 0) "-" else ""
        val absolute = kotlin.math.abs(cents)
        val euros = groupThousands(absolute / 100)
        val decimals = (absolute % 100).toString().padStart(2, '0')
        return "$sign$euros,$decimals €"
    }

    companion object {
        val ZERO = Money(0)

        // Devuelve null si el texto no es un importe válido.
        fun parse(text: String): Money? = parseDecimal(text, maxDecimals = 2)?.let(::Money)
    }
}

// Un precio unitario (por hora o por noche), en diezmilésimas de euro: 9,4375 € -> 94375
// Algunas nóminas dan el precio de la hora con 4 decimales y en céntimos los perderíamos.
@JvmInline
value class Price(val tenThousandths: Long) : Comparable<Price> {

    override fun compareTo(other: Price) = tenThousandths.compareTo(other.tenThousandths)

    // 94375 -> "9,4375"   145600 -> "14,56"   (mínimo dos decimales)
    fun toText(): String {
        val euros = groupThousands(tenThousandths / 10_000)
        val decimals = (tenThousandths % 10_000).toString()
            .padStart(4, '0')
            .trimEnd('0')
            .padEnd(2, '0')
        return "$euros,$decimals"
    }

    companion object {
        val ZERO = Price(0)

        // Devuelve null si el texto no es un precio válido.
        fun parse(text: String): Price? = parseDecimal(text, maxDecimals = 4)?.let(::Price)
    }
}

// "1485" -> "1.485"
private fun groupThousands(value: Long): String =
    value.toString().reversed().chunked(3).joinToString(".").reversed()

// Sin miles, con coma o punto decimal: "9", "9,43", "9.4375"
private val PLAIN = Regex("""(\d{1,7})(?:[.,](\d+))?""")

// Con puntos de miles: "1.485", "1.485,91"
private val GROUPED = Regex("""(\d{1,3}(?:\.\d{3}){1,2})(?:,(\d+))?""")

// Convierte el texto a entero con [maxDecimals] decimales incluidos: "9,43" con 4 -> 94300.
//
// "1.485" es ambiguo: ¿1,485 o mil cuatrocientos ochenta y cinco? Lo decide maxDecimals:
// un sueldo solo admite 2 decimales, así que ahí el punto tiene que ser de miles.
private fun parseDecimal(text: String, maxDecimals: Int): Long? {
    val clean = text.trim().removeSuffix("€").trim()

    fun convert(match: MatchResult?): Long? {
        if (match == null) return null
        val integers = match.groupValues[1].replace(".", "")
        val decimals = match.groupValues[2]
        if (decimals.length > maxDecimals) return null
        return BigDecimal("$integers.${decimals.ifEmpty { "0" }}")
            .movePointRight(maxDecimals)
            .longValueExact()
    }

    return convert(PLAIN.matchEntire(clean)) ?: convert(GROUPED.matchEntire(clean))
}
