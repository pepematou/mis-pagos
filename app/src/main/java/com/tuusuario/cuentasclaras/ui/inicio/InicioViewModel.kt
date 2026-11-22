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
)

@HiltViewModel
class InicioViewModel @Inject constructor(
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val mensajes: Mensajes,
) : ViewModel() {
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
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioUiState())

    fun refrescar() { refresco.value++ }
    fun pagar(cobroId: Long) = viewModelScope.launch { repo.registrarPago(cobroId) }
    fun pagarTarjeta(t: PagoTarjetaVista) = viewModelScope.launch { repo.pagarTarjeta(t.metodoId, t.periodo.limite) }
    fun cambiarEstado(id: Long, e: EstadoSuscripcion) = viewModelScope.launch { repo.cambiarEstado(id, e) }
    fun permisoPedido() = viewModelScope.launch { prefs.permisoNotificacionesPedido() }
}
