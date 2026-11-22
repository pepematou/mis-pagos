package com.tuusuario.cuentasclaras.dominio.fechas

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Ventana de pago de una tarjeta de crédito: del último corte a su fecha límite. */
object VentanaTarjeta {
    data class Periodo(val corte: LocalDate, val limite: LocalDate, val siguienteCorte: LocalDate)

    sealed interface Estado {
        data class PorPagar(val dias: Long) : Estado
        data object UltimoDia : Estado
        data object Vencida : Estado
        data object Pagada : Estado
    }

    /** El periodo vigente es el del último corte en o antes de hoy (el día del corte ya abre la nueva ventana). */
    fun periodo(hoy: LocalDate, diaCorte: Int, diaLimite: Int): Periodo = periodo(hoy, ReglaPago(diaCorte, diaLimite = diaLimite))

    fun periodo(hoy: LocalDate, regla: ReglaPago): Periodo {
        var corte = regla.corteDelMes(hoy)
        if (corte.isAfter(hoy)) corte = regla.corteDelMes(hoy.withDayOfMonth(1).minusMonths(1))
        return Periodo(corte, regla.limite(corte), regla.corteDelMes(corte.withDayOfMonth(1).plusMonths(1)))
    }

    /** El periodo cuyo límite cae exactamente en [fecha], si lo hay (calendario). */
    fun periodoConLimite(fecha: LocalDate, regla: ReglaPago): Periodo? = (0L..2L).asSequence()
        .map { regla.corteDelMes(fecha.withDayOfMonth(1).minusMonths(it)) }
        .firstOrNull { regla.limite(it) == fecha }
        ?.let { Periodo(it, fecha, regla.corteDelMes(it.withDayOfMonth(1).plusMonths(1))) }

    fun estado(p: Periodo, hoy: LocalDate, pagada: Boolean): Estado = when {
        pagada -> Estado.Pagada
        hoy.isAfter(p.limite) -> Estado.Vencida
        hoy == p.limite -> Estado.UltimoDia
        else -> Estado.PorPagar(ChronoUnit.DAYS.between(hoy, p.limite))
    }
}
