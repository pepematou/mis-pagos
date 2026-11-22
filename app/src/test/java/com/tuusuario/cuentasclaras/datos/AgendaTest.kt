package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Calculos
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AgendaTest {
    private val hoy = LocalDate.of(2026, 11, 7)
    private fun sub(id: Long, f: Frecuencia, proximo: LocalDate, monto: Long, cat: Long = 1, estado: EstadoSuscripcion = EstadoSuscripcion.ACTIVA) =
        Suscripcion(id, "S$id", monto, f, hoy, proximo, proximo.dayOfMonth, 3, estado, null, cat, null, "", 0)

    @Test fun totalMesIncluyeProyeccionesSemanales() {
        val s = sub(1, Frecuencia.SEMANAL, LocalDate.of(2026, 11, 2), 10_000)
        val pagado = Cobro(1, 1, null, 0, LocalDate.of(2026, 11, 2), 10_000, EstadoCobro.PAGADO)
        val pendiente = Cobro(2, 1, null, 0, LocalDate.of(2026, 11, 9), 10_000, EstadoCobro.PROGRAMADO)
        val ag = Agenda(listOf(s.copy(proximoCobro = LocalDate.of(2026, 11, 9))), cobros = listOf(pagado, pendiente))
        // 2, 9, 16, 23, 30 de noviembre
        assertEquals(50_000L, ag.totalDelMes(hoy).totalCentavos)
    }

    @Test fun anualSoloEnSuMesRn03() {
        val s = sub(1, Frecuencia.ANUAL, LocalDate.of(2026, 12, 1), 120_000)
        val ag = Agenda(listOf(s), cobros = listOf(Cobro(1, 1, null, 0, s.proximoCobro, 120_000, EstadoCobro.PROGRAMADO)))
        assertEquals(0L, ag.totalDelMes(hoy).totalCentavos)
        assertEquals(120_000L, ag.totalDelMes(LocalDate.of(2026, 12, 1)).totalCentavos)
    }

    @Test fun pausadaNoSuma() {
        val s = sub(1, Frecuencia.MENSUAL, LocalDate.of(2026, 11, 20), 10_000, estado = EstadoSuscripcion.PAUSADA)
        assertEquals(0L, Agenda(listOf(s)).totalDelMes(hoy).totalCentavos)
    }

    @Test fun porcentajesSuman100() {
        assertEquals(listOf(34, 33, 33), Calculos.porcentajes(listOf(1, 1, 1)))
        assertEquals(100, Calculos.porcentajes(listOf(119_900, 70_600, 65_000, 29_100)).sum())
        assertEquals(listOf(0, 0), Calculos.porcentajes(listOf(0, 0)))
    }

    @Test fun categoriaMensualYAnual() {
        val cats = listOf(Categoria(1, "A", "#000000"), Categoria(2, "B", "#000000"))
        val ag = Agenda(listOf(sub(1, Frecuencia.MENSUAL, hoy, 30_000, 1), sub(2, Frecuencia.ANUAL, hoy, 120_000, 2)), categorias = cats)
        val m = ag.porCategoria(anual = false)
        assertEquals(listOf(30_000L, 10_000L), m.map { it.montoCentavos })
        assertEquals(listOf(75, 25), m.map { it.porcentaje })
        assertEquals(listOf(360_000L, 120_000L), ag.porCategoria(anual = true).map { it.montoCentavos })
    }
}
