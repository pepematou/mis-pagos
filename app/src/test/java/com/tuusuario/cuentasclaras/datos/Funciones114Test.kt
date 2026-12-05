package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto
import com.tuusuario.cuentasclaras.datos.local.Ingreso
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.PlanDeudas
import com.tuusuario.cuentasclaras.dominio.PlanDeudas.Deuda
import com.tuusuario.cuentasclaras.dominio.PlanDeudas.Estrategia
import com.tuusuario.cuentasclaras.dominio.PlanDeudas.Resultado
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Funciones114Test {
    private val hoy = LocalDate.of(2026, 12, 4)

    @Test fun avalanchaPagaMenosInteresesQueBolaDeNieve() {
        // Cara: $10,000 al 60 %; barata: $2,000 al 20 %; mínimos de $200
        val deudas = listOf(Deuda(1, "Cara", 1_000_000, 6_000, 20_000), Deuda(2, "Barata", 200_000, 2_000, 20_000))
        val a = PlanDeudas.simular(deudas, 200_000, Estrategia.AVALANCHA) as Resultado.Termina
        val b = PlanDeudas.simular(deudas, 200_000, Estrategia.BOLA_DE_NIEVE) as Resultado.Termina
        assertTrue(a.intereses < b.intereses)
        assertEquals(listOf("Cara", "Barata"), a.orden)
        assertEquals(listOf("Barata", "Cara"), b.orden)
        assertTrue(a.meses in 6..8)
    }

    @Test fun pagoInsuficiente() {
        val d = listOf(Deuda(1, "T", 1_000_000, 6_000, 30_000))
        assertEquals(Resultado.NoCubreMinimos(30_000), PlanDeudas.simular(d, 20_000, Estrategia.AVALANCHA))
        // 5 % mensual = $500 de interés; pagar $400 nunca termina
        assertEquals(Resultado.Nunca, PlanDeudas.simular(listOf(Deuda(1, "T", 1_000_000, 6_000)), 40_000, Estrategia.AVALANCHA))
        assertEquals(Resultado.Termina(0, 0, emptyList()), PlanDeudas.simular(emptyList(), 1, Estrategia.AVALANCHA))
    }

    @Test fun presupuesto503020() {
        val cats = listOf(Categoria(1, "Hogar", "#000", grupo = GrupoPresupuesto.NECESIDAD), Categoria(2, "Cine", "#000", grupo = GrupoPresupuesto.GUSTO), Categoria(3, "Otra", "#000"))
        fun g(id: Long, monto: Long, cat: Long?) = Gasto(id = id, montoCentavos = monto, comercio = null, fecha = hoy.atTime(12, 0), tipo = TipoMovimiento.COMPRA,
            medio = Medio.TARJETA, origen = OrigenGasto.MANUAL, estado = EstadoGasto.CONFIRMADO, categoriaId = cat)
        val ag = Agenda(categorias = cats, ingresos = listOf(Ingreso(1, "Sueldo", 1_000_000, Frecuencia.MENSUAL)),
            gastos = listOf(g(1, 400_000, 1), g(2, 100_000, 2), g(3, 50_000, 3), g(4, 10_000, null)))
        val p = ag.presupuesto(hoy)!!
        assertEquals(400_000L, p.necesidades); assertEquals(100_000L, p.gustos); assertEquals(60_000L, p.otros); assertEquals(440_000L, p.ahorro)
        // Sin categorías agrupadas no aparece
        assertNull(ag.copy(categorias = cats.map { it.copy(grupo = null) }).presupuesto(hoy))
    }

    @Test fun respaldoAutomaticoConservaLos4MasRecientes() {
        val R = com.tuusuario.cuentasclaras.datos.respaldo.RespaldoAutomatico
        val nombres = (1..6).map { R.nombre(hoy.minusWeeks(it.toLong())) } + "fotos.zip" + "cuentas-claras-2026-01-01.ccr"
        assertEquals(listOf(R.nombre(hoy.minusWeeks(5)), R.nombre(hoy.minusWeeks(6))), R.sobrantes(nombres))
    }
}
