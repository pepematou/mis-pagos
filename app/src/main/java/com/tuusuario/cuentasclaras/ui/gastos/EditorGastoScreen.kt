package com.tuusuario.cuentasclaras.ui.gastos

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.CampoSelector
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoFecha
import com.tuusuario.cuentasclaras.ui.componentes.DialogoLista
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.core.app.NotificationManagerCompat
import com.tuusuario.cuentasclaras.gastos.AccionGastoReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

data class EditorGastoUiState(
    val original: Gasto? = null,
    val retiro: Boolean = false,
    val monto: String = "",
    val comercio: String = "",
    val categoriaId: Long? = null,
    val medio: Medio = Medio.TARJETA,
    val metodoId: Long? = null,
    val fecha: LocalDate = LocalDate.now(),
    val origen: OrigenGasto = OrigenGasto.MANUAL,
    val notas: String = "",
    val categorias: List<Categoria> = emptyList(),
    val metodos: List<MetodoPago> = emptyList(),
    val nombreCobro: String? = null,
    val error: Int? = null,
    /** RF-40: cuánto quedaría en negativo el efectivo si se guarda. */
    val faltaEfectivo: Long? = null,
    val guardando: Boolean = false,
    val listo: Boolean = false,
    val hoy: LocalDate = LocalDate.now(),
) {
    val pendiente get() = original?.estado == EstadoGasto.PENDIENTE
}

@HiltViewModel
class EditorGastoViewModel @Inject constructor(
    private val repo: Repositorio,
    private val mensajes: Mensajes,
    @ApplicationContext private val ctx: Context,
    h: SavedStateHandle,
    private val limites: com.tuusuario.cuentasclaras.avisos.RevisorLimites,
) : ViewModel() {
    val estado = MutableStateFlow(
        EditorGastoUiState(
            retiro = h.get<Boolean>("retiro") ?: false,
            monto = h.get<String>("monto").orEmpty(),
            comercio = h.get<String>("comercio").orEmpty(),
            fecha = h.get<String>("fecha")?.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: repo.hoy(),
            origen = if (h.get<Boolean>("ticket") == true) OrigenGasto.TICKET else OrigenGasto.MANUAL,
            hoy = repo.hoy(),
        ),
    )

    init {
        val id = h.get<Long>("id") ?: 0L
        viewModelScope.launch {
            val ag = repo.agenda.first()
            estado.update { it.copy(categorias = ag.categorias, metodos = ag.metodos.filter { m -> m.tipo == TipoMetodo.CREDITO || m.tipo == TipoMetodo.DEBITO }) }
            if (id != 0L) ag.gastos.firstOrNull { it.id == id }?.let { g ->
                estado.update {
                    it.copy(
                        original = g, retiro = g.tipo == TipoMovimiento.RETIRO_EFECTIVO, monto = if (g.montoCentavos > 0) Dinero.paraCampo(g.montoCentavos) else "",
                        comercio = g.comercio.orEmpty(), categoriaId = g.categoriaId, medio = g.medio, metodoId = g.metodoPagoId,
                        fecha = g.fecha.toLocalDate(), origen = g.origen, notas = g.notas, nombreCobro = ag.nombreCobro(g.cobroId),
                    )
                }
            }
            if (estado.value.categoriaId == null && estado.value.comercio.isNotBlank()) {
                repo.categoriaAprendida(estado.value.comercio)?.let { c -> estado.update { it.copy(categoriaId = c) } }
            }
        }
    }

    fun cambiar(f: (EditorGastoUiState) -> EditorGastoUiState) = estado.update { f(it).copy(error = null, faltaEfectivo = null) }

    private fun armar(e: EditorGastoUiState, monto: Long): Gasto {
        val base = e.original
        val hora = base?.fecha?.toLocalTime() ?: if (e.fecha == e.hoy) LocalTime.now().withNano(0) else LocalTime.NOON
        return Gasto(
            id = base?.id ?: 0, montoCentavos = monto, comercio = e.comercio.trim().ifEmpty { null }.takeIf { !e.retiro },
            fecha = LocalDateTime.of(e.fecha, hora),
            tipo = if (e.retiro) TipoMovimiento.RETIRO_EFECTIVO else base?.tipo?.takeIf { it != TipoMovimiento.RETIRO_EFECTIVO } ?: TipoMovimiento.COMPRA,
            medio = if (e.retiro) Medio.EFECTIVO else e.medio, origen = base?.origen ?: e.origen, estado = base?.estado ?: EstadoGasto.CONFIRMADO,
            textoOriginal = base?.textoOriginal, paqueteApp = base?.paqueteApp, ultimos4 = base?.ultimos4,
            categoriaId = if (e.retiro) null else e.categoriaId, metodoPagoId = if (e.medio == Medio.TARJETA && !e.retiro) e.metodoId else null,
            cobroId = base?.cobroId, notas = e.notas.trim(),
        )
    }

    /** [resolver]: null la primera vez; "retiro" o "ajuste" cuando el usuario respondió a RF-40. */
    fun guardar(resolver: String? = null) {
        val e = estado.value
        if (e.guardando) return
        val monto = Dinero.leer(e.monto) ?: return estado.update { it.copy(error = R.string.error_monto) }
        if (ValidadorTarjeta.errorTextoLibre(e.comercio) != null || ValidadorTarjeta.errorTextoLibre(e.notas) != null) {
            return estado.update { it.copy(error = R.string.error_dato_tarjeta) }
        }
        estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            runCatching {
                val g = armar(e, monto)
                val esGastoEfectivo = !e.retiro && g.medio == Medio.EFECTIVO
                if (esGastoEfectivo && resolver == null) {
                    // Lo que ya contaba este mismo gasto (si se está editando) no se resta dos veces
                    val previo = e.original?.takeIf { it.estado == EstadoGasto.CONFIRMADO && it.medio == Medio.EFECTIVO }?.montoCentavos ?: 0
                    val quedaria = repo.agendaConGastos().efectivoReal() + previo - monto
                    if (quedaria < 0) { estado.update { it.copy(guardando = false, faltaEfectivo = -quedaria) }; return@runCatching false }
                }
                if (resolver == "retiro") {
                    repo.guardarGasto(Gasto(montoCentavos = e.faltaEfectivo ?: 0, fecha = g.fecha, tipo = TipoMovimiento.RETIRO_EFECTIVO, medio = Medio.EFECTIVO,
                        origen = OrigenGasto.MANUAL, estado = EstadoGasto.CONFIRMADO))
                }
                if (e.pendiente) {
                    NotificationManagerCompat.from(ctx).cancel(AccionGastoReceiver.idNotificacion(g.id))
                    repo.confirmarGasto(g.copy(categoriaId = g.categoriaId ?: repo.categoriaAprendida(g.comercio)))
                } else {
                    repo.guardarGasto(g.copy(categoriaId = g.categoriaId ?: repo.categoriaAprendida(g.comercio)))
                }
                if (resolver == "ajuste") repo.ajustarEfectivo(0, ctx.getString(R.string.ajuste_sin_retiro))
                runCatching { limites.revisar() }
                mensajes.mostrar(Mensajes.Mensaje(ctx.getString(if (e.retiro) R.string.retiro_guardado else R.string.gasto_guardado)))
                true
            }.onSuccess { guardado -> if (guardado) estado.update { it.copy(guardando = false, faltaEfectivo = null, listo = true) } }
                .onFailure { estado.update { it.copy(guardando = false, error = R.string.error_guardar) } }
        }
    }

    /** "No es un gasto" (RF-34) o eliminar uno guardado, con deshacer. */
    fun descartar() {
        val g = estado.value.original ?: return
        viewModelScope.launch {
            repo.descartarGasto(g.id)
            NotificationManagerCompat.from(ctx).cancel(AccionGastoReceiver.idNotificacion(g.id))
            mensajes.mostrar(Mensajes.Mensaje(ctx.getString(R.string.gasto_eliminado), ctx.getString(R.string.deshacer)) { repo.restaurarGasto(g) })
            estado.update { it.copy(listo = true) }
        }
    }
}

@Composable
fun EditorGastoScreen(cerrar: () -> Unit, vm: EditorGastoViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var dialogo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(e.listo) { if (e.listo) cerrar() }

    val titulo = when {
        e.pendiente -> R.string.detectamos_gasto
        e.retiro -> R.string.retiro_efectivo
        e.original != null -> R.string.editar_gasto
        else -> R.string.nuevo_gasto
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(Espacio.s), verticalAlignment = Alignment.CenterVertically) {
            TextButton(cerrar) { Text(stringResource(R.string.cancelar), color = c.apagado) }
            Text(stringResource(titulo), style = Texto.subtitulo, color = c.tinta, modifier = Modifier.weight(1f).semantics { heading() })
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.l)) {
            // §10.7: primero monto y comercio; el texto original del banco va después para que el usuario confíe en lo leído
            CampoMonto(stringResource(R.string.monto), e.monto, { t -> vm.cambiar { it.copy(monto = t) } }, e.error?.takeIf { it == R.string.error_monto }?.let { stringResource(it) })
            e.nombreCobro?.let { Text(stringResource(R.string.corresponde_a, it), style = Texto.cuerpo, color = c.pagado) }
            if (!e.retiro) {
                CampoTexto(stringResource(R.string.comercio), e.comercio, { t -> vm.cambiar { it.copy(comercio = t.take(40)) } })
                CampoSelector(stringResource(if (e.pendiente) R.string.categoria_sugerida else R.string.categoria),
                    e.categorias.firstOrNull { it.id == e.categoriaId }?.nombre ?: stringResource(R.string.sin_categoria), { dialogo = "cat" })
                GrupoChips(stringResource(R.string.medio), listOf(Medio.TARJETA to stringResource(R.string.tarjeta), Medio.EFECTIVO to stringResource(R.string.efectivo)),
                    e.medio, { m -> vm.cambiar { it.copy(medio = m) } })
                if (e.medio == Medio.TARJETA) CampoSelector(stringResource(R.string.tarjeta),
                    e.metodos.firstOrNull { it.id == e.metodoId }?.alias ?: e.original?.ultimos4?.let { "•••• $it" } ?: stringResource(R.string.ninguno), { dialogo = "met" })
            }
            CampoSelector(stringResource(R.string.fecha), Formato.fechaConAnio(r, e.fecha), { dialogo = "fecha" })
            if (!e.retiro) CampoTexto(stringResource(R.string.notas), e.notas, { t -> vm.cambiar { it.copy(notas = t.take(500)) } }, maxLineas = 3)
            e.original?.textoOriginal?.let { t ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Espacio.radioM)).background(c.relleno).padding(Espacio.m)) {
                    Text(stringResource(R.string.notificacion_banco), style = Texto.etiqueta, color = c.tinta)
                    Text(t, style = Texto.secundario, color = c.tinta)
                }
            }
            e.error?.takeIf { it != R.string.error_monto }?.let { Text(stringResource(it), color = c.urgente, style = Texto.secundario) }
            Spacer(Modifier.height(Espacio.s))
        }
        Column(Modifier.padding(Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            BotonPrincipal(
                stringResource(if (e.pendiente) R.string.registrar_gasto else if (e.retiro) R.string.guardar_retiro else R.string.guardar_gasto),
                { vm.guardar() }, habilitado = e.monto.isNotBlank(), cargando = e.guardando,
            )
            if (e.original != null) BotonSecundario(stringResource(if (e.pendiente) R.string.no_es_gasto else R.string.eliminar), vm::descartar, color = c.urgente)
        }
    }

    when (dialogo) {
        "cat" -> DialogoLista(stringResource(R.string.categoria), listOf<Pair<Long?, String>>(null to stringResource(R.string.sin_categoria)) + e.categorias.map { it.id to it.nombre },
            { id -> vm.cambiar { it.copy(categoriaId = id) } }) { dialogo = null }
        "met" -> DialogoLista(stringResource(R.string.tarjeta), listOf<Pair<Long?, String>>(null to stringResource(R.string.ninguno)) + e.metodos.map { it.id to it.alias },
            { id -> vm.cambiar { it.copy(metodoId = id) } }) { dialogo = null }
        "fecha" -> DialogoFecha(e.fecha, null, { f -> vm.cambiar { it.copy(fecha = if (f.isAfter(e.hoy)) e.hoy else f) } }) { dialogo = null }
    }
    e.faltaEfectivo?.let { falta ->
        // RF-40: el efectivo nunca se muestra negativo; se pregunta si hubo otro retiro
        AlertDialog(
            onDismissRequest = { vm.cambiar { it } },
            title = { Text(stringResource(R.string.hubo_otro_retiro)) },
            text = { Text(stringResource(R.string.hubo_otro_retiro_desc, Dinero.formatear(falta))) },
            confirmButton = { TextButton({ vm.guardar("retiro") }) { Text(stringResource(R.string.si_registrar_retiro, Dinero.formatear(falta))) } },
            dismissButton = { TextButton({ vm.guardar("ajuste") }) { Text(stringResource(R.string.no_guardar_igual)) } },
        )
    }
}
