package com.tuusuario.cuentasclaras.dominio.fechas

import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import java.time.LocalDate

object CalculadoraFechas {

    /** RN-01: si el día ancla no existe en el mes resultante, cae el último día de ese mes. */
    fun siguienteCobro(fecha: LocalDate, frecuencia: Frecuencia, diaAncla: Int): LocalDate =
        if (frecuencia.meses == 0L) fecha.plusDays(frecuencia.dias)
        else conAncla(fecha.withDayOfMonth(1).plusMonths(frecuencia.meses), diaAncla)

    fun conAncla(mes: LocalDate, diaAncla: Int): LocalDate =
        mes.withDayOfMonth(diaAncla.coerceIn(1, mes.lengthOfMonth()))

    data class AlDia(val proximo: LocalDate, val vencidos: List<LocalDate>)

    /** Diagrama 9.9: si la app estuvo cerrada, cada fecha que ya pasó queda vencida. Hoy no cuenta como pasado. */
    fun ponerAlDia(fecha: LocalDate, frecuencia: Frecuencia, diaAncla: Int, hoy: LocalDate): AlDia {
        val vencidos = mutableListOf<LocalDate>()
        var actual = fecha
        while (actual.isBefore(hoy)) {
            vencidos += actual
            actual = siguienteCobro(actual, frecuencia, diaAncla)
        }
        return AlDia(actual, vencidos)
    }

    /** Fechas de cobro desde [desde] (incluida) hasta [hasta] (incluida). */
    fun proyectar(desde: LocalDate, frecuencia: Frecuencia, diaAncla: Int, hasta: LocalDate): List<LocalDate> {
        val fechas = mutableListOf<LocalDate>()
        var actual = desde
        while (!actual.isAfter(hasta)) {
            fechas += actual
            actual = siguienteCobro(actual, frecuencia, diaAncla)
        }
        return fechas
    }
}
