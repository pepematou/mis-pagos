package com.tuusuario.cuentasclaras.avisos

import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import java.time.DayOfWeek
import java.time.LocalDate

/** Diagrama 9.6: un solo trabajo diario (RNF-05). */
@HiltWorker
class RevisorDiarioWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val notificador: Notificador,
    private val revisorDeseos: com.tuusuario.cuentasclaras.deseos.RevisorDeseos,
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        repo.revisar()
        val hoy = repo.hoy()
        val ajustes = prefs.actual()
        val ag = repo.agenda.first()
        val subsPorId = ag.suscripciones.associateBy { it.id }
        val pruebas = ag.suscripciones.filter { it.estado == EstadoSuscripcion.PRUEBA }.map { it.id }.toSet()

        // Se avisa todo lo que ya llegó a su fecha de aviso y no se ha avisado; así un día perdido no pierde avisos.
        val porAvisar = repo.programadosDesde(hoy).filter { c ->
            val dias = c.suscripcionId?.let { sid ->
                val s = subsPorId[sid] ?: return@filter false
                if (s.estado == EstadoSuscripcion.PRUEBA) maxOf(s.diasAviso, 2) else s.diasAviso // RF-15: 2 días antes por defecto
            } ?: ajustes.diasAvisoMeses
            !c.fecha.minusDays(dias.toLong()).isAfter(hoy)
        }
        // RN-07: el aviso de un día reemplaza al anterior del mismo día, así que incluye también los ya avisados de esa fecha
        val nuevos = porAvisar.mapNotNull(ag::vista)
        val yaAvisados = ag.cobros.filter { it.estado == EstadoCobro.AVISADO && !it.fecha.isBefore(hoy) }.mapNotNull(ag::vista)
        val subs = nuevos.filter { it.suscripcionId != null }
        subs.map { it.fecha }.distinct().forEach { f ->
            notificador.avisarCobros(f, subs.filter { it.fecha == f } + yaAvisados.filter { it.suscripcionId != null && it.fecha == f }, hoy, pruebas)
        }
        // 1.4: fecha límite de cada tarjeta. Si ese día también vencen meses de la tarjeta, este aviso los incluye
        // y reemplaza al aviso de meses (RF-27) para no mandar dos.
        val tarjetasAvisadas = mutableSetOf<Pair<LocalDate, String>>()
        val periodos = ag.periodos.associateBy { it.metodoId to it.fechaLimite }
        ag.pagosTarjeta(hoy).forEach { t ->
            val renglon = periodos[t.metodoId to t.periodo.limite]
            when {
                t.estado == VentanaTarjeta.Estado.UltimoDia && renglon?.avisadoDia != true -> {
                    notificador.avisarTarjeta(t, hoy, ultimoDia = true)
                    repo.marcarAvisoTarjeta(t.metodoId, t.periodo.limite, previo = true, dia = true)
                    tarjetasAvisadas += t.periodo.limite to t.nombre
                }
                t.estado is VentanaTarjeta.Estado.PorPagar && renglon?.avisadoPrevio != true &&
                    !t.periodo.limite.minusDays(ajustes.diasAvisoMeses.toLong()).isAfter(hoy) -> {
                    notificador.avisarTarjeta(t, hoy, ultimoDia = false)
                    repo.marcarAvisoTarjeta(t.metodoId, t.periodo.limite, previo = true)
                    tarjetasAvisadas += t.periodo.limite to t.nombre
                }
                // Se registra el periodo aunque no toque avisar, para poder marcarlo vencido si se pasa la fecha
                renglon == null && t.estado !is VentanaTarjeta.Estado.Pagada -> repo.marcarAvisoTarjeta(t.metodoId, t.periodo.limite)
            }
        }

        val meses = nuevos.filter { it.compraId != null && (it.fecha to it.metodo.orEmpty()) !in tarjetasAvisadas }
        meses.map { it.fecha to it.metodo.orEmpty() }.distinct().forEach { k ->
            val grupo = (meses + yaAvisados.filter { it.compraId != null }).filter { it.fecha == k.first && it.metodo.orEmpty() == k.second }
            notificador.avisarMeses(k.first, k.second, grupo, hoy)
        }
        repo.marcarAvisados(porAvisar.map { it.id })
        // 1.18: Buen Fin / Hot Sale
        runCatching { revisorDeseos.avisarTemporada() }

        if (hoy.dayOfWeek == DayOfWeek.MONDAY && ajustes.resumenSemanal && prefs.marcarResumen(hoy.toEpochDay())) {
            notificador.resumenSemanal(ag.cobrosEntre(hoy, hoy.plusDays(6)))
        }
        // 1.10: cierre del mes (último día) y aumentos de precio todavía no avisados
        if (ajustes.cierreMes && hoy == hoy.with(java.time.temporal.TemporalAdjusters.lastDayOfMonth()) && prefs.marcarCierre(hoy.toEpochDay())) {
            notificador.cierreMes(java.time.YearMonth.from(hoy), ag.cierre(java.time.YearMonth.from(hoy)))
        }
        // 1.11: préstamos con recordatorio para hoy
        repo.prestamosLista().filter { !it.saldado && it.recordar == hoy }.forEach(notificador::prestamo)
        // 1.12: garantías a 30 y 7 días, retos que terminaron ayer y fotos que ya nadie usa
        ag.garantiasPorVencer(hoy).forEach { g -> notificador.garantia(g, java.time.temporal.ChronoUnit.DAYS.between(hoy, g.garantiaHasta).toInt()) }
        ag.retos.filter { it.inicio.plusDays(it.dias.toLong()) == hoy }.forEach { notificador.retoTerminado(ag.avanceReto(it, hoy)) }
        runCatching { repo.limpiarFotos(com.tuusuario.cuentasclaras.gastos.FotosTicket.carpeta(applicationContext)) }
        // 1.13: gastos raros, una vez cada uno
        val raros = if (!ajustes.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.GASTOS_RAROS)) emptyList() else com.tuusuario.cuentasclaras.dominio.Analisis.raros(ag, hoy).filter { it.gasto.id.toString() !in ajustes.rarosAvisados && it.gasto.id.toString() !in ajustes.rarosDescartados }
        raros.forEach(notificador::gastoRaro)
        if (raros.isNotEmpty()) prefs.rarosAvisados(raros.map { it.gasto.id.toString() }.toSet())
        val aumentos = ag.aumentosRecientes(hoy).filter { it.cambio.id.toString() !in ajustes.aumentosAvisados }
        aumentos.forEach(notificador::aumento)
        if (aumentos.isNotEmpty()) prefs.aumentosAvisados(aumentos.map { it.cambio.id.toString() }.toSet())
        // 1.8: los cobros del día también cuentan para los límites; y el widget se pone al día
        RevisorLimites(repo, prefs, notificador).revisar()
        com.tuusuario.cuentasclaras.widget.WidgetPagos.actualizar(applicationContext)
        return Result.success()
    }
}
