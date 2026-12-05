package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.Ingreso
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Analisis
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class Analisis113Test {
    private val hoy = LocalDate.of(2026, 12, 5)
    private val sueldo = Ingreso(1, "Sueldo", 1_000_000, Frecuencia.QUINCENAL, proximoPago = LocalDate.of(2026, 12, 15))
    private fun gasto(id: Long, monto: Long, fecha: LocalDateTime, comercio: String? = "OXXO", cat: Long = 1) = Gasto(
        id = id, montoCentavos = monto, comercio = comercio, fecha = fecha, tipo = TipoMovimiento.COMPRA,
        medio = Medio.TARJETA, origen = OrigenGasto.MANUAL, estado = EstadoGasto.CONFIRMADO, categoriaId = cat,
    )

    @Test fun pronosticoSumaPagosYRestaCobros() {
        val s = Suscripcion(1, "Netflix", 20_000, Frecuencia.MENSUAL, hoy, LocalDate.of(2026, 12, 10), 10, 3, EstadoSuscripcion.ACTIVA, null, 1, null, "", 0)
        val ag = Agenda(listOf(s), cobros = listOf(Cobro(1, 1, null, 0, LocalDate.of(2026, 12, 10), 20_000, EstadoCobro.PROGRAMADO)), ingresos = listOf(sueldo))
        val p = Analisis.pronostico(ag, hoy, 40)!!
        assertEquals(1_000_000L, p.dias.first().saldo) // lo del pago del 30 de noviembre
        assertEquals(980_000L, p.dias.first { it.fecha == LocalDate.of(2026, 12, 10) }.saldo)
        assertEquals(1_980_000L, p.dias.first { it.fecha == LocalDate.of(2026, 12, 15) }.saldo)
        assertTrue(p.dias.first { it.fecha == LocalDate.of(2026, 12, 31) }.ingreso)
        assertNull(p.primerNegativo)
        assertNull(Analisis.pronostico(Agenda(ingresos = listOf(sueldo.copy(proximoPago = null))), hoy))
    }

    @Test fun puedoComprarloMarcaElDiaNegativo() {
        val ag = Agenda(ingresos = listOf(sueldo))
        val contado = Analisis.pronostico(ag, hoy, 30, Analisis.cargosCompra(1_500_000, 1, hoy))!!
        assertEquals(hoy, contado.primerNegativo!!.fecha)
        val cargos = Analisis.cargosCompra(1_000_001, 12, hoy)
        assertEquals(12, cargos.size); assertEquals(1_000_001L, cargos.sumOf { it.second }); assertEquals(hoy.plusMonths(1), cargos.first().first)
        assertNull(Analisis.pronostico(ag, hoy, 30, cargos)!!.primerNegativo)
    }

    @Test fun gastoAtipicoYDobleCobro() {
        val base = LocalDateTime.of(2026, 11, 1, 12, 0)
        val normales = (1..4L).map { gasto(it, 10_000, base.plusDays(it * 3)) }
        val caro = gasto(10, 45_000, hoy.atTime(13, 0))
        val doble1 = gasto(11, 25_000, hoy.atTime(18, 0), "Gasolinera Pemex", 2)
        val doble2 = gasto(12, 25_000, hoy.atTime(18, 4), "GASOLINERA PEMEX", 2)
        val r = Analisis.raros(Agenda(gastos = normales + caro + doble1 + doble2), hoy)
        assertEquals(setOf(10L to Analisis.TipoRaro.ATIPICO, 12L to Analisis.TipoRaro.DOBLE), r.map { it.gasto.id to it.tipo }.toSet())
        assertEquals(10_000L, r.first { it.tipo == Analisis.TipoRaro.ATIPICO }.normalCentavos)
    }

    @Test fun detectaSuscripcionMensual() {
        val spotify = (0..3L).map { gasto(it + 1, 12_900, LocalDateTime.of(2026, 8, 20, 9, 0).plusMonths(it), "SPOTIFY P2B4") }
        val ag = Agenda(gastos = spotify)
        val s = Analisis.posiblesSuscripciones(ag, hoy).single()
        assertEquals(Frecuencia.MENSUAL, s.frecuencia); assertEquals(12_900L, s.montoCentavos); assertEquals("SPOTIFY P2B4", s.nombre)
        // Montos dispares no
        assertTrue(Analisis.posiblesSuscripciones(Agenda(gastos = spotify.mapIndexed { i, g -> g.copy(montoCentavos = 10_000L + i * 5_000) }), hoy).isEmpty())
        // Ya dada de alta no
        val ya = Suscripcion(9, "Spotify P2B4", 12_900, Frecuencia.MENSUAL, hoy, hoy, 20, 3, EstadoSuscripcion.ACTIVA, null, 1, null, "", 0)
        assertTrue(Analisis.posiblesSuscripciones(Agenda(listOf(ya), gastos = spotify), hoy).isEmpty())
    }
}
