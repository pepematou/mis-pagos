package com.tuusuario.cuentasclaras.ui.deseos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.datos.local.Deseo
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.red.Descargador
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.deseos.RevisorDeseos
import com.tuusuario.cuentasclaras.dominio.LectorProducto
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 1.17: Quiero comprar. */
@HiltViewModel
class DeseosViewModel @Inject constructor(
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val descargador: Descargador,
    private val revisor: RevisorDeseos,
) : ViewModel() {
    val deseos = repo.deseos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Agenda())
    val revisarPrecios = prefs.ajustes.map { it.revisarPrecios }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val leyendo = MutableStateFlow(false)

    fun hoy() = repo.hoy()

    /** Lee la página una vez. null si la tienda no responde o no trae datos que sirvan. */
    fun leer(url: String, alTerminar: (LectorProducto.Producto?) -> Unit) = viewModelScope.launch {
        leyendo.value = true
        val p = descargador.producto(url)
        leyendo.value = false
        // Un título con algo que parezca tarjeta (raro, pero es texto de internet) no se usa
        // Algunas tiendas solo dan su propio nombre de título ("Mercado Libre"): eso no sirve como nombre del producto
        val tienda = LectorProducto.tienda(url)
        alTerminar(p?.let { it.copy(titulo = it.titulo?.takeIf { t -> ValidadorTarjeta.errorTextoLibre(t) == null && !LectorProducto.esSoloLaTienda(t, tienda) }) })
    }

    fun guardar(d: Deseo, alTerminar: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = runCatching { repo.guardarDeseo(d.copy(tienda = d.url?.let(LectorProducto::tienda))) }.isSuccess
        if (ok) revisor.programar()
        alTerminar(ok)
    }

    fun nuevo(nombre: String, url: String?, precio: Long?, msi: Int?, leido: Boolean, alTerminar: (Boolean) -> Unit) =
        guardar(Deseo(nombre = nombre.trim(), url = url?.takeIf { it.isNotBlank() }, precioCentavos = precio, precioMinimo = precio, msi = msi,
            revisadoEn = if (leido) System.currentTimeMillis() else null, creadoEn = repo.hoy()), alTerminar)

    /** "Actualizar precio" en el detalle. */
    fun actualizar(d: Deseo) {
        val url = d.url ?: return
        leer(url) { p -> if (p != null) viewModelScope.launch { runCatching { repo.guardarDeseo(revisor.conLectura(d, p, System.currentTimeMillis())) } } }
    }

    fun comprado(d: Deseo) = viewModelScope.launch { repo.guardarDeseo(d.copy(comprado = true)); revisor.programar() }
    fun borrar(d: Deseo) = viewModelScope.launch { repo.borrarDeseo(d); revisor.programar() }
    fun revisarPrecios(b: Boolean) = viewModelScope.launch { prefs.revisarPrecios(b); revisor.programar() }
}
