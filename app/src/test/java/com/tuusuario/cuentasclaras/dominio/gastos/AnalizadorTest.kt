package com.tuusuario.cuentasclaras.dominio.gastos

import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

// Casos de la spec §13.1b y RN-12, RN-13, RN-15, RNF-18
class AnalizadorTest {
    private fun a(t: String) = AnalizadorNotificacion.analizar(t)

    @Test fun compraOxxo() {
        val r = a("Compra aprobada por $345.00 en OXXO SUC CENTRO con tu tarjeta terminación 4821.")
        assertEquals(TipoMovimiento.COMPRA, r.tipo); assertEquals(34_500L, r.montoCentavos)
        assertEquals("OXXO SUC CENTRO", r.comercio); assertEquals("4821", r.ultimos4)
    }

    @Test fun retiroCajero() {
        val r = a("Retiro en cajero por $1,000.00 con tarjeta *4821")
        assertEquals(TipoMovimiento.RETIRO_EFECTIVO, r.tipo); assertEquals(100_000L, r.montoCentavos); assertEquals("4821", r.ultimos4)
    }

    @Test fun cargoRecurrente() {
        val r = a("Cargo recurrente NETFLIX.COM $219.00")
        assertEquals(TipoMovimiento.CARGO_RECURRENTE, r.tipo); assertEquals(21_900L, r.montoCentavos); assertEquals("NETFLIX.COM", r.comercio)
    }

    @Test fun ignorados() {
        listOf(
            "Recibiste una transferencia de $500.00",
            "Tu compra por $1,200.00 fue rechazada",
            "Tu código de verificación es 482913",
            "Tu saldo disponible es $8,450.20",
            "Abono a tu cuenta por $3,000.00",
        ).forEach { assertEquals(it, TipoMovimiento.IGNORAR, a(it).tipo) }
    }

    @Test fun compraConSaldoNoSeIgnora() {
        val r = a("Compraste $89.50 en STARBUCKS. Saldo disponible $1,234.00")
        assertEquals(TipoMovimiento.COMPRA, r.tipo); assertEquals(8_950L, r.montoCentavos); assertEquals("STARBUCKS", r.comercio)
    }

    @Test fun montoSinCentavos() = assertEquals(25_000L, a("Pagaste $250 en Farmacia").montoCentavos)
    @Test fun sinMontoNoSeEntiende() = assertEquals(0.0, a("Movimiento en tu cuenta, revisa la app").confianza, 0.0)

    @Test fun reglaAprendidaLeeElMismoFormato() {
        val raro = "BANCOX: Se registro mov. de 345.00 MX en comercio OXXO SUC CENTRO, tarj 4821"
        assertNull(a(raro).montoCentavos) // sin "$" la regla genérica no encuentra monto
        val regla = AnalizadorNotificacion.crearRegla(raro, "345.00", "OXXO SUC CENTRO")!!
        val r = AnalizadorNotificacion.analizar("BANCOX: Se registro mov. de 1,250.90 MX en comercio LIVERPOOL, tarj 4821", regla)
        assertEquals(125_090L, r.montoCentavos); assertEquals("LIVERPOOL", r.comercio)
    }

    @Test fun reglaRotaNoTruena() {
        val r = AnalizadorNotificacion.analizar("Compra $10.00 en X1", Patrones("((", "[", null))
        assertEquals(1_000L, r.montoCentavos)
    }

    @Test fun sanitizarQuitaSaldoCodigoYNumerosLargos() {
        val s = AnalizadorNotificacion.sanitizar("Compra por $345.00 en OXXO con tarjeta 4111111111111111. Tu saldo es $8,000.00. Código 482913.")
        assertFalse(s.contains("8,000")); assertFalse(s.contains("482913")); assertFalse(s.contains("4111111111111111"))
        assertTrue(s.contains("$345.00"))
    }

    @Test fun duplicadosRn12() {
        val t = LocalDateTime.of(2026, 11, 7, 18, 14)
        assertTrue(ReglasGastos.esDuplicado(34_500, "4821", t, 34_500, "4821", t.plusMinutes(3)))
        assertFalse(ReglasGastos.esDuplicado(34_500, "4821", t, 34_500, "4821", t.plusMinutes(11)))
        assertFalse(ReglasGastos.esDuplicado(34_500, "4821", t, 34_500, "1111", t))
    }

    @Test fun coincidenciaRn13() {
        val d = LocalDate.of(2026, 11, 9)
        assertTrue(ReglasGastos.coincide(21_900, "NETFLIX.COM", d, 21_900, "Netflix", d))
        assertTrue(ReglasGastos.coincide(23_900, "NETFLIX.COM", d.plusDays(2), 21_900, "Netflix", d)) // +9 %
        assertFalse(ReglasGastos.coincide(25_000, "NETFLIX.COM", d, 21_900, "Netflix", d))           // +14 %
        assertFalse(ReglasGastos.coincide(21_900, "NETFLIX.COM", d.plusDays(4), 21_900, "Netflix", d))
        assertTrue(ReglasGastos.coincide(19_900, "SPOTIFY P3A1", d, 19_900, "Spotify Familiar", d))
        assertTrue(ReglasGastos.coincide(10_000, "DISNEYPLUS", d, 10_000, "Disney plus", d))
        assertFalse(ReglasGastos.coincide(10_000, "OXXO", d, 10_000, "Gimnasio", d))
    }

    @Test fun efectivoRn15() = assertEquals(88_000L, ReglasGastos.efectivo(100_000, 12_000, 0))

    @Test fun ticketDelMockup() {
        val t = """
            FARMACIA SAN JUAN
            07/11/2026 18:30
            PARACETAMOL 500   48.00
            VITAMINA C   129.50
            GASAS 10 PZ   35.00
            ALCOHOL 250ML   42.00
            SUBTOTAL   254.50
            TOTAL   254.50
        """.trimIndent()
        val l = LectorTicket.leer(t)
        assertEquals(25_450L, l.totalCentavos); assertEquals("FARMACIA SAN JUAN", l.tienda); assertEquals(LocalDate.of(2026, 11, 7), l.fecha)
    }

    @Test fun ticketTotalEnLineaSiguienteYArticulos() {
        val l = LectorTicket.leer("OXXO\nTOTAL ARTICULOS 3\nTOTAL\n$1,045.00\nEFECTIVO 1,100.00\nCAMBIO 55.00")
        assertEquals(104_500L, l.totalCentavos)
    }

    @Test fun ticketSinTotalUsaElMayor() = assertNotNull(LectorTicket.leer("TIENDA\nA 10.00\nB 20.00").totalCentavos)

    // ---- Regresiones de la auditoría 1.1 ----
    @Test fun sanitizarQuitaCreditoDisponible() {
        val t = AnalizadorNotificacion.sanitizar("Compra $500.00 en OXXO. Credito disponible $45,000.00")
        assertFalse(t, t.contains("45,000")); assertTrue(t.contains("$500.00"))
    }

    @Test fun sanitizarTapaCuentasPegadasAPunto() {
        val t = AnalizadorNotificacion.sanitizar("Cargo a Cuenta No.0123456789012 ref.98765432 por $1,250.90")
        assertFalse(t, t.contains("0123456789012")); assertFalse(t, t.contains("98765432")); assertTrue(t, t.contains("$1,250.90"))
    }

    @Test fun reglaConDiagonalInvertidaPasaValidacion() {
        val p = AnalizadorNotificacion.crearRegla("BANCO\\MX mov de 345.00 en OXXO\\SUC fin", "345.00", "OXXO")!!
        assertFalse(p.monto!!.contains("\\\\"))
        assertEquals(34_500L, AnalizadorNotificacion.analizar("BANCO\\MX mov de 345.00 en OXXO\\SUC fin", p).montoCentavos)
    }

    @Test fun `la plantilla ignora los numeros`() {
        val a = AnalizadorNotificacion.plantilla("Ganaste 120 puntos el 05/11")
        org.junit.Assert.assertEquals("ganaste # puntos el #/#", a)
        org.junit.Assert.assertEquals(a, AnalizadorNotificacion.plantilla("Ganaste 1,080 puntos el 12/11"))
        org.junit.Assert.assertEquals("cuenta •••••", AnalizadorNotificacion.plantilla("Cuenta •••••").replace("#", "•••••"))
        org.junit.Assert.assertNotEquals(a, AnalizadorNotificacion.plantilla("Compraste 120 puntos el 05/11"))
    }

    @Test fun `retiro solo cuando es de cajero o efectivo`() {
        val compra = a("Retiro/Compra con tarjeta por $250.00 en OXXO")
        assertEquals(TipoMovimiento.COMPRA, compra.tipo); assertEquals("OXXO", compra.comercio)
        assertEquals(TipoMovimiento.COMPRA, a("Compra por $300.00 en OXXO. Saldo disponible para retiro $5,000").tipo)
        assertEquals(TipoMovimiento.RETIRO_EFECTIVO, a("Retiro de efectivo por $800.00").tipo)
        assertEquals(TipoMovimiento.RETIRO_EFECTIVO, a("Retiro por $500.00 tarjeta *4821").tipo)
    }

    @Test fun `dinero que entra no es gasto`() {
        assertEquals(TipoMovimiento.IGNORAR, a("Devolución de compra por $300.00 en OXXO").tipo)
        assertEquals(TipoMovimiento.IGNORAR, a("Reembolso por $120.00 de AMAZON").tipo)
        assertEquals(TipoMovimiento.IGNORAR, a("Compra cancelada por $99.00 en LIVERPOOL").tipo)
        assertEquals(TipoMovimiento.IGNORAR, a("Recibimos tu pago de $5,000.00 a tu tarjeta").tipo)
    }

    @Test fun `pagos de servicio y en comercio son compra`() {
        assertEquals(TipoMovimiento.COMPRA, a("Pago de servicio CFE por $450.00").tipo)
        val r = a("Pago en WALMART por $812.50")
        assertEquals(TipoMovimiento.COMPRA, r.tipo); assertEquals(81_250L, r.montoCentavos)
        assertEquals(TipoMovimiento.COMPRA, a("Se realizó un cargo por $200.00 en UBER").tipo)
    }
}
