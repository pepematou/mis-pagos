package com.tuusuario.cuentasclaras.ui.editor

import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.ui.componentes.coloresSwitch
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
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

/** RF-01 / RF-02, mockup "Nueva suscripción". */
@Composable
fun EditorScreen(cerrar: () -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var dialogo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(e.guardado) { if (e.guardado) cerrar() }

    Column(Modifier.fillMaxSize().imePadding()) {
        com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
            TextButton(cerrar) { Text(stringResource(R.string.cancelar), color = LocalColores.current.apagado) }
            Text(
                stringResource(if (e.id != 0L) R.string.editar_suscripcion else if (e.anual) R.string.nuevo_pago_anual else R.string.nueva_suscripcion),
                style = Texto.subtitulo, color = LocalColores.current.tinta, modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l),
            verticalArrangement = Arrangement.spacedBy(Espacio.l),
        ) {
            CampoTexto(stringResource(R.string.nombre), e.nombre, { t -> vm.cambiar { it.copy(nombre = t.take(40)) } }, error = e.errNombre?.let { stringResource(it) })
            CampoMonto(stringResource(if (e.montoVariable) R.string.monto_aproximado else R.string.monto), e.monto, { t -> vm.cambiar { it.copy(monto = t) } }, e.errMonto?.let { stringResource(it) })
            // 1.11: luz, agua, gas: el monto cambia cada recibo
            RenglonSwitch(stringResource(R.string.monto_variable), stringResource(R.string.monto_variable_desc), e.montoVariable) { v -> vm.cambiar { it.copy(montoVariable = v) } }
            // 1.16: el banco lo cobra solo; al pasar la fecha queda pagado
            RenglonSwitch(stringResource(R.string.domiciliado), stringResource(R.string.domiciliado_desc), e.domiciliado) { v -> vm.cambiar { it.copy(domiciliado = v) } }
            GrupoChips(
                stringResource(R.string.cada_cuanto), Frecuencia.entries.map { it to Formato.frecuencia(r, it) }, e.frecuencia,
                { f -> vm.cambiar { it.copy(frecuencia = f) } },
            )
            RenglonSwitch(stringResource(R.string.es_prueba), stringResource(R.string.es_prueba_desc), e.prueba) { p -> vm.cambiar { it.copy(prueba = p, finPrueba = it.finPrueba ?: it.proximo) } }
            if (e.prueba) {
                CampoSelector(stringResource(R.string.fin_prueba), e.finPrueba?.let { Formato.fechaConAnio(r, it) } ?: "—", { dialogo = "fin" })
            } else {
                CampoSelector(stringResource(R.string.proximo_cobro), Formato.fechaConAnio(r, e.proximo), { dialogo = "fecha" })
            }
            e.errFecha?.let { Text(stringResource(it), color = c.urgente, style = Texto.secundario) }
            GrupoChips(
                stringResource(R.string.avisarme_antes),
                listOf(0 to stringResource(R.string.mismo_dia), 1 to stringResource(R.string.un_dia), 3 to stringResource(R.string.tres_dias), 7 to stringResource(R.string.una_semana))
                    // 1.10: los pagos grandes del año se avisan con más tiempo
                    .let { if (e.anual || e.diasAviso > 7 || e.frecuencia == Frecuencia.ANUAL || e.frecuencia == Frecuencia.SEMESTRAL) it + listOf(14 to stringResource(R.string.dos_semanas), 30 to stringResource(R.string.un_mes)) else it },
                e.diasAviso, { d -> vm.cambiar { it.copy(diasAviso = d) } },
            )
            CampoSelector(stringResource(R.string.categoria), e.categorias.firstOrNull { it.id == e.categoriaId }?.nombre ?: "—", { dialogo = "cat" })
            // 1.12: solo si hay personas dadas de alta
            if (e.personas.isNotEmpty()) CampoSelector(stringResource(R.string.de_quien), e.personas.firstOrNull { it.id == e.personaId }?.nombre ?: stringResource(R.string.nadie_en_especial), { dialogo = "persona" })
            CampoSelector(stringResource(R.string.metodo_pago), e.metodos.firstOrNull { it.id == e.metodoId }?.alias ?: stringResource(R.string.ninguno), { dialogo = "met" })
            CampoTexto(stringResource(R.string.notas), e.notas, { t -> vm.cambiar { it.copy(notas = t.take(500)) } }, error = e.errNotas?.let { stringResource(it) }, maxLineas = 3)
            Spacer(Modifier.height(Espacio.s))
        }
        BotonPrincipal(
            stringResource(if (e.anual) R.string.guardar_pago else R.string.guardar_suscripcion), vm::guardar,
            Modifier.padding(Espacio.l), habilitado = e.completo, cargando = e.guardando,
        )
    }

    when (dialogo) {
        "fecha" -> DialogoFecha(e.proximo, e.hoy, { f -> vm.cambiar { it.copy(proximo = f) } }) { dialogo = null }
        "fin" -> DialogoFecha(e.finPrueba ?: e.hoy, e.hoy, { f -> vm.cambiar { it.copy(finPrueba = f) } }) { dialogo = null }
        "persona" -> DialogoLista(stringResource(R.string.de_quien), listOf<Pair<Long?, String>>(null to stringResource(R.string.nadie_en_especial)) + e.personas.map { it.id to it.nombre },
            { id -> vm.cambiar { it.copy(personaId = id) } }) { dialogo = null }
        "cat" -> DialogoLista(stringResource(R.string.categoria), e.categorias.map { it.id to it.nombre }, { id -> vm.cambiar { it.copy(categoriaId = id) } }) { dialogo = null }
        "met" -> DialogoLista(
            stringResource(R.string.metodo_pago),
            listOf<Pair<Long?, String>>(null to stringResource(R.string.ninguno)) + e.metodos.map { it.id to it.alias },
            { id -> vm.cambiar { it.copy(metodoId = id) } },
        ) { dialogo = null }
    }
}

/** 1.16: todo el renglón cambia el interruptor, no solo el switch. */
@Composable
private fun RenglonSwitch(titulo: String, sub: String, valor: Boolean, onCambio: (Boolean) -> Unit) {
    val c = LocalColores.current
    Row(
        Modifier.fillMaxWidth().toggleable(valor, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onCambio).padding(vertical = Espacio.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Texto.cuerpo, color = c.tinta)
            Text(sub, style = Texto.secundario, color = c.apagado)
        }
        Switch(valor, null, colors = coloresSwitch())
    }
}
