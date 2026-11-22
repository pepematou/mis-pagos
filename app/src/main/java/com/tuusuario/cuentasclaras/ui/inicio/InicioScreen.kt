package com.tuusuario.cuentasclaras.ui.inicio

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

@Composable
fun InicioScreen(abrirDetalle: (Long) -> Unit, abrirAjustes: () -> Unit, agregar: () -> Unit, abrirMeses: () -> Unit, abrirTarjetas: () -> Unit = {}, vm: InicioViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val ctx = LocalContext.current
    val r = ctx.resources
    var desglose by remember { mutableStateOf(false) }
    var verTodos by remember { mutableStateOf(false) }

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

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        item {
            TituloPantalla(null, Formato.mesTitulo(r, e.hoy)) {
                IconButton(onClick = abrirAjustes) { Icon(Icons.Filled.Settings, stringResource(R.string.ajustes), tint = c.tinta) }
            }
        }
        if (!e.cargado) return@LazyColumn
        if (!e.haySuscripciones && !e.hayCompras && e.tarjetas.isEmpty()) {
            item { EstadoVacio(stringResource(R.string.vacio_inicio), stringResource(R.string.agregar_suscripcion), agregar) }
            return@LazyColumn
        }
        item {
            val partes = listOfNotNull(
                pluralStringResource(R.plurals.servicios, e.total.servicios, e.total.servicios).takeIf { e.total.servicios > 0 },
                pluralStringResource(R.plurals.compras_meses, e.total.compras, e.total.compras).takeIf { e.total.compras > 0 },
            ).joinToString(stringResource(R.string.y))
            // Recién agregados: el primer cobro cae el mes que entra; se explica en vez de mostrar un $0 sin contexto
            val detalle = when {
                partes.isNotEmpty() -> partes
                e.alMes > 0 && e.primerCobro != null -> stringResource(R.string.sin_cobros_aun, Dinero.formatear(e.alMes, conCentavos = false), Formato.fechaLarga(r, e.primerCobro!!))
                else -> stringResource(R.string.sin_cobros_mes)
            }
            TarjetaTotal(stringResource(R.string.este_mes_pagas), e.total.totalCentavos, detalle, onClick = { desglose = true })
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
        val filas: List<Any> = (proximos + e.tarjetas).sortedWith(compareBy(
            { if (it is CobroVista) it.estado != EstadoCobro.VENCIDO else (it as PagoTarjetaVista).estado != VentanaTarjeta.Estado.Vencida },
            { if (it is CobroVista) it.fecha else (it as PagoTarjetaVista).periodo.limite },
        ))
        items(filas, key = { if (it is CobroVista) "${it.cobroId}-${it.suscripcionId}-${it.compraId}-${it.fecha}" else "t${(it as PagoTarjetaVista).metodoId}" }) { fila ->
            if (fila is PagoTarjetaVista) {
                Box2(Modifier.animateItem()) { RenglonTarjeta(fila, e.hoy, onPagar = { vm.pagarTarjeta(fila) }, onClick = abrirTarjetas) }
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
                    stringResource(R.string.desglose_texto, Dinero.formatear(e.total.deSuscripciones), Dinero.formatear(e.total.deMeses), Dinero.formatear(e.total.totalCentavos)),
                )
            },
        )
    }
}

@Composable private fun Box2(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) =
    androidx.compose.foundation.layout.Box(modifier.padding(horizontal = MargenPantalla)) { contenido() }

@Composable private fun Column2(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) =
    androidx.compose.foundation.layout.Column(modifier.padding(horizontal = MargenPantalla)) { contenido() }
