package com.tuusuario.cuentasclaras.ui.gastos

import androidx.compose.foundation.horizontalScroll
import kotlinx.coroutines.flow.map
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.activity.compose.rememberLauncherForActivityResult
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
    val personas: List<com.tuusuario.cuentasclaras.datos.local.Persona> = emptyList(),
    val personaId: Long? = null,
    val garantiaHasta: LocalDate? = null,
    val foto: String? = null,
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
    // 1.15: etiquetas ya usadas para tocarlas en vez de escribirlas
    val etiquetas = repo.agenda.map { it.etiquetasUsadas().take(10) }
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
            estado.update { it.copy(categorias = ag.categorias, personas = ag.personas, metodos = ag.metodos.filter { m -> m.tipo == TipoMetodo.CREDITO || m.tipo == TipoMetodo.DEBITO }) }
            if (id != 0L) ag.gastos.firstOrNull { it.id == id }?.let { g ->
                estado.update {
                    it.copy(
                        original = g, retiro = g.tipo == TipoMovimiento.RETIRO_EFECTIVO, monto = if (g.montoCentavos > 0) Dinero.paraCampo(g.montoCentavos) else "",
                        comercio = g.comercio.orEmpty(), categoriaId = g.categoriaId, medio = g.medio, metodoId = g.metodoPagoId,
                        fecha = g.fecha.toLocalDate(), origen = g.origen, notas = g.notas, nombreCobro = ag.nombreCobro(g.cobroId),
                        personaId = g.personaId, garantiaHasta = g.garantiaHasta, foto = g.foto,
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
            personaId = e.personaId, garantiaHasta = if (e.retiro) null else e.garantiaHasta, foto = if (e.retiro) null else e.foto,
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

    /** 1.12: guarda la foto reducida; la anterior queda huérfana y la borra el aviso diario. */
    fun usarFoto(uri: android.net.Uri) = viewModelScope.launch {
        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.tuusuario.cuentasclaras.gastos.FotosTicket.guardar(ctx, uri) } }
            .onSuccess { n -> estado.update { it.copy(foto = n) } }
            .onFailure { mensajes.mostrar(Mensajes.Mensaje(ctx.getString(R.string.foto_error))) }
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
        com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
            TextButton(cerrar) { Text(stringResource(R.string.cancelar), color = LocalColores.current.apagado) }
            Text(stringResource(titulo), style = Texto.subtitulo, color = LocalColores.current.tinta, modifier = Modifier.weight(1f).semantics { heading() })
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
            // 1.12: solo si hay personas dadas de alta
            if (e.personas.isNotEmpty()) CampoSelector(stringResource(R.string.de_quien), e.personas.firstOrNull { it.id == e.personaId }?.nombre ?: stringResource(R.string.nadie_en_especial), { dialogo = "persona" })
            if (!e.retiro) Garantia(e, vm) { dialogo = "garantia" }
            if (!e.retiro) CampoTexto(stringResource(R.string.notas), e.notas, { t -> vm.cambiar { it.copy(notas = t.take(500)) } }, maxLineas = 3)
            val etiquetas by vm.etiquetas.collectAsStateWithLifecycle(emptyList())
            if (!e.retiro && etiquetas.isNotEmpty() && com.tuusuario.cuentasclaras.ui.tema.LocalAjustes.current.funcionesApagadas.none { it == "ETIQUETAS" }) {
                val yaPuestas = com.tuusuario.cuentasclaras.dominio.Etiquetas.de(e.notas)
                androidx.compose.foundation.layout.Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
                    etiquetas.filter { it !in yaPuestas }.forEach { et ->
                        androidx.compose.material3.SuggestionChip({ vm.cambiar { it.copy(notas = (it.notas.trimEnd() + " #" + et).trim().take(500)) } }, { Text("#$et") })
                    }
                }
            }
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
        "persona" -> DialogoLista(stringResource(R.string.de_quien), listOf<Pair<Long?, String>>(null to stringResource(R.string.nadie_en_especial)) + e.personas.map { it.id to it.nombre },
            { id -> vm.cambiar { it.copy(personaId = id) } }) { dialogo = null }
        "garantia" -> DialogoFecha(e.garantiaHasta ?: e.fecha.plusYears(1), e.fecha, { f -> vm.cambiar { it.copy(garantiaHasta = f) } }) { dialogo = null }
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

/** 1.12: fecha de garantía y foto del ticket. */
@Composable
private fun Garantia(e: EditorGastoUiState, vm: EditorGastoViewModel, elegirFecha: () -> Unit) {
    val c = LocalColores.current
    val ctx = LocalContext.current
    val r = ctx.resources
    var verFoto by remember { mutableStateOf(false) }
    val camara = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        if (ok) vm.usarFoto(com.tuusuario.cuentasclaras.gastos.FotosTicket.uriCamara(ctx))
    }
    val permiso = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) camara.launch(com.tuusuario.cuentasclaras.gastos.FotosTicket.uriCamara(ctx))
    }
    val galeria = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::usarFoto) }
    val miniatura by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, e.foto) {
        value = e.foto?.let { n ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                android.graphics.BitmapFactory.decodeFile(com.tuusuario.cuentasclaras.gastos.FotosTicket.archivo(ctx, n).path)?.asImageBitmap()
            }
        }
    }

    CampoSelector(stringResource(R.string.garantia_hasta), e.garantiaHasta?.let { Formato.fechaConAnio(r, it) } ?: stringResource(R.string.sin_garantia), elegirFecha)
    if (e.garantiaHasta != null) TextButton({ vm.cambiar { it.copy(garantiaHasta = null) } }) { Text(stringResource(R.string.quitar), color = c.marcador) }
    Text(stringResource(R.string.foto_ticket), style = Texto.etiqueta, color = c.tinta)
    miniatura?.let { img ->
        androidx.compose.foundation.Image(
            img, stringResource(R.string.ver_foto),
            Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(Espacio.radioM)).clickable(role = androidx.compose.ui.semantics.Role.Button) { verFoto = true },
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
        TextButton({
            if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                camara.launch(com.tuusuario.cuentasclaras.gastos.FotosTicket.uriCamara(ctx))
            } else permiso.launch(android.Manifest.permission.CAMERA)
        }) { Text(stringResource(R.string.tomar_foto), color = c.marcador) }
        TextButton({ galeria.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(stringResource(R.string.elegir_foto), color = c.marcador)
        }
        if (e.foto != null) TextButton({ vm.cambiar { it.copy(foto = null) } }) { Text(stringResource(R.string.quitar), color = c.urgente) }
    }
    if (e.foto != null) Text(stringResource(R.string.foto_no_respaldo), style = Texto.secundario, color = c.apagado)
    if (verFoto) miniatura?.let { img ->
        androidx.compose.ui.window.Dialog({ verFoto = false }) {
            androidx.compose.foundation.Image(img, stringResource(R.string.foto_ticket), Modifier.fillMaxWidth().clickable { verFoto = false }, contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        }
    }
}
