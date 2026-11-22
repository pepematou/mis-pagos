package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.dominio.fechas.CalculadoraFechas
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

// Casos de la spec §13.1
class CalculadoraFechasTest {
    private fun d(a: Int, m: Int, dia: Int) = LocalDate.of(a, m, dia)
    private fun sig(f: LocalDate, fr: Frecuencia, ancla: Int) = CalculadoraFechas.siguienteCobro(f, fr, ancla)

    @Test fun mensualNormal() = assertEquals(d(2026, 12, 15), sig(d(2026, 11, 15), Frecuencia.MENSUAL, 15))
    @Test fun finDeMesCorto() = assertEquals(d(2026, 11, 30), sig(d(2026, 10, 31), Frecuencia.MENSUAL, 31))
    @Test fun regresaAlAncla() = assertEquals(d(2026, 12, 31), sig(d(2026, 11, 30), Frecuencia.MENSUAL, 31))
    @Test fun febreroNoBisiesto() = assertEquals(d(2027, 2, 28), sig(d(2027, 1, 31), Frecuencia.MENSUAL, 31))
    @Test fun febreroBisiesto() = assertEquals(d(2028, 2, 29), sig(d(2028, 1, 31), Frecuencia.MENSUAL, 31))
    @Test fun anualEn29DeFebrero() = assertEquals(d(2029, 2, 28), sig(d(2028, 2, 29), Frecuencia.ANUAL, 29))
    @Test fun quincenal() = assertEquals(d(2026, 11, 15), sig(d(2026, 11, 1), Frecuencia.QUINCENAL, 1))
    @Test fun semanal() = assertEquals(d(2026, 11, 8), sig(d(2026, 11, 1), Frecuencia.SEMANAL, 1))
    @Test fun bimestralConFinDeMes() = assertEquals(d(2027, 2, 28), sig(d(2026, 12, 31), Frecuencia.BIMESTRAL, 31))
    @Test fun trimestral() = assertEquals(d(2027, 2, 15), sig(d(2026, 11, 15), Frecuencia.TRIMESTRAL, 15))
    @Test fun semestral() = assertEquals(d(2027, 5, 15), sig(d(2026, 11, 15), Frecuencia.SEMESTRAL, 15))

    @Test fun appCerradaTresMeses() {
        val r = CalculadoraFechas.ponerAlDia(d(2026, 8, 5), Frecuencia.MENSUAL, 5, hoy = d(2026, 11, 7))
        assertEquals(d(2026, 12, 5), r.proximo)
        assertEquals(listOf(d(2026, 8, 5), d(2026, 9, 5), d(2026, 10, 5), d(2026, 11, 5)), r.vencidos)
    }

    @Test fun cobroHoyNoEstaVencido() {
        val r = CalculadoraFechas.ponerAlDia(d(2026, 11, 7), Frecuencia.MENSUAL, 7, hoy = d(2026, 11, 7))
        assertEquals(d(2026, 11, 7), r.proximo)
        assertEquals(emptyList<LocalDate>(), r.vencidos)
    }

    @Test fun proyectarSemanalEnUnMes() {
        val fechas = CalculadoraFechas.proyectar(d(2026, 11, 2), Frecuencia.SEMANAL, 2, hasta = d(2026, 11, 30))
        assertEquals(listOf(d(2026, 11, 2), d(2026, 11, 9), d(2026, 11, 16), d(2026, 11, 23), d(2026, 11, 30)), fechas)
    }

    @Test fun proyectarAntesDelInicioEsVacio() =
        assertEquals(emptyList<LocalDate>(), CalculadoraFechas.proyectar(d(2026, 12, 1), Frecuencia.MENSUAL, 1, hasta = d(2026, 11, 30)))
}
