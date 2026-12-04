package com.tuusuario.cuentasclaras.ui.meses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.DialogoConfirmar
import com.tuusuario.cuentasclaras.ui.componentes.EstadoVacio
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaTotal
import com.tuusuario.cuentasclaras.ui.componentes.TiraPagos
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import java.time.YearMonth

/** RF-26 y RF-30, mockup "Compras a meses". */
@Composable
fun MesesScreen(agregar: () -> Unit, volver: () -> Unit = {}, vm: MesesViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val hoy = remember { vm.hoy() }
    var abierta by remember { mutableStateOf<Agenda.EstadoCompraVista?>(null) }
    var confirmar by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val a = ag

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        // Se abre desde Gastos o Inicio sin barra de abajo: hace falta volver y un botón para agregar
        item {
            // 1.9.0 Sunbringer: la flecha va dentro de la barra negra
            if (!c.sunbringer) IconButton(volver, Modifier.padding(start = Espacio.xs, top = Espacio.xs)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = c.tinta) }
            TituloPantalla(stringResource(R.string.tarjetas_credito), stringResource(R.string.compras_a_meses), volver = volver.takeIf { c.sunbringer }) {
                IconButton(agregar) { Icon(Icons.Filled.Add, stringResource(R.string.agregar_compra), tint = LocalColores.current.tinta) }
            }
        }
        if (a == null) return@LazyColumn
        val compras = a.estadoCompras().sortedWith(compareBy({ it.compra.estado != EstadoCompra.ACTIVA }, { it.fin }))
        if (compras.isEmpty()) {
            item { EstadoVacio(stringResource(R.string.vacio_meses), stringResource(R.string.agregar_compra), agregar) }
            return@LazyColumn
        }
        item {
            val mes = YearMonth.from(hoy)
            val esteMes = a.cobros.filter { it.compraMesesId != null && YearMonth.from(it.fecha) == mes }.sumOf { it.montoCentavos }
            val activas = compras.filter { it.compra.estado == EstadoCompra.ACTIVA }
            TarjetaTotal(
                stringResource(R.string.este_mes_pagas_meses), esteMes,
                pluralStringResource(R.plurals.te_faltan, activas.size, Dinero.formatear(activas.sumOf { it.restante }, false), activas.size),
            )
        }
        a.proximaLiberacion()?.let { l ->
            item {
                Text(
                    stringResource(R.string.liberacion, Formato.mes(r, l.mes) + if (l.mes.year != hoy.year) " ${l.mes.year}" else "", Dinero.formatear(l.montoCentavos, false), l.nombres.joinToString(", ")),
                    style = Texto.secundario, color = c.pagado, modifier = Modifier.padding(horizontal = Espacio.l),
                )
            }
        }
        items(compras, key = { it.compra.id }) { e -> TarjetaCompra(e, hoy) { abierta = e } }
        item { Spacer(Modifier.height(24.dp)) }
    }

    abierta?.let { e ->
        AlertDialog(
            onDismissRequest = { abierta = null },
            title = { Text(e.compra.descripcion) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
                    Text(stringResource(R.string.restante_x, Dinero.formatear(e.restante)))
                    if (e.compra.conIntereses) {
                        Text(stringResource(R.string.costo_intereses_x, Dinero.formatear(e.compra.pagoMensualCentavos * e.compra.meses - e.compra.totalCentavos)))
                    }
                    if (e.compra.estado == EstadoCompra.ACTIVA) {
                        BotonSecundario(stringResource(R.string.registrar_pago_adelantado), { vm.pagarSiguiente(e.compra.id); abierta = null })
                        BotonSecundario(stringResource(R.string.liquidar), { confirmar = r.getString(R.string.liquidar_texto) to { vm.liquidar(e.compra.id) }; abierta = null })
                    }
                    BotonSecundario(stringResource(R.string.eliminar), { confirmar = r.getString(R.string.eliminar_compra_texto) to { vm.eliminar(e.compra.id) }; abierta = null }, color = c.urgente)
                }
            },
            confirmButton = { TextButton({ abierta = null }) { Text(stringResource(R.string.listo)) } },
        )
    }
    confirmar?.let { (texto, accion) ->
        DialogoConfirmar(stringResource(R.string.confirmar), texto, stringResource(R.string.si_continuar), accion) { confirmar = null }
    }
}

@Composable
private fun TarjetaCompra(e: Agenda.EstadoCompraVista, hoy: java.time.LocalDate, onClick: () -> Unit) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val compra = e.compra
    val tipo = stringResource(if (compra.conIntereses) R.string.con_intereses_n else R.string.sin_intereses_n, compra.meses)
    val estadoTexto = when {
        compra.estado == EstadoCompra.LIQUIDADA -> stringResource(R.string.liquidada)
        compra.estado == EstadoCompra.TERMINADA -> stringResource(R.string.terminada)
        // 1.6.1: se cuenta lo ya pagado ("0 de 12 pagados" al agregarla), no el número del siguiente pago
        e.pagados == compra.meses - 1 -> stringResource(R.string.n_de_m_pagados, e.pagados, compra.meses) + " · " + stringResource(R.string.falta_el_ultimo)
        else -> stringResource(R.string.n_de_m_pagados, e.pagados, compra.meses)
    }
    val fin = e.fin?.let {
        if (YearMonth.from(it) == YearMonth.from(hoy)) stringResource(R.string.termina_este_mes)
        else stringResource(R.string.termina_en, Formato.mes(r, it), it.year)
    }.orEmpty()
    val faltan = compra.meses - e.pagados
    val hablado = stringResource(R.string.tira_hablada, e.pagados, compra.meses, faltan, Formato.montoHablado(r, compra.pagoMensualCentavos))
    Column(
        Modifier.padding(horizontal = Espacio.l).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .clickable(role = Role.Button, onClick = onClick).padding(Espacio.l)
            .clearAndSetSemantics { contentDescription = "${compra.descripcion}, $tipo, ${e.metodo.orEmpty()}. $hablado. $fin" },
    ) {
        Row {
            Text(compra.descripcion, style = Texto.cuerpo, color = c.tinta, modifier = Modifier.weight(1f))
            Text(Dinero.formatear(compra.pagoMensualCentavos, compra.pagoMensualCentavos % 100 != 0L), style = Texto.monto, color = c.tinta)
        }
        Text("$tipo, ${e.metodo.orEmpty()}", style = Texto.secundario, color = c.apagado)
        Spacer(Modifier.height(Espacio.m))
        TiraPagos(compra.meses, e.pagados, e.actual?.takeIf { compra.estado == EstadoCompra.ACTIVA })
        Spacer(Modifier.height(Espacio.s))
        Row {
            Text(estadoTexto, style = Texto.secundario, color = c.apagado, modifier = Modifier.weight(1f))
            if (compra.estado == EstadoCompra.ACTIVA) Text(fin, style = Texto.secundario, color = c.apagado)
        }
    }
}
