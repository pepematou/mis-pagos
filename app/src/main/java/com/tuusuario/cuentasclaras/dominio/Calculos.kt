package com.tuusuario.cuentasclaras.dominio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.tuusuario.cuentasclaras.dominio.fechas.CalculadoraFechas
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import java.time.LocalDate

object Calculos {
    fun equivalenteMensual(montoCentavos: Long, frecuencia: Frecuencia): Long = frecuencia.mensualDe(montoCentavos)

    data class Aumento(val mensual: Long, val anual: Long)

    /** RN-05: solo cuenta si sube al menos $1. */
    fun aumento(anterior: Long, nuevo: Long, frecuencia: Frecuencia): Aumento? {
        if (nuevo - anterior < 100) return null
        val mensual = equivalenteMensual(nuevo, frecuencia) - equivalenteMensual(anterior, frecuencia)
        return Aumento(mensual, mensual * 12)
    }

    /** RN-06 */
    fun ahorroAnual(montoCentavos: Long, frecuencia: Frecuencia): Long = equivalenteMensual(montoCentavos, frecuencia) * 12

    /** Lo que ya no se cobró: cada fecha de cobro evitada entre la cancelación y hoy. */
    fun ahorroAcumulado(montoCentavos: Long, frecuencia: Frecuencia, diaAncla: Int, proximoAlCancelar: LocalDate, hoy: LocalDate): Long =
        CalculadoraFechas.proyectar(proximoAlCancelar, frecuencia, diaAncla, hoy).size * montoCentavos

    /** Porcentajes enteros que siempre suman 100 (método del mayor residuo). */
    fun porcentajes(montos: List<Long>): List<Int> {
        val total = montos.sum()
        if (total <= 0) return montos.map { 0 }
        val exactos = montos.map { it * 100.0 / total }
        val base = exactos.map { it.toInt() }.toMutableList()
        var falta = 100 - base.sum()
        exactos.indices.sortedByDescending { exactos[it] - base[it] }.forEach { if (falta > 0) { base[it]++; falta-- } }
        return base
    }
}

object Dinero {
    const val MAXIMO = 99_999_999L // $999,999.99 (§10.5)

    // 1.15 modo privado: estado de snapshot para que Compose se recomponga al cambiarlo
    var privado by androidx.compose.runtime.mutableStateOf(false)
    /** El ojo de Inicio los muestra hasta que la app se va a segundo plano. */
    var revelado by androidx.compose.runtime.mutableStateOf(false)
    val oculto get() = privado && !revelado

    /** Formato es-MX fijo: $1,234.56. No depende del idioma del teléfono para que los montos se vean igual siempre. [real]: ignora el modo privado (reportes). */
    fun formatear(centavos: Long, conCentavos: Boolean = true, real: Boolean = false): String {
        if (oculto && !real) return "$••••"
        val signo = if (centavos < 0) "-" else ""
        val abs = kotlin.math.abs(centavos)
        val pesos = "%,d".format(java.util.Locale.US, abs / 100)
        return if (conCentavos) "$signo$$pesos.${"%02d".format(abs % 100)}" else "$signo$$pesos"
    }

    private val patron = Regex("""^\d{1,3}(,\d{3})*(\.\d{1,2})?$|^\d+(\.\d{1,2})?$""")

    /** Lee lo que escribe el usuario. Devuelve null si no es un monto válido entre $0.01 y el máximo. */
    fun leer(texto: String): Long? {
        val t = texto.trim().removePrefix("$").trim()
        if (!patron.matches(t)) return null
        val partes = t.replace(",", "").split('.')
        val pesos = partes[0].toLongOrNull() ?: return null
        if (pesos > MAXIMO / 100) return null
        val cent = partes.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0
        val total = pesos * 100 + cent
        return total.takeIf { it in 1..MAXIMO }
    }

    /** Para mostrar un monto guardado en un campo editable: 179.00 */
    fun paraCampo(centavos: Long): String = "${centavos / 100}.${"%02d".format(centavos % 100)}"
}
