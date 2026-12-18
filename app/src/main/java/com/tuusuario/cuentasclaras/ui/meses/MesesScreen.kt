package com.tuusuario.cuentasclaras.ui.meses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import androidx.compose.ui.Alignment
import com.tuusuario.cuentasclaras.dominio.Analisis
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
    var simulando by remember { mutableStateOf<Agenda.EstadoCompraVista?>(null) }
    val deseos by vm.deseos.collectAsStateWithLifecycle()
    val deseosEnOrden by vm.deseosEnOrden.collectAsStateWithLifecycle()
    val aj = com.tuusuario.cuentasclaras.ui.tema.LocalAjustes.current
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
        // 1.18: línea de tiempo de lo que se te libera (antes, solo la próxima)
        val libera = Analisis.liberacion(a, hoy)
        if (libera.isNotEmpty() && aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.LIBERACION)) item { LineaLiberacion(libera, hoy) }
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
                        BotonSecundario(stringResource(R.string.y_si_la_liquido), { simulando = e; abierta = null })
                    }
                    BotonSecundario(stringResource(R.string.eliminar), { confirmar = r.getString(R.string.eliminar_compra_texto) to { vm.eliminar(e.compra.id) }; abierta = null }, color = c.urgente)
                }
            },
            confirmButton = { TextButton({ abierta = null }) { Text(stringResource(R.string.listo)) } },
        )
    }
    simulando?.let { e ->
        val l = remember(e, a) { a?.let { Analisis.liquidarAntes(e.compra, it.cobros, hoy) } }
        // Efecto en Quiero comprar: el primero de la lista que cambia de fecha
        val cambio = remember(e, a, deseos, deseosEnOrden) {
            val ag0 = a ?: return@remember null
            val sin = ag0.copy(cobros = ag0.cobros.filter { it.compraMesesId != e.compra.id || it.fecha.isBefore(hoy) })
            val pendientes = deseos.filter { !it.comprado }
            val conCompra = Analisis.planesDeseos(ag0, hoy, pendientes, deseosEnOrden)
            val sinCompra = Analisis.planesDeseos(sin, hoy, pendientes, deseosEnOrden)
            pendientes.filter { it.precioCentavos != null }.firstNotNullOfOrNull { d ->
                val antes = conCompra[d.id]?.let(Analisis::mejor)?.desde
                val despues = sinCompra[d.id]?.let(Analisis::mejor)?.desde
                if (despues != null && (antes == null || despues < antes)) Triple(d.nombre, despues, antes) else null
            }
        }
        AlertDialog(
            onDismissRequest = { simulando = null },
            title = { Text(stringResource(R.string.y_si_la_liquido)) },
            text = {
                if (l != null) Column(verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
                    Text(stringResource(R.string.liquidar_pagas_hoy, Dinero.formatear(l.pagoHoy)), style = Texto.cuerpo)
                    Text(if (l.ahorro > 0) stringResource(R.string.liquidar_ahorras, Dinero.formatear(l.ahorro)) else stringResource(R.string.liquidar_sin_ahorro), style = Texto.secundario)
                    l.libera?.let { m -> Text(stringResource(R.string.liquidar_libera, Formato.mes(r, m.atDay(1)) + if (m.year != hoy.year) " ${m.year}" else "", Dinero.formatear(l.mensualidad, false)), style = Texto.secundario) }
                    cambio?.let { (nombre, despues, antes) ->
                        fun mes(m: YearMonth) = Formato.mes(r, m.atDay(1)) + if (m.year != hoy.year) " ${m.year}" else ""
                        Text(stringResource(R.string.liquidar_deseo, nombre, mes(despues), antes?.let(::mes) ?: r.getString(R.string.mas_de_un_anio)), style = Texto.secundario, color = c.pagado)
                    }
                }
            },
            confirmButton = { TextButton({ vm.liquidar(e.compra.id); simulando = null }) { Text(stringResource(R.string.liquidar_si)) } },
            dismissButton = { TextButton({ simulando = null }) { Text(stringResource(R.string.cancelar)) } },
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

/** 1.18: mes por mes, cuánto vuelve a tu bolsillo cuando termina cada compra a meses. */
@Composable
private fun LineaLiberacion(libera: List<Analisis.Liberacion>, hoy: java.time.LocalDate) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    Column(Modifier.padding(horizontal = Espacio.l).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).padding(Espacio.l)) {
        Text(stringResource(R.string.se_te_libera), style = Texto.subtitulo, color = c.tinta)
        Text(stringResource(R.string.se_te_libera_desc), style = Texto.secundario, color = c.apagado)
        Spacer(Modifier.height(Espacio.m))
        libera.take(6).forEachIndexed { i, l ->
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                // Riel con punto: el texto dice lo mismo, el dibujo solo acompaña
                Box(Modifier.width(20.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    if (i < minOf(libera.size, 6) - 1) Box(Modifier.padding(top = 10.dp).width(2.dp).fillMaxHeight().background(c.pagado.copy(alpha = 0.35f)))
                    Box(Modifier.padding(top = 4.dp).size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.pagado))
                }
                Spacer(Modifier.width(Espacio.m))
                Column(Modifier.weight(1f).padding(bottom = Espacio.m)) {
                    Row {
                        Text(Formato.mes(r, l.mes.atDay(1)).replaceFirstChar { it.uppercase() } + if (l.mes.year != hoy.year) " ${l.mes.year}" else "", style = Texto.cuerpo, color = c.tinta, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.libera_mas, Dinero.formatear(l.liberado, false)), style = Texto.cuerpo, color = c.pagado)
                    }
                    Text(l.terminan.joinToString(", "), style = Texto.secundario, color = c.apagado)
                }
            }
        }
        Text(stringResource(R.string.libera_acumulado, Dinero.formatear(libera.take(6).last().acumulado, false)), style = Texto.secundario, color = c.tinta)
    }
}
