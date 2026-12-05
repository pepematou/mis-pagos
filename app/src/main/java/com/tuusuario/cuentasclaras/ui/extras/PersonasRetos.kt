package com.tuusuario.cuentasclaras.ui.extras

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Persona
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.CampoSelector
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoLista
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 1.12: personas de la casa, para repartir gastos. */
@Composable
fun PersonasScreen(volver: () -> Unit, vm: ExtrasViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    var editando by remember { mutableStateOf<Persona?>(null) }

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.personas), volver = volver)
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = Espacio.m), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            if (ag.personas.isEmpty()) item {
                Text(stringResource(R.string.personas_vacio), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(horizontal = MargenPantalla))
            }
            items(ag.personas, key = { it.id }) { p ->
                Text(
                    p.nombre, style = Texto.cuerpo, color = c.tinta,
                    modifier = Modifier.padding(horizontal = MargenPantalla).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
                        .clickable(role = Role.Button) { editando = p }.padding(Espacio.l),
                )
            }
        }
        BotonPrincipal(stringResource(R.string.agregar_persona), { editando = Persona(nombre = "") }, Modifier.padding(Espacio.l))
    }

    editando?.let { p ->
        var nombre by remember(p) { mutableStateOf(p.nombre) }
        val valido = nombre.isNotBlank() && ValidadorTarjeta.errorTextoLibre(nombre) == null
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text(stringResource(if (p.id == 0L) R.string.agregar_persona else R.string.editar_persona)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                    CampoTexto(stringResource(R.string.nombre), nombre, { nombre = it.take(Repositorio.MAX_NOMBRE) })
                    if (p.id != 0L) TextButton({ vm.borrar(p); editando = null }) { Text(stringResource(R.string.eliminar), color = c.urgente) }
                }
            },
            confirmButton = { TextButton({ vm.guardar(p.copy(nombre = nombre)); editando = null }, enabled = valido) { Text(stringResource(R.string.guardar)) } },
            dismissButton = { TextButton({ editando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
    }
}

/** 1.12: tarjeta de retos en Gastos. Muestra los activos y los que terminaron hace menos de una semana. */
@Composable
fun TarjetaRetos(ag: Agenda, hoy: LocalDate, crear: (String, Long, Int) -> Unit, borrar: (com.tuusuario.cuentasclaras.datos.local.Reto) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    var nuevo by remember { mutableStateOf(false) }
    val visibles = ag.retos.map { ag.avanceReto(it, hoy) }.filter { !it.terminado || !hoy.isAfter(it.reto.inicio.plusDays(it.reto.dias + 6L)) }
    Tarjeta(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.retos), style = Texto.subtitulo, color = c.tinta, modifier = Modifier.weight(1f))
            TextButton({ nuevo = true }) { Text(stringResource(R.string.nuevo_reto), color = c.marcador) }
        }
        if (visibles.isEmpty()) Text(stringResource(R.string.reto_desc), style = Texto.secundario, color = c.apagado)
        visibles.forEach { a ->
            val categoria = ag.categorias.firstOrNull { it.id == a.reto.categoriaId }?.nombre.orEmpty()
            Column(Modifier.padding(top = Espacio.m)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${a.reto.nombre} · $categoria", style = Texto.cuerpo, color = c.tinta, modifier = Modifier.weight(1f))
                    TextButton({ borrar(a.reto) }) { Text(stringResource(R.string.quitar), color = c.apagado) }
                }
                LinearProgressIndicator({ a.transcurridos / a.reto.dias.toFloat() }, Modifier.fillMaxWidth().height(8.dp), color = if (a.terminado) c.pagado else c.marcador, trackColor = c.relleno)
                Text(
                    if (a.terminado) stringResource(R.string.reto_terminado, a.cumplidos, a.reto.dias, Dinero.formatear(a.ahorrado, false))
                    else stringResource(R.string.reto_avance, a.transcurridos, a.reto.dias, a.cumplidos),
                    style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(top = Espacio.s),
                )
                if (!a.terminado) Text(
                    if (a.reto.promedioDiarioCentavos > 0) stringResource(R.string.reto_ahorrado, Dinero.formatear(a.ahorrado, false)) else stringResource(R.string.reto_sin_promedio),
                    style = Texto.secundario, color = if (a.ahorrado > 0) c.pagado else c.apagado,
                )
            }
        }
    }

    if (nuevo) {
        var nombre by remember { mutableStateOf("") }
        var categoriaId by remember { mutableStateOf<Long?>(null) }
        var dias by remember { mutableStateOf(7) }
        var elegirCategoria by remember { mutableStateOf(false) }
        val valido = nombre.isNotBlank() && ValidadorTarjeta.errorTextoLibre(nombre) == null && categoriaId != null
        AlertDialog(
            onDismissRequest = { nuevo = false },
            title = { Text(stringResource(R.string.nuevo_reto)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                    Text(stringResource(R.string.reto_desc), style = Texto.secundario, color = c.apagado)
                    CampoTexto(stringResource(R.string.nombre_reto), nombre, { nombre = it.take(Repositorio.MAX_NOMBRE) })
                    Text(stringResource(R.string.nombre_reto_pista), style = Texto.secundario, color = c.apagado)
                    CampoSelector(stringResource(R.string.categoria), ag.categorias.firstOrNull { it.id == categoriaId }?.nombre ?: "—", { elegirCategoria = true })
                    GrupoChips(stringResource(R.string.reto_cuantos_dias), listOf(7, 14, 30).map { it to stringResource(R.string.dias_n, it) }, dias, { dias = it })
                }
            },
            confirmButton = { TextButton({ crear(nombre, categoriaId!!, dias); nuevo = false }, enabled = valido) { Text(stringResource(R.string.empezar)) } },
            dismissButton = { TextButton({ nuevo = false }) { Text(stringResource(R.string.cancelar)) } },
        )
        if (elegirCategoria) DialogoLista(stringResource(R.string.categoria), ag.categorias.map { it.id to it.nombre }, { categoriaId = it }) { elegirCategoria = false }
    }
}
