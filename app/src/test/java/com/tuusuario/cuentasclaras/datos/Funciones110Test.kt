package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.CambioPrecio
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio
import com.tuusuario.cuentasclaras.dominio.Busqueda
import com.tuusuario.cuentasclaras.dominio.ExportarCsv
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
import java.time.YearMonth

class Funciones110Test {
    private val hoy = LocalDate.of(2026, 11, 30)
    private fun sub(id: Long, nombre: String, monto: Long, f: Frecuencia = Frecuencia.MENSUAL, proximo: LocalDate = hoy.plusDays(5), estado: EstadoSuscripcion = EstadoSuscripcion.ACTIVA) =
        Suscripcion(id, nombre, monto, f, hoy, proximo, proximo.dayOfMonth, 3, estado, null, 1, null, "", 0)
    private fun gasto(id: Long, monto: Long, fecha: LocalDate, comercio: String? = null) = Gasto(
        id = id, montoCentavos = monto, comercio = comercio, fecha = fecha.atTime(12, 0), tipo = TipoMovimiento.COMPRA,
        medio = Medio.TARJETA, origen = OrigenGasto.MANUAL, estado = EstadoGasto.CONFIRMADO, categoriaId = 1,
    )

    @Test fun tipoServicioPorNombre() {
        assertEquals(TipoServicio.STREAMING, TipoServicio.de("Netflix Premium"))
        assertEquals(TipoServicio.MUSICA, TipoServicio.de("YouTube Music"))
        assertEquals(TipoServicio.MUSICA, TipoServicio.de("Spotify Dúo"))
        assertEquals(TipoServicio.STREAMING, TipoServicio.de("Max"))
        assertNull(TipoServicio.de("Telmax internet"))
        assertNull(TipoServicio.de("Gimnasio"))
    }

    @Test fun repetidasSoloConDosOMasActivas() {
        val ag = Agenda(listOf(
            sub(1, "Spotify", 12_900), sub(2, "Apple Music", 11_500), sub(3, "Netflix", 21_900),
            sub(4, "Disney+", 17_900, estado = EstadoSuscripcion.CANCELADA),
        ))
        val r = ag.repetidas()
        assertEquals(1, r.size)
        assertEquals(TipoServicio.MUSICA, r[0].tipo)
        assertEquals(24_400L, r[0].mensual)
    }

    @Test fun cierreComparaConMesAnterior() {
        val s = sub(1, "Netflix", 20_000, proximo = LocalDate.of(2026, 12, 5))
        val cobros = listOf(
            Cobro(1, 1, null, 0, LocalDate.of(2026, 10, 5), 20_000, EstadoCobro.PAGADO),
            Cobro(2, 1, null, 0, LocalDate.of(2026, 11, 5), 20_000, EstadoCobro.PAGADO),
        )
        val gastos = listOf(gasto(1, 5_000, LocalDate.of(2026, 11, 10)), gasto(2, 1_000, LocalDate.of(2026, 10, 3)))
        val c = Agenda(listOf(s), cobros = cobros, gastos = gastos).cierre(YearMonth.of(2026, 11))
        assertEquals(20_000L, c.pagos)
        assertEquals(5_000L, c.gastos)
        assertEquals(21_000L, c.totalAnterior)
    }

    @Test fun aumentoRecienteSoloUltimos30Dias() {
        val s = sub(1, "Netflix", 24_900)
        val viejo = CambioPrecio(1, 1, 19_900, 21_900, hoy.minusDays(60))
        val nuevo = CambioPrecio(2, 1, 21_900, 24_900, hoy.minusDays(2))
        assertEquals(listOf(2L), Agenda(listOf(s), cambios = listOf(viejo, nuevo)).aumentosRecientes(hoy).map { it.cambio.id })
        assertTrue(Agenda(listOf(s), cambios = listOf(viejo)).aumentosRecientes(hoy).isEmpty())
    }

    @Test fun pagosGrandesSoloAnualesYSemestrales() {
        // El próximo cobro real existe como renglón (así lo guarda el repositorio); lo siguiente se proyecta
        val ag = Agenda(
            listOf(sub(1, "Predial", 300_000, Frecuencia.ANUAL, LocalDate.of(2027, 1, 15)), sub(2, "Netflix", 21_900)),
            cobros = listOf(Cobro(1, 1, null, 0, LocalDate.of(2027, 1, 15), 300_000, EstadoCobro.PROGRAMADO)),
        )
        val g = ag.pagosGrandes(hoy)
        assertEquals(listOf("Predial"), g.map { it.nombre })
    }

    @Test fun buscaPorTextoSinAcentosYPorMonto() {
        val ag = Agenda(
            listOf(sub(1, "Netflix", 21_900)),
            gastos = listOf(gasto(1, 34_550, hoy, "OXXO Álamos"), gasto(2, 21_900, hoy.minusDays(1), "Café")),
        )
        assertEquals(listOf("OXXO Álamos"), Busqueda.filtrar(ag, "alamos").map { it.titulo })
        assertEquals(setOf("Netflix", "Café"), Busqueda.filtrar(ag, "219").map { it.titulo }.toSet())
        assertEquals(listOf("OXXO Álamos"), Busqueda.filtrar(ag, "$345.50").map { it.titulo })
        assertTrue(Busqueda.filtrar(ag, "  ").isEmpty())
    }

    // ---- 1.11 ----
    @Test fun siguientePagoQuincenalYMensual() {
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.siguientePago(LocalDate.of(2026, 10, 15), Frecuencia.QUINCENAL, LocalDate.of(2026, 12, 2)))
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.siguientePago(LocalDate.of(2026, 10, 31), Frecuencia.QUINCENAL, hoy)) // hoy es día de pago: ya llegó
        assertEquals(LocalDate.of(2026, 11, 30), Agenda.anteriorPago(LocalDate.of(2026, 12, 15), Frecuencia.QUINCENAL))
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.anteriorPago(LocalDate.of(2026, 12, 31), Frecuencia.QUINCENAL))
        assertEquals(LocalDate.of(2026, 12, 1), Agenda.siguientePago(LocalDate.of(2026, 9, 1), Frecuencia.MENSUAL, LocalDate.of(2026, 11, 2)))
    }

    @Test fun cuotaQuincenalDeMeta() {
        val m = com.tuusuario.cuentasclaras.datos.local.Meta(nombre = "Viaje", objetivoCentavos = 1_000_000, ahorradoCentavos = 100_000, fechaLimite = hoy.plusDays(90), creadaEn = hoy)
        assertEquals(150_000L, Agenda.cuotaQuincenal(m, hoy)) // 900,000 en 6 quincenas
        assertNull(Agenda.cuotaQuincenal(m.copy(fechaLimite = null), hoy))
        assertNull(Agenda.cuotaQuincenal(m.copy(ahorradoCentavos = 1_000_000), hoy))
    }

    @Test fun alcanceSoloConFechaDePago() {
        val ing = com.tuusuario.cuentasclaras.datos.local.Ingreso(1, "Sueldo", 1_000_000, Frecuencia.QUINCENAL)
        assertNull(Agenda(ingresos = listOf(ing)).alcance(hoy))
        val al = Agenda(ingresos = listOf(ing.copy(proximoPago = LocalDate.of(2026, 12, 15)))).alcance(LocalDate.of(2026, 12, 5))!!
        assertEquals(LocalDate.of(2026, 12, 15), al.proximoPago)
        assertEquals(10L, al.dias)
        assertEquals(1_000_000L, al.queda) // lo del pago del 30 de noviembre, no el mes completo
        assertEquals(100_000L, al.porDia)
        // Un gasto desde el último pago se descuenta
        val conGasto = Agenda(ingresos = listOf(ing.copy(proximoPago = LocalDate.of(2026, 12, 15))), gastos = listOf(gasto(1, 200_000, LocalDate.of(2026, 12, 1)), gasto(2, 50_000, LocalDate.of(2026, 11, 20))))
        assertEquals(800_000L, conGasto.alcance(LocalDate.of(2026, 12, 5))!!.queda)
    }

    // ---- 1.12 ----
    @Test fun porPersonaSumaCobrosYGastosDelMes() {
        val ana = com.tuusuario.cuentasclaras.datos.local.Persona(1, "Ana")
        val s = sub(1, "Netflix", 20_000, proximo = LocalDate.of(2026, 11, 5)).copy(personaId = 1)
        val ag = Agenda(listOf(s), cobros = listOf(Cobro(1, 1, null, 0, LocalDate.of(2026, 11, 5), 20_000, EstadoCobro.PAGADO)),
            gastos = listOf(gasto(1, 5_000, hoy).copy(personaId = 1), gasto(2, 3_000, hoy)), personas = listOf(ana))
        val r = ag.porPersona(hoy)
        assertEquals(listOf(ana, null), r.map { it.persona })
        assertEquals(listOf(25_000L, 3_000L), r.map { it.montoCentavos })
        assertTrue(Agenda(gastos = listOf(gasto(1, 5_000, hoy))).porPersona(hoy).isEmpty())
    }

    @Test fun avanceDelReto() {
        val inicio = LocalDate.of(2026, 11, 20)
        val reto = com.tuusuario.cuentasclaras.datos.local.Reto(1, "Sin antojos", 1, inicio, 7, 10_000)
        val ag = Agenda(gastos = listOf(gasto(1, 4_000, inicio.plusDays(1)), gasto(2, 2_000, inicio.plusDays(1)), gasto(3, 9_999, inicio.minusDays(1))))
        val a = ag.avanceReto(reto, inicio.plusDays(3)) // 4 días transcurridos, 1 con gasto
        assertEquals(4, a.transcurridos); assertEquals(3, a.cumplidos); assertEquals(6_000L, a.gastado); assertEquals(34_000L, a.ahorrado)
        assertTrue(ag.avanceReto(reto, inicio.plusDays(30)).terminado)
        assertEquals(7, ag.avanceReto(reto, inicio.plusDays(30)).transcurridos)
    }

    @Test fun csvEscapaYProtegeFormulas() {
        assertEquals("\"Tacos, \"\"El Güero\"\"\"", ExportarCsv.campo("Tacos, \"El Güero\""))
        assertEquals("'=HYPERLINK(1)", ExportarCsv.campo("=HYPERLINK(1)"))
        assertEquals("-12.50", ExportarCsv.campo("-12.50"))
        assertEquals("1234.05", ExportarCsv.pesos(123_405))
        val ag = Agenda(
            listOf(sub(1, "Netflix", 21_900)), categorias = listOf(Categoria(1, "Entretenimiento", "#000000")),
            cobros = listOf(Cobro(1, 1, null, 0, LocalDate.of(2026, 11, 5), 21_900, EstadoCobro.PAGADO)),
            gastos = listOf(gasto(1, 5_000, LocalDate.of(2026, 11, 10), "OXXO")),
        )
        val csv = ExportarCsv.generar(ag)
        assertTrue(csv.startsWith("﻿Fecha,Tipo"))
        val lineas = csv.trim().lines()
        assertEquals(3, lineas.size)
        assertEquals("2026-11-05,Suscripción,Netflix,Entretenimiento,,219.00", lineas[1].trim())
        assertEquals("2026-11-10,Gasto,OXXO,Entretenimiento,Tarjeta,50.00", lineas[2].trim())
    }
}
