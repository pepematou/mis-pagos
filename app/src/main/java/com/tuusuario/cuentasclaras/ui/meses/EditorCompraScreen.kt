package com.tuusuario.cuentasclaras.ui.meses

import com.tuusuario.cuentasclaras.ui.componentes.textoRegla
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.fechas.PlanMeses
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.CampoSelector
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoFecha
import com.tuusuario.cuentasclaras.ui.componentes.DialogoLista
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

/** RF-24, mockup "Nueva compra a meses". */
@Composable
fun EditorCompraScreen(cerrar: () -> Unit, abrirTarjetas: () -> Unit, vm: EditorCompraViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var dialogo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(e.guardado) { if (e.guardado) cerrar() }

    Column(Modifier.fillMaxSize().imePadding()) {
        com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
            TextButton(cerrar) { Text(stringResource(R.string.cancelar), color = LocalColores.current.apagado) }
            Text(stringResource(R.string.compra_a_meses), style = Texto.subtitulo, color = LocalColores.current.tinta, modifier = Modifier.weight(1f).semantics { heading() })
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.l)) {
            CampoTexto(stringResource(R.string.que_compraste), e.descripcion, { t -> vm.cambiar { it.copy(descripcion = t.take(40)) } })
            CampoMonto(stringResource(R.string.precio_total), e.total, { t -> vm.cambiar { it.copy(total = t) } }, null)
            GrupoChips(
                stringResource(R.string.a_cuantos_meses), listOf(3, 6, 9, 12, 18, 24).map { it to "$it" } + (0 to stringResource(R.string.otro)),
                e.meses, { m -> vm.cambiar { it.copy(meses = m) } },
            )
            if (e.meses == 0) CampoTexto(stringResource(R.string.numero_meses), e.mesesOtro, { t -> vm.cambiar { it.copy(mesesOtro = t.filter(Char::isDigit).take(3)) } }, teclado = KeyboardType.Number)
            GrupoChips(
                stringResource(R.string.tipo), listOf(false to stringResource(R.string.sin_intereses), true to stringResource(R.string.con_intereses)),
                e.conIntereses, { b -> vm.cambiar { it.copy(conIntereses = b) } },
            )
            if (e.conIntereses) CampoMonto(stringResource(R.string.pago_mensual_banco), e.pagoMensual, { t -> vm.cambiar { it.copy(pagoMensual = t) } }, null)
            if (e.tarjetas.isEmpty()) {
                Text(stringResource(R.string.sin_tarjetas_credito), style = Texto.secundario, color = c.apagado)
                BotonSecundario(stringResource(R.string.agregar_tarjeta), abrirTarjetas)
            } else {
                val t = e.tarjetas.firstOrNull { it.id == e.tarjetaId }
                CampoSelector(stringResource(R.string.tarjeta), t?.let { "${it.alias} · " + textoRegla(it) } ?: "—", { dialogo = "tarjeta" })
            }
            CampoSelector(stringResource(R.string.fecha_compra), Formato.fechaConAnio(r, e.fechaCompra), { dialogo = "fecha" })
            CampoSelector(stringResource(R.string.categoria), e.categorias.firstOrNull { it.id == e.categoriaId }?.nombre ?: "—", { dialogo = "cat" })
            // 1.12: solo si hay personas dadas de alta
            if (e.personas.isNotEmpty()) CampoSelector(stringResource(R.string.de_quien), e.personas.firstOrNull { it.id == e.personaId }?.nombre ?: stringResource(R.string.nadie_en_especial), { dialogo = "persona" })
            if (e.plan.isNotEmpty()) VistaPrevia(e.plan, e.conIntereses, Dinero.leer(e.total) ?: 0, e.fechaCompra)
            e.error?.let { Text(stringResource(it), color = c.urgente, style = Texto.secundario) }
            Spacer(Modifier.height(Espacio.s))
        }
        BotonPrincipal(stringResource(R.string.guardar_compra), vm::guardar, Modifier.padding(Espacio.l), habilitado = e.plan.isNotEmpty() && e.descripcion.isNotBlank(), cargando = e.guardando)
    }

    when (dialogo) {
        "tarjeta" -> DialogoLista(stringResource(R.string.tarjeta), e.tarjetas.map { it.id to it.alias }, { id -> vm.cambiar { it.copy(tarjetaId = id) } }) { dialogo = null }
        "persona" -> DialogoLista(stringResource(R.string.de_quien), listOf<Pair<Long?, String>>(null to stringResource(R.string.nadie_en_especial)) + e.personas.map { it.id to it.nombre },
            { id -> vm.cambiar { it.copy(personaId = id) } }) { dialogo = null }
        "cat" -> DialogoLista(stringResource(R.string.categoria), e.categorias.map { it.id to it.nombre }, { id -> vm.cambiar { it.copy(categoriaId = id) } }) { dialogo = null }
        "fecha" -> DialogoFecha(e.fechaCompra, null, { f -> vm.cambiar { it.copy(fechaCompra = f) } }) { dialogo = null }
    }
}

@Composable
private fun VistaPrevia(plan: List<PlanMeses.Pago>, conIntereses: Boolean, precio: Long, compra: java.time.LocalDate) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val pago = plan.first().montoCentavos
    val ultimo = plan.last().montoCentavos
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Espacio.radioM)).background(c.relleno).padding(Espacio.l)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            if (ultimo == pago) stringResource(R.string.n_pagos_de, plan.size, Dinero.formatear(pago, pago % 100 != 0L))
            else stringResource(R.string.n_pagos_de_ultimo, plan.size - 1, Dinero.formatear(pago), Dinero.formatear(ultimo)),
            style = Texto.subtitulo, color = c.tinta,
        )
        Text(
            stringResource(R.string.primero_ultimo, Formato.fechaLarga(r, plan.first().fecha), Formato.fechaConAnio(r, plan.last().fecha)),
            style = Texto.secundario, color = c.tinta,
        )
        if (conIntereses) {
            val financiado = PlanMeses.totalFinanciado(pago, plan.size)
            Text(stringResource(R.string.financiado_intereses, Dinero.formatear(financiado), Dinero.formatear(financiado - precio)), style = Texto.secundario, color = c.urgente)
        }
        if (plan.any { it.fecha.isBefore(java.time.LocalDate.now()) }) {
            Text(stringResource(R.string.pagos_pasados_hechos), style = Texto.secundario, color = c.apagado)
        }
    }
}
