package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import java.time.LocalDate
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

    // ---------------- ¿Cuándo te alcanza? (1.17) ----------------

    /** [meses] = 1 es de contado. [desde] = mes en que ya puedes comprarlo (null: no en los próximos 12). [terminan]: compras a meses que acaban antes. */
    data class PlanAlcance(val meses: Int, val cuota: Long, val desde: java.time.YearMonth?, val terminan: List<String>)

    private const val HORIZONTE = 12

    /**
     * Mes por mes: lo que ganas menos tus cobros (suscripciones y mensualidades, que ya terminan en su fecha)
     * menos lo que sueles gastar al día. Se deja libre un colchón del 10 % de tus ingresos.
     * Vacío si no hay ingresos anotados.
     * shortcut: no cuenta deuda de tarjeta que no esté a meses ni ingresos variables; si se piden, sumarlos a libre().
     */
    fun cuandoAlcanza(ag: Agenda, hoy: LocalDate, precio: Long, msi: Int?): List<PlanAlcance> {
        val q = ag.queda(hoy) ?: return emptyList()
        val ingreso = q.ingresos
        val colchon = ingreso / 10
        val diario = gastoDiario(ag, hoy)
        val mes0 = java.time.YearMonth.from(hoy)
        val ultimo = HORIZONTE + 24
        val cobros = ag.cobrosEntre(mes0.plusMonths(1).atDay(1), mes0.plusMonths(ultimo.toLong()).atEndOfMonth())
            .groupBy({ java.time.YearMonth.from(it.fecha) }, { it.montoCentavos })
        val libre = (0..ultimo).map { k ->
            val m = mes0.plusMonths(k.toLong())
            if (k == 0) q.queda - diario * (m.lengthOfMonth() - hoy.dayOfMonth)
            else ingreso - (cobros[m]?.sum() ?: 0) - diario * m.lengthOfMonth()
        }
        // Cuándo acaba cada compra a meses (su último pago pendiente)
        val finCompras = ag.compras.mapNotNull { c ->
            ag.cobros.filter { it.compraMesesId == c.id }.maxOfOrNull { it.fecha }?.takeIf { !it.isBefore(hoy) }?.let { c.descripcion to java.time.YearMonth.from(it) }
        }
        val planes = (listOf(1) + if (msi == null) emptyList() else (listOf(3, 6, 9, 12, 18, 24).filter { it < msi } + msi)).distinct()
        return planes.map { n ->
            val cuota = if (n == 1) precio else (precio + n - 1) / n
            val s = (0..HORIZONTE).firstOrNull { s ->
                if (n == 1) (0..s).sumOf { libre[it] - colchon } >= precio
                else (s + 1..s + n).all { libre[it] - cuota >= colchon }
            }
            val desde = s?.let { mes0.plusMonths(it.toLong()) }
            PlanAlcance(n, cuota, desde, if (desde == null || s == 0) emptyList() else finCompras.filter { it.second <= desde }.map { it.first })
        }
    }
}
