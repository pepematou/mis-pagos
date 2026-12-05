package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio

/** 1.15: etiquetas libres escritas como #palabra en las notas del gasto (no necesitan tabla). */
object Etiquetas {
    private val rx = Regex("""#([\p{L}\p{N}_]+)""")

    /** Sin acentos ni mayúsculas para que #Viaje y #viaje sean la misma. */
    fun de(texto: String): List<String> =
        rx.findAll(texto).map { TipoServicio.normalizar(it.groupValues[1]) }.filter { it.isNotEmpty() }.distinct().toList()
}
