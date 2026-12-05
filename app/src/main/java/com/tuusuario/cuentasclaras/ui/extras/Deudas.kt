package com.tuusuario.cuentasclaras.ui.extras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.PlanDeudas
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

/** 1.14: compara pagar primero la tasa más alta (avalancha) o el saldo más chico (bola de nieve). */
@Composable
fun DeudasScreen(volver: () -> Unit, abrirTarjetas: () -> Unit, vm: ExtrasViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val deudas = remember(ag) {
        ag.metodos.filter { it.tipo == TipoMetodo.CREDITO && (it.saldoCentavos ?: 0) > 0 }
            .map { PlanDeudas.Deuda(it.id, it.alias, it.saldoCentavos!!, it.tasaAnual ?: 0, it.pagoMinimoCentavos ?: 0) }
    }
    var pago by rememberSaveable { mutableStateOf("") }
    val centavos = Dinero.leer(pago)

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.salir_de_deudas), volver = volver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MargenPantalla), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
            Spacer(Modifier.height(Espacio.s))
            if (deudas.isEmpty()) {
                Text(stringResource(R.string.deudas_vacio), style = Texto.cuerpo, color = c.apagado)
                BotonSecundario(stringResource(R.string.tarjetas_metodos), abrirTarjetas)
                return@Column
            }
            Tarjeta {
                Text(stringResource(R.string.debes_total, Dinero.formatear(deudas.sumOf { it.saldo }, false)), style = Texto.subtitulo, color = c.tinta)
                deudas.forEach { d ->
                    Text("${d.nombre}: ${Dinero.formatear(d.saldo, false)} · ${Dinero.paraCampo(d.tasaAnual.toLong()).removeSuffix(".00")} %", style = Texto.secundario, color = c.apagado)
                }
                if (deudas.any { it.tasaAnual == 0 }) Text(stringResource(R.string.deudas_sin_tasa), style = Texto.secundario, color = c.urgente)
                Spacer(Modifier.height(Espacio.m))
                CampoMonto(stringResource(R.string.cuanto_al_mes), pago, { pago = it }, null)
            }
            if (centavos != null) {
                val avalancha = remember(deudas, centavos) { PlanDeudas.simular(deudas, centavos, PlanDeudas.Estrategia.AVALANCHA) }
                val bola = remember(deudas, centavos) { PlanDeudas.simular(deudas, centavos, PlanDeudas.Estrategia.BOLA_DE_NIEVE) }
                when {
                    avalancha is PlanDeudas.Resultado.NoCubreMinimos -> Text(stringResource(R.string.no_cubre_minimos, Dinero.formatear(avalancha.minimos, false)), style = Texto.cuerpo, color = c.urgente)
                    avalancha is PlanDeudas.Resultado.Nunca -> Text(stringResource(R.string.nunca_terminas), style = Texto.cuerpo, color = c.urgente)
                    // Con una sola tarjeta no hay orden que elegir
                    avalancha is PlanDeudas.Resultado.Termina && deudas.size == 1 -> Estrategia(stringResource(R.string.tu_plan), stringResource(R.string.tu_plan_desc), avalancha)
                    avalancha is PlanDeudas.Resultado.Termina && bola is PlanDeudas.Resultado.Termina -> {
                        Estrategia(stringResource(R.string.avalancha), stringResource(R.string.avalancha_desc), avalancha)
                        Estrategia(stringResource(R.string.bola_de_nieve), stringResource(R.string.bola_de_nieve_desc), bola)
                        val ahorro = bola.intereses - avalancha.intereses
                        Text(
                            if (ahorro > 0) stringResource(R.string.recomienda_avalancha, Dinero.formatear(ahorro, false)) else stringResource(R.string.recomienda_bola),
                            style = Texto.cuerpo, color = c.pagado,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Espacio.l))
        }
    }
}

@Composable
private fun Estrategia(titulo: String, desc: String, t: PlanDeudas.Resultado.Termina) {
    val c = LocalColores.current
    Tarjeta {
        Text(titulo, style = Texto.subtitulo, color = c.tinta)
        Text(desc, style = Texto.secundario, color = c.apagado)
        Spacer(Modifier.height(Espacio.s))
        Text(pluralStringResource(R.plurals.terminas_en, t.meses, t.meses), style = Texto.cuerpo, color = c.tinta)
        Text(stringResource(R.string.intereses_total, Dinero.formatear(t.intereses, false)), style = Texto.cuerpo, color = c.tinta)
        Text(stringResource(R.string.orden_pago, t.orden.joinToString(" → ")), style = Texto.secundario, color = c.apagado)
    }
}
