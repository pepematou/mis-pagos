package com.tuusuario.cuentasclaras.ui.meses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.fechas.PlanMeses
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class MesesViewModel @Inject constructor(private val repo: Repositorio, prefs: com.tuusuario.cuentasclaras.datos.preferencias.Preferencias) : ViewModel() {
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    // 1.18: para decir cómo cambia "Quiero comprar" si liquidas una compra
    val deseos = repo.deseos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val deseosEnOrden = prefs.ajustes.map { it.deseosEnOrden }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun hoy() = repo.hoy()

    /** Pago adelantado (RF-28): marca pagado el siguiente pago pendiente. */
    fun pagarSiguiente(compraId: Long) = viewModelScope.launch {
        val ag = agenda.value ?: return@launch
        ag.cobros.filter { it.compraMesesId == compraId && it.estado != EstadoCobro.PAGADO }.minByOrNull { it.numeroPago }?.let { repo.registrarPago(it.id) }
    }
    fun liquidar(id: Long) = viewModelScope.launch { repo.liquidarCompra(id) }
    fun eliminar(id: Long) = viewModelScope.launch { repo.eliminarCompra(id) }
}

data class EditorCompraUiState(
    val descripcion: String = "",
    val total: String = "",
    val meses: Int = 12,
    val mesesOtro: String = "",
    val conIntereses: Boolean = false,
    val pagoMensual: String = "",
    val tarjetaId: Long? = null,
    val categoriaId: Long? = null,
    val fechaCompra: LocalDate = LocalDate.now(),
    val tarjetas: List<MetodoPago> = emptyList(),
    val categorias: List<Categoria> = emptyList(),
    val personas: List<com.tuusuario.cuentasclaras.datos.local.Persona> = emptyList(),
    val personaId: Long? = null,
    val plan: List<PlanMeses.Pago> = emptyList(),
    val error: Int? = null,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
)

@HiltViewModel
class EditorCompraViewModel @Inject constructor(private val repo: Repositorio, guardado: androidx.lifecycle.SavedStateHandle) : ViewModel() {
    // 1.17: desde Quiero comprar llega ya con nombre, precio y meses
    val estado = MutableStateFlow(EditorCompraUiState(fechaCompra = repo.hoy()).let { e ->
        val m = guardado.get<Int>("meses")?.takeIf { it > 1 }
        e.copy(
            descripcion = guardado.get<String>("desc").orEmpty().take(Repositorio.MAX_NOMBRE),
            total = guardado.get<String>("total").orEmpty(),
            meses = if (m == null) e.meses else if (m in listOf(3, 6, 9, 12, 18, 24)) m else 0,
            mesesOtro = if (m != null && m !in listOf(3, 6, 9, 12, 18, 24)) m.toString() else e.mesesOtro,
        )
    })

    init {
        viewModelScope.launch {
            repo.agenda.collect { ag -> actualizarListas(ag) }
        }
    }

    private fun actualizarListas(ag: Agenda) = cambiar { e ->
        val tarjetas = ag.metodos.filter { it.tipo == TipoMetodo.CREDITO }
        e.copy(
            tarjetas = tarjetas, categorias = ag.categorias, personas = ag.personas,
            tarjetaId = e.tarjetaId?.takeIf { id -> tarjetas.any { it.id == id } } ?: tarjetas.firstOrNull()?.id,
            categoriaId = e.categoriaId ?: (ag.categorias.firstOrNull { it.nombre == "Otros" } ?: ag.categorias.firstOrNull())?.id,
        )
    }

    private fun mesesElegidos(e: EditorCompraUiState) = if (e.meses == 0) e.mesesOtro.toIntOrNull() else e.meses

    fun cambiar(f: (EditorCompraUiState) -> EditorCompraUiState) = estado.update { vista(f(it).copy(error = null)) }

    /** RF-24: vista previa del plan antes de guardar. */
    private fun vista(e: EditorCompraUiState): EditorCompraUiState {
        val total = Dinero.leer(e.total)
        val meses = mesesElegidos(e)
        val tarjeta = e.tarjetas.firstOrNull { it.id == e.tarjetaId }
        val pago = if (e.conIntereses) Dinero.leer(e.pagoMensual) else null
        val plan = if (total != null && meses != null && meses in 1..120 && tarjeta != null && (!e.conIntereses || pago != null)) {
            runCatching { PlanMeses.calcular(total, meses, e.fechaCompra, tarjeta.regla()!!, pago) }.getOrDefault(emptyList())
        } else emptyList()
        return e.copy(plan = plan)
    }

    fun guardar() {
        val e = estado.value
        if (e.guardando) return
        val error = when {
            e.descripcion.isBlank() -> R.string.error_descripcion
            ValidadorTarjeta.errorTextoLibre(e.descripcion) != null -> R.string.error_dato_tarjeta
            Dinero.leer(e.total) == null -> R.string.error_monto
            mesesElegidos(e)?.let { it in 1..120 } != true -> R.string.error_meses
            e.conIntereses && Dinero.leer(e.pagoMensual) == null -> R.string.error_pago_mensual
            e.tarjetaId == null -> R.string.error_tarjeta
            e.plan.isEmpty() -> R.string.error_guardar
            else -> null
        }
        if (error != null) { estado.update { it.copy(error = error) }; return }
        estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            runCatching {
                repo.guardarCompra(
                    CompraMeses(
                        descripcion = e.descripcion.trim(), totalCentavos = Dinero.leer(e.total)!!, meses = mesesElegidos(e)!!,
                        conIntereses = e.conIntereses, pagoMensualCentavos = if (e.conIntereses) Dinero.leer(e.pagoMensual)!! else 0,
                        fechaCompra = e.fechaCompra, estado = EstadoCompra.ACTIVA, metodoPagoId = e.tarjetaId!!, categoriaId = e.categoriaId!!, personaId = e.personaId,
                    ),
                )
            }.onSuccess { estado.update { it.copy(guardando = false, guardado = true) } }
                .onFailure { estado.update { it.copy(guardando = false, error = R.string.error_guardar) } }
        }
    }
}
