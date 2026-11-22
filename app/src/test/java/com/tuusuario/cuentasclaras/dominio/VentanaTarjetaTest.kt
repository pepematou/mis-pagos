package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta.Estado
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class VentanaTarjetaTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun `corte 15 limite 25 a mitad de la ventana`() {
        val p = VentanaTarjeta.periodo(d("2026-11-19"), 15, 25)
        assertEquals(d("2026-11-15"), p.corte)
        assertEquals(d("2026-11-25"), p.limite)
        assertEquals(d("2026-12-15"), p.siguienteCorte)
        assertEquals(Estado.PorPagar(6), VentanaTarjeta.estado(p, d("2026-11-19"), pagada = false))
    }

    @Test fun `el dia del corte ya empieza la nueva ventana`() {
        val p = VentanaTarjeta.periodo(d("2026-11-15"), 15, 25)
        assertEquals(d("2026-11-15"), p.corte)
        assertEquals(d("2026-11-25"), p.limite)
    }

    @Test fun `antes del corte la ventana es la del mes pasado`() {
        val p = VentanaTarjeta.periodo(d("2026-11-10"), 15, 25)
        assertEquals(d("2026-10-15"), p.corte)
        assertEquals(d("2026-10-25"), p.limite)
        assertEquals(d("2026-11-15"), p.siguienteCorte)
    }

    @Test fun `limite menor que el corte cae el mes siguiente`() {
        val p = VentanaTarjeta.periodo(d("2026-12-05"), 28, 18)
        assertEquals(d("2026-11-28"), p.corte)
        assertEquals(d("2026-12-18"), p.limite)
        assertEquals(Estado.PorPagar(13), VentanaTarjeta.estado(p, d("2026-12-05"), pagada = false))
    }

    @Test fun `corte 31 en febrero usa el ultimo dia del mes`() {
        val p = VentanaTarjeta.periodo(d("2027-03-01"), 31, 20)
        assertEquals(d("2027-02-28"), p.corte)
        assertEquals(d("2027-03-20"), p.limite)
        assertEquals(d("2027-03-31"), p.siguienteCorte)
    }

    @Test fun `ultimo dia, vencida y pagada`() {
        val p = VentanaTarjeta.periodo(d("2026-11-25"), 15, 25)
        assertEquals(Estado.UltimoDia, VentanaTarjeta.estado(p, d("2026-11-25"), pagada = false))
        val despues = VentanaTarjeta.periodo(d("2026-11-26"), 15, 25)
        assertEquals(d("2026-11-25"), despues.limite)
        assertEquals(Estado.Vencida, VentanaTarjeta.estado(despues, d("2026-11-26"), pagada = false))
        assertEquals(Estado.Pagada, VentanaTarjeta.estado(despues, d("2026-11-26"), pagada = true))
    }

    @Test fun `el limite coincide con el primer pago de una compra hecha el dia del corte`() {
        val p = VentanaTarjeta.periodo(d("2026-11-28"), 28, 18)
        assertEquals(com.tuusuario.cuentasclaras.dominio.fechas.PlanMeses.primerPago(d("2026-11-28"), 28, 18), p.limite)
    }

    // ---- 1.5: días para pagar después del corte ----
    private val veinte = com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago(15, diasParaPagar = 20)

    @Test fun `corte 15 mas 20 dias`() {
        val p = VentanaTarjeta.periodo(d("2026-11-20"), veinte)
        assertEquals(d("2026-11-15"), p.corte)
        assertEquals(d("2026-12-05"), p.limite)
        assertEquals(Estado.PorPagar(15), VentanaTarjeta.estado(p, d("2026-11-20"), pagada = false))
        assertEquals(Estado.UltimoDia, VentanaTarjeta.estado(VentanaTarjeta.periodo(d("2026-12-05"), veinte), d("2026-12-05"), false))
        val despues = VentanaTarjeta.periodo(d("2026-12-06"), veinte)
        assertEquals(d("2026-12-05"), despues.limite)
        assertEquals(Estado.Vencida, VentanaTarjeta.estado(despues, d("2026-12-06"), pagada = false))
    }

    @Test fun `corte 31 en febrero mas 20 dias`() {
        val p = VentanaTarjeta.periodo(d("2027-03-01"), com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago(31, diasParaPagar = 20))
        assertEquals(d("2027-02-28"), p.corte)
        assertEquals(d("2027-03-20"), p.limite)
    }

    @Test fun `corte 28 mas 25 dias cruza de año`() {
        val p = VentanaTarjeta.periodo(d("2027-01-03"), com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago(28, diasParaPagar = 25))
        assertEquals(d("2026-12-28"), p.corte)
        assertEquals(d("2027-01-22"), p.limite)
    }

    @Test fun `periodo con limite en una fecha`() {
        assertEquals(d("2026-11-15"), VentanaTarjeta.periodoConLimite(d("2026-12-05"), veinte)?.corte)
        assertEquals(null, VentanaTarjeta.periodoConLimite(d("2026-12-06"), veinte))
    }

    @Test(expected = IllegalArgumentException::class) fun `mas de 28 dias no se permite`() {
        com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago(15, diasParaPagar = 29)
    }

    @Test fun `dia fijo pasa a dias con mes de 30`() {
        assertEquals(20, ReglaPago.diasDesdeDiaFijo(15, 5))
        assertEquals(10, ReglaPago.diasDesdeDiaFijo(15, 25))
        assertEquals(null, ReglaPago.diasDesdeDiaFijo(1, 31))  // 30 días: se queda el día fijo
        assertEquals(null, ReglaPago.diasDesdeDiaFijo(10, 10))
        // Ya convertida, febrero sale con la cuenta real: corte 15 ene + 20 = 4 feb
        assertEquals(d("2027-02-04"), ReglaPago(15, diasParaPagar = ReglaPago.diasDesdeDiaFijo(15, 5)).limite(d("2027-01-15")))
    }
}
