package com.tuusuario.cuentasclaras.datos.repositorio

import com.tuusuario.cuentasclaras.datos.local.PeriodoTarjeta
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import com.tuusuario.cuentasclaras.datos.local.AjusteEfectivo
import com.tuusuario.cuentasclaras.datos.local.CambioPrecio
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.ReglaBanco
import com.tuusuario.cuentasclaras.dominio.gastos.ReglasGastos
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.dominio.Calculos
import com.tuusuario.cuentasclaras.dominio.fechas.CalculadoraFechas
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Un cobro para mostrar: real (con id) o proyectado (sin id) a partir de la frecuencia. */
data class CobroVista(
    val cobroId: Long?,
    val fecha: LocalDate,
    val nombre: String,
    val montoCentavos: Long,
    val estado: EstadoCobro,
    val suscripcionId: Long?,
    val compraId: Long?,
    val metodo: String?,
    val numeroPago: Int = 0,
    val totalPagos: Int = 0,
    /** 1.16: lo cobra el banco solo. */
    val domiciliado: Boolean = false,
)

/** Pago de una tarjeta de crédito completa en su periodo vigente (1.4). */
data class PagoTarjetaVista(
    val metodoId: Long,
    val nombre: String,
    val periodo: VentanaTarjeta.Periodo,
    val estado: VentanaTarjeta.Estado,
    /** Pagos a meses de esa tarjeta que vencen en la misma fecha límite y siguen sin pagar. */
    val mesesCentavos: Long,
    /** 1.16: esas mismas mensualidades, para desplegarlas dentro del pago de la tarjeta. */
    val compras: List<CobroVista> = emptyList(),
)

data class BarraCategoria(val categoria: Categoria, val montoCentavos: Long, val porcentaje: Int)

/** Foto de todos los datos. Toda la lógica de lectura es pura para probarla sin Android. */
data class Agenda(
    val suscripciones: List<Suscripcion> = emptyList(),
    val compras: List<CompraMeses> = emptyList(),
    val cobros: List<Cobro> = emptyList(),
    val metodos: List<MetodoPago> = emptyList(),
    val categorias: List<Categoria> = emptyList(),
    val cambios: List<CambioPrecio> = emptyList(),
    val gastos: List<Gasto> = emptyList(),
    val ajustes: List<AjusteEfectivo> = emptyList(),
    val reglas: List<ReglaBanco> = emptyList(),
    val periodos: List<PeriodoTarjeta> = emptyList(),
    val ingresos: List<com.tuusuario.cuentasclaras.datos.local.Ingreso> = emptyList(),
    // 1.12
    val personas: List<com.tuusuario.cuentasclaras.datos.local.Persona> = emptyList(),
    val retos: List<com.tuusuario.cuentasclaras.datos.local.Reto> = emptyList(),
) {
    private val subPorId = suscripciones.associateBy { it.id }
    private val compraPorId = compras.associateBy { it.id }
    private val metodoPorId = metodos.associateBy { it.id }

    fun activa(s: Suscripcion) = s.estado == EstadoSuscripcion.ACTIVA || s.estado == EstadoSuscripcion.PRUEBA

    /** RN-03 / RN-14: cobros reales del rango más los que todavía no existen como renglón. */
    fun cobrosEntre(desde: LocalDate, hasta: LocalDate): List<CobroVista> {
        val reales = cobros.filter { !it.fecha.isBefore(desde) && !it.fecha.isAfter(hasta) }.mapNotNull(::vista)
        val proyectados = suscripciones.filter(::activa).flatMap { s ->
            CalculadoraFechas.proyectar(CalculadoraFechas.siguienteCobro(s.proximoCobro, s.frecuencia, s.diaAncla), s.frecuencia, s.diaAncla, hasta)
                .filter { !it.isBefore(desde) }
                .map { CobroVista(null, it, s.nombre, s.montoCentavos, EstadoCobro.PROGRAMADO, s.id, null, s.metodoPagoId?.let(metodoPorId::get)?.alias, domiciliado = s.domiciliado) }
        }
        return (reales + proyectados).sortedWith(compareBy({ it.fecha }, { it.nombre }))
    }

    fun vista(c: Cobro): CobroVista? {
        c.suscripcionId?.let { id ->
            val s = subPorId[id] ?: return null
            return CobroVista(c.id, c.fecha, s.nombre, c.montoCentavos, c.estado, s.id, null, s.metodoPagoId?.let(metodoPorId::get)?.alias, domiciliado = s.domiciliado)
        }
        val compra = c.compraMesesId?.let(compraPorId::get) ?: return null
        return CobroVista(c.id, c.fecha, compra.descripcion, c.montoCentavos, c.estado, null, compra.id, metodoPorId[compra.metodoPagoId]?.alias, c.numeroPago, compra.meses)
    }

    data class TotalMes(val totalCentavos: Long, val servicios: Int, val compras: Int, val deSuscripciones: Long, val deMeses: Long)

    fun totalDelMes(hoy: LocalDate): TotalMes {
        val lista = cobrosEntre(hoy.withDayOfMonth(1), hoy.with(TemporalAdjusters.lastDayOfMonth()))
        val subs = lista.filter { it.suscripcionId != null }
        val meses = lista.filter { it.compraId != null }
        return TotalMes(
            lista.sumOf { it.montoCentavos },
            subs.mapNotNull { it.suscripcionId }.distinct().size,
            meses.mapNotNull { it.compraId }.distinct().size,
            subs.sumOf { it.montoCentavos },
            meses.sumOf { it.montoCentavos },
        )
    }

    data class PorPagar(val total: Long, val falta: Long, val deSuscripciones: Long, val deMeses: Long, val deTarjetas: Long, val domiciliado: Long = 0)

    /**
     * 1.16: todo lo que se paga este mes: cobros (suscripciones y mensualidades) más el pago mínimo de las tarjetas
     * que vencen este mes, sin las mensualidades de esa tarjeta que ya se contaron (el mínimo las incluye).
     */
    fun porPagar(hoy: LocalDate): PorPagar {
        val t = totalDelMes(hoy)
        val cobrosMes = cobrosEntre(hoy.withDayOfMonth(1), hoy.with(TemporalAdjusters.lastDayOfMonth()))
        val mes = java.time.YearMonth.from(hoy)
        val tarjetas = diasLimiteEn(mes).flatMap { pagosTarjetaEn(mes.atDay(it), hoy) }.mapNotNull { p ->
            val minimo = metodoPorId[p.metodoId]?.pagoMinimoCentavos ?: return@mapNotNull null
            maxOf(0, minimo - p.mesesCentavos) to (p.estado != VentanaTarjeta.Estado.Pagada)
        }
        val deTarjetas = tarjetas.sumOf { it.first }
        val falta = cobrosMes.filter { it.estado != EstadoCobro.PAGADO }.sumOf { it.montoCentavos } + tarjetas.filter { it.second }.sumOf { it.first }
        return PorPagar(t.totalCentavos + deTarjetas, falta, t.deSuscripciones, t.deMeses, deTarjetas, cobrosMes.filter { it.domiciliado }.sumOf { it.montoCentavos })
    }

    /** 1.16: solo los gastos del día del mes, por categoría (Resumen los muestra aparte de los cobros). */
    fun gastosPorCategoria(hoy: LocalDate): List<BarraCategoria> {
        val inicio = hoy.withDayOfMonth(1)
        val fin = hoy.with(TemporalAdjusters.lastDayOfMonth())
        val montos = gastos.filter { esGastoDelDia(it) && !it.fecha.toLocalDate().isBefore(inicio) && !it.fecha.toLocalDate().isAfter(fin) }
            .groupBy { it.categoriaId }.mapValues { (_, l) -> l.sumOf { it.montoCentavos } }
        val sinCategoria = Categoria(0, "", "#94A3B8")
        val lista = montos.entries.sortedByDescending { it.value }.map { (id, m) -> (categorias.firstOrNull { it.id == id } ?: sinCategoria) to m }
        val pct = Calculos.porcentajes(lista.map { it.second })
        return lista.mapIndexed { i, (c, m) -> BarraCategoria(c, m, pct[i]) }
    }

    /** Próximos cobros desde hoy, más los vencidos sin confirmar (RN-04). */
    fun proximos(hoy: LocalDate, dias: Long = 31): List<CobroVista> {
        val vencidos = cobros.filter { c ->
            c.estado == EstadoCobro.VENCIDO &&
                (c.suscripcionId?.let { subPorId[it]?.let(::activa) } ?: (compraPorId[c.compraMesesId]?.estado == EstadoCompra.ACTIVA))
        }.mapNotNull(::vista)
        val siguientes = cobrosEntre(hoy, hoy.plusDays(dias)).filter { it.estado != EstadoCobro.PAGADO }
        return vencidos.sortedBy { it.fecha } + siguientes
    }

    /**
     * 1.4: la ventana de pago vigente de cada tarjeta de crédito con aviso.
     * Un periodo ya vencido que la app nunca siguió (sin renglón) cuenta como pagado: así una tarjeta recién
     * agregada no aparece "vencida" por un mes que el usuario ya pagó antes de registrarla.
     */
    fun pagosTarjeta(hoy: LocalDate): List<PagoTarjetaVista> = tarjetasConAviso().map { m ->
        vistaTarjeta(m, VentanaTarjeta.periodo(hoy, m.regla()!!), hoy)
    }

    /** Tarjetas cuya fecha límite cae en [fecha] (calendario). */
    fun pagosTarjetaEn(fecha: LocalDate, hoy: LocalDate): List<PagoTarjetaVista> = tarjetasConAviso()
        .mapNotNull { m -> VentanaTarjeta.periodoConLimite(fecha, m.regla()!!)?.let { vistaTarjeta(m, it, hoy) } }

    /** Ventana vigente de una tarjeta de crédito, tenga o no el aviso encendido (Ajustes › Tarjetas). */
    fun ventanaDe(m: MetodoPago, hoy: LocalDate): PagoTarjetaVista? {
        val regla = m.regla() ?: return null
        return vistaTarjeta(m, VentanaTarjeta.periodo(hoy, regla), hoy)
    }

    /** Días del mes en que vence el pago de alguna tarjeta con aviso (puntos del calendario). */
    fun diasLimiteEn(mes: java.time.YearMonth): Set<Int> = tarjetasConAviso().flatMap { m ->
        val regla = m.regla()!!
        (0L..2L).map { regla.limite(regla.corteDelMes(mes.atDay(1).minusMonths(it))) }
    }.filter { java.time.YearMonth.from(it) == mes }.map { it.dayOfMonth }.toSet()

    private fun tarjetasConAviso() = metodos.filter { it.avisarPago && it.regla() != null }

    private fun vistaTarjeta(m: MetodoPago, p: VentanaTarjeta.Periodo, hoy: LocalDate): PagoTarjetaVista {
        val renglon = periodos.firstOrNull { it.metodoId == m.id && it.fechaLimite == p.limite }
        val pagada = renglon?.pagada ?: hoy.isAfter(p.limite)
        val meses = cobros.filter { c ->
            c.fecha == p.limite && c.estado != EstadoCobro.PAGADO && compraPorId[c.compraMesesId]?.metodoPagoId == m.id
        }
        return PagoTarjetaVista(m.id, m.alias, p, VentanaTarjeta.estado(p, hoy, pagada), meses.sumOf { it.montoCentavos }, meses.mapNotNull(::vista))
    }

    /** RF-11. Mensual = equivalente mensual; anual = lo que se paga en 12 meses. */
    fun porCategoria(anual: Boolean): List<BarraCategoria> {
        val montos = mutableMapOf<Long, Long>()
        suscripciones.filter(::activa).forEach {
            val m = Calculos.equivalenteMensual(it.montoCentavos, it.frecuencia)
            montos.merge(it.categoriaId, if (anual) m * 12 else m, Long::plus)
        }
        compras.filter { it.estado == EstadoCompra.ACTIVA }.forEach { c ->
            val restantes = cobros.count { it.compraMesesId == c.id && it.estado != EstadoCobro.PAGADO }
            val monto = if (anual) c.pagoMensualCentavos * minOf(restantes, 12) else if (restantes > 0) c.pagoMensualCentavos else 0
            montos.merge(c.categoriaId, monto, Long::plus)
        }
        val conMonto = categorias.filter { (montos[it.id] ?: 0) > 0 }.sortedByDescending { montos[it.id] }
        val pct = Calculos.porcentajes(conMonto.map { montos[it.id]!! })
        return conMonto.mapIndexed { i, c -> BarraCategoria(c, montos[c.id]!!, pct[i]) }
    }

    data class AvisoAumento(val suscripcion: Suscripcion, val cambio: CambioPrecio, val aumento: Calculos.Aumento)

    /** RF-12: el último cambio de cada servicio activo, si fue aumento. */
    fun aumentos(): List<AvisoAumento> = cambios.groupBy { it.suscripcionId }.mapNotNull { (id, lista) ->
        val s = subPorId[id]?.takeIf(::activa) ?: return@mapNotNull null
        val ultimo = lista.maxBy { it.fecha.toEpochDay() * 1_000_000 + it.id }
        Calculos.aumento(ultimo.montoAnterior, ultimo.montoNuevo, s.frecuencia)?.let { AvisoAumento(s, ultimo, it) }
    }

    data class Ahorro(val acumulado: Long, val anual: Long, val canceladas: Int)

    /** RN-06 */
    fun ahorro(hoy: LocalDate): Ahorro {
        val canceladas = suscripciones.filter { it.estado == EstadoSuscripcion.CANCELADA }
        return Ahorro(
            canceladas.sumOf {
                val desde = CalculadoraFechas.ponerAlDia(it.proximoCobro, it.frecuencia, it.diaAncla, it.canceladaEn ?: it.proximoCobro).proximo
                Calculos.ahorroAcumulado(it.montoCentavos, it.frecuencia, it.diaAncla, desde, hoy)
            },
            canceladas.sumOf { Calculos.ahorroAnual(it.montoCentavos, it.frecuencia) },
            canceladas.size,
        )
    }

    data class EstadoCompraVista(val compra: CompraMeses, val pagados: Int, val actual: Int?, val fin: LocalDate?, val restante: Long, val metodo: String?)

    /** RF-26: tira de pagos. "Actual" es el primer pago sin pagar. */
    fun estadoCompras(): List<EstadoCompraVista> = compras.map { c ->
        val propios = cobros.filter { it.compraMesesId == c.id }.sortedBy { it.numeroPago }
        val pagados = propios.count { it.estado == EstadoCobro.PAGADO }
        EstadoCompraVista(
            c, pagados,
            propios.firstOrNull { it.estado != EstadoCobro.PAGADO }?.numeroPago,
            propios.lastOrNull()?.fecha,
            propios.filter { it.estado != EstadoCobro.PAGADO }.sumOf { it.montoCentavos },
            metodoPorId[c.metodoPagoId]?.alias,
        )
    }

    data class Liberacion(val mes: LocalDate, val montoCentavos: Long, val nombres: List<String>)

    /** RF-30: el próximo mes en que baja el pago porque termina una compra. */
    fun proximaLiberacion(): Liberacion? {
        val activas = estadoCompras().filter { it.compra.estado == EstadoCompra.ACTIVA && it.fin != null && it.actual != null }
        val mesFin = activas.minOfOrNull { it.fin!!.withDayOfMonth(1) } ?: return null
        val terminan = activas.filter { it.fin!!.withDayOfMonth(1) == mesFin }
        return Liberacion(mesFin.plusMonths(1), terminan.sumOf { it.compra.pagoMensualCentavos }, terminan.map { it.compra.descripcion })
    }

    // ---------------- 1.1: gastos y efectivo ----------------

    /** Cuenta como gasto del día: confirmado, compra o cargo, y no ligado a un cobro programado (RN-14). */
    fun esGastoDelDia(g: Gasto) = g.estado == EstadoGasto.CONFIRMADO && g.cobroId == null &&
        (g.tipo == TipoMovimiento.COMPRA || g.tipo == TipoMovimiento.CARGO_RECURRENTE)

    // ---------- 1.8: lo que te queda y límites por categoría ----------

    data class Queda(val ingresos: Long, val pagos: Long, val gastos: Long) { val queda get() = ingresos - pagos - gastos }

    /** Ingresos del mes (semanal × 52/12, quincenal × 2) menos cobros del mes y gastos del día confirmados. null si no hay ingresos. */
    fun queda(hoy: LocalDate): Queda? {
        if (ingresos.isEmpty()) return null
        return Queda(ingresos.sumOf { it.frecuencia.mensualDe(it.montoCentavos) }, totalDelMes(hoy).totalCentavos, resumenGastos(hoy).totalMes)
    }

    data class UsoLimite(val categoria: Categoria, val gastado: Long, val limite: Long) {
        val fraccion get() = gastado / limite.toFloat()
    }

    /** Por cada categoría con límite: cobros del mes de sus suscripciones y compras más sus gastos del día confirmados. */
    fun usoCategorias(hoy: LocalDate): List<UsoLimite> {
        val conLimite = categorias.filter { it.limiteCentavos != null }
        if (conLimite.isEmpty()) return emptyList()
        val porCat = gastadoPorCategoria(hoy)
        return conLimite.map { UsoLimite(it, porCat[it.id] ?: 0, it.limiteCentavos!!) }.sortedByDescending { it.fraccion }
    }

    /** Cobros del mes de suscripciones y compras más gastos del día confirmados, por categoría (null = sin categoría). */
    fun gastadoPorCategoria(hoy: LocalDate): Map<Long?, Long> {
        val inicio = hoy.withDayOfMonth(1)
        val fin = hoy.with(TemporalAdjusters.lastDayOfMonth())
        val porCat = mutableMapOf<Long?, Long>()
        cobrosEntre(inicio, fin).forEach { c ->
            val cat = c.suscripcionId?.let { subPorId[it]?.categoriaId } ?: c.compraId?.let { compraPorId[it]?.categoriaId }
            porCat.merge(cat, c.montoCentavos, Long::plus)
        }
        gastos.filter { esGastoDelDia(it) && !it.fecha.toLocalDate().isBefore(inicio) && !it.fecha.toLocalDate().isAfter(fin) }
            .forEach { porCat.merge(it.categoriaId, it.montoCentavos, Long::plus) }
        return porCat
    }

    /** 1.15: lo gastado por categoría en los últimos [meses] meses (el último es el actual). */
    data class Tendencias(val meses: List<java.time.YearMonth>, val porMes: List<Map<Long?, Long>>) {
        fun de(cat: Long?) = porMes.map { it[cat] ?: 0L }
    }

    fun tendencias(hoy: LocalDate, meses: Int = 6): Tendencias {
        val lista = (meses - 1 downTo 0).map { java.time.YearMonth.from(hoy).minusMonths(it.toLong()) }
        return Tendencias(lista, lista.map { gastadoPorCategoria(it.atDay(1)) })
    }

    data class Subida(val categoria: Categoria, val actual: Long, val promedio: Long)

    /** Categorías que este mes van arriba de 1.5 veces su promedio de los 3 meses anteriores (y al menos $500 más). */
    fun subidas(hoy: LocalDate): List<Subida> {
        val t = tendencias(hoy, 4)
        return categorias.mapNotNull { c ->
            val v = t.de(c.id)
            val promedio = v.dropLast(1).sum() / 3
            val actual = v.last()
            if (promedio > 0 && actual * 2 > promedio * 3 && actual - promedio >= 50_000) Subida(c, actual, promedio) else null
        }.sortedByDescending { it.actual - it.promedio }
    }

    /** 1.15: gastos del mes por etiqueta (#viaje en las notas). Un gasto con dos etiquetas cuenta en las dos. */
    fun porEtiqueta(hoy: LocalDate): List<Pair<String, Long>> {
        val inicio = hoy.withDayOfMonth(1)
        val porEt = mutableMapOf<String, Long>()
        gastos.filter { esGastoDelDia(it) && !it.fecha.toLocalDate().isBefore(inicio) && !it.fecha.toLocalDate().isAfter(hoy.with(TemporalAdjusters.lastDayOfMonth())) }
            .forEach { g -> com.tuusuario.cuentasclaras.dominio.Etiquetas.de(g.notas).forEach { porEt.merge(it, g.montoCentavos, Long::plus) } }
        return porEt.toList().sortedByDescending { it.second }
    }

    /** Etiquetas ya usadas, las más frecuentes primero (para sugerirlas en el editor). */
    fun etiquetasUsadas(): List<String> =
        gastos.flatMap { com.tuusuario.cuentasclaras.dominio.Etiquetas.de(it.notas) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    data class Presupuesto(val ingreso: Long, val necesidades: Long, val gustos: Long, val otros: Long) {
        /** Lo que no se gastó cuenta como ahorro; nunca negativo. */
        val ahorro get() = maxOf(0, ingreso - necesidades - gustos - otros)
    }

    /** 1.14: regla 50/30/20 con el grupo de cada categoría. Null sin ingresos o sin ninguna categoría agrupada. */
    fun presupuesto(hoy: LocalDate): Presupuesto? {
        val q = queda(hoy) ?: return null
        if (categorias.none { it.grupo != null }) return null
        val grupo = categorias.associate { it.id to it.grupo }
        var nec = 0L; var gus = 0L; var otr = 0L
        gastadoPorCategoria(hoy).forEach { (cat, m) ->
            when (cat?.let(grupo::get)) {
                com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto.NECESIDAD -> nec += m
                com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto.GUSTO -> gus += m
                else -> otr += m // sin grupo o marcado como ahorro (p. ej. inversión): resta del ahorro libre
            }
        }
        return Presupuesto(q.ingresos, nec, gus, otr)
    }

    data class ResumenGastos(val totalMes: Long, val mesAnteriorMismoDia: Long, val efectivo: Long)

    /** RF-42: total del mes, comparación al mismo día del mes anterior y efectivo (RN-15, nunca negativo). */
    fun resumenGastos(hoy: java.time.LocalDate): ResumenGastos {
        val delDia = gastos.filter(::esGastoDelDia)
        val inicio = hoy.withDayOfMonth(1)
        val anterior = inicio.minusMonths(1)
        val corteAnterior = anterior.withDayOfMonth(minOf(hoy.dayOfMonth, anterior.lengthOfMonth()))
        return ResumenGastos(
            delDia.filter { !it.fecha.toLocalDate().isBefore(inicio) && !it.fecha.toLocalDate().isAfter(hoy) }.sumOf { it.montoCentavos },
            delDia.filter { !it.fecha.toLocalDate().isBefore(anterior) && !it.fecha.toLocalDate().isAfter(corteAnterior) }.sumOf { it.montoCentavos },
            maxOf(0, efectivoReal()),
        )
    }

    /** RN-15 sin piso: sirve para saber si un gasto en efectivo dejaría la bolsa en negativo (RF-40). */
    fun efectivoReal(): Long {
        val confirmados = gastos.filter { it.estado == EstadoGasto.CONFIRMADO }
        return ReglasGastos.efectivo(
            confirmados.filter { it.tipo == TipoMovimiento.RETIRO_EFECTIVO }.sumOf { it.montoCentavos },
            confirmados.filter { it.medio == Medio.EFECTIVO && it.tipo != TipoMovimiento.RETIRO_EFECTIVO }.sumOf { it.montoCentavos },
            ajustes.sumOf { it.montoCentavos },
        )
    }

    fun pendientes(): List<Gasto> = gastos.filter { it.estado == EstadoGasto.PENDIENTE || it.estado == EstadoGasto.SIN_LEER }

    fun metodo(id: Long?): MetodoPago? = id?.let(metodoPorId::get)
    fun nombreCobro(cobroId: Long?): String? = cobros.firstOrNull { it.id == cobroId }?.let(::vista)?.nombre

    // ---------------- 1.10 ----------------

    /** Aumentos de los últimos [dias] días (tarjeta de Inicio y aviso). */
    fun aumentosRecientes(hoy: LocalDate, dias: Long = 30): List<AvisoAumento> =
        aumentos().filter { !it.cambio.fecha.isBefore(hoy.minusDays(dias)) }

    data class Cierre(val pagos: Long, val gastos: Long, val pagosAnterior: Long, val gastosAnterior: Long) {
        val total get() = pagos + gastos
        val totalAnterior get() = pagosAnterior + gastosAnterior
    }

    /** Cierre de [mes] contra el mes anterior: cobros del mes completo y gastos del día confirmados. */
    fun cierre(mes: java.time.YearMonth): Cierre {
        fun pagos(m: java.time.YearMonth) = cobrosEntre(m.atDay(1), m.atEndOfMonth()).sumOf { it.montoCentavos }
        fun gastosDe(m: java.time.YearMonth) = gastos.filter { esGastoDelDia(it) && java.time.YearMonth.from(it.fecha) == m }.sumOf { it.montoCentavos }
        val antes = mes.minusMonths(1)
        return Cierre(pagos(mes), gastosDe(mes), pagos(antes), gastosDe(antes))
    }

    data class Repetidas(val tipo: TipoServicio, val suscripciones: List<Suscripcion>, val mensual: Long)

    /** Dos o más servicios activos del mismo tipo (dos de streaming, dos de música…). Solo informa. */
    fun repetidas(): List<Repetidas> = suscripciones.filter(::activa)
        .groupBy { TipoServicio.de(it.nombre) }
        .filterKeys { it != null }
        .filterValues { it.size >= 2 }
        .map { (t, l) -> Repetidas(t!!, l.sortedBy { it.nombre }, l.sumOf { Calculos.equivalenteMensual(it.montoCentavos, it.frecuencia) }) }
        .sortedByDescending { it.mensual }

    /** Pagos anuales y semestrales de los próximos [meses] meses (predial, tenencia, seguros…). */
    fun pagosGrandes(hoy: LocalDate, meses: Long = 6): List<CobroVista> {
        val largos = suscripciones.filter { it.frecuencia == com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.ANUAL || it.frecuencia == com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.SEMESTRAL }.map { it.id }.toSet()
        return cobrosEntre(hoy, hoy.plusMonths(meses)).filter { it.suscripcionId in largos && it.estado != EstadoCobro.PAGADO }
    }

    // ---------------- 1.11 ----------------

    data class Alcance(val proximoPago: LocalDate, val dias: Long, val cobrosAntes: Long, val queda: Long) {
        /** Lo que queda del mes repartido entre los días que faltan para el siguiente ingreso; 0 si ya no queda. */
        val porDia get() = maxOf(0, queda) / maxOf(1, dias)
    }

    /**
     * "¿Me alcanza a la quincena?": de lo que llegó en el último pago, cuánto queda para llegar al siguiente.
     * Solo con ingresos que tienen fecha de pago.
     */
    fun alcance(hoy: LocalDate): Alcance? {
        val conFecha = ingresos.filter { it.proximoPago != null }.map { it to siguientePago(it.proximoPago!!, it.frecuencia, hoy) }
        if (conFecha.isEmpty()) return null
        val (primero, siguiente) = conFecha.minBy { it.second }
        val anterior = anteriorPago(siguiente, primero.frecuencia)
        val recibido = conFecha.filter { (i, sig) -> !anteriorPago(sig, i.frecuencia).isBefore(anterior) }.sumOf { it.first.montoCentavos }
        val cobros = cobrosEntre(anterior, siguiente.minusDays(1))
        val gastado = gastos.filter { esGastoDelDia(it) && it.fecha.toLocalDate() in anterior..hoy }.sumOf { it.montoCentavos }
        val pendientes = cobros.filter { it.estado != EstadoCobro.PAGADO && !it.fecha.isBefore(hoy) }.sumOf { it.montoCentavos }
        return Alcance(siguiente, java.time.temporal.ChronoUnit.DAYS.between(hoy, siguiente), pendientes, recibido - cobros.sumOf { it.montoCentavos } - gastado)
    }

    // ---------------- 1.12 ----------------

    fun gastadoEnCategoria(categoriaId: Long, desde: LocalDate, hasta: LocalDate) =
        gastos.filter { esGastoDelDia(it) && it.categoriaId == categoriaId && it.fecha.toLocalDate() in desde..hasta }.sumOf { it.montoCentavos }

    data class PorPersona(val persona: com.tuusuario.cuentasclaras.datos.local.Persona?, val montoCentavos: Long)

    /** Cobros y gastos del mes por persona; null = sin asignar. Vacío si no hay personas. */
    fun porPersona(hoy: LocalDate): List<PorPersona> {
        if (personas.isEmpty()) return emptyList()
        val mes = java.time.YearMonth.from(hoy)
        val montos = mutableMapOf<Long?, Long>()
        cobrosEntre(mes.atDay(1), mes.atEndOfMonth()).forEach { c ->
            val p = c.suscripcionId?.let { subPorId[it]?.personaId } ?: c.compraId?.let { compraPorId[it]?.personaId }
            montos.merge(p, c.montoCentavos, Long::plus)
        }
        gastos.filter { esGastoDelDia(it) && java.time.YearMonth.from(it.fecha) == mes }.forEach { montos.merge(it.personaId, it.montoCentavos, Long::plus) }
        val porId = personas.associateBy { it.id }
        return montos.filter { it.value > 0 }.map { (id, m) -> PorPersona(id?.let(porId::get), m) }.sortedWith(compareBy({ it.persona == null }, { -it.montoCentavos }))
    }

    data class AvanceReto(val reto: com.tuusuario.cuentasclaras.datos.local.Reto, val transcurridos: Int, val cumplidos: Int, val gastado: Long) {
        val terminado get() = transcurridos >= reto.dias
        /** Lo que normalmente habría gastado menos lo que sí gastó; nunca negativo. */
        val ahorrado get() = maxOf(0, reto.promedioDiarioCentavos * transcurridos - gastado)
    }

    fun avanceReto(r: com.tuusuario.cuentasclaras.datos.local.Reto, hoy: LocalDate): AvanceReto {
        val fin = r.inicio.plusDays(r.dias - 1L)
        val ultimo = if (hoy.isBefore(fin)) hoy else fin
        val transcurridos = if (ultimo.isBefore(r.inicio)) 0 else (java.time.temporal.ChronoUnit.DAYS.between(r.inicio, ultimo) + 1).toInt()
        val delReto = gastos.filter { esGastoDelDia(it) && it.categoriaId == r.categoriaId && it.fecha.toLocalDate() in r.inicio..ultimo }
        val diasConGasto = delReto.map { it.fecha.toLocalDate() }.toSet().size
        return AvanceReto(r, transcurridos, transcurridos - diasConGasto, delReto.sumOf { it.montoCentavos })
    }

    /** Garantías que vencen justo en 30 o en 7 días (para avisar una vez en cada caso). */
    fun garantiasPorVencer(hoy: LocalDate) = gastos.filter { g -> g.garantiaHasta != null && (g.garantiaHasta == hoy.plusDays(30) || g.garantiaHasta == hoy.plusDays(7)) }

    companion object {
        /** 1.16: las mensualidades que ya van dentro del pago de su tarjeta no se repiten sueltas. */
        fun proximosSinMesesDeTarjeta(proximos: List<CobroVista>, tarjetas: List<PagoTarjetaVista>): List<CobroVista> {
            val adentro = tarjetas.flatMap { t -> t.compras.mapNotNull { it.cobroId } }.toSet()
            return proximos.filter { it.cobroId == null || it.cobroId !in adentro }
        }

        /** 1.16: las categorías que más usas en gastos confirmados; si hay pocas, las del día de fábrica. */
        fun categoriasFrecuentes(gastos: List<Gasto>, categorias: List<Categoria>): List<Long> {
            val usadas = gastos.filter { it.estado == EstadoGasto.CONFIRMADO && it.categoriaId != null }
                .groupingBy { it.categoriaId!! }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
            val deFabrica = com.tuusuario.cuentasclaras.datos.local.BaseDatos.CATEGORIAS_DIARIAS.mapNotNull { (n, _) -> categorias.firstOrNull { it.nombre == n }?.id }
            return (usadas + deFabrica).distinct()
        }

        /** La fecha guardada se queda vieja: se avanza por la frecuencia del ingreso hasta hoy o después. */
        fun siguientePago(f: LocalDate, frecuencia: com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia, hoy: LocalDate): LocalDate {
            var d = f
            var vueltas = 0
            // Estrictamente después de hoy: el día de pago el dinero ya llegó
            while (!d.isAfter(hoy) && vueltas++ < 2_000) d = when (frecuencia) {
                com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.SEMANAL -> d.plusWeeks(1)
                // Quincena mexicana: del 15 al último del mes y del último al 15 del siguiente
                com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.QUINCENAL -> if (d.dayOfMonth < 15) d.withDayOfMonth(15) else if (d.dayOfMonth < d.lengthOfMonth()) d.with(TemporalAdjusters.lastDayOfMonth()) else d.plusMonths(1).withDayOfMonth(15)
                else -> d.plusMonths(1)
            }
            return d
        }

        fun anteriorPago(d: LocalDate, frecuencia: com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia): LocalDate = when (frecuencia) {
            com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.SEMANAL -> d.minusWeeks(1)
            com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.QUINCENAL -> if (d.dayOfMonth <= 15) d.minusMonths(1).with(TemporalAdjusters.lastDayOfMonth()) else d.withDayOfMonth(15)
            else -> d.minusMonths(1)
        }

        /** Cuánto apartar por quincena para llegar a la meta en su fecha; null sin fecha o ya cumplida. */
        fun cuotaQuincenal(m: com.tuusuario.cuentasclaras.datos.local.Meta, hoy: LocalDate): Long? {
            val falta = m.objetivoCentavos - m.ahorradoCentavos
            val limite = m.fechaLimite ?: return null
            if (falta <= 0) return null
            val quincenas = maxOf(1L, (java.time.temporal.ChronoUnit.DAYS.between(hoy, limite) + 14) / 15)
            return (falta + quincenas - 1) / quincenas
        }
    }
}

/** 1.10: tipos de servicio para detectar suscripciones repetidas, por nombre conocido. */
enum class TipoServicio(private val claves: List<String>) {
    MUSICA(listOf("spotify", "applemusic", "youtubemusic", "deezer", "amazonmusic", "tidal", "soundcloud")),
    STREAMING(listOf("netflix", "disney", "hbo", "max", "primevideo", "amazonprime", "prime", "vix", "paramount", "appletv", "starplus", "crunchyroll", "mubi", "pluto", "youtubepremium", "clarovideo", "blim")),
    NUBE(listOf("icloud", "googleone", "dropbox", "onedrive")),
    VIDEOJUEGOS(listOf("xbox", "gamepass", "playstation", "psplus", "nintendo")),
    ;

    companion object {
        fun normalizar(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").lowercase().replace(Regex("[^a-z0-9]"), "")

        fun de(nombre: String): TipoServicio? {
            val n = normalizar(nombre)
            // Las claves cortas ("max", "vix") solo cuentan al inicio, para no confundir "Telmax" con Max
            return entries.firstOrNull { t -> t.claves.any { if (it.length <= 3) n.startsWith(it) else n.contains(it) } }
        }
    }
}
