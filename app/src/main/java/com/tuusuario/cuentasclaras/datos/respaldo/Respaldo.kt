package com.tuusuario.cuentasclaras.datos.respaldo

import com.tuusuario.cuentasclaras.datos.local.PeriodoTarjeta
import com.tuusuario.cuentasclaras.datos.local.AvisoIgnorado
import com.tuusuario.cuentasclaras.datos.local.AjusteEfectivo
import com.tuusuario.cuentasclaras.datos.local.CambioPrecio
import com.tuusuario.cuentasclaras.datos.local.CategoriaAprendida
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.ReglaBanco
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class Respaldo(
    val formato: String = FORMATO,
    val version: Int = VERSION,
    val exportadoEn: Long,
    val categorias: List<Categoria>,
    val metodos: List<MetodoPago>,
    val suscripciones: List<Suscripcion>,
    val compras: List<CompraMeses>,
    val cobros: List<Cobro>,
    val cambios: List<CambioPrecio>,
    // 1.1: con valor por defecto para que los respaldos de la versión 1 se sigan importando
    val gastos: List<Gasto> = emptyList(),
    val reglas: List<ReglaBanco> = emptyList(),
    val aprendidas: List<CategoriaAprendida> = emptyList(),
    val ajustes: List<AjusteEfectivo> = emptyList(),
    // 1.4: pagos de tarjeta; vacío en respaldos anteriores
    val periodos: List<PeriodoTarjeta> = emptyList(),
    // 1.6: avisos que el usuario enseñó a ignorar; vacío en respaldos anteriores
    val ignorados: List<AvisoIgnorado> = emptyList(),
    // 1.8
    val ingresos: List<com.tuusuario.cuentasclaras.datos.local.Ingreso> = emptyList(),
    // 1.11
    val prestamos: List<com.tuusuario.cuentasclaras.datos.local.Prestamo> = emptyList(),
    val metas: List<com.tuusuario.cuentasclaras.datos.local.Meta> = emptyList(),
    // 1.12 (las fotos de tickets no viajan: solo el nombre del archivo, que se descarta al importar)
    val personas: List<com.tuusuario.cuentasclaras.datos.local.Persona> = emptyList(),
    val retos: List<com.tuusuario.cuentasclaras.datos.local.Reto> = emptyList(),
    // 1.17
    val deseos: List<com.tuusuario.cuentasclaras.datos.local.Deseo> = emptyList(),
    // 1.18
    val preciosVistos: List<com.tuusuario.cuentasclaras.datos.local.PrecioVisto> = emptyList(),
) {
    fun aJson(): ByteArray = json.encodeToString(serializer(), this).toByteArray()

    /**
     * Frontera de confianza: un archivo importado puede venir modificado.
     * Se revisa todo antes de tocar la base; si algo falla no se escribe nada.
     */
    fun validar() {
        fun ok(cond: Boolean, que: String) = require(cond) { "Respaldo inválido: $que" }
        fun texto(t: String, max: Int) = t.length <= max && ValidadorTarjeta.errorTextoLibre(t) == null
        fun monto(m: Long) = m in 1..Dinero.MAXIMO
        // Fechas absurdas harían que el cálculo de cobros vencidos dé miles de millones de vueltas
        fun fecha(f: LocalDate?) = f == null || (!f.isBefore(FECHA_MIN) && !f.isAfter(FECHA_MAX))

        ok(formato == FORMATO && version in 1..VERSION, "formato")
        ok(listOf(categorias, metodos, suscripciones, compras, cambios).all { it.size <= MAX_ELEMENTOS } && cobros.size <= MAX_ELEMENTOS * 10, "tamaño")

        val idsCat = categorias.map { it.id }.toSet()
        val idsMet = metodos.map { it.id }.toSet()
        val idsSub = suscripciones.map { it.id }.toSet()
        val idsCom = compras.map { it.id }.toSet()
        ok(idsCat.size == categorias.size && idsMet.size == metodos.size && idsSub.size == suscripciones.size && idsCom.size == compras.size, "ids repetidos")
        ok(cobros.map { it.id }.toSet().size == cobros.size, "ids repetidos")

        categorias.forEach { ok(it.nombre.isNotBlank() && texto(it.nombre, Repositorio.MAX_NOMBRE) && COLOR.matches(it.colorHex) && (it.limiteCentavos == null || monto(it.limiteCentavos)), "categoría") }
        metodos.forEach {
            ok(ValidadorTarjeta.errorAlias(it.alias) == null && ValidadorTarjeta.errorUltimos4(it.ultimos4.orEmpty()) == null, "tarjeta")
            ok(it.diaCorte == null || it.diaCorte in 1..31, "tarjeta"); ok(it.diaLimitePago == null || it.diaLimitePago in 1..31, "tarjeta")
            ok(it.diasParaPagar == null || it.diasParaPagar in 1..com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago.MAX_DIAS, "tarjeta")
            if (it.tipo == TipoMetodo.CREDITO) ok(it.regla() != null, "tarjeta")
        }
        suscripciones.forEach {
            ok(it.nombre.isNotBlank() && texto(it.nombre, Repositorio.MAX_NOMBRE) && texto(it.notas, Repositorio.MAX_NOTAS), "suscripción")
            ok(monto(it.montoCentavos) && it.diaAncla in 1..31 && it.diasAviso in 0..30, "suscripción")
            ok(it.categoriaId in idsCat && (it.metodoPagoId == null || it.metodoPagoId in idsMet), "suscripción")
            ok(listOf(it.fechaInicio, it.proximoCobro, it.finPrueba, it.canceladaEn).all(::fecha), "fecha")
        }
        compras.forEach {
            ok(it.descripcion.isNotBlank() && texto(it.descripcion, Repositorio.MAX_NOMBRE), "compra")
            ok(monto(it.totalCentavos) && monto(it.pagoMensualCentavos) && it.meses in 1..120, "compra")
            ok(it.categoriaId in idsCat && it.metodoPagoId in idsMet && fecha(it.fechaCompra), "compra")
        }
        cobros.forEach {
            ok((it.suscripcionId == null) != (it.compraMesesId == null), "cobro")
            ok(it.suscripcionId == null || it.suscripcionId in idsSub, "cobro"); ok(it.compraMesesId == null || it.compraMesesId in idsCom, "cobro")
            ok(monto(it.montoCentavos) && it.numeroPago in 0..120 && fecha(it.fecha), "cobro")
            ok(it.pagadoEn == null || it.pagadoEn >= 0, "cobro")
        }
        cambios.forEach { ok(it.suscripcionId in idsSub && monto(it.montoAnterior) && monto(it.montoNuevo) && fecha(it.fecha), "cambio de precio") }

        ok(listOf(gastos, reglas, aprendidas, ajustes).all { it.size <= MAX_ELEMENTOS * 10 }, "tamaño")
        ok(gastos.map { it.id }.toSet().size == gastos.size && reglas.map { it.paqueteApp }.toSet().size == reglas.size, "ids repetidos")
        val idsCobro = cobros.map { it.id }.toSet()
        gastos.forEach {
            // Un "sin leer" no tiene monto, tampoco después de descartarlo
            ok(monto(it.montoCentavos) || (it.montoCentavos == 0L && it.estado in setOf(EstadoGasto.SIN_LEER, EstadoGasto.DESCARTADO)), "gasto")
            ok(texto(it.comercio.orEmpty(), Repositorio.MAX_NOMBRE) && texto(it.notas, Repositorio.MAX_NOTAS) && texto(it.textoOriginal.orEmpty(), 500), "gasto")
            ok(fecha(it.fecha.toLocalDate()) && (it.ultimos4 == null || ValidadorTarjeta.errorUltimos4(it.ultimos4) == null), "gasto")
            ok((it.categoriaId == null || it.categoriaId in idsCat) && (it.metodoPagoId == null || it.metodoPagoId in idsMet) && (it.cobroId == null || it.cobroId in idsCobro), "gasto")
            ok(it.paqueteApp == null || PAQUETE.matches(it.paqueteApp), "gasto")
        }
        reglas.forEach {
            ok(PAQUETE.matches(it.paqueteApp) && it.nombreBanco.isNotBlank() && texto(it.nombreBanco, Repositorio.MAX_NOMBRE), "banco")
            ok(patronSeguro(it.patronMonto, PATRON_MONTO) && patronSeguro(it.patronComercio, PATRON_COMERCIO) && it.patronUltimos4 == null, "banco")
        }
        aprendidas.forEach { ok(it.comercioNormalizado.length in 1..Repositorio.MAX_NOMBRE && it.categoriaId in idsCat && it.vecesUsada >= 0, "categoría aprendida") }
        ok(periodos.size <= MAX_ELEMENTOS * 10 && periodos.map { it.metodoId to it.fechaLimite }.toSet().size == periodos.size, "pagos de tarjeta")
        periodos.forEach { ok(it.metodoId in idsMet && fecha(it.fechaLimite), "pago de tarjeta") }
        ok(ignorados.size <= MAX_ELEMENTOS * 10 && ignorados.toSet().size == ignorados.size, "avisos ignorados")
        ignorados.forEach { ok(PAQUETE.matches(it.paqueteApp) && it.plantilla.length in 1..500, "aviso ignorado") }
        ok(ingresos.size <= MAX_ELEMENTOS && ingresos.map { it.id }.toSet().size == ingresos.size, "ingresos")
        ingresos.forEach { ok(it.nombre.isNotBlank() && texto(it.nombre, Repositorio.MAX_NOMBRE) && monto(it.montoCentavos) && it.frecuencia in Repositorio.FRECUENCIAS_INGRESO, "ingreso") }
        ok(prestamos.size <= MAX_ELEMENTOS && prestamos.map { it.id }.toSet().size == prestamos.size, "préstamos")
        prestamos.forEach { ok(it.persona.isNotBlank() && texto(it.persona, Repositorio.MAX_NOMBRE) && texto(it.notas, Repositorio.MAX_NOTAS) && monto(it.montoCentavos) && fecha(it.fecha) && fecha(it.recordar), "préstamo") }
        ok(metas.size <= MAX_ELEMENTOS && metas.map { it.id }.toSet().size == metas.size, "metas")
        ok(deseos.size <= MAX_ELEMENTOS && deseos.map { it.id }.toSet().size == deseos.size, "deseos")
        deseos.forEach { d ->
            ok(d.nombre.isNotBlank() && texto(d.nombre, Repositorio.MAX_NOMBRE) && (d.url == null || com.tuusuario.cuentasclaras.dominio.LectorProducto.urlValida(d.url)) &&
                (d.tienda == null || texto(d.tienda, Repositorio.MAX_NOMBRE)) && listOf(d.precioCentavos, d.precioAnterior, d.precioMinimo).all { it == null || monto(it) } &&
                (d.msi == null || d.msi in 2..48) && fecha(d.creadoEn) && (d.descuentoContado == null || d.descuentoContado in 0..50) &&
                (d.precioAntesTienda == null || monto(d.precioAntesTienda)) && d.orden in 0..MAX_ELEMENTOS, "deseo")
        }
        val idsDeseo = deseos.map { it.id }.toSet()
        ok(preciosVistos.size <= MAX_ELEMENTOS * 10, "precios")
        preciosVistos.forEach { ok(it.deseoId in idsDeseo && monto(it.centavos) && fecha(it.fecha), "precio") }
        metas.forEach { ok(it.nombre.isNotBlank() && texto(it.nombre, Repositorio.MAX_NOMBRE) && monto(it.objetivoCentavos) && it.ahorradoCentavos in 0..Dinero.MAXIMO && fecha(it.fechaLimite) && fecha(it.creadaEn), "meta") }
        ingresos.forEach { ok(fecha(it.proximoPago), "ingreso") }
        metodos.forEach { ok((it.saldoCentavos == null || it.saldoCentavos in 0..Dinero.MAXIMO) && (it.tasaAnual == null || it.tasaAnual in 0..50_000) && (it.pagoMinimoCentavos == null || it.pagoMinimoCentavos in 0..Dinero.MAXIMO), "deuda") }
        ok(personas.size <= MAX_ELEMENTOS && personas.map { it.id }.toSet().size == personas.size, "personas")
        personas.forEach { ok(it.nombre.isNotBlank() && texto(it.nombre, Repositorio.MAX_NOMBRE), "persona") }
        val idsPersona = personas.map { it.id }.toSet()
        ok(gastos.all { (it.personaId == null || it.personaId in idsPersona) && fecha(it.garantiaHasta) } &&
            suscripciones.all { it.personaId == null || it.personaId in idsPersona } && compras.all { it.personaId == null || it.personaId in idsPersona }, "persona")
        ok(retos.size <= MAX_ELEMENTOS && retos.map { it.id }.toSet().size == retos.size, "retos")
        retos.forEach { ok(it.nombre.isNotBlank() && texto(it.nombre, Repositorio.MAX_NOMBRE) && it.categoriaId in idsCat && it.dias in 1..365 && it.promedioDiarioCentavos in 0..Dinero.MAXIMO && fecha(it.inicio), "reto") }
        ajustes.forEach { ok(Math.abs(it.montoCentavos) <= Dinero.MAXIMO && fecha(it.fecha.toLocalDate()) && texto(it.motivo, Repositorio.MAX_NOMBRE), "ajuste") }
    }

    companion object {
        const val FORMATO = "cuentas-claras"
        const val VERSION = 12
        const val MAX_ELEMENTOS = 5_000
        private val COLOR = Regex("^#[0-9A-Fa-f]{6}$")
        private val PAQUETE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
        // Solo la forma exacta que genera AnalizadorNotificacion.crearRegla: literal escapado + grupo fijo.
        // Un patrón arbitrario en un archivo manipulado podría colgar el lector de notificaciones (ReDoS).
        private val PATRON_MONTO = Regex("""^(\\Q[^\\]*\\E)?\Q\s*\$?\s*(\d{1,3}(?:,\d{3})*(?:\.\d{2})?|\d+(?:\.\d{2})?)\E$""")
        private val PATRON_COMERCIO = Regex("""^(\\Q[^\\]*\\E)?\Q(.+?)\E(\$|\\Q[^\\]*\\E)$""")
        private fun patronSeguro(p: String?, forma: Regex) = p == null || (p.length <= 200 && forma.matches(p))
        val FECHA_MIN: LocalDate = LocalDate.of(1990, 1, 1)
        val FECHA_MAX: LocalDate = LocalDate.of(2100, 12, 31)
        private val json = Json { ignoreUnknownKeys = false; encodeDefaults = true }

        fun deJson(bytes: ByteArray): Respaldo =
            try { json.decodeFromString(serializer(), bytes.decodeToString()) }
            catch (e: kotlinx.serialization.SerializationException) { throw IllegalArgumentException("Respaldo inválido: JSON", e) }
            catch (e: java.time.DateTimeException) { throw IllegalArgumentException("Respaldo inválido: fecha", e) }
    }
}
