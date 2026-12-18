package com.tuusuario.cuentasclaras.ui.inicio

import com.tuusuario.cuentasclaras.datos.repositorio.PagoTarjetaVista
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.CobroVista
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class InicioUiState(
    val cargado: Boolean = false,
    val hoy: LocalDate = LocalDate.now(),
    val total: Agenda.TotalMes = Agenda.TotalMes(0, 0, 0, 0, 0),
    val proximos: List<CobroVista> = emptyList(),
    val haySuscripciones: Boolean = false,
    val hayCompras: Boolean = false,
    val permisoYaPedido: Boolean = true,
    val alMes: Long = 0,
    val primerCobro: LocalDate? = null,
    val tarjetas: List<PagoTarjetaVista> = emptyList(),
    val queda: Agenda.Queda? = null,
    /** 1.8: versión nueva ya avisada y su APK; vacío si no hay. */
    val versionDisponible: String = "",
    val apkDisponible: String = "",
    val consejo: Consejo? = null,
    /** 1.10: subidas de precio de los últimos 30 días que no se han descartado. */
    val aumentos: List<com.tuusuario.cuentasclaras.datos.repositorio.Agenda.AvisoAumento> = emptyList(),
    val alcance: Agenda.Alcance? = null,
    /** 1.16: los dos apartados de arriba. */
    val porPagar: Agenda.PorPagar = Agenda.PorPagar(0, 0, 0, 0, 0),
    val gastado: Agenda.ResumenGastos = Agenda.ResumenGastos(0, 0, 0),
    val hayGastos: Boolean = false,
    val presupuesto: Long? = null,
    /** 1.16: ingreso, pago, gasto y detección; null si ya se completó o se ocultó. */
    val pasos: List<Boolean>? = null,
)

@HiltViewModel
class InicioViewModel @Inject constructor(
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val mensajes: Mensajes,
    private val instalador: com.tuusuario.cuentasclaras.actualizaciones.Instalador,
) : ViewModel() {
    /** 1.8: null = sin descargar; 0..100 = avance. */
    val avance = MutableStateFlow<Int?>(null)

    /** Devuelve el resultado para que la pantalla abra el permiso o el navegador si hace falta. */
    fun actualizar(apk: String, alTerminar: (com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado) -> Unit) = viewModelScope.launch {
        if (avance.value != null) return@launch
        avance.value = 0
        val r = instalador.actualizar(apk) { avance.value = it }
        avance.value = null
        alTerminar(r)
    }

    // Se incrementa al volver a la app: si pasó la medianoche, "hoy" y los textos relativos se recalculan
    private val refresco = MutableStateFlow(0)

    val estado = combine(repo.agenda, prefs.ajustes, refresco) { ag, aj, _ ->
        val hoy = repo.hoy()
        InicioUiState(
            cargado = true, hoy = hoy, total = ag.totalDelMes(hoy), proximos = ag.proximos(hoy),
            haySuscripciones = ag.suscripciones.isNotEmpty(), hayCompras = ag.compras.isNotEmpty(),
            permisoYaPedido = aj.permisoNotificacionesPedido,
            alMes = ag.porCategoria(false).sumOf { it.montoCentavos },
            primerCobro = ag.proximos(hoy, 366).firstOrNull()?.fecha,
            tarjetas = ag.pagosTarjeta(hoy).filter { it.estado != VentanaTarjeta.Estado.Pagada },
            queda = ag.queda(hoy),
            versionDisponible = aj.versionDisponible.takeIf { com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones.esMasNueva(it, com.tuusuario.cuentasclaras.BuildConfig.VERSION_NAME) }.orEmpty(),
            apkDisponible = aj.apkDisponible,
            consejo = Consejo.siguiente(aj.consejosVistos, hayCobros = ag.proximos(hoy).isNotEmpty(), hayIngresos = ag.ingresos.isNotEmpty(),
                hayLimites = ag.categorias.any { it.limiteCentavos != null }),
            alcance = ag.alcance(hoy),
            porPagar = ag.porPagar(hoy), gastado = ag.resumenGastos(hoy), hayGastos = ag.gastos.isNotEmpty(), presupuesto = aj.presupuestoMes,
            pasos = listOf(ag.ingresos.isNotEmpty(), ag.suscripciones.isNotEmpty() || ag.compras.isNotEmpty(), ag.gastos.isNotEmpty(), ag.reglas.any { it.activa })
                .takeIf { !aj.primerosPasosOcultos && !it.all { h -> h } },
            aumentos = ag.aumentosRecientes(hoy).filter { it.cambio.id.toString() !in aj.aumentosDescartados },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioUiState())

    fun refrescar() { refresco.value++ }
    fun ocultarPasos() = viewModelScope.launch { prefs.ocultarPrimerosPasos() }
    fun pagar(cobroId: Long) = viewModelScope.launch { repo.registrarPago(cobroId) }
    fun pagarTarjeta(t: PagoTarjetaVista) = viewModelScope.launch { repo.pagarTarjeta(t.metodoId, t.periodo.limite) }
    fun cambiarEstado(id: Long, e: EstadoSuscripcion) = viewModelScope.launch { repo.cambiarEstado(id, e) }
    fun permisoPedido() = viewModelScope.launch { prefs.permisoNotificacionesPedido() }
    fun descartarAumento(id: Long) = viewModelScope.launch { prefs.descartarAumento(id.toString()) }
    fun consejoVisto(c: Consejo) = viewModelScope.launch { prefs.consejoVisto(c.name) }
}
