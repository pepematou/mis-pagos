package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.widget.ColoresWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class Funciones116Test {
    private val hoy = LocalDate.of(2026, 12, 4)
    private val netflix = Suscripcion(1, "Netflix", 30_000, Frecuencia.MENSUAL, hoy, LocalDate.of(2026, 12, 10), 10, 3, EstadoSuscripcion.ACTIVA, null, 1, null, "", 0)
    // Corte el 1, se paga el 20: la fecha límite de diciembre cae en este mes
    private fun tarjeta(minimo: Long?) = MetodoPago(5, "Oro", TipoMetodo.CREDITO, diaCorte = 1, diaLimitePago = 20, pagoMinimoCentavos = minimo)
    private val laptop = CompraMeses(7, "Laptop", 1_200_000, 12, false, 100_000, hoy.minusMonths(2), EstadoCompra.ACTIVA, 5, 1)

    private fun agenda(minimo: Long?, netflixPagado: Boolean = false) = Agenda(
        suscripciones = listOf(netflix), compras = listOf(laptop), metodos = listOf(tarjeta(minimo)),
        cobros = listOf(
            Cobro(1, 1, null, 0, LocalDate.of(2026, 12, 10), 30_000, if (netflixPagado) EstadoCobro.PAGADO else EstadoCobro.PROGRAMADO),
            Cobro(2, null, 7, 3, LocalDate.of(2026, 12, 20), 100_000, EstadoCobro.PROGRAMADO),
        ),
    )

    @Test fun porPagarSumaTodoSinContarDosVecesLasMensualidades() {
        // Mínimo $1,500 incluye la mensualidad de $1,000 de la laptop: solo se agregan $500
        val p = agenda(150_000).porPagar(hoy)
        assertEquals(30_000L, p.deSuscripciones)
        assertEquals(100_000L, p.deMeses)
        assertEquals(50_000L, p.deTarjetas)
        assertEquals(180_000L, p.total)
        assertEquals(180_000L, p.falta)
    }

    @Test fun faltaBajaAlPagar() {
        assertEquals(150_000L, agenda(150_000, netflixPagado = true).porPagar(hoy).falta)
    }

    @Test fun tarjetaSinMinimoNoSuma() {
        val p = agenda(null).porPagar(hoy)
        assertEquals(0L, p.deTarjetas)
        assertEquals(130_000L, p.total)
    }

    @Test fun widgetTextoSegunElFondo() {
        assertTrue(ColoresWidget.fondoClaro(hints = android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT, principal = null))
        assertFalse(ColoresWidget.fondoClaro(hints = 0, principal = 0xFFFFFFFF.toInt()))
        assertTrue(ColoresWidget.fondoClaro(hints = null, principal = 0xFFF5F5F5.toInt()))
        assertFalse(ColoresWidget.fondoClaro(hints = null, principal = 0xFF101010.toInt()))
        assertEquals(0xFF0F172A.toInt(), ColoresWidget.elegir(true, null).texto)
        assertEquals(0xFFFFFFFF.toInt(), ColoresWidget.elegir(false, null).texto)
    }

    @Test fun soloAvisosConMontoEnPesos() {
        val m = com.tuusuario.cuentasclaras.gastos.DetectorNotificaciones.MONTO
        assertTrue(m.containsMatchIn("Compra aprobada por $1,234.50 en OXXO"))
        assertTrue(m.containsMatchIn("Cargo de MXN 450.00"))
        assertFalse(m.containsMatchIn("¡Solicita tu tarjeta de crédito en 5 minutos! 0 anualidad"))
        assertFalse(m.containsMatchIn("Tu código es 482913"))
    }

    @Test fun mesesVanDentroDelPagoDeSuTarjetaSinRepetirse() {
        val ag = agenda(150_000)
        val t = ag.pagosTarjeta(hoy).single()
        assertEquals(listOf("Laptop"), t.compras.map { it.nombre })
        assertEquals(100_000L, t.mesesCentavos)
        val lista = Agenda.proximosSinMesesDeTarjeta(ag.proximos(hoy), listOf(t))
        assertEquals(listOf("Netflix"), lista.map { it.nombre })
    }
}
