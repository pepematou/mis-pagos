package com.tuusuario.cuentasclaras.datos

import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.respaldo.Respaldo
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class RespaldoValidacionTest {
    private val hoy = LocalDate.of(2026, 11, 7)
    private val base = Respaldo(
        exportadoEn = 0,
        categorias = listOf(Categoria(1, "Otros", "#687089", true)),
        metodos = listOf(MetodoPago(1, "Débito azul", TipoMetodo.DEBITO)),
        suscripciones = listOf(Suscripcion(1, "Netflix", 21_900, Frecuencia.MENSUAL, hoy, hoy, 7, 3, EstadoSuscripcion.ACTIVA, null, 1, 1, "", 0)),
        compras = emptyList(),
        cobros = listOf(Cobro(1, 1, null, 0, hoy, 21_900, EstadoCobro.PROGRAMADO)),
        cambios = emptyList(),
    )

    private fun falla(r: Respaldo) { assertThrows(IllegalArgumentException::class.java) { r.validar() } }

    @Test fun valido() = base.validar()
    @Test fun idaYVueltaJson() = Respaldo.deJson(base.aJson()).validar()
    @Test fun formatoAjeno() = falla(base.copy(formato = "otra-app"))
    @Test fun numeroDeTarjetaEnAlias() = falla(base.copy(metodos = listOf(MetodoPago(1, "4111111111111111", TipoMetodo.DEBITO))))
    @Test fun montoNegativo() = falla(base.copy(suscripciones = listOf(base.suscripciones[0].copy(montoCentavos = -1))))
    @Test fun categoriaInexistente() = falla(base.copy(suscripciones = listOf(base.suscripciones[0].copy(categoriaId = 99))))
    @Test fun cobroConDosDuenos() = falla(base.copy(cobros = listOf(base.cobros[0].copy(compraMesesId = 1))))
    @Test fun creditoSinDias() = falla(base.copy(metodos = listOf(MetodoPago(1, "Crédito", TipoMetodo.CREDITO))))
    @Test fun idsRepetidos() = falla(base.copy(categorias = base.categorias + base.categorias))
    @Test fun nombreLargo() = falla(base.copy(suscripciones = listOf(base.suscripciones[0].copy(nombre = "x".repeat(41)))))
    @Test fun colorInvalido() = falla(base.copy(categorias = listOf(Categoria(1, "Otros", "red; drop", true))))
    @Test fun fechaExtrema() = falla(base.copy(suscripciones = listOf(base.suscripciones[0].copy(proximoCobro = LocalDate.of(-999_999, 1, 1)))))
    @Test fun fechaLejana() = falla(base.copy(cobros = listOf(base.cobros[0].copy(fecha = LocalDate.of(3000, 1, 1)))))
    @Test fun jsonBasura() { assertThrows(IllegalArgumentException::class.java) { Respaldo.deJson("{nope".toByteArray()) } }
    @Test fun campoDesconocido() { assertThrows(IllegalArgumentException::class.java) { Respaldo.deJson(base.aJson().decodeToString().replaceFirst("{", "{\"extra\":1,").toByteArray()) } }
    @Test fun fechaInvalida() { assertThrows(IllegalArgumentException::class.java) { Respaldo.deJson(base.aJson().decodeToString().replace("2026-11-07", "2026-13-45").toByteArray()) } }

    // 1.5: días para pagar después del corte
    @Test fun tarjetaConDiasParaPagar() =
        base.copy(metodos = base.metodos + MetodoPago(2, "Oro", TipoMetodo.CREDITO, diaCorte = 15, diasParaPagar = 20)).validar()
    @Test fun diasParaPagarFueraDeRango() =
        falla(base.copy(metodos = base.metodos + MetodoPago(2, "Oro", TipoMetodo.CREDITO, diaCorte = 15, diasParaPagar = 45)))
    @Test fun creditoSinFechaLimite() =
        falla(base.copy(metodos = base.metodos + MetodoPago(2, "Oro", TipoMetodo.CREDITO, diaCorte = 15)))
}
