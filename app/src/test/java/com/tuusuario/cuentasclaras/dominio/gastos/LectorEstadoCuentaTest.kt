package com.tuusuario.cuentasclaras.dominio.gastos

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Texto inventado con la forma de dos estilos de estado de cuenta; ningún dato real. */
class LectorEstadoCuentaTest {
    private val hoy = LocalDate.of(2026, 12, 4)

    @Test fun formatoConFechasNumericas() {
        val lineas = listOf(
            "Fecha de corte 20/11/2026",
            "15/11/2026 16/11/2026 TIENDA DE PRUEBA SUCURSAL 12  \$1,250.00",
            "17/11  CAFETERÍA   EJEMPLO  89.50", // el OCR junta columnas con espacios de más
            "18/11/2026 SU PAGO GRACIAS 5,000.00-",
            "19/11/2026 DEVOLUCION TIENDA DE PRUEBA 300.00",
            "20/11/2026 INTERESES 412.33",
            "Saldo anterior 12,345.67",
        )
        val r = LectorEstadoCuenta.leer(lineas, hoy)
        assertEquals(2, r.size)
        assertEquals(LectorEstadoCuenta.Movimiento(LocalDate.of(2026, 11, 15), "TIENDA DE PRUEBA SUCURSAL 12", 125_000), r[0])
        assertEquals(LocalDate.of(2026, 11, 17), r[1].fecha); assertEquals(8_950L, r[1].montoCentavos); assertEquals("CAFETERÍA EJEMPLO", r[1].descripcion)
    }

    @Test fun formatoConMesEnLetras() {
        val lineas = listOf(
            "03-DIC SUPERMERCADO EJEMPLO \$ 2,100.40",
            "28 NOV PLATAFORMA DE VIDEO 219.00",
            "28-NOV ABONO A TARJETA -3,000.00",
            "15-DIC GASOLINERA FUTURA 500.00", // diciembre de 2025: no hay fechas futuras
        )
        val r = LectorEstadoCuenta.leer(lineas, hoy)
        assertEquals(listOf(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 11, 28), LocalDate.of(2025, 12, 15)), r.map { it.fecha })
        assertEquals(listOf(210_040L, 21_900L, 50_000L), r.map { it.montoCentavos })
    }
}
