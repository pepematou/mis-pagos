package com.tuusuario.cuentasclaras.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class EditorUiState(
    val id: Long = 0,
    val nombre: String = "",
    val monto: String = "",
    val frecuencia: Frecuencia = Frecuencia.MENSUAL,
    val proximo: LocalDate = LocalDate.now(),
    val diasAviso: Int = 3,
    val anual: Boolean = false,
    val montoVariable: Boolean = false,
    val domiciliado: Boolean = false,
    val personas: List<com.tuusuario.cuentasclaras.datos.local.Persona> = emptyList(),
    val personaId: Long? = null,
    val categoriaId: Long? = null,
    val metodoId: Long? = null,
    val prueba: Boolean = false,
    val finPrueba: LocalDate? = null,
    val notas: String = "",
    val categorias: List<Categoria> = emptyList(),
    val metodos: List<MetodoPago> = emptyList(),
    val errNombre: Int? = null,
    val errMonto: Int? = null,
    val errFecha: Int? = null,
    val errNotas: Int? = null,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val hoy: LocalDate = LocalDate.now(),
) {
    /** RNF-07: solo nombre, monto y fecha son obligatorios */
    val completo get() = nombre.isNotBlank() && monto.isNotBlank()
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val repo: Repositorio,
    private val mensajes: Mensajes,
    @dagger.hilt.android.qualifiers.ApplicationContext private val ctx: android.content.Context,
    estadoGuardado: SavedStateHandle,
) : ViewModel() {
    private val id: Long = estadoGuardado["id"] ?: 0L
    // 1.10: "Pago del año" abre el editor ya en anual y con aviso de un mes
    private val anual: Boolean = estadoGuardado["anual"] ?: false
    val estado = MutableStateFlow(
        if (anual) EditorUiState(hoy = repo.hoy(), proximo = repo.hoy().plusMonths(1), frecuencia = com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.ANUAL, diasAviso = 30, anual = true)
        else EditorUiState(
            hoy = repo.hoy(), proximo = repo.hoy().plusMonths(1),
            // 1.13: "Parece que pagas X cada mes": llega con nombre, monto y frecuencia
            nombre = estadoGuardado.get<String>("nombre").orEmpty().take(Repositorio.MAX_NOMBRE),
            monto = estadoGuardado.get<String>("monto").orEmpty(),
            frecuencia = estadoGuardado.get<String>("frec")?.let { f -> runCatching { com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.valueOf(f) }.getOrNull() } ?: com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.MENSUAL,
        ),
    )
    private var original: Suscripcion? = null

    init {
        viewModelScope.launch {
            val ag = repo.agenda.first()
            val otros = ag.categorias.firstOrNull { it.nombre == "Otros" } ?: ag.categorias.firstOrNull()
            estado.update { it.copy(categorias = ag.categorias, personas = ag.personas, metodos = ag.metodos, categoriaId = it.categoriaId ?: otros?.id) }
            if (id != 0L) repo.suscripcion(id).first()?.let { s ->
                original = s
                estado.update {
                    it.copy(
                        id = s.id, nombre = s.nombre, monto = Dinero.paraCampo(s.montoCentavos), frecuencia = s.frecuencia, proximo = s.proximoCobro,
                        diasAviso = s.diasAviso, categoriaId = s.categoriaId, metodoId = s.metodoPagoId, notas = s.notas,
                        prueba = s.estado == EstadoSuscripcion.PRUEBA, finPrueba = s.finPrueba, montoVariable = s.montoVariable, domiciliado = s.domiciliado, personaId = s.personaId,
                    )
                }
            }
        }
    }

    fun cambiar(f: (EditorUiState) -> EditorUiState) = estado.update { f(it).copy(errNombre = null, errMonto = null, errFecha = null, errNotas = null) }

    fun guardar() {
        val e = estado.value
        if (e.guardando) return
        val monto = Dinero.leer(e.monto)
        val errNombre = when {
            e.nombre.isBlank() -> R.string.error_nombre
            e.nombre.length > Repositorio.MAX_NOMBRE -> R.string.error_nombre_largo
            ValidadorTarjeta.errorTextoLibre(e.nombre) != null -> R.string.error_dato_tarjeta
            else -> null
        }
        val errMonto = if (monto == null) R.string.error_monto else null
        val fecha = if (e.prueba) e.finPrueba else e.proximo
        val errFecha = when {
            fecha == null -> R.string.error_fin_prueba
            fecha.isBefore(e.hoy) -> R.string.error_fecha_pasada
            else -> null
        }
        val errNotas = if (ValidadorTarjeta.errorTextoLibre(e.notas) != null) R.string.error_dato_tarjeta else null
        if (errNombre != null || errMonto != null || errFecha != null || errNotas != null) {
            estado.update { it.copy(errNombre = errNombre, errMonto = errMonto, errFecha = errFecha, errNotas = errNotas) }
            return
        }
        estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            val base = original
            val s = Suscripcion(
                id = e.id, nombre = e.nombre.trim(), montoCentavos = monto!!, frecuencia = e.frecuencia,
                fechaInicio = base?.fechaInicio ?: e.hoy, proximoCobro = fecha!!, diaAncla = base?.diaAncla ?: fecha.dayOfMonth,
                diasAviso = e.diasAviso, estado = base?.estado ?: EstadoSuscripcion.ACTIVA,
                finPrueba = if (e.prueba) e.finPrueba else null, categoriaId = e.categoriaId!!, metodoPagoId = e.metodoId,
                notas = e.notas.trim(), creadaEn = base?.creadaEn ?: 0, montoVariable = e.montoVariable, domiciliado = e.domiciliado, personaId = e.personaId,
            )
            runCatching { repo.guardarSuscripcion(s) }
                .onSuccess {
                    mensajes.mostrar(Mensajes.Mensaje(ctx.getString(R.string.suscripcion_guardada)))
                    estado.update { it.copy(guardando = false, guardado = true) }
                }
                .onFailure { estado.update { it.copy(guardando = false, errNombre = R.string.error_guardar) } }
        }
    }
}
