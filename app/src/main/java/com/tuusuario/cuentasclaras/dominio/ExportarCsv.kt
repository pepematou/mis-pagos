package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento

/**
 * 1.10: gastos confirmados y cobros pagados en CSV para Excel. Va SIN cifrar: la pantalla lo avisa.
 * UTF-8 con BOM para que Excel lea los acentos; los montos van como número (1234.50) para poder sumarlos.
 */
object ExportarCsv {
    private val ENCABEZADO = listOf("Fecha", "Tipo", "Nombre", "Categoría", "Medio", "Monto")

    fun generar(a: Agenda): String {
        val cat = a.categorias.associate { it.id to it.nombre }
        val subCat = a.suscripciones.associate { it.id to it.categoriaId }
        val compraCat = a.compras.associate { it.id to it.categoriaId }
        val filas = mutableListOf<Pair<String, List<String>>>()
        a.gastos.filter { it.estado == EstadoGasto.CONFIRMADO && it.tipo != TipoMovimiento.IGNORAR }.forEach { g ->
            val tipo = if (g.tipo == TipoMovimiento.RETIRO_EFECTIVO) "Retiro" else "Gasto"
            val medio = if (g.medio == Medio.EFECTIVO) "Efectivo" else a.metodo(g.metodoPagoId)?.alias ?: "Tarjeta"
            filas += g.fecha.toString() to listOf(g.fecha.toLocalDate().toString(), tipo, g.comercio.orEmpty(), g.categoriaId?.let(cat::get).orEmpty(), medio, pesos(g.montoCentavos))
        }
        a.cobros.filter { it.estado == EstadoCobro.PAGADO }.forEach { c ->
            val v = a.vista(c) ?: return@forEach
            val categoria = (c.suscripcionId?.let(subCat::get) ?: c.compraMesesId?.let(compraCat::get))?.let(cat::get).orEmpty()
            val tipo = if (c.compraMesesId != null) "Pago a meses" else "Suscripción"
            filas += c.fecha.toString() to listOf(c.fecha.toString(), tipo, v.nombre, categoria, v.metodo.orEmpty(), pesos(c.montoCentavos))
        }
        val cuerpo = (listOf(ENCABEZADO) + filas.sortedBy { it.first }.map { it.second }).joinToString("\r\n") { fila -> fila.joinToString(",") { campo(it) } }
        return "﻿" + cuerpo + "\r\n"
    }

    fun pesos(centavos: Long) = "${if (centavos < 0) "-" else ""}${kotlin.math.abs(centavos) / 100}.${"%02d".format(kotlin.math.abs(centavos) % 100)}"

    /** RFC 4180; y un texto que empiece con = + - @ se antepone con ' para que Excel no lo tome como fórmula. */
    fun campo(t: String): String {
        val seguro = if (t.isNotEmpty() && t[0] in "=+-@" && t.toDoubleOrNull() == null) "'$t" else t
        return if (seguro.any { it == ',' || it == '"' || it == '\n' || it == '\r' || it == ';' }) "\"" + seguro.replace("\"", "\"\"") + "\"" else seguro
    }
}
