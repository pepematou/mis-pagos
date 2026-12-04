package com.tuusuario.cuentasclaras.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.tuusuario.cuentasclaras.ui.tema.ColoresExtra
import com.tuusuario.cuentasclaras.ui.tema.SunClaro
import com.tuusuario.cuentasclaras.ui.tema.SunOscuro
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.9.0: el estilo Sunbringer se lee igual de bien que los demás (WCAG 4.5:1), también en barras, banner y pestañas doradas. */
class ContrasteSunbringerTest {
    private fun contraste(a: Color, b: Color): Double {
        val (l1, l2) = listOf(a.luminance() + 0.05, b.luminance() + 0.05).sorted().reversed()
        return (l1 / l2).toDouble()
    }

    private fun revisar(c: ColoresExtra) {
        val pares = mutableListOf(
            "sobreMarcador" to (c.sobreMarcador to c.marcador), "sobreFuerte" to (c.sobreFuerte to c.tarjetaFuerte),
            "sobreSeleccion" to (c.sobreSeleccion to c.seleccion), "tinta en chip" to (c.tinta to c.relleno),
            "barra" to (c.sobreBarra to c.barra), "gris de barra" to (Color(0xFFA9ADBA) to c.barra),
            "precio" to (Color(0xFF15161C) to c.dorado), "ticker" to (c.dorado to c.barra), "ticker plata" to (Color(0xFFE6E8EE) to c.barra),
            "detalle del banner" to (Color(0xFFDCE3FA) to Color(0xFF2B52D6)), "botón rojo" to (Color.White to Color(0xFFB81E25)),
        )
        listOf(c.superficie, c.fondo).forEach { f ->
            listOf("tinta" to c.tinta, "apagado" to c.apagado, "pagado" to c.pagado, "urgente" to c.urgente, "marcador" to c.marcador)
                .forEach { (n, t) -> pares += "$n sobre $f" to (t to f) }
        }
        pares.forEach { (n, p) -> assertTrue("$n: ${contraste(p.first, p.second)}", contraste(p.first, p.second) >= 4.5) }
    }

    @Test fun claroSeLee() = revisar(SunClaro)
    @Test fun oscuroSeLee() = revisar(SunOscuro)
}
