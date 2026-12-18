package com.tuusuario.cuentasclaras.ui.gastos

import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.componentes.BarraLimite
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.preferencias.Ajustes
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.ui.componentes.montoAnimado
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoLista
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.Seccion
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaAviso
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaTotal
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.tuusuario.cuentasclaras.gastos.AccionGastoReceiver
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class GastosViewModel @Inject constructor(
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val mensajes: Mensajes,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    val datos = combine(repo.agenda, prefs.ajustes, ::Pair).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun hoy() = repo.hoy()
    fun descartarRaro(id: Long) = viewModelScope.launch { prefs.descartarRaro(id.toString()) }
    fun crearReto(nombre: String, categoriaId: Long, dias: Int) = viewModelScope.launch { runCatching { repo.crearReto(nombre, categoriaId, dias) } }
    fun borrarReto(r: com.tuusuario.cuentasclaras.datos.local.Reto) = viewModelScope.launch { repo.borrarReto(r) }

    fun descartar(id: Long) = viewModelScope.launch {
        val g = repo.descartarGasto(id) ?: return@launch
        NotificationManagerCompat.from(ctx).cancel(AccionGastoReceiver.idNotificacion(id))
        mensajes.mostrar(Mensajes.Mensaje(ctx.getString(if (g.estado == EstadoGasto.SIN_LEER) R.string.aviso_ignorado else R.string.gasto_eliminado), ctx.getString(R.string.deshacer)) { repo.restaurarGasto(g) })
    }
    fun ajustarEfectivo(c: Long) = viewModelScope.launch { repo.ajustarEfectivo(c, ctx.getString(R.string.ajuste_manual)) }
    fun pausar(b: Boolean) = viewModelScope.launch { prefs.pausarDeteccion(b) }
    fun ensenar(id: Long, monto: String, comercio: String, listo: (Boolean) -> Unit) = viewModelScope.launch { listo(repo.ensenarRegla(id, monto, comercio.ifBlank { null })) }
}

fun deteccionConPermiso(ctx: Context) = ctx.packageName in NotificationManagerCompat.getEnabledListenerPackages(ctx)

/** RF-42, mockup "Gastos del mes". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GastosScreen(
    abrirGasto: (Long) -> Unit,
    abrirMeses: () -> Unit,
    abrirDeteccion: () -> Unit,
    buscar: () -> Unit = {},
    vm: GastosViewModel = hiltViewModel(),
) {
    val d by vm.datos.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val ctx = LocalContext.current
    val r = ctx.resources
    var hoy by remember { mutableStateOf(vm.hoy()) }
    var conPermiso by remember { mutableStateOf(deteccionConPermiso(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hoy = vm.hoy(); conPermiso = deteccionConPermiso(ctx) }
    var filtroOrigen by remember { mutableStateOf<OrigenGasto?>(null) }
    var filtroMedio by remember { mutableStateOf<Medio?>(null) }
    var filtroCategoria by remember { mutableStateOf<Long?>(null) }
    var dialogo by remember { mutableStateOf<String?>(null) }
    var ensenando by remember { mutableStateOf<Gasto?>(null) }

    val (ag, aj) = d ?: (null to null)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        item {
            TituloPantalla(Formato.mesTitulo(r, hoy), stringResource(R.string.nav_gastos)) {
                androidx.compose.material3.IconButton(onClick = buscar) { Icon(androidx.compose.material.icons.Icons.Filled.Search, stringResource(R.string.buscar), tint = LocalColores.current.tinta) }
            }
        }
        if (ag == null || aj == null) return@LazyColumn
        val res = ag.resumenGastos(hoy)
        item {
            val dif = res.totalMes - res.mesAnteriorMismoDia
            val mesAnterior = Formato.mes(r, hoy.minusMonths(1))
            TarjetaTotal(
                stringResource(R.string.llevas_gastado), res.totalMes,
                when {
                    res.mesAnteriorMismoDia == 0L -> stringResource(R.string.sin_comparacion)
                    dif <= 0 -> stringResource(R.string.menos_que, Dinero.formatear(-dif, false), mesAnterior)
                    else -> stringResource(R.string.mas_que, Dinero.formatear(dif, false), mesAnterior)
                },
            )
        }
        item { Box(Modifier.padding(horizontal = Espacio.l)) { TarjetaEfectivo(res.efectivo) { dialogo = "efectivo" } } }
        item {
            val mes = YearMonth.from(hoy)
            val meses = ag.cobros.filter { it.compraMesesId != null && YearMonth.from(it.fecha) == mes }.sumOf { it.montoCentavos }
            val activas = ag.compras.count { it.estado == EstadoCompra.ACTIVA }
            if (activas > 0) EnlaceMeses(meses, activas, abrirMeses)
        }
        // 1.8: límites por categoría (se ponen en Ajustes › Categorías)
        val usos = ag.usoCategorias(hoy)
        if (usos.isNotEmpty()) item(key = "limites") {
            Tarjeta(Modifier.padding(horizontal = Espacio.l)) {
                Text(stringResource(R.string.limites_del_mes), style = Texto.subtitulo, color = c.tinta)
                usos.forEach { BarraLimite(it.categoria.nombre, it.gastado, it.limite) }
            }
        }
        // 1.13: gastos fuera de lo normal o posible doble cobro
        val raros = if (!aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.GASTOS_RAROS)) emptyList() else com.tuusuario.cuentasclaras.dominio.Analisis.raros(ag, hoy).filter { it.gasto.id.toString() !in aj.rarosDescartados }
        items(raros, key = { "raro${it.gasto.id}" }) { rr ->
            val nombre = rr.gasto.comercio ?: Dinero.formatear(rr.gasto.montoCentavos)
            TarjetaAviso(
                if (rr.tipo == com.tuusuario.cuentasclaras.dominio.Analisis.TipoRaro.DOBLE) stringResource(R.string.raro_doble, nombre) else stringResource(R.string.raro_atipico, nombre),
                if (rr.tipo == com.tuusuario.cuentasclaras.dominio.Analisis.TipoRaro.DOBLE) stringResource(R.string.raro_doble_desc, Dinero.formatear(rr.gasto.montoCentavos))
                else stringResource(R.string.raro_atipico_desc, Dinero.formatear(rr.gasto.montoCentavos), Dinero.formatear(rr.normalCentavos)),
                c.urgente, Modifier.padding(horizontal = Espacio.l),
                accion = stringResource(R.string.descartar) to { vm.descartarRaro(rr.gasto.id) },
            )
        }
        // 1.12: retos de no gastar
        // 1.16: lo que ya está en uso va arriba; las invitaciones (sin retos, sin detección) van después de la lista
        val retos = aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.RETOS)
        if (retos && ag.retos.isNotEmpty()) item(key = "retos") { com.tuusuario.cuentasclaras.ui.extras.TarjetaRetos(ag, hoy, vm::crearReto, vm::borrarReto, Modifier.padding(horizontal = Espacio.l)) }
        if (conPermiso) item(key = "deteccion") { EstadoDeteccion(conPermiso, ag, aj, abrirDeteccion) { vm.pausar(false) } }

        val pendientes = ag.pendientes()
        if (pendientes.isNotEmpty()) {
            item { Seccion(stringResource(R.string.pendientes_n, pendientes.size), Modifier.padding(horizontal = Espacio.l)) }
            items(pendientes, key = { "p${it.id}" }) { g ->
                Box(Modifier.padding(horizontal = Espacio.l).animateItem()) {
                    RenglonGasto(g, ag, pendiente = true) { if (g.estado == EstadoGasto.SIN_LEER) ensenando = g else abrirGasto(g.id) }
                }
            }
        }

        item(key = "filtrar") {
            // Los tres filtros viven en una hoja: la lista de gastos queda a la vista
            val activos = listOfNotNull(filtroOrigen, filtroMedio, filtroCategoria).size
            Row(Modifier.padding(horizontal = Espacio.l).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    { dialogo = "filtros" }, Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (activos > 0) c.marcador else c.apagado),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = if (activos > 0) c.seleccion else c.superficie, contentColor = if (activos > 0) c.sobreSeleccion else c.tinta),
                ) { Text(if (activos > 0) stringResource(R.string.filtrar_n, activos) else stringResource(R.string.filtrar), style = Texto.secundario) }
            }
        }

        val lista = ag.gastos.filter {
            it.estado == EstadoGasto.CONFIRMADO && it.cobroId == null &&
                (filtroOrigen == null || it.origen == filtroOrigen) &&
                (filtroMedio == null || (it.medio == filtroMedio && it.tipo != TipoMovimiento.RETIRO_EFECTIVO) || (filtroMedio == Medio.EFECTIVO && it.tipo == TipoMovimiento.RETIRO_EFECTIVO)) &&
                (filtroCategoria == null || it.categoriaId == filtroCategoria)
        }
        if (lista.isEmpty()) item(key = "vacio") { Text(stringResource(R.string.vacio_gastos), color = c.apagado, style = Texto.secundario, modifier = Modifier.padding(Espacio.l).animateItem()) }
        lista.groupBy { it.fecha.toLocalDate() }.forEach { (dia, gastos) ->
            item(key = "d$dia") {
                val etiqueta = when (dia) {
                    hoy -> stringResource(R.string.hoy_dia, Formato.fechaConDia(r, dia).substringBefore(" de "))
                    hoy.minusDays(1) -> stringResource(R.string.ayer_dia, Formato.fechaConDia(r, dia).substringBefore(" de "))
                    else -> Formato.fechaConDia(r, dia).replaceFirstChar { it.uppercase() }
                }
                Text(etiqueta, style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(start = Espacio.l, top = Espacio.s).animateItem())
            }
            items(gastos, key = { "g${it.id}" }) { g ->
                Box(Modifier.padding(horizontal = Espacio.l).animateItem()) { RenglonGasto(g, ag, pendiente = false) { abrirGasto(g.id) } }
            }
        }
        if (!conPermiso || (retos && ag.retos.isEmpty()) || ag.compras.none { it.estado == EstadoCompra.ACTIVA }) item(key = "mas") {
            Seccion(stringResource(R.string.mas_herramientas), Modifier.padding(start = Espacio.l, end = Espacio.l, top = Espacio.m))
        }
        if (!conPermiso) item(key = "deteccion") { EstadoDeteccion(conPermiso, ag, aj, abrirDeteccion) { vm.pausar(false) } }
        if (retos && ag.retos.isEmpty()) item(key = "retos") { com.tuusuario.cuentasclaras.ui.extras.TarjetaRetos(ag, hoy, vm::crearReto, vm::borrarReto, Modifier.padding(horizontal = Espacio.l)) }
        if (ag.compras.none { it.estado == EstadoCompra.ACTIVA }) item(key = "meses") { EnlaceMeses(0, 0, abrirMeses) }
        item { Spacer(Modifier.height(24.dp)) }
    }

    when (dialogo) {
        "efectivo" -> d?.first?.let { a -> DialogoEfectivo(a.resumenGastos(hoy).efectivo, { vm.ajustarEfectivo(it); dialogo = null }) { dialogo = null } }
        "filtros" -> d?.first?.let { a ->
            ModalBottomSheet(onDismissRequest = { dialogo = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = if (c.vidrio) c.superficieSolida else c.fondo) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = Espacio.l).padding(bottom = Espacio.l).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Espacio.l)) {
                    GrupoChips(
                        stringResource(R.string.origen),
                        listOf<Pair<OrigenGasto?, String>>(null to stringResource(R.string.todos), OrigenGasto.NOTIFICACION to stringResource(R.string.detectado),
                            OrigenGasto.MANUAL to stringResource(R.string.a_mano), OrigenGasto.TICKET to stringResource(R.string.ticket), OrigenGasto.ESTADO_CUENTA to stringResource(R.string.estado_cuenta_corto)),
                        filtroOrigen, { filtroOrigen = it },
                    )
                    GrupoChips(
                        stringResource(R.string.medio),
                        listOf<Pair<Medio?, String>>(null to stringResource(R.string.todo_medio), Medio.TARJETA to stringResource(R.string.tarjeta), Medio.EFECTIVO to stringResource(R.string.efectivo)),
                        filtroMedio, { filtroMedio = it },
                    )
                    GrupoChips(
                        stringResource(R.string.categoria),
                        listOf<Pair<Long?, String>>(null to stringResource(R.string.todas_categorias)) + a.categorias.map { it.id to it.nombre },
                        filtroCategoria, { filtroCategoria = it },
                    )
                    BotonPrincipal(stringResource(R.string.listo), { dialogo = null })
                    Spacer(Modifier.height(Espacio.l))
                }
            }
        }
    }
    ensenando?.let { g -> DialogoEnsenar(g, vm) { ensenando = null } }
}

@Composable
private fun EnlaceMeses(esteMes: Long, activas: Int, onClick: () -> Unit) {
    val c = LocalColores.current
    Row(
        Modifier.padding(horizontal = Espacio.l).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = Espacio.l, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.ShoppingCart, null, tint = c.apagado, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Espacio.m))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.compras_a_meses), style = Texto.cuerpo, color = c.tinta)
            Text(if (activas == 0) stringResource(R.string.sin_compras_meses) else pluralStringResource(R.plurals.meses_resumen, activas, activas), style = Texto.secundario, color = c.apagado)
        }
        Text(Dinero.formatear(esteMes, false), style = Texto.monto, color = c.tinta)
    }
}

/** §10.3 TarjetaEfectivo: al tocarla se ajusta el monto. */
@Composable
fun TarjetaEfectivo(monto: Long, onClick: () -> Unit) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val desc = stringResource(R.string.efectivo_hablado, Formato.montoHablado(r, monto))
    Row(
        Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .clickable(role = Role.Button, onClick = onClick, onClickLabel = stringResource(R.string.ajustar))
            .heightIn(min = 52.dp).padding(horizontal = Espacio.l, vertical = Espacio.m)
            .clearAndSetSemantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.efectivo_bolsa), style = Texto.normal, color = c.tinta)
            Text(stringResource(R.string.ajustar_flecha), style = Texto.secundario, color = c.apagado)
        }
        val visible = montoAnimado(monto)
        Text(Dinero.formatear(visible, visible % 100 != 0L), style = Texto.monto, color = c.tinta)
    }
}

@Composable
private fun EstadoDeteccion(conPermiso: Boolean, ag: Agenda, aj: Ajustes, abrir: () -> Unit, reanudar: () -> Unit) {
    val c = LocalColores.current
    val bancos = ag.reglas.count { it.activa }
    val (titulo, texto, accion) = when {
        !conPermiso || bancos == 0 -> Triple(R.string.activa_deteccion, R.string.activa_deteccion_desc, R.string.activar)
        aj.deteccionPausada -> Triple(R.string.deteccion_pausada, R.string.deteccion_pausada_desc, R.string.reanudar)
        else -> return
    }
    TarjetaAviso(
        stringResource(titulo), stringResource(texto), null, Modifier.padding(horizontal = Espacio.l),
        accion = stringResource(accion) to (if (aj.deteccionPausada && conPermiso && bancos > 0) reanudar else abrir),
    )
}

/** §10.3 EtiquetaOrigen: Detectado en amarillo; las demás en gris. */
@Composable
fun EtiquetaOrigen(origen: OrigenGasto) {
    val c = LocalColores.current
    val (texto, fondo, color) = when (origen) {
        OrigenGasto.NOTIFICACION -> Triple(R.string.detectado, c.marcador, c.sobreMarcador)
        OrigenGasto.MANUAL -> Triple(R.string.a_mano, c.relleno, c.tinta)
        OrigenGasto.TICKET -> Triple(R.string.ticket, c.relleno, c.tinta)
        OrigenGasto.ESTADO_CUENTA -> Triple(R.string.etiqueta_estado, c.relleno, c.tinta)
    }
    Text(stringResource(texto), style = Texto.etiqueta, color = color,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(fondo).padding(horizontal = 6.dp, vertical = 1.dp))
}

@Composable
private fun RenglonGasto(g: Gasto, ag: Agenda, pendiente: Boolean, onClick: () -> Unit) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val retiro = g.tipo == TipoMovimiento.RETIRO_EFECTIVO
    val titulo = when {
        g.estado == EstadoGasto.SIN_LEER -> stringResource(R.string.movimiento_sin_leer)
        retiro -> stringResource(R.string.retiro_cajero)
        g.cobroId != null -> ag.nombreCobro(g.cobroId) ?: g.comercio.orEmpty()
        else -> g.comercio ?: stringResource(R.string.comercio_desconocido)
    }
    val sub = when {
        g.estado == EstadoGasto.SIN_LEER -> stringResource(R.string.ensenar_app)
        retiro -> stringResource(R.string.a_tu_efectivo)
        g.cobroId != null -> stringResource(R.string.marcar_como_pagado)
        g.medio == Medio.EFECTIVO -> stringResource(R.string.efectivo)
        else -> ag.metodo(g.metodoPagoId)?.alias ?: g.ultimos4?.let { "•••• $it" } ?: stringResource(R.string.tarjeta)
    }
    val desc = "$titulo, ${if (g.montoCentavos > 0) Formato.montoHablado(r, g.montoCentavos) else ""}, $sub"
    Row(
        Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .then(if (pendiente) Modifier.border(1.5.dp, c.marcador, RoundedCornerShape(Espacio.radioM)) else Modifier)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(Espacio.m)
            .clearAndSetSemantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(Espacio.radioS)).background(c.relleno), contentAlignment = Alignment.Center) {
            Text(if (retiro) "$" else titulo.take(1).uppercase(), style = Texto.subtitulo, color = c.tinta)
        }
        Spacer(Modifier.width(Espacio.m))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Texto.cuerpo, color = c.tinta, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sub, style = Texto.secundario, color = c.apagado, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(Espacio.xs))
                EtiquetaOrigen(g.origen)
            }
        }
        if (g.montoCentavos > 0) Text(Dinero.formatear(g.montoCentavos, g.montoCentavos % 100 != 0L), style = Texto.monto, color = c.tinta)
    }
}

@Composable
private fun DialogoEfectivo(actual: Long, onListo: (Long) -> Unit, onCerrar: () -> Unit) {
    var texto by remember { mutableStateOf(Dinero.paraCampo(actual)) }
    val monto = if (texto.trim() == "0" || texto.trim() == "0.00") 0L else Dinero.leer(texto)
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(stringResource(R.string.ajustar_efectivo)) },
        text = { Column { Text(stringResource(R.string.ajustar_efectivo_desc), style = Texto.secundario); CampoMonto(stringResource(R.string.efectivo_real), texto, { texto = it }, null) } },
        confirmButton = { TextButton({ monto?.let(onListo) }, enabled = monto != null) { Text(stringResource(R.string.guardar)) } },
        dismissButton = { TextButton(onCerrar) { Text(stringResource(R.string.cancelar)) } },
    )
}

/** §10.5 / RF-36: el usuario dice cuál es el monto y el comercio; la app crea la regla del banco. */
@Composable
private fun DialogoEnsenar(g: Gasto, vm: GastosViewModel, cerrar: () -> Unit) {
    val c = LocalColores.current
    var monto by remember { mutableStateOf("") }
    var comercio by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(stringResource(R.string.ensenar_app)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                Text(g.textoOriginal ?: stringResource(R.string.texto_borrado), style = Texto.secundario, color = c.tinta,
                    modifier = Modifier.clip(RoundedCornerShape(Espacio.radioS)).background(c.relleno).padding(Espacio.m))
                CampoTexto(stringResource(R.string.cual_monto), monto, { monto = it.take(15) }, error = if (error) stringResource(R.string.ensenar_error) else null)
                CampoTexto(stringResource(R.string.cual_comercio), comercio, { comercio = it.take(40) })
            }
        },
        confirmButton = { TextButton({ vm.ensenar(g.id, monto, comercio) { ok -> if (ok) cerrar() else error = true } }, enabled = monto.isNotBlank() && g.textoOriginal != null) { Text(stringResource(R.string.ensenar)) } },
        dismissButton = {
            Row {
                TextButton({ vm.descartar(g.id); cerrar() }) { Text(stringResource(R.string.no_es_gasto), color = c.urgente) }
                TextButton(cerrar) { Text(stringResource(R.string.cancelar)) }
            }
        },
    )
}
