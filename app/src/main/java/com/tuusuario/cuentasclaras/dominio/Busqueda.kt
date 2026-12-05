package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import java.time.LocalDate

/** 1.10: buscador de gastos, suscripciones y compras a meses, por texto o por monto. */
object Busqueda {
    enum class Tipo { GASTO, SUSCRIPCION, COMPRA }

    data class Resultado(val tipo: Tipo, val id: Long, val titulo: String, val montoCentavos: Long, val fecha: LocalDate)

    fun filtrar(agenda: Agenda, texto: String, max: Int = 100): List<Resultado> {
        val q = texto.trim()
        if (q.isEmpty()) return emptyList()
        val n = TipoServicio.normalizar(q)
        // "219", "$219", "219.50" o "1,200" buscan por monto (entero en pesos o exacto con centavos)
        val monto = q.removePrefix("$").replace(",", "").trim().takeIf { it.matches(Regex("\\d+(\\.\\d{1,2})?")) }
        fun coincide(nombre: String, extra: String, centavos: Long): Boolean {
            if (monto != null) {
                return if ('.' in monto) Dinero.leer(monto) == centavos else centavos / 100 == monto.toLongOrNull()
            }
            return n.isNotEmpty() && (TipoServicio.normalizar(nombre).contains(n) || TipoServicio.normalizar(extra).contains(n))
        }
        val gastos = agenda.gastos.filter { it.estado == EstadoGasto.CONFIRMADO && coincide(it.comercio.orEmpty(), it.notas, it.montoCentavos) }
            .map { Resultado(Tipo.GASTO, it.id, it.comercio ?: "", it.montoCentavos, it.fecha.toLocalDate()) }
        val subs = agenda.suscripciones.filter { coincide(it.nombre, it.notas, it.montoCentavos) }
            .map { Resultado(Tipo.SUSCRIPCION, it.id, it.nombre, it.montoCentavos, it.proximoCobro) }
        val compras = agenda.compras.filter { coincide(it.descripcion, "", it.totalCentavos) || (monto != null && coincide(it.descripcion, "", it.pagoMensualCentavos)) }
            .map { Resultado(Tipo.COMPRA, it.id, it.descripcion, it.totalCentavos, it.fechaCompra) }
        return (subs + compras + gastos.sortedByDescending { it.fecha }).take(max)
    }
}
