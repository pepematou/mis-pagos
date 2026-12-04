package com.tuusuario.cuentasclaras.ui.detalle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoConfirmar
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.Seccion
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaAviso
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

@Composable
fun DetalleScreen(volver: () -> Unit, editar: (Long) -> Unit, vm: DetalleViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var confirmarBorrar by remember { mutableStateOf(false) }
    var confirmarCancelar by remember { mutableStateOf(false) }
    var pagando by remember { mutableStateOf<Long?>(null) }
    val s = e.s

    Column(Modifier.fillMaxSize()) {
        com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
            IconButton(volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = LocalColores.current.tinta) }
            Text(s?.nombre.orEmpty(), style = Texto.subtitulo, color = LocalColores.current.tinta, modifier = Modifier.weight(1f).semantics { heading() })
            if (s != null) TextButton({ editar(s.id) }) { Text(stringResource(R.string.editar), color = LocalColores.current.tinta) }
        }
        if (e.cargado && s == null) { Text(stringResource(R.string.no_existe), Modifier.padding(Espacio.l), color = c.apagado); return@Column }
        if (s == null) return@Column
        val pendiente = e.cobros.firstOrNull { it.estado == EstadoCobro.PROGRAMADO || it.estado == EstadoCobro.AVISADO }

        LazyColumn(Modifier.weight(1f).padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            item {
                Tarjeta {
                    Text(Dinero.formatear(s.montoCentavos), style = Texto.titulo, color = c.tinta)
                    Text(Formato.frecuencia(r, s.frecuencia) + " · " + stringResource(R.string.equivale_mes, Dinero.formatear(e.mensual)), style = Texto.secundario, color = c.apagado)
                    Spacer(Modifier.height(Espacio.m))
                    Dato(stringResource(R.string.estado), r.getStringArray(R.array.estados_suscripcion)[s.estado.ordinal])
                    if (s.estado == EstadoSuscripcion.ACTIVA || s.estado == EstadoSuscripcion.PRUEBA) {
                        Dato(stringResource(R.string.proximo_cobro), Formato.fechaConAnio(r, s.proximoCobro) + " · " + Formato.relativo(r, s.proximoCobro, e.hoy))
                    }
                    if (s.estado == EstadoSuscripcion.PRUEBA && s.finPrueba != null) Dato(stringResource(R.string.fin_prueba), Formato.fechaConAnio(r, s.finPrueba))
                    Dato(stringResource(R.string.categoria), e.categoria)
                    Dato(stringResource(R.string.metodo_pago), e.metodo ?: stringResource(R.string.ninguno))
                    Dato(stringResource(R.string.aviso), r.getQuantityString(R.plurals.dias_antes, s.diasAviso, s.diasAviso))
                    if (s.notas.isNotBlank()) Dato(stringResource(R.string.notas), s.notas)
                }
            }
            e.aumento?.let { a ->
                item {
                    TarjetaAviso(
                        stringResource(R.string.subio, s.nombre, Dinero.formatear(a.aumento.mensual, a.aumento.mensual % 100 != 0L)),
                        stringResource(R.string.subio_desc, Dinero.formatear(a.cambio.montoAnterior), Dinero.formatear(a.cambio.montoNuevo), Dinero.formatear(a.aumento.anual, false)),
                        c.urgente,
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Espacio.s), modifier = Modifier.padding(top = Espacio.s)) {
                    // "Ya lo pagué" solo cuando el cobro está cerca o ya pasó; a 30 días confunde
                    if (pendiente != null && !pendiente.fecha.isAfter(e.hoy.plusDays(7))) {
                        BotonPrincipal(stringResource(R.string.ya_lo_pague), { pagando = pendiente.id })
                    }
                    when (s.estado) {
                        EstadoSuscripcion.ACTIVA, EstadoSuscripcion.PRUEBA -> {
                            if (s.estado == EstadoSuscripcion.ACTIVA) BotonSecundario(stringResource(R.string.pausar), { vm.cambiarEstado(EstadoSuscripcion.PAUSADA) })
                            BotonSecundario(stringResource(R.string.cancelar_suscripcion), { confirmarCancelar = true }, color = c.urgente)
                        }
                        EstadoSuscripcion.PAUSADA -> {
                            BotonSecundario(stringResource(R.string.reanudar), { vm.cambiarEstado(EstadoSuscripcion.ACTIVA) })
                            BotonSecundario(stringResource(R.string.cancelar_suscripcion), { confirmarCancelar = true }, color = c.urgente)
                        }
                        EstadoSuscripcion.CANCELADA -> BotonSecundario(stringResource(R.string.reactivar), { vm.cambiarEstado(EstadoSuscripcion.ACTIVA) })
                    }
                }
            }
            item { Seccion(stringResource(R.string.historial)) }
            val historial = e.cobros.filter { it.estado == EstadoCobro.PAGADO || it.estado == EstadoCobro.VENCIDO }
            if (historial.isEmpty()) item { Text(stringResource(R.string.historial_vacio), style = Texto.secundario, color = c.apagado) }
            items(historial, key = { it.id }) { cobro ->
                Row(Modifier.fillMaxWidth().padding(vertical = Espacio.xs).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Formato.fechaConAnio(r, cobro.fecha), style = Texto.normal, color = c.tinta, modifier = Modifier.weight(1f))
                    if (cobro.estado == EstadoCobro.VENCIDO) {
                        TextButton({ vm.pagar(cobro.id, null) }) { Text(stringResource(R.string.confirmar), color = c.urgente) }
                    } else {
                        Text(Dinero.formatear(cobro.montoCentavos), style = Texto.monto, color = c.pagado)
                    }
                }
            }
            // Eliminar es raro e irreversible: queda al final y sin peso visual
            item {
                TextButton({ confirmarBorrar = true }, Modifier.fillMaxWidth().padding(top = Espacio.l).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.eliminar), color = c.urgente, style = Texto.secundario)
                }
            }
            item { Spacer(Modifier.height(Espacio.l)) }
        }
    }

    if (confirmarBorrar) DialogoConfirmar(
        stringResource(R.string.eliminar_titulo), stringResource(R.string.eliminar_texto), stringResource(R.string.eliminar),
        { vm.eliminar(volver) },
    ) { confirmarBorrar = false }
    if (confirmarCancelar && s != null) DialogoConfirmar(
        stringResource(R.string.cancelar_titulo, s.nombre), stringResource(R.string.cancelar_texto), stringResource(R.string.cancelar_suscripcion),
        { vm.cambiarEstado(EstadoSuscripcion.CANCELADA) },
    ) { confirmarCancelar = false }
    pagando?.let { id ->
        // RF-08: el usuario puede ajustar el monto real si fue distinto
        var texto by remember(id) { mutableStateOf(Dinero.paraCampo(s?.montoCentavos ?: 0)) }
        val monto = Dinero.leer(texto)
        AlertDialog(
            onDismissRequest = { pagando = null },
            title = { Text(stringResource(R.string.registrar_pago)) },
            text = { CampoMonto(stringResource(R.string.monto_cobrado), texto, { texto = it }, if (monto == null) stringResource(R.string.error_monto) else null) },
            confirmButton = { TextButton({ vm.pagar(id, monto?.takeIf { it != s?.montoCentavos }); pagando = null }, enabled = monto != null) { Text(stringResource(R.string.registrar)) } },
            dismissButton = { TextButton({ pagando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    val c = LocalColores.current
    Row(Modifier.fillMaxWidth().padding(vertical = Espacio.xs)) {
        Text(etiqueta, style = Texto.secundario, color = c.apagado, modifier = Modifier.weight(0.4f))
        Text(valor, style = Texto.normal, color = c.tinta, modifier = Modifier.weight(0.6f))
    }
}
