package com.tuusuario.cuentasclaras.ui.buscar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Busqueda
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class BuscarViewModel @Inject constructor(repo: Repositorio) : ViewModel() {
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** 1.10: buscador. Al tocar un resultado abre su pantalla de siempre. */
@Composable
fun BuscarScreen(volver: () -> Unit, inicial: String = "", abrir: (Busqueda.Resultado) -> Unit, vm: BuscarViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var texto by rememberSaveable { mutableStateOf(inicial) }
    val resultados = remember(ag, texto) { ag?.let { Busqueda.filtrar(it, texto) }.orEmpty() }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Column(Modifier.fillMaxSize().imePadding()) {
        TituloPantalla(null, stringResource(R.string.buscar), volver = volver)
        CampoTexto(
            stringResource(R.string.buscar_pista), texto, { texto = it.take(60) },
            Modifier.padding(horizontal = MargenPantalla).focusRequester(foco),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = Espacio.m, bottom = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            if (texto.isBlank()) item {
                Text(stringResource(R.string.buscar_inicio), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(MargenPantalla))
            } else if (resultados.isEmpty()) item {
                Text(stringResource(R.string.buscar_vacio, texto.trim()), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(MargenPantalla))
            }
            items(resultados, key = { it.tipo.name + it.id }) { res ->
                val tipo = stringResource(
                    when (res.tipo) {
                        Busqueda.Tipo.GASTO -> R.string.resultado_gasto
                        Busqueda.Tipo.SUSCRIPCION -> R.string.resultado_suscripcion
                        Busqueda.Tipo.COMPRA -> R.string.resultado_compra
                    },
                )
                Row(
                    Modifier.padding(horizontal = MargenPantalla).fillMaxWidth().superficie(c, androidx.compose.foundation.shape.RoundedCornerShape(Espacio.radioM)).clickable(role = Role.Button) { abrir(res) }.padding(Espacio.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(res.titulo.ifBlank { tipo }, style = Texto.cuerpo, color = c.tinta, maxLines = 1)
                        Text("$tipo · ${Formato.fechaConAnio(r, res.fecha)}", style = Texto.secundario, color = c.apagado)
                    }
                    Text(Dinero.formatear(res.montoCentavos), style = Texto.monto, color = c.tinta)
                }
            }
        }
    }
}
