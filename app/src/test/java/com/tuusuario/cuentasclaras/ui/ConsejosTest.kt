package com.tuusuario.cuentasclaras.ui

import com.tuusuario.cuentasclaras.ui.inicio.Consejo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsejosTest {
    @Test fun unoALaVezYSaltaLoQueNoAplica() {
        assertEquals(Consejo.DESLIZAR, Consejo.siguiente(emptySet(), hayCobros = true, hayIngresos = false, hayLimites = false))
        // Sin cobros no hay nada que deslizar
        assertEquals(Consejo.DESGLOSE, Consejo.siguiente(emptySet(), hayCobros = false, hayIngresos = false, hayLimites = false))
        assertEquals(Consejo.WIDGET, Consejo.siguiente(setOf("DESLIZAR", "DESGLOSE"), true, false, false))
        // Con ingresos ya anotados se salta ese consejo
        assertEquals(Consejo.LIMITES, Consejo.siguiente(setOf("DESLIZAR", "DESGLOSE", "WIDGET"), true, hayIngresos = true, hayLimites = false))
        assertNull(Consejo.siguiente(Consejo.entries.map { it.name }.toSet(), true, false, false))
    }
}
