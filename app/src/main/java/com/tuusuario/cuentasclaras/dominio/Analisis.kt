package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 1.13: análisis sobre los datos del usuario. Todo puro y sin salir del teléfono. */
object Analisis {

    // ---------------- Pronóstico ----------------

    data class Dia(val fecha: LocalDate, val saldo: Long, val ingreso: Boolean)

    data class Pronostico(val dias: List<Dia>, val gastoDiario: Long) {
        val minimo get() = dias.minBy { it.saldo }
        val primerNegativo get() = dias.firstOrNull { it.saldo < 0 }
    }

    /** Gasto del día promedio de los últimos 60 días (sin contar hoy). */
    fun gastoDiario(ag: Agenda, hoy: LocalDate): Long =
        ag.gastos.filter { ag.esGastoDelDia(it) && it.fecha.toLocalDate() in hoy.minusDays(60)..hoy.minusDays(1) }.sumOf { it.montoCentavos } / 60

    /**
     * Saldo día por día: parte de lo que queda del último pago, suma cada día de pago,
     * resta los cobros pendientes y el gasto diario promedio. [extra]: cargos hipotéticos (¿puedo comprarlo?).
     * Null si ningún ingreso tiene fecha de pago.
     */
    fun pronostico(ag: Agenda, hoy: LocalDate, dias: Int = 90, extra: List<Pair<LocalDate, Long>> = emptyList()): Pronostico? {
        val al = ag.alcance(hoy) ?: return null
        val fin = hoy.plusDays(dias - 1L)
        // alcance ya restó los cobros pendientes hasta el siguiente pago; se devuelven para restarlos en su día
        var saldo = al.queda + al.cobrosAntes
        val cobros = ag.cobrosEntre(hoy, fin).filter { it.estado != EstadoCobro.PAGADO }.groupBy({ it.fecha }, { it.montoCentavos })
        val ingresos = mutableMapOf<LocalDate, Long>()
        ag.ingresos.filter { it.proximoPago != null }.forEach { i ->
            var d = Agenda.siguientePago(i.proximoPago!!, i.frecuencia, hoy)
            var vueltas = 0
            while (!d.isAfter(fin) && vueltas++ < 400) { ingresos.merge(d, i.montoCentavos, Long::plus); d = Agenda.siguientePago(d, i.frecuencia, d) }
        }
        val extras = extra.groupBy({ it.first }, { it.second })
        val diario = gastoDiario(ag, hoy)
        val lista = (0 until dias).map { k ->
            val d = hoy.plusDays(k.toLong())
            saldo += ingresos[d] ?: 0
            saldo -= cobros[d]?.sum() ?: 0
            saldo -= extras[d]?.sum() ?: 0
            if (k > 0) saldo -= diario
            Dia(d, saldo, d in ingresos)
        }
        return Pronostico(lista, diario)
    }

    /** ¿Puedo comprarlo?: contado hoy, o N mensualidades a partir del mes siguiente (el sobrante de centavos va en la primera). */
    fun cargosCompra(precio: Long, meses: Int, hoy: LocalDate): List<Pair<LocalDate, Long>> {
        if (meses <= 1) return listOf(hoy to precio)
        val base = precio / meses
        return (1..meses).map { k -> hoy.plusMonths(k.toLong()) to if (k == 1) base + precio % meses else base }
    }

    // ---------------- Gastos raros ----------------

    enum class TipoRaro { ATIPICO, DOBLE }
    data class GastoRaro(val gasto: Gasto, val tipo: TipoRaro, val normalCentavos: Long)

    private fun clave(g: Gasto) = g.comercio?.let(TipoServicio::normalizar)?.takeIf { it.length >= 3 }
    private fun mediana(l: List<Long>) = l.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }

    /** Gastos de los últimos 7 días que se salen de lo normal: 3× la mediana del comercio (o de la categoría) o posible doble cobro. */
    fun raros(ag: Agenda, hoy: LocalDate): List<GastoRaro> {
        val validos = ag.gastos.filter(ag::esGastoDelDia)
        val recientes = validos.filter { it.fecha.toLocalDate() in hoy.minusDays(6)..hoy }
        return recientes.mapNotNull { g ->
            val k = clave(g)
            // Mismo comercio y monto con menos de 10 minutos: se reporta solo el segundo
            val doble = k != null && validos.any { o ->
                o.id != g.id && o.montoCentavos == g.montoCentavos && clave(o) == k && Math.abs(ChronoUnit.MINUTES.between(o.fecha, g.fecha)) <= 10 &&
                    (o.fecha.isBefore(g.fecha) || (o.fecha == g.fecha && o.id < g.id))
            }
            if (doble) return@mapNotNull GastoRaro(g, TipoRaro.DOBLE, g.montoCentavos)
            if (g.montoCentavos < 10_000) return@mapNotNull null // menos de $100 no vale la alarma
            val antes = validos.filter { it.fecha.isBefore(g.fecha) && it.fecha.toLocalDate().isAfter(g.fecha.toLocalDate().minusDays(180)) }
            val delComercio = antes.filter { k != null && clave(it) == k }.map { it.montoCentavos }
            if (delComercio.size >= 3) {
                val m = mediana(delComercio)
                return@mapNotNull if (g.montoCentavos > m * 3) GastoRaro(g, TipoRaro.ATIPICO, m) else null
            }
            val deCategoria = antes.filter { g.categoriaId != null && it.categoriaId == g.categoriaId }.map { it.montoCentavos }
            if (deCategoria.size >= 5 && g.montoCentavos >= 50_000) {
                val m = mediana(deCategoria)
                if (g.montoCentavos > m * 3) return@mapNotNull GastoRaro(g, TipoRaro.ATIPICO, m)
            }
            null
        }.sortedByDescending { it.gasto.fecha }
    }

    // ---------------- Detectar suscripciones ----------------

    data class PosibleSuscripcion(val clave: String, val nombre: String, val montoCentavos: Long, val frecuencia: Frecuencia, val veces: Int)

    /** Comercios que se cobran cada mes (26-35 días) o cada semana (6-8 días) con montos parecidos y que aún no son suscripción. */
    fun posiblesSuscripciones(ag: Agenda, hoy: LocalDate): List<PosibleSuscripcion> {
        val conocidas = ag.suscripciones.filter(ag::activa).map { TipoServicio.normalizar(it.nombre) }.filter { it.length >= 3 }
        return ag.gastos.filter { ag.esGastoDelDia(it) && clave(it) != null }.groupBy { clave(it)!! }
            .filterKeys { k -> conocidas.none { it.contains(k) || k.contains(it) } }
            .mapNotNull { (k, lista) ->
                val ultimos = lista.sortedBy { it.fecha }.takeLast(6)
                if (ultimos.size < 3) return@mapNotNull null
                val saltos = ultimos.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.fecha.toLocalDate(), b.fecha.toLocalDate()) }
                val frecuencia = when {
                    saltos.all { it in 26..35 } -> Frecuencia.MENSUAL
                    saltos.all { it in 6..8 } -> Frecuencia.SEMANAL
                    else -> return@mapNotNull null
                }
                val montos = ultimos.map { it.montoCentavos }
                if (montos.max() * 100 > montos.min() * 110) return@mapNotNull null
                val ultimo = ultimos.last()
                val vigencia = if (frecuencia == Frecuencia.MENSUAL) 45L else 14L
                if (ultimo.fecha.toLocalDate().isBefore(hoy.minusDays(vigencia))) return@mapNotNull null
                PosibleSuscripcion(k, ultimo.comercio!!.trim(), ultimo.montoCentavos, frecuencia, ultimos.size)
            }.sortedByDescending { it.montoCentavos }
    }

    // ---------------- ¿Cuándo te alcanza? (1.17, en cadena y con tarjetas desde 1.18) ----------------

    /** [meses] = 1 es de contado. [desde] = mes en que ya puedes comprarlo (null: no en los próximos 12). [terminan]: compras a meses que acaban antes. */
    data class PlanAlcance(val meses: Int, val cuota: Long, val desde: YearMonth?, val terminan: List<String>)

    private const val HORIZONTE = 12
    private const val ULTIMO = HORIZONTE + 24

    /** Dinero libre de cada mes (índice 0 = este mes) antes del colchón. */
    private class Base(val mes0: YearMonth, val libre: List<Long>, val colchon: Long, val finCompras: List<Pair<String, YearMonth>>)

    /**
     * Mes por mes: lo que ganas menos tus cobros (suscripciones y mensualidades, que ya terminan en su fecha),
     * menos el pago mínimo de tus tarjetas con saldo (sin sus mensualidades, que ya se contaron) hasta que se terminan de pagar,
     * menos lo que sueles gastar al día. Se deja libre un colchón del 10 % de tus ingresos. null si no hay ingresos.
     * shortcut: no cuenta ingresos variables; si se piden, sumarlos aquí.
     */
    private fun base(ag: Agenda, hoy: LocalDate): Base? {
        val q = ag.queda(hoy) ?: return null
        val ingreso = q.ingresos
        val diario = gastoDiario(ag, hoy)
        val mes0 = YearMonth.from(hoy)
        val cobros = ag.cobrosEntre(mes0.plusMonths(1).atDay(1), mes0.plusMonths(ULTIMO.toLong()).atEndOfMonth())
            .groupBy({ YearMonth.from(it.fecha) }, { it.montoCentavos })
        val tarjetas = reservaTarjetas(ag, mes0)
        val libre = (0..ULTIMO).map { k ->
            val m = mes0.plusMonths(k.toLong())
            val base = if (k == 0) q.queda - diario * (m.lengthOfMonth() - hoy.dayOfMonth)
            else ingreso - (cobros[m]?.sum() ?: 0) - diario * m.lengthOfMonth()
            base - (tarjetas[k] ?: 0)
        }
        return Base(mes0, libre, ingreso / 10, finDeCompras(ag, hoy).map { it.first.descripcion to it.second })
    }

    /** Último mes con pago pendiente de cada compra a meses. */
    private fun finDeCompras(ag: Agenda, hoy: LocalDate) = ag.compras.mapNotNull { c ->
        ag.cobros.filter { it.compraMesesId == c.id }.maxOfOrNull { it.fecha }?.takeIf { !it.isBefore(hoy) }?.let { c to YearMonth.from(it) }
    }

    /** 1.18: por tarjeta con saldo y mínimo, el mínimo menos sus mensualidades de cada mes, mientras dure la deuda. */
    private fun reservaTarjetas(ag: Agenda, mes0: YearMonth): Map<Int, Long> {
        val r = mutableMapOf<Int, Long>()
        val compraTarjeta = ag.compras.associate { it.id to it.metodoPagoId }
        ag.metodos.filter { (it.saldoCentavos ?: 0) > 0 && (it.pagoMinimoCentavos ?: 0) > 0 }.forEach { t ->
            val minimo = t.pagoMinimoCentavos!!
            val meses = when (val res = PlanDeudas.simular(listOf(PlanDeudas.Deuda(t.id, t.alias, t.saldoCentavos!!, t.tasaAnual ?: 0, minimo)), minimo, PlanDeudas.Estrategia.AVALANCHA)) {
                is PlanDeudas.Resultado.Termina -> res.meses
                else -> ULTIMO + 1
            }
            val mensualidades = ag.cobros.filter { compraTarjeta[it.compraMesesId] == t.id }.groupBy({ YearMonth.from(it.fecha) }, { it.montoCentavos })
            (0 until minOf(meses, ULTIMO + 1)).forEach { k ->
                val m = mes0.plusMonths(k.toLong())
                r[k] = (r[k] ?: 0) + maxOf(0, minimo - (mensualidades[m]?.sum() ?: 0))
            }
        }
        return r
    }

    private fun planesDe(b: Base, precio: Long, msi: Int?, comprometido: Map<Int, Long>): List<PlanAlcance> {
        val libre = b.libre.mapIndexed { k, v -> v - (comprometido[k] ?: 0) }
        val planes = (listOf(1) + if (msi == null) emptyList() else (listOf(3, 6, 9, 12, 18, 24).filter { it < msi } + msi)).distinct()
        return planes.map { n ->
            val cuota = if (n == 1) precio else (precio + n - 1) / n
            val s = (0..HORIZONTE).firstOrNull { s ->
                if (n == 1) (0..s).sumOf { libre[it] - b.colchon } >= precio
                else (s + 1..s + n).all { libre[it] - cuota >= b.colchon }
            }
            val desde = s?.let { b.mes0.plusMonths(it.toLong()) }
            PlanAlcance(n, cuota, desde, if (desde == null || s == 0) emptyList() else b.finCompras.filter { it.second <= desde }.map { it.first })
        }
    }

    /** Vacío si no hay ingresos anotados. */
    fun cuandoAlcanza(ag: Agenda, hoy: LocalDate, precio: Long, msi: Int?): List<PlanAlcance> =
        base(ag, hoy)?.let { planesDe(it, precio, msi, emptyMap()) }.orEmpty()

    /** El mejor plan: el que alcanza antes; a igual mes, menos mensualidades. */
    fun mejor(planes: List<PlanAlcance>) = planes.filter { it.desde != null }.minWithOrNull(compareBy({ it.desde }, { it.meses }))

    /**
     * 1.18: en orden de prioridad. Cada deseo "compra" su mejor plan y eso ya no está libre para los siguientes:
     * las mensualidades ocupan sus meses; de contado se usa lo ahorrado de los meses anteriores.
     * Devuelve los planes de cada deseo (por id), calculados después de los de arriba.
     */
    /** Lo que muestra "Quiero comprar": en orden (cascada) o cada uno solo. */
    fun planesDeseos(ag: Agenda, hoy: LocalDate, pendientes: List<com.tuusuario.cuentasclaras.datos.local.Deseo>, enOrden: Boolean): Map<Long, List<PlanAlcance>> =
        if (enOrden) enCadena(ag, hoy, pendientes)
        else pendientes.filter { it.precioCentavos != null }.associate { it.id to cuandoAlcanza(ag, hoy, it.precioCentavos!!, it.msi) }

    fun enCadena(ag: Agenda, hoy: LocalDate, deseos: List<com.tuusuario.cuentasclaras.datos.local.Deseo>): Map<Long, List<PlanAlcance>> {
        val b = base(ag, hoy) ?: return emptyMap()
        val comprometido = mutableMapOf<Int, Long>()
        return deseos.filter { it.precioCentavos != null }.associate { d ->
            val planes = planesDe(b, d.precioCentavos!!, d.msi, comprometido)
            mejor(planes)?.let { p ->
                val s = (p.desde!!.year - b.mes0.year) * 12 + p.desde.monthValue - b.mes0.monthValue
                if (p.meses == 1) {
                    var falta = d.precioCentavos
                    for (k in 0..s) {
                        val toma = minOf(falta, maxOf(0, b.libre[k] - b.colchon - (comprometido[k] ?: 0)))
                        comprometido[k] = (comprometido[k] ?: 0) + toma; falta -= toma
                    }
                } else (s + 1..s + p.meses).forEach { comprometido[it] = (comprometido[it] ?: 0) + p.cuota }
            }
            d.id to planes
        }
    }

    // ---------------- Cuándo se libera (1.18) ----------------

    /** En [mes] dejas de pagar [liberado] al mes porque terminan [terminan]; [acumulado] = todo lo liberado hasta ese mes. */
    data class Liberacion(val mes: YearMonth, val liberado: Long, val terminan: List<String>, val acumulado: Long)

    fun liberacion(ag: Agenda, hoy: LocalDate, meses: Int = 24): List<Liberacion> {
        val limite = YearMonth.from(hoy).plusMonths(meses.toLong())
        val fines = ag.compras.mapNotNull { c ->
            val ultimo = ag.cobros.filter { it.compraMesesId == c.id }.maxByOrNull { it.fecha }?.takeIf { !it.fecha.isBefore(hoy) } ?: return@mapNotNull null
            Triple(YearMonth.from(ultimo.fecha).plusMonths(1), ultimo.montoCentavos, c.descripcion)
        }.filter { it.first <= limite }
        var acumulado = 0L
        return fines.groupBy { it.first }.toSortedMap().map { (mes, l) ->
            val liberado = l.sumOf { it.second }; acumulado += liberado
            Liberacion(mes, liberado, l.map { it.third }, acumulado)
        }
    }

    // ---------------- ¿MSI o contado? (1.18) ----------------

    /** [porMsi] > 0: conviene a meses por esa cantidad (lo que rinde tu dinero guardado); < 0: conviene de contado. */
    data class MsiVsContado(val contado: Long, val valorHoyMsi: Long, val porMsi: Long)

    /**
     * Compara pagar [precio] a [meses] sin intereses contra pagar de contado con [descuentoPct] de descuento.
     * Las mensualidades valen menos hoy porque mientras tanto tu dinero rinde ([rendimientoAnual]).
     * shortcut: tasa fija del 7 % anual (parecida a un ahorro en CETES); permitir cambiarla si se pide.
     */
    fun msiVsContado(precio: Long, descuentoPct: Int, meses: Int, rendimientoAnual: Double = 0.07): MsiVsContado {
        val contado = precio * (100 - descuentoPct) / 100
        val i = rendimientoAnual / 12
        val cuota = precio.toDouble() / meses
        val vp = (1..meses).sumOf { k -> cuota / Math.pow(1 + i, k.toDouble()) }
        return MsiVsContado(contado, Math.round(vp), contado - Math.round(vp))
    }

    // ---------------- Liquidar antes (1.18) ----------------

    /** Pagas [pagoHoy] y te ahorras [ahorro]; desde [libera] ya no pagas [mensualidad]. */
    data class Liquidacion(val pagoHoy: Long, val ahorro: Long, val mensualidad: Long, val libera: YearMonth?)

    fun liquidarAntes(c: com.tuusuario.cuentasclaras.datos.local.CompraMeses, cobros: List<com.tuusuario.cuentasclaras.datos.local.Cobro>, hoy: LocalDate): Liquidacion {
        val pendientes = cobros.filter { it.compraMesesId == c.id && it.estado != com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro.PAGADO && !it.fecha.isBefore(hoy) }.sortedBy { it.fecha }
        val restante = pendientes.sumOf { it.montoCentavos }
        val mensualidad = pendientes.firstOrNull()?.montoCentavos ?: 0
        val libera = pendientes.firstOrNull()?.let { YearMonth.from(it.fecha) }
        if (!c.conIntereses || pendientes.isEmpty()) return Liquidacion(restante, 0, mensualidad, libera)
        // Con intereses: la tasa mensual sale de total = cuota × (1 − (1+r)^−n) / r; lo que debes hoy es el valor de los pagos que faltan
        val r = tasaMensual(c.totalCentavos.toDouble(), c.pagoMensualCentavos.toDouble(), c.meses)
        val k = pendientes.size
        val saldo = if (r <= 0.0) restante else Math.round(c.pagoMensualCentavos * (1 - Math.pow(1 + r, -k.toDouble())) / r)
        return Liquidacion(minOf(saldo, restante), maxOf(0, restante - saldo), mensualidad, libera)
    }

    /** Bisección: la tasa mensual con la que [cuota] × n paga [principal]. 0 si no hay intereses. */
    fun tasaMensual(principal: Double, cuota: Double, n: Int): Double {
        if (cuota * n <= principal) return 0.0
        fun valor(r: Double) = cuota * (1 - Math.pow(1 + r, -n.toDouble())) / r
        var lo = 1e-9; var hi = 1.0
        repeat(100) { val mid = (lo + hi) / 2; if (valor(mid) > principal) lo = mid else hi = mid }
        return (lo + hi) / 2
    }
}
