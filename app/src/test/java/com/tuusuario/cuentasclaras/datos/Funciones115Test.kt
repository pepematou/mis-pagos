package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.preferencias.Ajustes
import com.tuusuario.cuentasclaras.datos.preferencias.Funcion
import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.Etiquetas
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Funciones115Test {
    private val hoy = LocalDate.of(2026, 12, 4)
    private fun g(id: Long, monto: Long, fecha: LocalDate, cat: Long? = 1, notas: String = "") = Gasto(id = id, montoCentavos = monto, comercio = null, fecha = fecha.atTime(12, 0),
        tipo = TipoMovimiento.COMPRA, medio = Medio.TARJETA, origen = OrigenGasto.MANUAL, estado = EstadoGasto.CONFIRMADO, categoriaId = cat, notas = notas)

    @Test fun funcionesApagadas() {
        assertTrue(Ajustes().prendida(Funcion.REGLA_503020))
        assertFalse(Ajustes(funcionesApagadas = setOf("REGLA_503020")).prendida(Funcion.REGLA_503020))
    }

    @Test fun modoPrivadoTapaMontosMenosLosReales() {
        try {
            Dinero.privado = true
            assertEquals("$••••", Dinero.formatear(12_345))
            assertEquals("$123.45", Dinero.formatear(12_345, real = true))
            Dinero.revelado = true
            assertEquals("$123.45", Dinero.formatear(12_345))
        } finally { Dinero.privado = false; Dinero.revelado = false }
    }

    @Test fun etiquetasSinRepetirNiAcentos() {
        assertEquals(listOf("viaje", "boda"), Etiquetas.de("Cena #Viaje y #viaje, #Bóda"))
        val ag = Agenda(gastos = listOf(g(1, 10_000, hoy, notas = "#viaje #playa"), g(2, 5_000, hoy, notas = "#viaje"), g(3, 7_000, hoy.minusMonths(1), notas = "#viaje")))
        assertEquals(listOf("viaje" to 15_000L, "playa" to 10_000L), ag.porEtiqueta(hoy))
        assertEquals(listOf("viaje", "playa"), ag.etiquetasUsadas())
    }

    @Test fun tendenciaYSubida() {
        val comida = Categoria(1, "Comida", "#000")
        val antes = (1..3).map { g(it.toLong(), 100_000, hoy.minusMonths(it.toLong())) }
        val ag = Agenda(categorias = listOf(comida), gastos = antes + g(9, 200_000, hoy))
        val t = ag.tendencias(hoy)
        assertEquals(6, t.meses.size)
        assertEquals(listOf(0L, 0L, 100_000L, 100_000L, 100_000L, 200_000L), t.de(1))
        assertEquals(listOf(Agenda.Subida(comida, 200_000, 100_000)), ag.subidas(hoy))
        assertTrue(Agenda(categorias = listOf(comida), gastos = antes + g(9, 120_000, hoy)).subidas(hoy).isEmpty())
    }
}
