package com.tuusuario.cuentasclaras.seguridad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidadorTarjetaTest {
    @Test fun aliasValido() = assertNull(ValidadorTarjeta.errorAlias("Crédito azul"))
    @Test fun aliasVacio() = assertEquals(ValidadorTarjeta.Error.VACIO, ValidadorTarjeta.errorAlias("  "))
    @Test fun aliasLargo() = assertEquals(ValidadorTarjeta.Error.LARGO, ValidadorTarjeta.errorAlias("x".repeat(31)))
    @Test fun rechaza16Digitos() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorAlias("4111111111111111"))
    @Test fun rechazaConEspacios() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorAlias("4111 1111 1111 1111"))
    @Test fun rechazaConGuiones() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorAlias("4111-1111-1111-1111"))
    @Test fun rechazaAmex15() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorAlias("378282246310005"))
    @Test fun rechazaCvv() = assertEquals(ValidadorTarjeta.Error.CVV, ValidadorTarjeta.errorAlias("azul cvv 123"))
    @Test fun permiteUltimos4EnAlias() = assertNull(ValidadorTarjeta.errorAlias("Azul 4821"))

    @Test fun ultimos4() {
        assertNull(ValidadorTarjeta.errorUltimos4(""))
        assertNull(ValidadorTarjeta.errorUltimos4("4821"))
        assertEquals(ValidadorTarjeta.Error.ULTIMOS4, ValidadorTarjeta.errorUltimos4("482"))
        assertEquals(ValidadorTarjeta.Error.ULTIMOS4, ValidadorTarjeta.errorUltimos4("48215"))
    }

    @Test fun textoLibreSinTarjeta() {
        assertNull(ValidadorTarjeta.errorTextoLibre("Pago del gimnasio"))
        assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorTextoLibre("tarjeta 4111 1111 1111 1111 vence"))
    }

    @Test fun rechazaConPuntos() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorTextoLibre("4111.1111.1111.1111"))
    @Test fun rechazaConDiagonalesYDobleEspacio() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorTextoLibre("4111/1111  1111/1111"))
    @Test fun rechazaTarjetaPegadaATexto() = assertEquals(ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.errorTextoLibre("x 9 4111111111111111"))
    @Test fun permiteNumerosQueNoSonTarjeta() {
        // Fechas y folios largos que no pasan Luhn
        assertNull(ValidadorTarjeta.errorTextoLibre("Folio 1234567890123"))
        assertNull(ValidadorTarjeta.errorTextoLibre("Pago 15/11/2026 1500"))
    }
}
