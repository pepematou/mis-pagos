package com.tuusuario.cuentasclaras.dominio.gastos

import java.time.LocalDate

/**
 * 1.14: saca los cargos de las líneas de un estado de cuenta (ya leídas con OCR y armadas por renglón).
 * Un cargo es una línea que empieza con fecha (dd/mm, dd/mm/aa, dd-mmm, dd mmm) y termina en un monto.
 * Se descartan pagos, abonos, saldos, intereses y montos en negativo: solo interesan compras.
 */
object LectorEstadoCuenta {
    data class Movimiento(val fecha: LocalDate, val descripcion: String, val montoCentavos: Long)

    private val meses = mapOf(
        "ene" to 1, "jan" to 1, "feb" to 2, "mar" to 3, "abr" to 4, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "ago" to 8, "aug" to 8, "sep" to 9, "set" to 9, "oct" to 10, "nov" to 11, "dic" to 12, "dec" to 12,
    )
    private val fechaNum = Regex("""^(\d{1,2})[/-](\d{1,2})(?:[/-](\d{2,4}))?\b""")
    private val fechaTxt = Regex("""^(\d{1,2})[\s/-]?([a-z]{3})[a-z]*\.?(?:[\s/-](\d{2,4}))?\b""")
    private val montoFinal = Regex("""(-)?\s?\$?\s?(\d{1,3}(?:,\d{3})+|\d+)\.(\d{2})\s*(-|cr)?$""")
    private val descarte = Regex("""\b(pago|pagos|abono|su pago|gracias|saldo|deposito|bonificacion|devolucion|reembolso|interes|intereses|iva de intereses|limite|minimo|corte)\b""")

    fun leer(lineas: List<String>, hoy: LocalDate): List<Movimiento> = lineas.mapNotNull { linea ->
        // o y n miden lo mismo (NFC + espacios simples), así los cortes en n sirven para o, que conserva mayúsculas y acentos
        val o = java.text.Normalizer.normalize(linea, java.text.Normalizer.Form.NFC).replace(Regex("\\s+"), " ").trim()
        val n = AnalizadorNotificacion.normalizar(o).lowercase()
        if (n.length != o.length) return@mapNotNull null
        val (fecha, largo) = fecha(n, hoy) ?: return@mapNotNull null
        var i = largo
        // Muchos bancos ponen fecha de operación y de cargo: la segunda se salta
        fecha(n.substring(i).trimStart(), hoy)?.let { i = n.length - n.substring(i).trimStart().length + it.second }
        val m = montoFinal.find(n, i) ?: return@mapNotNull null
        if (m.groupValues[1].isNotEmpty() || m.groupValues[4].isNotEmpty()) return@mapNotNull null
        val monto = AnalizadorNotificacion.montoDeTexto(m.groupValues[2] + "." + m.groupValues[3])?.takeIf { it > 0 } ?: return@mapNotNull null
        // Columnas extra de montos (p. ej. moneda extranjera) no son parte de la descripción
        fun limpiar(t: String) = t.replace(Regex("""\$?\s?\d[\d,]*\.\d{2}"""), " ").replace(Regex("\\s+"), " ").trim()
        val desc = limpiar(n.substring(i, m.range.first))
        if (desc.count(Char::isLetter) < 3 || descarte.containsMatchIn(desc)) return@mapNotNull null
        Movimiento(fecha, limpiar(o.substring(i, m.range.first)).take(60), monto)
    }

    /** Fecha al inicio y cuántos caracteres ocupa. Sin año: el más reciente que no sea futuro. */
    private fun fecha(n: String, hoy: LocalDate): Pair<LocalDate, Int>? {
        val (d, mes, a, largo) = fechaNum.find(n)?.let { Quad(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3], it.value.length) }
            ?: fechaTxt.find(n)?.let { m -> meses[m.groupValues[2]]?.let { Quad(m.groupValues[1].toInt(), it, m.groupValues[3], m.value.length) } }
            ?: return null
        val anio = a.toIntOrNull()?.let { if (it < 100) 2000 + it else it }
        val f = runCatching { LocalDate.of(anio ?: hoy.year, mes, d) }.getOrNull() ?: return null
        return (if (anio == null && f.isAfter(hoy)) f.minusYears(1) else f) to largo
    }

    private data class Quad(val d: Int, val m: Int, val a: String, val largo: Int)
}
