package com.tuusuario.cuentasclaras.ui.detalle

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Calculos
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DetalleUiState(
    val s: Suscripcion? = null,
    val cobros: List<Cobro> = emptyList(),
    val categoria: String = "",
    val metodo: String? = null,
    val mensual: Long = 0,
    val aumento: Agenda.AvisoAumento? = null,
    val hoy: LocalDate = LocalDate.now(),
    val cargado: Boolean = false,
)

@HiltViewModel
class DetalleViewModel @Inject constructor(
    private val repo: Repositorio,
    private val mensajes: Mensajes,
    @ApplicationContext private val ctx: Context,
    estadoGuardado: SavedStateHandle,
) : ViewModel() {
    private val id: Long = checkNotNull(estadoGuardado["id"])

    val estado = combine(repo.suscripcion(id), repo.cobrosDeSuscripcion(id), repo.agenda) { s, cobros, ag ->
        DetalleUiState(
            s = s, cobros = cobros, hoy = repo.hoy(), cargado = true,
            categoria = ag.categorias.firstOrNull { it.id == s?.categoriaId }?.nombre.orEmpty(),
            metodo = ag.metodos.firstOrNull { it.id == s?.metodoPagoId }?.alias,
            mensual = s?.let { Calculos.equivalenteMensual(it.montoCentavos, it.frecuencia) } ?: 0,
            aumento = ag.aumentos().firstOrNull { it.suscripcion.id == id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalleUiState())

    fun pagar(cobroId: Long, montoReal: Long?) = viewModelScope.launch { repo.registrarPago(cobroId, montoReal) }
    fun cambiarEstado(e: EstadoSuscripcion) = viewModelScope.launch { repo.cambiarEstado(id, e) }

    /** RF-04: borra y ofrece deshacer 5 segundos. */
    fun eliminar(alTerminar: () -> Unit) = viewModelScope.launch {
        val borrada = repo.eliminarSuscripcion(id) ?: return@launch
        alTerminar()
        mensajes.mostrar(Mensajes.Mensaje(ctx.getString(R.string.suscripcion_eliminada), ctx.getString(R.string.deshacer)) { repo.deshacerEliminar(borrada) })
    }
}
