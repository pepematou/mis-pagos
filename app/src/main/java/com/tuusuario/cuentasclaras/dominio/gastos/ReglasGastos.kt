package com.tuusuario.cuentasclaras.dominio.gastos

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

object ReglasGastos {
    /** RN-12: mismo monto, mismos últimos 4 y menos de 10 minutos de diferencia. */
    fun esDuplicado(monto: Long, ultimos4: String?, fecha: LocalDateTime, otroMonto: Long, otroUltimos4: String?, otraFecha: LocalDateTime): Boolean =
        monto == otroMonto && ultimos4 == otroUltimos4 && Duration.between(otraFecha, fecha).abs() < Duration.ofMinutes(10)

    /**
     * RN-13: monto dentro de ±10 %, el comercio contiene el nombre del servicio (sin acentos ni mayúsculas)
     * y la fecha a 3 días o menos. Extensión: también vale la primera palabra del nombre si tiene 4 letras o más
     * ("Spotify Familiar" coincide con "SPOTIFY P3A1").
     */
    fun coincide(montoCargo: Long, comercio: String?, fechaCargo: LocalDate, montoCobro: Long, nombreServicio: String, fechaCobro: LocalDate): Boolean {
        if (comercio.isNullOrBlank()) return false
        val c = AnalizadorNotificacion.comercioNormalizado(comercio)
        val n = AnalizadorNotificacion.comercioNormalizado(nombreServicio)
        val primera = n.substringBefore(' ').takeIf { it.length >= 4 }
        val nombreOk = n.isNotEmpty() && (c.contains(n) || c.replace(" ", "").contains(n.replace(" ", "")) || (primera != null && c.contains(primera)))
        val montoOk = montoCargo * 10 >= montoCobro * 9 && montoCargo * 10 <= montoCobro * 11
        return nombreOk && montoOk && Math.abs(ChronoUnit.DAYS.between(fechaCobro, fechaCargo)) <= 3
    }

    /** RN-15. Se muestra con piso en cero (RF-40). */
    fun efectivo(retiros: Long, gastosEfectivo: Long, ajustes: Long): Long = retiros - gastosEfectivo + ajustes
}

/** RF-41: lee total, tienda y fecha del texto que entrega ML Kit. Kotlin puro. */
object LectorTicket {
    data class Lectura(val totalCentavos: Long?, val tienda: String?, val fecha: LocalDate?)

    private val monto = Regex("""(\d{1,3}(?:,\d{3})+|\d+)[.,](\d{2})(?!\d)""")
    private val fechaRx = Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})\b""")

    fun leer(texto: String): Lectura {
        val lineas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        fun montos(l: String) = monto.findAll(l).mapNotNull { AnalizadorNotificacion.montoDeTexto(it.groupValues[1] + "." + it.groupValues[2]) }.toList()
        fun esTotal(l: String): Boolean {
            val n = AnalizadorNotificacion.normalizar(l).lowercase()
            return Regex("\\btotal\\b").containsMatchIn(n) && !Regex("sub ?total|articulos|piezas|items|productos").containsMatchIn(n)
        }
        // La última línea "TOTAL" con monto; si el monto viene en la línea siguiente, también sirve
        var total: Long? = null
        lineas.forEachIndexed { i, l ->
            if (esTotal(l)) (montos(l).lastOrNull() ?: lineas.getOrNull(i + 1)?.let { montos(it).firstOrNull() })?.let { total = it }
        }
        val tienda = lineas.firstOrNull { l -> l.count(Char::isLetter) >= 3 && l.count(Char::isDigit) <= 2 }?.take(40)
        val fecha = fechaRx.find(texto)?.let { m ->
            val (d, mes, a) = m.destructured
            runCatching { LocalDate.of(if (a.length == 2) 2000 + a.toInt() else a.toInt(), mes.toInt(), d.toInt()) }.getOrNull()
        }
        return Lectura(total ?: lineas.flatMap(::montos).maxOrNull(), tienda, fecha)
    }
}
