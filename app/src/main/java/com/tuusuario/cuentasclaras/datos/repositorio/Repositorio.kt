package com.tuusuario.cuentasclaras.datos.repositorio

import com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago
import androidx.room.withTransaction
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import com.tuusuario.cuentasclaras.datos.local.AvisoIgnorado
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.datos.local.Ingreso
import com.tuusuario.cuentasclaras.datos.local.PeriodoTarjeta
import com.tuusuario.cuentasclaras.datos.local.AjusteEfectivo
import com.tuusuario.cuentasclaras.datos.local.CambioPrecio
import com.tuusuario.cuentasclaras.datos.local.CategoriaAprendida
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.ReglaBanco
import com.tuusuario.cuentasclaras.dominio.gastos.AnalizadorNotificacion
import com.tuusuario.cuentasclaras.dominio.gastos.Patrones
import com.tuusuario.cuentasclaras.dominio.gastos.ReglasGastos
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.respaldo.Respaldo
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.fechas.CalculadoraFechas
import com.tuusuario.cuentasclaras.dominio.fechas.PlanMeses
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Reglas de negocio que escriben en la base. Todo cambio de varias tablas va en una transacción. */
@Singleton
class Repositorio @Inject constructor(private val db: BaseDatos, private val reloj: Clock) {
    private val dao = db.dao()

    fun hoy(): LocalDate = LocalDate.now(reloj)
    private fun ahora() = reloj.millis()

    val agenda: Flow<Agenda> = combine(
        dao.suscripciones(), dao.compras(), dao.cobros(), dao.metodos(),
        combine(dao.categorias(), dao.cambios(), dao.gastos(), dao.ajustes(), dao.reglas()) { cat, cam, g, a, r -> Agenda(categorias = cat, cambios = cam, gastos = g, ajustes = a, reglas = r) },
        dao.periodos(), dao.ingresos(), dao.personas(), dao.retos(),
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        (arr[4] as Agenda).copy(
            suscripciones = arr[0] as List<Suscripcion>, compras = arr[1] as List<CompraMeses>, cobros = arr[2] as List<Cobro>,
            metodos = arr[3] as List<MetodoPago>, periodos = arr[5] as List<PeriodoTarjeta>, ingresos = arr[6] as List<Ingreso>,
            personas = arr[7] as List<com.tuusuario.cuentasclaras.datos.local.Persona>, retos = arr[8] as List<com.tuusuario.cuentasclaras.datos.local.Reto>,
        )
    }

    fun suscripcion(id: Long) = dao.suscripcion(id)
    fun cobrosDeSuscripcion(id: Long) = dao.cobrosDeSuscripcion(id)

    // ---------- Suscripciones ----------

    /** RF-01 / RF-02. Devuelve el id. Lanza IllegalArgumentException si los datos no son válidos. */
    suspend fun guardarSuscripcion(s: Suscripcion): Long = db.withTransaction {
        validar(s)
        if (s.id == 0L) {
            val prueba = s.finPrueba != null
            val proximo = s.finPrueba ?: s.proximoCobro
            val id = dao.insertarSuscripcion(
                s.copy(
                    estado = if (prueba) EstadoSuscripcion.PRUEBA else EstadoSuscripcion.ACTIVA,
                    proximoCobro = proximo, diaAncla = proximo.dayOfMonth, creadaEn = ahora(),
                ),
            )
            dao.insertarCobro(Cobro(suscripcionId = id, fecha = proximo, montoCentavos = s.montoCentavos, estado = EstadoCobro.PROGRAMADO))
            id
        } else {
            val anterior = requireNotNull(dao.suscripcionAhora(s.id)) { "no existe" }
            // 1.11: en un servicio de monto variable cambiar el monto estimado no es un aumento
            if (anterior.montoCentavos != s.montoCentavos && !s.montoVariable) {
                dao.insertarCambio(CambioPrecio(suscripcionId = s.id, montoAnterior = anterior.montoCentavos, montoNuevo = s.montoCentavos, fecha = hoy()))
            }
            val ancla = if (anterior.proximoCobro != s.proximoCobro || anterior.frecuencia != s.frecuencia) s.proximoCobro.dayOfMonth else anterior.diaAncla
            val estado = if (anterior.estado == EstadoSuscripcion.PRUEBA && s.finPrueba == null) EstadoSuscripcion.ACTIVA else anterior.estado
            val nueva = s.copy(estado = estado, diaAncla = ancla, creadaEn = anterior.creadaEn, canceladaEn = anterior.canceladaEn)
            dao.actualizarSuscripcion(nueva)
            if (nueva.estado == EstadoSuscripcion.ACTIVA || nueva.estado == EstadoSuscripcion.PRUEBA) {
                dao.borrarPendientesDeSuscripcion(s.id)
                dao.insertarCobro(Cobro(suscripcionId = s.id, fecha = nueva.proximoCobro, montoCentavos = nueva.montoCentavos, estado = EstadoCobro.PROGRAMADO))
            }
            s.id
        }
    }

    private fun validar(s: Suscripcion) {
        require(s.nombre.isNotBlank() && s.nombre.length <= MAX_NOMBRE) { "nombre" }
        require(ValidadorTarjeta.errorTextoLibre(s.nombre) == null) { "nombre" }
        require(s.montoCentavos in 1..Dinero.MAXIMO) { "monto" }
        require(s.diasAviso in 0..30) { "aviso" } // 1.10: hasta un mes para pagos del año
        require(s.notas.length <= MAX_NOTAS && ValidadorTarjeta.errorTextoLibre(s.notas) == null) { "notas" }
    }

    /** RF-03. Pausar y cancelar borran el cobro pendiente; reactivar crea el siguiente desde hoy. */
    suspend fun cambiarEstado(id: Long, nuevo: EstadoSuscripcion) = db.withTransaction {
        val s = requireNotNull(dao.suscripcionAhora(id))
        when (nuevo) {
            EstadoSuscripcion.PAUSADA, EstadoSuscripcion.CANCELADA -> {
                dao.borrarPendientesDeSuscripcion(id)
                dao.actualizarSuscripcion(s.copy(estado = nuevo, canceladaEn = if (nuevo == EstadoSuscripcion.CANCELADA) hoy() else null))
            }
            EstadoSuscripcion.ACTIVA -> {
                // Lo que pasó mientras estaba pausada no se cobró: no se marcan vencidos.
                val proximo = CalculadoraFechas.ponerAlDia(s.proximoCobro, s.frecuencia, s.diaAncla, hoy()).proximo
                dao.borrarPendientesDeSuscripcion(id)
                dao.actualizarSuscripcion(s.copy(estado = nuevo, proximoCobro = proximo, canceladaEn = null, finPrueba = null))
                dao.insertarCobro(Cobro(suscripcionId = id, fecha = proximo, montoCentavos = s.montoCentavos, estado = EstadoCobro.PROGRAMADO))
            }
            EstadoSuscripcion.PRUEBA -> error("una prueba solo se crea al registrar")
        }
    }

    data class Eliminada(val s: Suscripcion, val cobros: List<Cobro>, val cambios: List<CambioPrecio>)

    /** RF-04. Devuelve lo borrado para poder deshacer durante 5 segundos. */
    suspend fun eliminarSuscripcion(id: Long): Eliminada? = db.withTransaction {
        val s = dao.suscripcionAhora(id) ?: return@withTransaction null
        val e = Eliminada(s, dao.cobrosDeSuscripcionLista(id), dao.cambiosDeSuscripcion(id))
        dao.borrarSuscripcion(s)
        e
    }

    suspend fun deshacerEliminar(e: Eliminada) = db.withTransaction {
        dao.insertarSuscripcion(e.s)
        dao.insertarCobros(e.cobros)
        dao.insertarCambios(e.cambios)
    }

    // ---------- Pagos ----------

    /** RF-08. Marca pagado y, si era el cobro pendiente de una suscripción, crea el siguiente. */
    suspend fun registrarPago(cobroId: Long, montoReal: Long? = null) = db.withTransaction {
        val c = dao.cobro(cobroId) ?: return@withTransaction
        if (c.estado == EstadoCobro.PAGADO) return@withTransaction
        if (montoReal != null) require(montoReal in 1..Dinero.MAXIMO) { "monto" }
        dao.actualizarCobro(c.copy(estado = EstadoCobro.PAGADO, montoCentavos = montoReal ?: c.montoCentavos, pagadoEn = ahora()))

        c.suscripcionId?.let { sid ->
            val s = dao.suscripcionAhora(sid) ?: return@let
            var actual = s
            if (s.montoVariable && montoReal != null) {
                // 1.11: monto variable (luz, agua): no es aumento; lo que sigue se estima con el promedio de los últimos 3 pagos
                val promedio = dao.ultimosPagados(sid, 3).map { it.montoCentavos }.average().toLong().coerceIn(1, Dinero.MAXIMO)
                actual = actual.copy(montoCentavos = promedio)
                dao.cambiarMontoPendientes(sid, promedio)
            } else if (montoReal != null && montoReal != s.montoCentavos) {
                // Si el cobro real fue distinto, cambió el precio (extiende a RF-12)
                dao.insertarCambio(CambioPrecio(suscripcionId = sid, montoAnterior = s.montoCentavos, montoNuevo = montoReal, fecha = hoy()))
                actual = actual.copy(montoCentavos = montoReal)
                dao.cambiarMontoPendientes(sid, montoReal)
            }
            if (s.estado == EstadoSuscripcion.PRUEBA) actual = actual.copy(estado = EstadoSuscripcion.ACTIVA)
            // Un vencido ya generó su siguiente en revisar(); solo el cobro pendiente avanza la fecha.
            if (c.estado != EstadoCobro.VENCIDO && c.fecha == s.proximoCobro) {
                val siguiente = CalculadoraFechas.siguienteCobro(c.fecha, s.frecuencia, s.diaAncla)
                actual = actual.copy(proximoCobro = siguiente)
                dao.insertarCobro(Cobro(suscripcionId = sid, fecha = siguiente, montoCentavos = actual.montoCentavos, estado = EstadoCobro.PROGRAMADO))
            }
            if (actual != s) dao.actualizarSuscripcion(actual)
        }
        c.compraMesesId?.let { terminarSiCompleta(it) }
    }

    suspend fun registrarPagos(ids: List<Long>) = ids.forEach { registrarPago(it) }

    // ---------- Pago de tarjeta de crédito (1.4) ----------

    /** Marca pagada la tarjeta en el periodo de esa fecha límite; pagar la tarjeta también cubre sus meses de esa fecha. */
    suspend fun pagarTarjeta(metodoId: Long, limite: LocalDate) {
        val meses = db.withTransaction {
            val actual = dao.periodo(metodoId, limite) ?: PeriodoTarjeta(metodoId, limite)
            dao.guardarPeriodo(actual.copy(pagada = true))
            val compras = dao.comprasLista().filter { it.metodoPagoId == metodoId }.map { it.id }.toSet()
            dao.cobrosLista().filter { it.fecha == limite && it.compraMesesId in compras && it.estado != EstadoCobro.PAGADO }.map { it.id }
        }
        registrarPagos(meses)
    }

    /** Lleva la cuenta de qué avisos de la tarjeta ya se mandaron, para no repetirlos. */
    suspend fun marcarAvisoTarjeta(metodoId: Long, limite: LocalDate, previo: Boolean = false, dia: Boolean = false) {
        val actual = dao.periodo(metodoId, limite) ?: PeriodoTarjeta(metodoId, limite)
        dao.guardarPeriodo(actual.copy(avisadoPrevio = actual.avisadoPrevio || previo, avisadoDia = actual.avisadoDia || dia))
    }

    private suspend fun terminarSiCompleta(compraId: Long) {
        val compra = dao.compra(compraId) ?: return
        if (compra.estado == EstadoCompra.ACTIVA && dao.cobrosDeCompra(compraId).all { it.estado == EstadoCobro.PAGADO }) {
            dao.actualizarCompra(compra.copy(estado = EstadoCompra.TERMINADA))
        }
    }

    /**
     * RN-04, RN-08 y diagrama 9.9. Se corre a diario y al abrir la app:
     * los cobros que pasaron quedan Vencidos y se crea el siguiente.
     */
    suspend fun revisar() = db.withTransaction {
        val hoy = hoy()
        dao.suscripcionesLista().filter { it.estado == EstadoSuscripcion.ACTIVA || it.estado == EstadoSuscripcion.PRUEBA }.forEach { s ->
            var actual = s
            if (s.estado == EstadoSuscripcion.PRUEBA && (s.finPrueba ?: s.proximoCobro).isBefore(hoy)) {
                actual = actual.copy(estado = EstadoSuscripcion.ACTIVA)
            }
            if (s.proximoCobro.isBefore(hoy)) {
                val alDia = CalculadoraFechas.ponerAlDia(s.proximoCobro, s.frecuencia, s.diaAncla, hoy)
                val todos = dao.cobrosDeSuscripcionLista(s.id)
                val pendientes = todos.filter { it.estado == EstadoCobro.PROGRAMADO || it.estado == EstadoCobro.AVISADO }
                // 1.16: lo domiciliado lo cobra el banco solo: al pasar la fecha queda pagado, no vencido
                val pasado = if (s.domiciliado) EstadoCobro.PAGADO else EstadoCobro.VENCIDO
                dao.cambiarEstadoCobros(pendientes.filter { it.fecha.isBefore(hoy) }.map { it.id }, pasado)
                val yaExisten = todos.map { it.fecha }.toSet()
                dao.insertarCobros(
                    alDia.vencidos.filter { it !in yaExisten }.map { Cobro(suscripcionId = s.id, fecha = it, montoCentavos = s.montoCentavos, estado = pasado) } +
                        listOfNotNull(Cobro(suscripcionId = s.id, fecha = alDia.proximo, montoCentavos = s.montoCentavos, estado = EstadoCobro.PROGRAMADO).takeIf { alDia.proximo !in yaExisten }),
                )
                actual = actual.copy(proximoCobro = alDia.proximo)
            }
            if (actual != s) dao.actualizarSuscripcion(actual)
        }
        dao.pendientesAntesDe(hoy).filter { it.compraMesesId != null }.let { vencidos ->
            dao.cambiarEstadoCobros(vencidos.map { it.id }, EstadoCobro.VENCIDO)
        }
        // RNF-15: el texto original del banco se borra a los 30 días
        val hace30 = hoy.minusDays(30).atStartOfDay()
        dao.borrarTextosAntesDe(hace30)
        dao.borrarDescartadosAntesDe(hace30)
    }

    suspend fun marcarAvisados(ids: List<Long>) = dao.cambiarEstadoCobros(ids, EstadoCobro.AVISADO)
    suspend fun programadosDesde(hoy: LocalDate) = dao.programadosDesde(hoy)

    // ---------- Compras a meses ----------

    /** RF-24 / RF-25. Genera un cobro por mes. */
    suspend fun guardarCompra(c: CompraMeses): Long = db.withTransaction {
        require(c.descripcion.isNotBlank() && c.descripcion.length <= MAX_NOMBRE) { "descripcion" }
        require(ValidadorTarjeta.errorTextoLibre(c.descripcion) == null) { "descripcion" }
        val tarjeta = requireNotNull(dao.metodo(c.metodoPagoId)) { "tarjeta" }
        val plan = planDe(c, tarjeta)
        val id = dao.insertarCompra(c.copy(pagoMensualCentavos = plan.first().montoCentavos, estado = EstadoCompra.ACTIVA))
        // Una compra que ya venía pagándose: los pagos anteriores a hoy se registran como hechos
        val hoy = hoy()
        dao.insertarCobros(plan.map {
            val hecho = it.fecha.isBefore(hoy)
            Cobro(compraMesesId = id, numeroPago = it.numero, fecha = it.fecha, montoCentavos = it.montoCentavos,
                estado = if (hecho) EstadoCobro.PAGADO else EstadoCobro.PROGRAMADO, pagadoEn = if (hecho) ahora() else null)
        })
        terminarSiCompleta(id)
        id
    }

    fun planDe(c: CompraMeses, tarjeta: MetodoPago): List<PlanMeses.Pago> {
        val regla = requireNotNull(tarjeta.regla()) { "tarjeta" }
        return PlanMeses.calcular(
            c.totalCentavos, c.meses, c.fechaCompra, regla,
            if (c.conIntereses) c.pagoMensualCentavos else null,
        )
    }

    /** RF-28: los pagos que faltan desaparecen; los vencidos se conservan (RN-04 los da por pagados). */
    suspend fun liquidarCompra(id: Long) = db.withTransaction {
        val c = dao.compra(id) ?: return@withTransaction
        dao.borrarPendientesDeCompra(id)
        dao.actualizarCompra(c.copy(estado = EstadoCompra.LIQUIDADA))
    }

    suspend fun eliminarCompra(id: Long) = dao.compra(id)?.let { dao.borrarCompra(it) }

    // ---------- Tarjetas y categorías ----------

    /** RF-14 / RF-23 */
    suspend fun guardarMetodo(m: MetodoPago): Long {
        require(ValidadorTarjeta.errorAlias(m.alias) == null) { "alias" }
        require(ValidadorTarjeta.errorUltimos4(m.ultimos4.orEmpty()) == null) { "ultimos4" }
        if (m.tipo == TipoMetodo.CREDITO) require(m.regla() != null) { "dias" }
        require((m.saldoCentavos ?: 0) in 0..Dinero.MAXIMO && (m.tasaAnual ?: 0) in 0..50_000 && (m.pagoMinimoCentavos ?: 0) in 0..Dinero.MAXIMO) { "deuda" }
        return dao.guardarMetodo(m.copy(alias = m.alias.trim(), ultimos4 = m.ultimos4?.ifEmpty { null }))
    }

    /** No se puede borrar una tarjeta con compras a meses. */
    suspend fun borrarMetodo(m: MetodoPago): Boolean {
        if (dao.comprasConMetodo(m.id) > 0) return false
        dao.borrarMetodo(m)
        return true
    }

    suspend fun guardarCategoria(c: Categoria): Long {
        require(c.nombre.isNotBlank() && c.nombre.length <= MAX_NOMBRE) { "nombre" }
        require(c.limiteCentavos == null || c.limiteCentavos in 1..Dinero.MAXIMO) { "límite" }
        return dao.guardarCategoria(c.copy(nombre = c.nombre.trim()))
    }

    /** RF-13: una categoría en uso se borra solo reasignando sus servicios a otra. */
    suspend fun borrarCategoria(c: Categoria, reasignarA: Long?) = db.withTransaction {
        require(!c.predeterminada) { "predeterminada" }
        dao.borrarRetosDeCategoria(c.id)
        if (dao.usosCategoria(c.id) > 0) {
            requireNotNull(reasignarA) { "en uso" }
            dao.reasignarSuscripciones(c.id, reasignarA)
            dao.reasignarCompras(c.id, reasignarA)
        }
        // Los gastos y lo aprendido no bloquean el borrado: pasan a la categoría elegida o quedan sin categoría
        if (reasignarA != null) { dao.reasignarGastos(c.id, reasignarA); dao.reasignarAprendidas(c.id, reasignarA) }
        dao.borrarCategoria(c)
    }

    // ---------- Ingresos (1.8) ----------

    suspend fun guardarIngreso(i: Ingreso): Long {
        require(i.nombre.isNotBlank() && i.nombre.length <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(i.nombre) == null) { "nombre" }
        require(i.montoCentavos in 1..Dinero.MAXIMO) { "monto" }
        require(i.frecuencia in FRECUENCIAS_INGRESO) { "frecuencia" }
        return dao.guardarIngreso(i)
    }

    suspend fun borrarIngreso(i: Ingreso) = dao.borrarIngreso(i)

    // ---------- Personas y retos (1.12) ----------

    suspend fun guardarPersona(p: com.tuusuario.cuentasclaras.datos.local.Persona): Long {
        require(p.nombre.isNotBlank() && p.nombre.length <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(p.nombre) == null) { "nombre" }
        return dao.guardarPersona(p.copy(nombre = p.nombre.trim()))
    }

    suspend fun borrarPersona(p: com.tuusuario.cuentasclaras.datos.local.Persona) = db.withTransaction {
        dao.soltarPersonaGastos(p.id); dao.soltarPersonaSuscripciones(p.id); dao.soltarPersonaCompras(p.id)
        dao.borrarPersona(p)
    }

    /** El promedio se fija al crear: lo gastado en la categoría los 30 días anteriores entre 30. */
    suspend fun crearReto(nombre: String, categoriaId: Long, dias: Int): Long {
        require(nombre.isNotBlank() && nombre.length <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(nombre) == null) { "nombre" }
        require(dias in 1..365) { "días" }
        val hoy = hoy()
        val promedio = Agenda(gastos = dao.gastosLista()).gastadoEnCategoria(categoriaId, hoy.minusDays(30), hoy.minusDays(1)) / 30
        return dao.guardarReto(com.tuusuario.cuentasclaras.datos.local.Reto(nombre = nombre.trim(), categoriaId = categoriaId, inicio = hoy, dias = dias, promedioDiarioCentavos = promedio))
    }
    suspend fun borrarReto(r: com.tuusuario.cuentasclaras.datos.local.Reto) = dao.borrarReto(r)

    /** Borra fotos de tickets que ya ningún gasto usa (gasto eliminado o foto cambiada). */
    suspend fun limpiarFotos(carpeta: java.io.File) {
        val usadas = dao.fotos().toSet()
        // Las del último día pueden ser de un gasto que se está editando y aún no se guarda
        val limite = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        carpeta.listFiles()?.filter { it.name !in usadas && it.lastModified() < limite }?.forEach { it.delete() }
    }

    // ---------- Préstamos y metas (1.11) ----------

    val prestamos = dao.prestamos()
    suspend fun prestamosLista() = dao.prestamosLista()
    val metas = dao.metas()

    suspend fun guardarPrestamo(p: com.tuusuario.cuentasclaras.datos.local.Prestamo): Long {
        require(p.persona.isNotBlank() && p.persona.length <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(p.persona) == null) { "nombre" }
        require(p.notas.length <= MAX_NOTAS && ValidadorTarjeta.errorTextoLibre(p.notas) == null) { "notas" }
        require(p.montoCentavos in 1..Dinero.MAXIMO) { "monto" }
        return dao.guardarPrestamo(p)
    }
    suspend fun borrarPrestamo(p: com.tuusuario.cuentasclaras.datos.local.Prestamo) = dao.borrarPrestamo(p)

    suspend fun guardarMeta(m: com.tuusuario.cuentasclaras.datos.local.Meta): Long {
        require(m.nombre.isNotBlank() && m.nombre.length <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(m.nombre) == null) { "nombre" }
        require(m.objetivoCentavos in 1..Dinero.MAXIMO && m.ahorradoCentavos in 0..Dinero.MAXIMO) { "monto" }
        return dao.guardarMeta(m)
    }
    suspend fun borrarMeta(m: com.tuusuario.cuentasclaras.datos.local.Meta) = dao.borrarMeta(m)

    // ---------- Quiero comprar (1.17) ----------

    val deseos = dao.deseos()
    suspend fun deseosLista() = dao.deseosLista()
    suspend fun deseo(id: Long) = dao.deseo(id)

    suspend fun guardarDeseo(d: com.tuusuario.cuentasclaras.datos.local.Deseo): Long {
        require(d.nombre.isNotBlank() && d.nombre.length <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(d.nombre) == null) { "nombre" }
        require(d.url == null || com.tuusuario.cuentasclaras.dominio.LectorProducto.urlValida(d.url)) { "url" }
        require(d.precioCentavos == null || d.precioCentavos in 1..Dinero.MAXIMO) { "monto" }
        require(d.msi == null || d.msi in 2..48) { "msi" }
        return dao.guardarDeseo(d)
    }
    suspend fun borrarDeseo(d: com.tuusuario.cuentasclaras.datos.local.Deseo) = dao.borrarDeseo(d)

    val preciosVistos = dao.preciosVistos()

    /** 1.18: un precio por día por deseo; se guardan los últimos [MAX_PRECIOS]. */
    suspend fun anotarPrecio(deseoId: Long, centavos: Long) = db.withTransaction {
        dao.borrarPrecioDelDia(deseoId, hoy())
        dao.insertarPrecioVisto(com.tuusuario.cuentasclaras.datos.local.PrecioVisto(deseoId = deseoId, fecha = hoy(), centavos = centavos))
        dao.recortarPrecios(deseoId, MAX_PRECIOS)
    }

    /** 1.18: cambia la prioridad; los demás se renumeran para no repetir. */
    suspend fun moverDeseo(id: Long, arriba: Boolean) = db.withTransaction {
        val lista = dao.deseosLista().filter { !it.comprado }.sortedWith(compareBy({ it.orden }, { -it.creadoEn.toEpochDay() })).toMutableList()
        val i = lista.indexOfFirst { it.id == id }
        val j = if (arriba) i - 1 else i + 1
        if (i < 0 || j !in lista.indices) return@withTransaction
        java.util.Collections.swap(lista, i, j)
        lista.forEachIndexed { n, d -> if (d.orden != n) dao.guardarDeseo(d.copy(orden = n)) }
    }

    // ---------- Respaldo ----------

    suspend fun exportar(): Respaldo = db.withTransaction {
        Respaldo(
            exportadoEn = ahora(),
            categorias = dao.categoriasLista(), metodos = dao.metodosLista(), suscripciones = dao.suscripcionesLista(),
            compras = dao.comprasLista(), cobros = dao.cobrosLista(), cambios = dao.cambiosLista(),
            gastos = dao.gastosLista().map { it.copy(foto = null) }, reglas = dao.reglasLista(), aprendidas = dao.aprendidasLista(), ajustes = dao.ajustesLista(), periodos = dao.periodosLista(), ignorados = dao.ignoradosLista(), ingresos = dao.ingresosLista(),
            prestamos = dao.prestamosLista(), metas = dao.metasLista(), personas = dao.personasLista(), retos = dao.retosLista(),
            deseos = dao.deseosLista(), preciosVistos = dao.preciosVistosLista(),
        )
    }

    /** RF-17. Reemplaza todo. El respaldo ya viene validado (Respaldo.validar). */
    suspend fun importar(r: Respaldo) = db.withTransaction {
        vaciar()
        dao.insertarCategorias(r.categorias); dao.insertarMetodos(r.metodos.map { m ->
            // Respaldos de antes de 1.5.1: el día fijo pasa a días, igual que en la migración 4→5
            val dias = if (m.diasParaPagar == null && m.diaCorte != null && m.diaLimitePago != null) ReglaPago.diasDesdeDiaFijo(m.diaCorte, m.diaLimitePago) else null
            if (dias != null) m.copy(diasParaPagar = dias, diaLimitePago = null) else m
        }); dao.insertarSuscripciones(r.suscripciones)
        dao.insertarCompras(r.compras); dao.insertarCobros(r.cobros); dao.insertarCambios(r.cambios)
        dao.insertarGastos(r.gastos.map { it.copy(foto = null) }); dao.insertarReglas(r.reglas); dao.insertarAprendidas(r.aprendidas); dao.insertarAjustes(r.ajustes)
        r.periodos.forEach { dao.guardarPeriodo(it) }
        r.ignorados.forEach { dao.ignorar(it) }
        dao.insertarIngresos(r.ingresos)
        dao.insertarPrestamos(r.prestamos); dao.insertarMetas(r.metas)
        dao.insertarPersonas(r.personas); dao.insertarRetos(r.retos)
        dao.insertarDeseos(r.deseos); dao.insertarPreciosVistos(r.preciosVistos)
    }

    private suspend fun vaciar() {
        dao.vaciarPreciosVistos(); dao.vaciarDeseos(); dao.vaciarPersonas(); dao.vaciarRetos(); dao.vaciarPrestamos(); dao.vaciarMetas(); dao.vaciarPeriodos(); dao.vaciarIgnorados(); dao.vaciarIngresos(); dao.vaciarGastos(); dao.vaciarAprendidas(); dao.vaciarAjustes(); dao.vaciarReglas()
        dao.vaciarCobros(); dao.vaciarCambios(); dao.vaciarSuscripciones(); dao.vaciarCompras(); dao.vaciarMetodos(); dao.vaciarCategorias()
    }

    /** Derecho de cancelación (aviso de privacidad): borra todo y deja las categorías predeterminadas. */
    suspend fun borrarTodo() = db.withTransaction {
        vaciar()
        dao.insertarCategorias(BaseDatos.CATEGORIAS_PREDETERMINADAS.map { (n, c) -> Categoria(nombre = n, colorHex = c, predeterminada = true) })
    }

    // ---------- Gastos y efectivo (1.1) ----------

    private fun ahoraLocal(): LocalDateTime = LocalDateTime.now(reloj)

    private fun validarGasto(g: Gasto) {
        if (g.estado != EstadoGasto.SIN_LEER) require(g.montoCentavos in 1..Dinero.MAXIMO) { "monto" }
        require((g.comercio?.length ?: 0) <= MAX_NOMBRE && ValidadorTarjeta.errorTextoLibre(g.comercio.orEmpty()) == null) { "comercio" }
        require(g.notas.length <= MAX_NOTAS && ValidadorTarjeta.errorTextoLibre(g.notas) == null) { "notas" }
    }

    private suspend fun aprender(comercio: String?, categoriaId: Long?) {
        if (comercio.isNullOrBlank() || categoriaId == null) return
        val clave = AnalizadorNotificacion.comercioNormalizado(comercio)
        val previa = dao.aprendida(clave)
        dao.guardarAprendida(CategoriaAprendida(clave, categoriaId, (previa?.vecesUsada ?: 0) + 1))
    }

    /** RF-35: categoría que el usuario usó la última vez en ese comercio. */
    suspend fun categoriaAprendida(comercio: String?): Long? =
        comercio?.let { dao.aprendida(AnalizadorNotificacion.comercioNormalizado(it))?.categoriaId }

    /** RF-31 / RF-39: gasto o retiro escrito a mano o leído de un ticket. Se guarda confirmado. */
    suspend fun guardarGasto(g: Gasto): Long = db.withTransaction {
        validarGasto(g)
        val listo = g.copy(estado = EstadoGasto.CONFIRMADO, comercio = g.comercio?.trim()?.ifEmpty { null }, notas = g.notas.trim())
        val id = if (g.id == 0L) dao.insertarGasto(listo) else { dao.actualizarGasto(listo); g.id }
        aprender(listo.comercio, listo.categoriaId)
        id
    }

    /**
     * Diagrama 9.12. Llega una notificación de un banco elegido. Devuelve el gasto creado para avisarle al
     * usuario, o null si se ignoró (no elegido, pausado por el llamador, abono, código, duplicado).
     */
    suspend fun registrarDeteccion(paquete: String, texto: String): Gasto? = db.withTransaction {
        val regla = dao.regla(paquete)?.takeIf { it.activa } ?: return@withTransaction null
        val leido = AnalizadorNotificacion.analizar(texto, Patrones(regla.patronMonto, regla.patronComercio, regla.patronUltimos4))
        // Con una regla enseñada por el usuario, un monto leído sin palabras clave se toma como compra
        val r = if (leido.tipo == TipoMovimiento.DESCONOCIDO && regla.patronMonto != null && leido.montoCentavos != null) leido.copy(tipo = TipoMovimiento.COMPRA) else leido
        val ahora = ahoraLocal()
        val textoGuardado = AnalizadorNotificacion.sanitizar(texto)
        // Un gasto siempre trae monto: si el texto no tiene ni un número, no es un movimiento (avisos, promociones, "inicia sesión")
        if (r.tipo == TipoMovimiento.IGNORAR || texto.none { it.isDigit() }) return@withTransaction null
        if (r.montoCentavos == null || r.tipo == TipoMovimiento.DESCONOCIDO) {
            // §10.5: "Movimiento sin leer" con el texto para enseñarle a la app (una sola vez si el banco lo repite)
            if (dao.sinLeerDesde(paquete, textoGuardado, ahora.minusMinutes(10)) > 0) return@withTransaction null
            // 1.6: el usuario ya dijo que los avisos con esta forma no son gastos
            if (dao.estaIgnorado(paquete, AnalizadorNotificacion.plantilla(textoGuardado))) return@withTransaction null
            val g = Gasto(montoCentavos = 0, fecha = ahora, tipo = TipoMovimiento.DESCONOCIDO, medio = Medio.TARJETA, origen = OrigenGasto.NOTIFICACION,
                estado = EstadoGasto.SIN_LEER, textoOriginal = textoGuardado, paqueteApp = paquete)
            return@withTransaction g.copy(id = dao.insertarGasto(g))
        }
        val monto = r.montoCentavos
        val base = Gasto(
            montoCentavos = monto, comercio = r.comercio, fecha = ahora, tipo = r.tipo,
            medio = Medio.TARJETA, origen = OrigenGasto.NOTIFICACION, estado = EstadoGasto.PENDIENTE,
            textoOriginal = textoGuardado, paqueteApp = paquete, ultimos4 = r.ultimos4,
            metodoPagoId = r.ultimos4?.let { u -> dao.metodosLista().firstOrNull { it.ultimos4 == u }?.id },
        )
        // RN-12
        if (dao.detectadosDesde(ahora.minusMinutes(10)).any { ReglasGastos.esDuplicado(monto, r.ultimos4, ahora, it.montoCentavos, it.ultimos4, it.fecha) }) {
            dao.insertarGasto(base.copy(estado = EstadoGasto.DUPLICADO))
            return@withTransaction null
        }
        // RN-13 / RF-38: un cargo que corresponde a una suscripción o a un pago a meses
        val cobro = if (r.tipo == TipoMovimiento.RETIRO_EFECTIVO) null else {
            val ag = agendaAhora()
            ag.cobros.filter { it.estado != EstadoCobro.PAGADO }.mapNotNull { c -> ag.vista(c)?.let { c to it } }
                .firstOrNull { (c, v) -> ReglasGastos.coincide(monto, r.comercio, ahora.toLocalDate(), c.montoCentavos, v.nombre, c.fecha) }?.first
        }
        var g = base.copy(cobroId = cobro?.id, categoriaId = if (cobro == null) categoriaAprendida(r.comercio) else null)
        g = g.copy(id = dao.insertarGasto(g))
        if (regla.autoConfirmar) { confirmarGasto(g); g = g.copy(estado = EstadoGasto.CONFIRMADO) }
        g
    }

    private suspend fun agendaAhora() = Agenda(
        suscripciones = dao.suscripcionesLista(), compras = dao.comprasLista(), cobros = dao.cobrosLista(), metodos = dao.metodosLista(),
    )

    /** RF-34. Con los datos que el usuario haya corregido. Si estaba ligado a un cobro, lo marca pagado (RF-38). */
    suspend fun confirmarGasto(g: Gasto) = db.withTransaction {
        validarGasto(g)
        val actual = dao.gasto(g.id) ?: return@withTransaction
        // Solo un pendiente: un botón de una notificación vieja no revive un gasto ya descartado
        if (actual.estado != EstadoGasto.PENDIENTE) return@withTransaction
        dao.actualizarGasto(g.copy(estado = EstadoGasto.CONFIRMADO))
        g.cobroId?.let { registrarPago(it, g.montoCentavos) } ?: aprender(g.comercio, g.categoriaId)
    }

    /** 1.16: desde el aviso se puede confirmar eligiendo la categoría; también se aprende para ese comercio. */
    suspend fun confirmarGasto(id: Long, categoriaId: Long? = null) { dao.gasto(id)?.let { confirmarGasto(if (categoriaId != null) it.copy(categoriaId = categoriaId) else it) } }

    /** "No es un gasto" o borrar uno confirmado. Se puede deshacer con [restaurarGasto]. */
    suspend fun descartarGasto(id: Long): Gasto? {
        val g = dao.gasto(id) ?: return null
        dao.actualizarGasto(g.copy(estado = EstadoGasto.DESCARTADO))
        // 1.6: solo se aprende de los "sin leer"; aprender de una compra entendida ignoraría todas las compras
        ignoradoDe(g)?.let { dao.ignorar(it) }
        return g
    }

    suspend fun restaurarGasto(g: Gasto) {
        dao.actualizarGasto(g)
        ignoradoDe(g)?.let { dao.olvidarIgnorado(it) }
    }

    private fun ignoradoDe(g: Gasto): AvisoIgnorado? =
        if (g.estado == EstadoGasto.SIN_LEER && g.textoOriginal != null && g.paqueteApp != null) AvisoIgnorado(g.paqueteApp, AnalizadorNotificacion.plantilla(g.textoOriginal)) else null

    suspend fun olvidarIgnorados(paquete: String) = dao.olvidarIgnorados(paquete)

    val ignorados = dao.ignorados()

    /** RF-40: el usuario dice cuánto efectivo tiene de verdad; se guarda la diferencia. */
    suspend fun ajustarEfectivo(realCentavos: Long, motivo: String) {
        require(realCentavos in 0..Dinero.MAXIMO) { "monto" }
        val diferencia = realCentavos - agendaConGastos().efectivoReal()
        if (diferencia != 0L) dao.insertarAjuste(AjusteEfectivo(montoCentavos = diferencia, fecha = ahoraLocal(), motivo = motivo.take(MAX_NOMBRE)))
    }

    suspend fun agendaConGastos() = agendaAhora().copy(gastos = dao.gastosLista(), ajustes = dao.ajustesLista())

    /** RF-36: con lo que el usuario marcó como monto y comercio se crea la regla del banco y se relee el texto. */
    suspend fun ensenarRegla(gastoId: Long, montoEscrito: String, comercioEscrito: String?): Boolean = db.withTransaction {
        val g = dao.gasto(gastoId) ?: return@withTransaction false
        val texto = g.textoOriginal ?: return@withTransaction false
        val paquete = g.paqueteApp ?: return@withTransaction false
        val p = AnalizadorNotificacion.crearRegla(texto, montoEscrito, comercioEscrito) ?: return@withTransaction false
        val r = AnalizadorNotificacion.analizar(texto, p)
        val monto = r.montoCentavos ?: return@withTransaction false
        val regla = dao.regla(paquete) ?: return@withTransaction false
        dao.guardarRegla(regla.copy(patronMonto = p.monto, patronComercio = p.comercio, creadaPorUsuario = true))
        val tipo = if (r.tipo == TipoMovimiento.DESCONOCIDO || r.tipo == TipoMovimiento.IGNORAR) TipoMovimiento.COMPRA else r.tipo
        dao.actualizarGasto(g.copy(montoCentavos = monto, comercio = r.comercio, tipo = tipo, estado = EstadoGasto.PENDIENTE, categoriaId = categoriaAprendida(r.comercio)))
        true
    }

    /** RF-32: elegir o quitar una app de banco. Quitarla la desactiva pero conserva lo aprendido. */
    suspend fun elegirBanco(paquete: String, nombre: String, activa: Boolean) {
        val previa = dao.regla(paquete)
        dao.guardarRegla(previa?.copy(activa = activa) ?: ReglaBanco(paqueteApp = paquete, nombreBanco = nombre.take(MAX_NOMBRE), activa = activa))
    }

    suspend fun autoConfirmar(paquete: String, b: Boolean) { dao.regla(paquete)?.let { dao.guardarRegla(it.copy(autoConfirmar = b)) } }

    companion object {
        const val MAX_NOMBRE = 40
        const val MAX_PRECIOS = 90
        const val MAX_NOTAS = 500
        val FRECUENCIAS_INGRESO = setOf(Frecuencia.SEMANAL, Frecuencia.QUINCENAL, Frecuencia.MENSUAL)
    }
}
