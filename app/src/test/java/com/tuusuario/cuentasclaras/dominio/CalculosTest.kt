package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CalculosTest {
    @Test fun equivalenteMensualRn02() {
        assertEquals(21_900L, Calculos.equivalenteMensual(21_900, Frecuencia.MENSUAL))
        assertEquals(43_333L, Calculos.equivalenteMensual(10_000, Frecuencia.SEMANAL)) // 100*52/12 = 433.33
        assertEquals(20_000L, Calculos.equivalenteMensual(10_000, Frecuencia.QUINCENAL))
        assertEquals(5_000L, Calculos.equivalenteMensual(10_000, Frecuencia.BIMESTRAL))
        assertEquals(3_333L, Calculos.equivalenteMensual(10_000, Frecuencia.TRIMESTRAL))
        assertEquals(1_667L, Calculos.equivalenteMensual(10_000, Frecuencia.SEMESTRAL))
        assertEquals(10_000L, Calculos.equivalenteMensual(120_000, Frecuencia.ANUAL))
    }

    @Test fun aumentoNetflixRn05() {
        val a = Calculos.aumento(19_900, 21_900, Frecuencia.MENSUAL)!!
        assertEquals(2_000L, a.mensual)
        assertEquals(24_000L, a.anual)
    }

    @Test fun aumentoMenorAUnPesoNoCuenta() = assertNull(Calculos.aumento(19_900, 19_950, Frecuencia.MENSUAL))
    @Test fun bajaDePrecioNoEsAumento() = assertNull(Calculos.aumento(21_900, 19_900, Frecuencia.MENSUAL))

    @Test fun ahorroAnualRn06() = assertEquals(262_800L, Calculos.ahorroAnual(21_900, Frecuencia.MENSUAL))

    @Test fun ahorroAcumuladoCuentaCobrosEvitados() {
        // Cancelada con próximo cobro el 9 sep; hoy 7 nov: se evitaron 9 sep y 9 oct
        val r = Calculos.ahorroAcumulado(21_900, Frecuencia.MENSUAL, 9, LocalDate.of(2026, 9, 9), LocalDate.of(2026, 11, 7))
        assertEquals(43_800L, r)
    }

    @Test fun formatoMoneda() {
        assertEquals("$1,234.56", Dinero.formatear(123_456))
        assertEquals("$4,976", Dinero.formatear(497_600, conCentavos = false))
        assertEquals("$0.05", Dinero.formatear(5))
        assertEquals("-$20.00", Dinero.formatear(-2_000))
        assertEquals("$999,999.99", Dinero.formatear(99_999_999))
    }

    @Test fun leerMonto() {
        assertEquals(17_900L, Dinero.leer("179"))
        assertEquals(17_950L, Dinero.leer("179.5"))
        assertEquals(123_456L, Dinero.leer("1,234.56"))
        assertNull(Dinero.leer("12.345"))
        assertNull(Dinero.leer("abc"))
        assertNull(Dinero.leer("1000000")) // máximo $999,999.99 (§10.5)
        assertNull(Dinero.leer("0"))
    }
}
