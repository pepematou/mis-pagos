package com.tuusuario.cuentasclaras.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.tuusuario.cuentasclaras.ui.tema.ColoresExtra
import com.tuusuario.cuentasclaras.ui.tema.CristalClaro
import com.tuusuario.cuentasclaras.ui.tema.CristalOscuro
import com.tuusuario.cuentasclaras.ui.tema.FondoCristal
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.8.1: el estilo Cristal no puede sacrificar legibilidad (WCAG 4.5:1), ni sobre el vidrio ni sobre el fondo con luces. */
class ContrasteCristalTest {
    private fun contraste(a: Color, b: Color): Double {
        val (l1, l2) = listOf(a.luminance() + 0.05, b.luminance() + 0.05).sorted().reversed()
        return (l1 / l2).toDouble()
    }

    /** El fondo en el centro de cada luz (el punto más intenso) y en las dos puntas del degradado. */
    private fun puntosFondo(base: List<Color>, intensidad: Float) =
        base + base.flatMap { b -> FondoCristal.luces.map { it.copy(alpha = intensidad).compositeOver(b) } }

    private fun revisar(c: ColoresExtra, base: List<Color>, intensidad: Float) {
        puntosFondo(base, intensidad).forEach { fondo ->
            val vidrio = c.superficie.compositeOver(fondo)
            listOf("tinta" to c.tinta, "apagado" to c.apagado).forEach { (n, t) ->
                assertTrue("$n sobre vidrio: ${contraste(t, vidrio)}", contraste(t, vidrio) >= 4.5)
            }
            // Títulos, encabezados y "te quedan" van directo sobre el fondo
            listOf("tinta" to c.tinta, "apagado" to c.apagado, "pagado" to c.pagado, "urgente" to c.urgente, "marcador" to c.marcador).forEach { (n, t) ->
                assertTrue("$n sobre fondo: ${contraste(t, fondo)}", contraste(t, fondo) >= 4.5)
            }
        }
    }

    @Test fun cristalClaroSeLee() = revisar(CristalClaro, FondoCristal.baseClaro, FondoCristal.intensidadClaro)
    @Test fun cristalOscuroSeLee() = revisar(CristalOscuro, FondoCristal.baseOscuro, FondoCristal.intensidadOscuro)
}
