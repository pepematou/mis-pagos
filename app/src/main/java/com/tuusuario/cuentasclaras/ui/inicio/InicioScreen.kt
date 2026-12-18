package com.tuusuario.cuentasclaras.ui.inicio

import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.Lock
import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import com.tuusuario.cuentasclaras.datos.repositorio.CobroVista
import com.tuusuario.cuentasclaras.datos.repositorio.PagoTarjetaVista
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.ui.componentes.RenglonTarjeta
import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import com.tuusuario.cuentasclaras.ui.tema.Texto
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.EstadoVacio
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.RenglonCobro
import com.tuusuario.cuentasclaras.ui.componentes.Seccion
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaAviso
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaTotal
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun InicioScreen(abrirDetalle: (Long) -> Unit, abrirAjustes: () -> Unit, agregar: () -> Unit, abrirMeses: () -> Unit, abrirTarjetas: () -> Unit = {}, abrirIngresos: () -> Unit = {}, abrirCategorias: () -> Unit = {}, abrirDeteccion: () -> Unit = {}, buscar: () -> Unit = {}, abrirMetas: () -> Unit = {}, abrirPronostico: () -> Unit = {}, abrirDeudas: () -> Unit = {}, abrirPrestamos: () -> Unit = {}, abrirGastos: () -> Unit = {}, abrirPersonas: () -> Unit = {}, abrirEstadoCuenta: () -> Unit = {}, abrirTicket: () -> Unit = {}, abrirDeseos: () -> Unit = {}, nuevoGasto: () -> Unit = {}, vm: InicioViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val ctx = LocalContext.current
    val r = ctx.resources
    var desglose by remember { mutableStateOf(false) }
    var verTodos by remember { mutableStateOf(false) }
    var verHerramientas by remember { mutableStateOf(false) }

    // §10.5: tarjeta para activar notificaciones. Se revisa al volver de Ajustes del sistema.
    var notificaciones by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notificaciones = NotificationManagerCompat.from(ctx).areNotificationsEnabled(); vm.refrescar() }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notificaciones = it }
    val pedirPermiso = {
        if (Build.VERSION.SDK_INT >= 33 && !e.permisoYaPedido) { vm.permisoPedido(); permiso.launch(Manifest.permission.POST_NOTIFICATIONS) }
        else ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }
    // 11.3 punto 4: el permiso se pide después de guardar la primera suscripción, no al abrir la app
    LaunchedEffect(e.haySuscripciones, e.permisoYaPedido) {
        if (e.haySuscripciones && !e.permisoYaPedido && !notificaciones && Build.VERSION.SDK_INT >= 33) pedirPermiso()
    }

    val proximos = if (verTodos) e.proximos else e.proximos.take(8)

    val sun = LocalColores.current.sunbringer
    // 1.9.0 Sunbringer: ticker de noticias con lo que viene
    val noticias = if (sun) e.proximos.take(6).map { "✦ " + it.nombre.uppercase() + " · " + Formato.relativo(r, it.fecha, e.hoy) + " · " + com.tuusuario.cuentasclaras.dominio.Dinero.formatear(it.montoCentavos) } else emptyList()
    val aj = com.tuusuario.cuentasclaras.ui.tema.LocalAjustes.current
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        item {
            TituloPantalla(null, Formato.mesTitulo(r, e.hoy)) {
                // 1.15: con modo privado, el ojo muestra los montos hasta salir de la app
                if (com.tuusuario.cuentasclaras.dominio.Dinero.privado) IconButton(onClick = { com.tuusuario.cuentasclaras.dominio.Dinero.revelado = !com.tuusuario.cuentasclaras.dominio.Dinero.revelado }) {
                    Icon(if (com.tuusuario.cuentasclaras.dominio.Dinero.revelado) Icons.Filled.Lock else Icons.Filled.Face, stringResource(if (com.tuusuario.cuentasclaras.dominio.Dinero.revelado) R.string.ocultar_montos else R.string.mostrar_montos), tint = LocalColores.current.tinta)
                }
                IconButton(onClick = buscar) { Icon(Icons.Filled.Search, stringResource(R.string.buscar), tint = LocalColores.current.tinta) }
                IconButton(onClick = abrirAjustes) { Icon(Icons.Filled.Settings, stringResource(R.string.ajustes), tint = LocalColores.current.tinta) }
            }
        }
        if (noticias.isNotEmpty()) item(key = "ticker") { com.tuusuario.cuentasclaras.ui.componentes.Ticker(noticias, Modifier.padding(bottom = Espacio.s).layout { m, r ->
            // Pegado a la cinta de precaución, sin el hueco de la barra ni del espaciado de la lista
            val p = m.measure(r); val sube = (Espacio.m + Espacio.s).roundToPx()
            layout(p.width, p.height - sube) { p.place(0, -sube) }
        }) }
        if (!e.cargado) return@LazyColumn
        // 1.8: con ingresos anotados ya hay algo que mostrar ("te quedan")
        // 1.8: versión nueva lista para instalar desde aquí (1.8.2: también con la app vacía)
        // 1.10: subió de precio un servicio (se puede descartar)
        items(e.aumentos, key = { "aumento" + it.cambio.id }) { av ->
            TarjetaAviso(
                stringResource(R.string.notif_aumento_titulo, av.suscripcion.nombre),
                stringResource(R.string.subio_desc, Dinero.formatear(av.cambio.montoAnterior), Dinero.formatear(av.cambio.montoNuevo), Dinero.formatear(av.aumento.anual, false)),
                c.urgente, Modifier.animateItem().padding(horizontal = MargenPantalla),
                accion = stringResource(R.string.descartar) to { vm.descartarAumento(av.cambio.id) },
            )
        }
        if (e.versionDisponible.isNotEmpty()) item(key = "actualizar") {
            val avance by vm.avance.collectAsStateWithLifecycle()
            val pagina = "https://github.com/${com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones.REPO}/releases/latest"
            val navegador = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(pagina))) }; Unit }
            Column2(Modifier.animateItem()) {
                TarjetaAviso(
                    stringResource(R.string.version_lista, e.versionDisponible),
                    avance?.let { stringResource(R.string.descargando_n, it) } ?: stringResource(R.string.version_lista_desc), null,
                    accion = if (avance != null) null else if (e.apkDisponible.isEmpty()) stringResource(R.string.abrir_navegador) to navegador else stringResource(R.string.actualizar) to {
                        vm.actualizar(e.apkDisponible) { res -> resultadoActualizacion(ctx, res) }
                    },
                )
            }
        }
        // 1.16: en vez del estado vacío, una lista corta que se va palomeando sola
        e.pasos?.let { hechos ->
            item(key = "pasos") {
                PrimerosPasos(hechos, listOf(abrirIngresos, agregar, nuevoGasto, abrirDeteccion), vm::ocultarPasos, Modifier.animateItem())
            }
        }
        if (!e.haySuscripciones && !e.hayCompras && e.tarjetas.isEmpty() && e.queda == null && !e.hayGastos) {
            if (e.pasos == null) item { EstadoVacio(stringResource(R.string.vacio_inicio), stringResource(R.string.agregar_suscripcion), agregar) }
            return@LazyColumn
        }
        // 1.16: dos apartados: lo gastado y lo que se paga en el mes
        item(key = "totales") {
            val p = e.porPagar
            val g = e.gastado
            val dif = g.totalMes - g.mesAnteriorMismoDia
            val mesAnterior = Formato.mes(r, e.hoy.minusMonths(1))
            val detalleGasto = when {
                g.mesAnteriorMismoDia == 0L -> stringResource(R.string.gasto_primer_mes)
                dif <= 0 -> stringResource(R.string.gasto_menos, Dinero.formatear(-dif, false), mesAnterior)
                else -> stringResource(R.string.gasto_mas, Dinero.formatear(dif, false), mesAnterior)
            }
            val detallePago = when {
                p.total == 0L && e.alMes > 0 && e.primerCobro != null -> stringResource(R.string.sin_cobros_aun, Dinero.formatear(e.alMes, conCentavos = false), Formato.fechaLarga(r, e.primerCobro!!))
                p.total == 0L -> stringResource(R.string.sin_cobros_mes)
                p.falta == 0L -> stringResource(R.string.todo_pagado)
                else -> stringResource(R.string.falta_x, Dinero.formatear(p.falta, false))
            }
            val avance = e.presupuesto?.let { g.totalMes.toFloat() / it }
            val detalleG = e.presupuesto?.let { stringResource(R.string.de_presupuesto, Dinero.formatear(it, false)) + " · " + (avance!! * 100).toInt() + " %" } ?: detalleGasto
            if (c.sunbringer) androidx.compose.foundation.layout.Column {
                TarjetaTotal(stringResource(R.string.gastado_mes), g.totalMes, detalleG, onClick = abrirGastos, avance = avance)
                TarjetaTotal(stringResource(R.string.por_pagar), p.total, detallePago, onClick = { desglose = true })
            } else androidx.compose.foundation.layout.Row(Modifier.padding(horizontal = MargenPantalla).height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
                TarjetaTotal(stringResource(R.string.gastado_mes), g.totalMes, detalleG, Modifier.weight(1f).fillMaxHeight(), onClick = abrirGastos, compacta = true, avance = avance)
                TarjetaTotal(stringResource(R.string.por_pagar), p.total, detallePago, Modifier.weight(1f).fillMaxHeight(), onClick = { desglose = true }, compacta = true)
            }
        }
        // 1.8: lo que te queda del mes; sin ingresos, una invitación discreta a anotarlos
        item(key = "queda") {
            val q = e.queda
            val texto = when {
                q == null -> stringResource(R.string.agrega_ingresos)
                q.queda >= 0 -> stringResource(R.string.ganas_quedan, Dinero.formatear(q.ingresos, conCentavos = false), Dinero.formatear(q.queda, conCentavos = false))
                else -> stringResource(R.string.ganas_pasas, Dinero.formatear(q.ingresos, conCentavos = false), Dinero.formatear(-q.queda, conCentavos = false))
            }
            Text(
                texto, style = if (q == null) Texto.secundario else Texto.cuerpo,
                color = when { q == null -> c.apagado; q.queda >= 0 -> c.pagado; else -> c.urgente },
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = abrirIngresos).padding(horizontal = MargenPantalla, vertical = Espacio.s),
            )
        }
        // 1.11: ¿me alcanza hasta el siguiente pago? (solo si algún ingreso tiene fecha)
        e.alcance?.takeIf { aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.ALCANCE) }?.let { al ->
            item(key = "alcance") {
                val fecha = Formato.fechaLarga(r, al.proximoPago)
                androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = abrirIngresos).padding(horizontal = MargenPantalla)) {
                    Text(
                        if (al.queda > 0) stringResource(R.string.alcance, Dinero.formatear(al.porDia, conCentavos = false), fecha) else stringResource(R.string.alcance_no, fecha),
                        style = Texto.cuerpo, color = if (al.queda > 0) c.tinta else c.urgente,
                    )
                    if (al.cobrosAntes > 0) Text(stringResource(R.string.alcance_desc, Dinero.formatear(al.cobrosAntes, conCentavos = false)), style = Texto.secundario, color = c.apagado)
                }
            }
        }
        // 1.8.1: atajos a lo que antes solo se encontraba en Ajustes o dentro de otras pantallas
        // 1.16: cuadrícula compacta: 7 atajos + "Más" (hoja con todos). Antes, chips que ocupaban media pantalla
        item(key = "atajos") {
            val atajos = listOfNotNull(
                Triple(R.string.atajo_tarjetas, Icons.Filled.AccountBox, abrirTarjetas),
                Triple(R.string.atajo_meses, Icons.Filled.ShoppingCart, abrirMeses),
                Triple(R.string.atajo_ingresos, Icons.Filled.AddCircle, abrirIngresos),
                Triple(R.string.atajo_pronostico, Icons.Filled.DateRange, abrirPronostico).takeIf { aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.PRONOSTICO) },
                Triple(R.string.atajo_deudas, Icons.Filled.CheckCircle, abrirDeudas),
                Triple(R.string.atajo_metas, Icons.Filled.Star, abrirMetas),
                // 1.17: en lugar de Ticket entre los visibles (Ticket sigue en Más y en Agregar)
                Triple(R.string.atajo_quiero_comprar, Icons.Filled.Favorite, abrirDeseos).takeIf { aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.DESEOS) },
                Triple(R.string.atajo_ticket, Icons.Filled.Edit, abrirTicket),
                Triple(R.string.atajo_estado, Icons.Filled.Email, abrirEstadoCuenta),
                Triple(R.string.atajo_prestamos, Icons.Filled.Person, abrirPrestamos),
                Triple(R.string.atajo_personas, Icons.Filled.Face, abrirPersonas),
                Triple(R.string.atajo_limites, Icons.Filled.Warning, abrirCategorias),
                Triple(R.string.atajo_detectar, Icons.Filled.Notifications, abrirDeteccion),
            )
            CuadriculaAtajos(atajos.take(7) + Triple(R.string.mas, Icons.Filled.Menu, { verHerramientas = true }), Modifier.padding(horizontal = MargenPantalla))
            if (verHerramientas) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { verHerramientas = false }, containerColor = c.superficieSolida) {
                Text(stringResource(R.string.herramientas), style = Texto.subtitulo, color = c.tinta, modifier = Modifier.padding(horizontal = MargenPantalla))
                Spacer(Modifier.height(Espacio.m))
                CuadriculaAtajos(atajos.map { (t, i, a) -> Triple(t, i, { verHerramientas = false; a() }) }, Modifier.padding(horizontal = MargenPantalla))
                Spacer(Modifier.height(Espacio.l))
            }
        }
        // 1.8.1: un consejo a la vez para descubrir lo que no se ve a simple vista
        if (e.pasos == null) e.consejo?.let { k ->
            item(key = "consejo") {
                Column2(Modifier.animateItem()) {
                    TarjetaAviso(stringResource(k.titulo), stringResource(k.texto), null, accion = stringResource(R.string.entendido) to { vm.consejoVisto(k) }, accionCompacta = true)
                }
            }
        }
        if (!notificaciones) item(key = "notificaciones") {
            Column2(Modifier.animateItem()) {
                TarjetaAviso(stringResource(R.string.activa_notificaciones), stringResource(R.string.activa_notificaciones_desc), null, accion = stringResource(R.string.activar) to pedirPermiso)
            }
        }
        item {
            Seccion(stringResource(R.string.proximos_cobros), Modifier.padding(horizontal = MargenPantalla),
                (stringResource(if (verTodos) R.string.ver_menos else R.string.ver_todos) to { verTodos = !verTodos }).takeIf { e.proximos.size > 8 })
        }
        if (e.proximos.isEmpty() && e.tarjetas.isEmpty()) item { Text(stringResource(R.string.sin_proximos), color = c.apagado, modifier = Modifier.padding(horizontal = MargenPantalla)) }
        // 1.4: el pago de cada tarjeta se acomoda por fecha entre los cobros; lo vencido va primero
        val filas: List<Any> = (com.tuusuario.cuentasclaras.datos.repositorio.Agenda.proximosSinMesesDeTarjeta(proximos, e.tarjetas) + e.tarjetas).sortedWith(compareBy(
            { if (it is CobroVista) it.estado != EstadoCobro.VENCIDO else (it as PagoTarjetaVista).estado != VentanaTarjeta.Estado.Vencida },
            { if (it is CobroVista) it.fecha else (it as PagoTarjetaVista).periodo.limite },
        ))
        items(filas, key = { if (it is CobroVista) "${it.cobroId}-${it.suscripcionId}-${it.compraId}-${it.fecha}" else "t${(it as PagoTarjetaVista).metodoId}" }) { fila ->
            if (fila is PagoTarjetaVista) {
                Box2(Modifier.animateItem()) { RenglonTarjeta(fila, e.hoy, onPagar = { vm.pagarTarjeta(fila) }, onClick = abrirTarjetas, abrirMeses = abrirMeses) }
                return@items
            }
            val cobro = fila as CobroVista
            Box2(Modifier.animateItem()) {
                RenglonCobro(
                    cobro, e.hoy,
                    onClick = { cobro.suscripcionId?.let(abrirDetalle) ?: abrirMeses() },
                    onPagar = cobro.cobroId?.let { id -> { vm.pagar(id) } },
                    menu = cobro.suscripcionId?.let { sid ->
                        listOf(
                            stringResource(R.string.editar) to { abrirDetalle(sid) },
                            stringResource(R.string.pausar) to { vm.cambiarEstado(sid, EstadoSuscripcion.PAUSADA) },
                            stringResource(R.string.cancelar_suscripcion) to { vm.cambiarEstado(sid, EstadoSuscripcion.CANCELADA) },
                        )
                    } ?: emptyList(),
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (desglose) {
        // RF-29: desglose del total al tocarlo
        AlertDialog(
            onDismissRequest = { desglose = false },
            confirmButton = { TextButton({ desglose = false }) { Text(stringResource(R.string.listo)) } },
            title = { Text(stringResource(R.string.desglose_titulo, Formato.mes(r, e.hoy))) },
            text = {
                Text(
                    stringResource(R.string.desglose_completo, Dinero.formatear(e.porPagar.deSuscripciones), Dinero.formatear(e.porPagar.deMeses), Dinero.formatear(e.porPagar.deTarjetas), Dinero.formatear(e.porPagar.total), Dinero.formatear(e.porPagar.falta)) +
                        (if (e.porPagar.domiciliado > 0) "\n" + stringResource(R.string.desglose_domiciliado, Dinero.formatear(e.porPagar.domiciliado)) else ""),
                )
            },
        )
    }
}

@Composable private fun Box2(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) =
    androidx.compose.foundation.layout.Box(modifier.padding(horizontal = MargenPantalla)) { contenido() }

@Composable private fun Column2(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) =
    androidx.compose.foundation.layout.Column(modifier.padding(horizontal = MargenPantalla)) { contenido() }

/** 1.9.2: lo que pasa al terminar de bajar una versión, desde Inicio o desde Ajustes. Nunca manda al navegador. */
fun resultadoActualizacion(ctx: android.content.Context, res: com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado) {
    val aviso = { id: Int -> android.widget.Toast.makeText(ctx, ctx.getString(id), android.widget.Toast.LENGTH_LONG).show() }
    when (res) {
        com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado.FaltaPermiso -> {
            aviso(R.string.permitir_instalar)
            runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${ctx.packageName}"))) }
        }
        com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado.FirmaDistinta -> aviso(R.string.firma_distinta)
        com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado.Error -> aviso(R.string.error_actualizar)
        com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado.Instalando -> {}
    }
}

/** 1.16: atajos en 4 columnas, ícono en un cuadro de color y nombre debajo (toque de 72 dp de alto). */
@Composable
private fun CuadriculaAtajos(atajos: List<Triple<Int, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>>, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    androidx.compose.foundation.layout.Column(modifier, verticalArrangement = Arrangement.spacedBy(Espacio.xs)) {
        atajos.chunked(4).forEach { fila ->
            androidx.compose.foundation.layout.Row {
                fila.forEach { (texto, icono, accion) ->
                    androidx.compose.foundation.layout.Column(
                        Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(Espacio.radioM))
                            .clickable(role = Role.Button, onClick = accion).padding(vertical = Espacio.s),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    ) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(c.marcador.copy(alpha = 0.14f)),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) { Icon(icono, null, tint = c.marcador, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.height(Espacio.xs))
                        Text(stringResource(texto), style = Texto.etiqueta, color = c.tinta, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
