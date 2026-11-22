package com.tuusuario.cuentasclaras.dominio.fechas

import java.time.LocalDate

/**
 * Cómo se calcula la fecha límite de una tarjeta a partir de su corte.
 * 1.5: lo normal es [diasParaPagar] (días naturales después del corte, como en el estado de cuenta).
 * Las tarjetas guardadas antes usan [diaLimite], un día fijo del mes (RN-10).
 */
data class ReglaPago(val diaCorte: Int, val diaLimite: Int? = null, val diasParaPagar: Int? = null) {
    init {
        require(diaCorte in 1..31) { "día de corte inválido" }
        require(diasParaPagar != null || diaLimite != null) { "falta la fecha límite" }
        require(diasParaPagar == null || diasParaPagar in 1..MAX_DIAS) { "días para pagar inválidos" }
        require(diaLimite == null || diaLimite in 1..31) { "día límite inválido" }
    }

    fun limite(corte: LocalDate): LocalDate {
        diasParaPagar?.let { return corte.plusDays(it.toLong()) }
        val dia = diaLimite!!
        val mesPago = if (dia < diaCorte) corte.withDayOfMonth(1).plusMonths(1) else corte.withDayOfMonth(1)
        return CalculadoraFechas.conAncla(mesPago, dia)
    }

    /** Corte del mes de [fecha] (respeta fin de mes, RN-01). */
    fun corteDelMes(fecha: LocalDate): LocalDate = CalculadoraFechas.conAncla(fecha, diaCorte)

    companion object {
        // Más de 28 días encimaría la ventana de pago con el siguiente corte
        const val MAX_DIAS = 28

        /**
         * 1.5.1: pasa un día límite fijo a días después del corte, tomando el mes como de 30 días
         * (corte 15, límite 5 → 20). Si no cabe en 1..28 regresa null y se queda el día fijo.
         * La migración 4→5 hace la misma cuenta en SQL.
         */
        fun diasDesdeDiaFijo(diaCorte: Int, diaLimite: Int): Int? =
            (if (diaLimite > diaCorte) diaLimite - diaCorte else diaLimite + 30 - diaCorte).takeIf { it in 1..MAX_DIAS }
    }
}
