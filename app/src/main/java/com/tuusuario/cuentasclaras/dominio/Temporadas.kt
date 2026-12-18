package com.tuusuario.cuentasclaras.dominio

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * 1.18: temporadas de ofertas en México.
 * shortcut: fechas aproximadas por regla (así fueron 2024 y 2025); ajustar aquí si los organizadores las cambian.
 */
object Temporadas {
    enum class Nombre { BUEN_FIN, HOT_SALE }
    data class Temporada(val nombre: Nombre, val inicio: LocalDate, val fin: LocalDate)

    /** Buen Fin: termina el tercer lunes de noviembre (puente de la Revolución) y empieza el jueves anterior. */
    fun buenFin(anio: Int): Temporada {
        val fin = LocalDate.of(anio, 11, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY))
        return Temporada(Nombre.BUEN_FIN, fin.minusDays(4), fin)
    }

    /** Hot Sale: empieza el último lunes de mayo y dura 9 días. */
    fun hotSale(anio: Int): Temporada {
        val inicio = LocalDate.of(anio, 5, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY))
        return Temporada(Nombre.HOT_SALE, inicio, inicio.plusDays(8))
    }

    /** La siguiente temporada que no ha terminado (puede estar en curso). */
    fun proxima(hoy: LocalDate): Temporada =
        listOf(hoy.year, hoy.year + 1).flatMap { listOf(hotSale(it), buenFin(it)) }.filter { !it.fin.isBefore(hoy) }.minBy { it.inicio }
}
