package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.dominio.fechas.PlanMeses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// Casos de la spec §13.1a
class PlanMesesTest {
    private fun d(a: Int, m: Int, dia: Int) = LocalDate.of(a, m, dia)

    @Test fun divisionExacta() {
        val plan = PlanMeses.calcular(960_000, 12, d(2026, 11, 7), 15, 25)
        assertEquals(12, plan.size)
        assertTrue(plan.all { it.montoCentavos == 80_000L })
    }

    @Test fun centavosSobrantesAlUltimo() {
        val plan = PlanMeses.calcular(100_000, 3, d(2026, 11, 7), 15, 25)
        assertEquals(listOf(33_333L, 33_333L, 33_334L), plan.map { it.montoCentavos })
        assertEquals(100_000L, plan.sumOf { it.montoCentavos })
    }

    @Test fun compraAntesDelCorte() = assertEquals(d(2026, 11, 25), PlanMeses.calcular(100_000, 3, d(2026, 11, 7), 15, 25).first().fecha)
    @Test fun compraDespuesDelCorte() = assertEquals(d(2026, 12, 25), PlanMeses.calcular(100_000, 3, d(2026, 11, 20), 15, 25).first().fecha)
    @Test fun compraElDiaDelCorte() = assertEquals(d(2026, 11, 25), PlanMeses.calcular(100_000, 3, d(2026, 11, 15), 15, 25).first().fecha)
    @Test fun limiteMenorAlCorte() = assertEquals(d(2026, 12, 18), PlanMeses.calcular(100_000, 3, d(2026, 11, 7), 28, 18).first().fecha)

    @Test fun ultimoPago() {
        val plan = PlanMeses.calcular(960_000, 12, d(2026, 11, 7), 15, 25)
        assertEquals(d(2027, 10, 25), plan.last().fecha)
        assertEquals((1..12).toList(), plan.map { it.numero })
    }

    @Test fun corte31EnMesCorto() {
        // Corte 31 en noviembre cae el 30; pago 5 cae en diciembre
        assertEquals(d(2026, 12, 5), PlanMeses.calcular(100_000, 3, d(2026, 11, 10), 31, 5).first().fecha)
    }

    @Test fun conIntereses() {
        val plan = PlanMeses.calcular(1_000_000, 12, d(2026, 11, 7), 15, 25, pagoMensualConIntereses = 95_000)
        assertTrue(plan.all { it.montoCentavos == 95_000L })
        assertEquals(1_140_000L, PlanMeses.totalFinanciado(95_000, 12))
        assertEquals(140_000L, PlanMeses.costoIntereses(1_000_000, 95_000, 12))
    }

    @Test(expected = IllegalArgumentException::class)
    fun mesesInvalidos() { PlanMeses.calcular(100_000, 0, d(2026, 11, 7), 15, 25) }

    // 1.5: con días para pagar, cada pago vence 20 días después de su corte
    @Test fun conDiasParaPagar() {
        val plan = PlanMeses.calcular(300_000, 3, d(2026, 11, 7), com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago(15, diasParaPagar = 20))
        assertEquals(listOf(d(2026, 12, 5), d(2027, 1, 4), d(2027, 2, 4)), plan.map { it.fecha })
    }
}
