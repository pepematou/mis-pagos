package com.tuusuario.cuentasclaras.ui.gastos

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.ui.componentes.coloresSwitch
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaAviso
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DeteccionViewModel @Inject constructor(private val repo: Repositorio, private val prefs: Preferencias) : ViewModel() {
    val datos = combine(repo.agenda, prefs.ajustes, ::Pair).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val ignorados = repo.ignorados.map { l -> l.groupingBy { it.paqueteApp }.eachCount() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    fun olvidar(paquete: String) = viewModelScope.launch { repo.olvidarIgnorados(paquete) }
    fun elegir(paquete: String, nombre: String, b: Boolean) = viewModelScope.launch { repo.elegirBanco(paquete, nombre, b) }
    fun autoConfirmar(paquete: String, b: Boolean) = viewModelScope.launch { repo.autoConfirmar(paquete, b) }
    fun pausar(b: Boolean) = viewModelScope.launch { prefs.pausarDeteccion(b) }
}

private data class AppInstalada(val paquete: String, val nombre: String, val pareceBanco: Boolean)

// Solo para ordenar la lista: las que parecen de banco van primero. El usuario siempre decide.
private val PALABRAS_BANCO = listOf(
    "banco", "bank", "bbva", "santander", "banorte", "banamex", "citi", "hsbc", "scotia", "inbursa", "azteca", "coppel", "afirme",
    "banregio", "nu", "mercado pago", "spin", "klar", "stori", "hey", "openbank", "uala", "ualá", "didi", "rappi", "vexi", "plata",
    "invex", "amex", "american express", "liverpool", "palacio", "banbajio", "bajío", "compartamos", "albo", "fondeadora", "cuenca",
)

/** RF-32: explica la detección, pide el acceso a notificaciones y deja elegir de qué apps leer. */
@Composable
fun DeteccionScreen(volver: () -> Unit, vm: DeteccionViewModel = hiltViewModel()) {
    val d by vm.datos.collectAsStateWithLifecycle()
    val ignorados by vm.ignorados.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val ctx = LocalContext.current
    var conPermiso by remember { mutableStateOf(deteccionConPermiso(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { conPermiso = deteccionConPermiso(ctx) }
    var buscar by remember { mutableStateOf("") }
    var verTodas by remember { mutableStateOf(false) }
    val apps = remember {
        val pm = ctx.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ctx.packageName }.distinctBy { it.first }
            .map { (p, n) -> AppInstalada(p, n, PALABRAS_BANCO.any { k -> Regex("\\b${Regex.escape(k)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(n) }) }
            .sortedWith(compareBy({ !it.pareceBanco }, { it.nombre.lowercase() }))
    }
    val (ag, aj) = d ?: (null to null)
    val elegidos = ag?.reglas?.filter { it.activa }?.associateBy { it.paqueteApp }.orEmpty()

    Column(Modifier.fillMaxSize()) {
        com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
            IconButton(volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = LocalColores.current.tinta) }
            Text(stringResource(R.string.deteccion_titulo), style = Texto.titulo, color = LocalColores.current.tinta, modifier = Modifier.semantics { heading() })
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            item { Text(stringResource(R.string.deteccion_explica), style = Texto.normal, color = c.tinta) }
            item { TarjetaAviso(stringResource(R.string.deteccion_privacidad), stringResource(R.string.deteccion_privacidad_desc), c.pagado) }
            item { Paso(1, stringResource(R.string.paso_permiso)) }
            item {
                if (conPermiso) Text(stringResource(R.string.permiso_activo), style = Texto.cuerpo, color = c.pagado)
                else BotonPrincipal(stringResource(R.string.abrir_permiso), { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
            }
            item { Paso(2, stringResource(R.string.paso_bancos)) }
            item { CampoTexto(stringResource(R.string.buscar_app), buscar, { buscar = it.take(30) }) }
            // 1.16: primero las apps que ya avisaron un monto (y las elegidas); las demás, solo si se piden o se buscan
            val conMontos = aj?.appsConMontos.orEmpty()
            val sugeridas = apps.filter { it.paquete in conMontos || it.paquete in elegidos }
            val visibles = when {
                buscar.isNotBlank() -> apps.filter { it.nombre.contains(buscar, ignoreCase = true) }
                verTodas || conMontos.isEmpty() -> sugeridas + (apps - sugeridas.toSet())
                else -> sugeridas
            }
            item(key = "pista_montos") {
                Text(
                    stringResource(if (conMontos.isEmpty()) R.string.apps_montos_vacio else R.string.apps_montos),
                    style = Texto.secundario, color = c.apagado,
                )
            }
            items(visibles, key = { it.paquete }) { app ->
                val regla = elegidos[app.paquete]
                Column(Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))) {
                    Row(
                        Modifier.fillMaxWidth().toggleable(regla != null, role = Role.Checkbox) { vm.elegir(app.paquete, app.nombre, it) }
                            .heightIn(min = 52.dp).padding(horizontal = Espacio.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(regla != null, null, colors = CheckboxDefaults.colors(checkedColor = c.marcador, checkmarkColor = c.sobreMarcador))
                        Spacer(Modifier.padding(Espacio.xs))
                        Column(Modifier.weight(1f)) {
                            Text(app.nombre, style = Texto.cuerpo, color = c.tinta)
                            if (app.paquete in conMontos) Text(stringResource(R.string.aviso_monto), style = Texto.etiqueta, color = c.pagado)
                        }
                    }
                    if (regla != null) Row(Modifier.fillMaxWidth().toggleable(regla.autoConfirmar, role = androidx.compose.ui.semantics.Role.Switch) { vm.autoConfirmar(app.paquete, it) }.padding(start = Espacio.l * 2, end = Espacio.m, bottom = Espacio.s), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.confirmar_automatico), style = Texto.secundario, color = c.tinta)
                            Text(stringResource(R.string.confirmar_automatico_desc), style = Texto.etiqueta, color = c.apagado)
                        }
                        Switch(regla.autoConfirmar, null, colors = coloresSwitch())
                    }
                    // 1.6: lo que el usuario enseñó a ignorar se puede olvidar aquí
                    val n = ignorados[app.paquete] ?: 0
                    if (regla != null && n > 0) Row(Modifier.padding(start = Espacio.l * 2, end = Espacio.s, bottom = Espacio.s), verticalAlignment = Alignment.CenterVertically) {
                        Text(pluralStringResource(R.plurals.n_ignorados, n, n), style = Texto.secundario, color = c.apagado, modifier = Modifier.weight(1f))
                        TextButton({ vm.olvidar(app.paquete) }) { Text(stringResource(R.string.olvidar), color = c.marcador) }
                    }
                }
            }
            if (buscar.isBlank() && conMontos.isNotEmpty()) item(key = "ver_todas") {
                TextButton({ verTodas = !verTodas }) {
                    Text(if (verTodas) stringResource(R.string.ver_solo_montos) else stringResource(R.string.ver_todas_apps, apps.size - sugeridas.size), color = c.marcador)
                }
            }
            if (aj != null) item {
                Spacer(Modifier.height(Espacio.m))
                Row(Modifier.fillMaxWidth().toggleable(aj.deteccionPausada, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = vm::pausar), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.pausar_deteccion), style = Texto.cuerpo, color = c.tinta)
                        Text(stringResource(R.string.pausar_deteccion_desc), style = Texto.secundario, color = c.apagado)
                    }
                    Switch(aj.deteccionPausada, null, colors = coloresSwitch())
                }
                // 11.4: si pasan días sin lecturas, sugerir revisar la optimización de batería
                val dias = if (aj.ultimaLectura == 0L) null else (System.currentTimeMillis() - aj.ultimaLectura) / 86_400_000
                Text(
                    when (dias) { null -> stringResource(R.string.sin_lecturas); 0L -> stringResource(R.string.ultima_lectura_hoy); else -> stringResource(R.string.ultima_lectura_dias, dias) },
                    style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(top = Espacio.s),
                )
                if (elegidos.isNotEmpty() && (dias ?: 0) >= 3) Text(stringResource(R.string.revisar_bateria), style = Texto.secundario, color = c.urgente)
                Text(stringResource(R.string.deteccion_limites), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(vertical = Espacio.l))
            }
        }
    }
}

@Composable
private fun Paso(n: Int, texto: String) {
    val c = LocalColores.current
    Text("$n. $texto", style = Texto.subtitulo, color = c.tinta, modifier = Modifier.padding(top = Espacio.m).semantics { heading() })
}
