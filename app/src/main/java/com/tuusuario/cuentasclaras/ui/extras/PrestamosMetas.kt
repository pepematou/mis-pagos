package com.tuusuario.cuentasclaras.ui.extras

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.DireccionPrestamo
import com.tuusuario.cuentasclaras.datos.local.Meta
import com.tuusuario.cuentasclaras.datos.local.Prestamo
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.CampoSelector
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoFecha
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ExtrasViewModel @Inject constructor(val repo: Repositorio) : ViewModel() {
    val prestamos = repo.prestamos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val metas = repo.metas.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Agenda())
    fun hoy() = repo.hoy()
    fun guardar(p: Prestamo) = viewModelScope.launch { runCatching { repo.guardarPrestamo(p) } }
    fun borrar(p: Prestamo) = viewModelScope.launch { repo.borrarPrestamo(p) }
    fun guardar(m: Meta) = viewModelScope.launch { runCatching { repo.guardarMeta(m) } }
    fun borrar(m: Meta) = viewModelScope.launch { repo.borrarMeta(m) }
    fun guardar(p: com.tuusuario.cuentasclaras.datos.local.Persona) = viewModelScope.launch { runCatching { repo.guardarPersona(p) } }
    fun borrar(p: com.tuusuario.cuentasclaras.datos.local.Persona) = viewModelScope.launch { repo.borrarPersona(p) }
}

@Composable
private fun Renglon(onClick: () -> Unit, contenido: @Composable () -> Unit) {
    val c = LocalColores.current
    Column(
        Modifier.padding(horizontal = MargenPantalla).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .clickable(role = Role.Button, onClick = onClick).padding(Espacio.l),
    ) { contenido() }
}

private fun errorTexto(t: String) = t.isBlank() || ValidadorTarjeta.errorTextoLibre(t) != null

/** 1.11: lo que le prestaste a alguien y lo que te prestaron. Lista aparte: no entra en "te queda". */
@Composable
fun PrestamosScreen(volver: () -> Unit, vm: ExtrasViewModel = hiltViewModel()) {
    val lista by vm.prestamos.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var dir by rememberSaveable { mutableStateOf(DireccionPrestamo.ME_DEBEN) }
    var editando by remember { mutableStateOf<Prestamo?>(null) }
    val deEsta = lista.orEmpty().filter { it.direccion == dir }
    val pendiente = deEsta.filter { !it.saldado }.sumOf { it.montoCentavos }

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.prestamos), volver = volver)
        GrupoChips(null, listOf(DireccionPrestamo.ME_DEBEN to stringResource(R.string.me_deben), DireccionPrestamo.DEBO to stringResource(R.string.debo)), dir, { dir = it }, Modifier.padding(horizontal = MargenPantalla))
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = Espacio.m), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            if (lista != null && deEsta.isEmpty()) item {
                Text(stringResource(if (dir == DireccionPrestamo.ME_DEBEN) R.string.prestamos_vacio_deben else R.string.prestamos_vacio_debo), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(horizontal = MargenPantalla))
            }
            if (pendiente > 0) item {
                Text(
                    stringResource(if (dir == DireccionPrestamo.ME_DEBEN) R.string.total_me_deben else R.string.total_debo, Dinero.formatear(pendiente)),
                    style = Texto.subtitulo, color = c.tinta, modifier = Modifier.padding(horizontal = MargenPantalla),
                )
            }
            items(deEsta, key = { it.id }) { p ->
                Renglon({ editando = p }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.persona, style = Texto.cuerpo, color = if (p.saldado) c.apagado else c.tinta, textDecoration = if (p.saldado) TextDecoration.LineThrough else null)
                            Text(
                                Formato.fechaConAnio(r, p.fecha) + (p.recordar?.takeIf { !p.saldado }?.let { " · ⏰ " + Formato.fechaLarga(r, it) } ?: "") + if (p.saldado) " · " + stringResource(R.string.saldado) else "",
                                style = Texto.secundario, color = c.apagado,
                            )
                        }
                        Text(Dinero.formatear(p.montoCentavos), style = Texto.monto, color = if (p.saldado) c.apagado else c.tinta)
                    }
                    if (!p.saldado) TextButton({ vm.guardar(p.copy(saldado = true)) }) {
                        Text(stringResource(if (p.direccion == DireccionPrestamo.ME_DEBEN) R.string.ya_me_pago else R.string.ya_pague), color = c.marcador)
                    }
                }
            }
        }
        BotonPrincipal(stringResource(R.string.agregar_prestamo), { editando = Prestamo(persona = "", montoCentavos = 0, direccion = dir, fecha = vm.hoy()) }, Modifier.padding(Espacio.l))
    }

    editando?.let { p ->
        var persona by remember(p) { mutableStateOf(p.persona) }
        var monto by remember(p) { mutableStateOf(if (p.montoCentavos > 0) Dinero.paraCampo(p.montoCentavos) else "") }
        var direccion by remember(p) { mutableStateOf(p.direccion) }
        var recordar by remember(p) { mutableStateOf(p.recordar) }
        var notas by remember(p) { mutableStateOf(p.notas) }
        var fechaAbierta by remember { mutableStateOf(false) }
        val centavos = Dinero.leer(monto)
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text(stringResource(if (p.id == 0L) R.string.agregar_prestamo else R.string.editar_prestamo)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                    GrupoChips(null, listOf(DireccionPrestamo.ME_DEBEN to stringResource(R.string.me_deben), DireccionPrestamo.DEBO to stringResource(R.string.debo)), direccion, { direccion = it })
                    CampoTexto(stringResource(R.string.quien), persona, { persona = it.take(Repositorio.MAX_NOMBRE) })
                    CampoMonto(stringResource(R.string.cuanto), monto, { monto = it }, null)
                    CampoSelector(stringResource(R.string.recordarme), recordar?.let { Formato.fechaConAnio(r, it) } ?: stringResource(R.string.sin_fecha), { fechaAbierta = true })
                    if (recordar != null) TextButton({ recordar = null }) { Text(stringResource(R.string.quitar)) }
                    CampoTexto(stringResource(R.string.notas), notas, { notas = it.take(Repositorio.MAX_NOTAS) }, maxLineas = 3)
                    if (p.id != 0L) TextButton({ vm.borrar(p); editando = null }) { Text(stringResource(R.string.eliminar), color = c.urgente) }
                }
            },
            confirmButton = {
                TextButton(
                    { vm.guardar(p.copy(persona = persona.trim(), montoCentavos = centavos ?: 0, direccion = direccion, recordar = recordar, notas = notas.trim())); editando = null },
                    enabled = !errorTexto(persona) && centavos != null && (notas.isEmpty() || ValidadorTarjeta.errorTextoLibre(notas) == null),
                ) { Text(stringResource(R.string.guardar)) }
            },
            dismissButton = { TextButton({ editando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
        if (fechaAbierta) DialogoFecha(recordar ?: vm.hoy().plusDays(7), vm.hoy(), { recordar = it; fechaAbierta = false }, { fechaAbierta = false })
    }
}

/** 1.11: metas de ahorro con la cuota por quincena para llegar a tiempo. */
@Composable
fun MetasScreen(volver: () -> Unit, vm: ExtrasViewModel = hiltViewModel()) {
    val lista by vm.metas.collectAsStateWithLifecycle()
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val hoy = vm.hoy()
    var editando by remember { mutableStateOf<Meta?>(null) }
    var apartando by remember { mutableStateOf<Meta?>(null) }
    val queda = remember(ag) { ag.queda(hoy)?.queda }

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.metas), volver = volver)
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = Espacio.m), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            if (lista?.isEmpty() == true) item {
                Text(stringResource(R.string.metas_vacio), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(horizontal = MargenPantalla))
            }
            items(lista.orEmpty(), key = { it.id }) { m ->
                val cuota = Agenda.cuotaQuincenal(m, hoy)
                val avance = (m.ahorradoCentavos.toFloat() / m.objetivoCentavos).coerceIn(0f, 1f)
                Renglon({ editando = m }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.nombre, style = Texto.cuerpo, color = c.tinta, modifier = Modifier.weight(1f))
                        Text("${(avance * 100).toInt()} %", style = Texto.monto, color = if (avance >= 1f) c.pagado else c.tinta)
                    }
                    Spacer(Modifier.height(Espacio.s))
                    LinearProgressIndicator({ avance }, Modifier.fillMaxWidth().height(8.dp), color = if (avance >= 1f) c.pagado else c.marcador, trackColor = c.relleno)
                    Spacer(Modifier.height(Espacio.s))
                    Text(stringResource(R.string.meta_progreso, Dinero.formatear(m.ahorradoCentavos, false), Dinero.formatear(m.objetivoCentavos, false)), style = Texto.secundario, color = c.apagado)
                    when {
                        avance >= 1f -> Text(stringResource(R.string.meta_cumplida), style = Texto.secundario, color = c.pagado)
                        cuota != null -> {
                            Text(stringResource(R.string.meta_cuota, Dinero.formatear(cuota, false), Formato.fechaConAnio(r, m.fechaLimite!!)), style = Texto.secundario, color = c.tinta)
                            // Dos quincenas al mes contra lo que queda del mes
                            if (queda != null) Text(
                                if (cuota * 2 <= queda) stringResource(R.string.meta_cabe) else stringResource(R.string.meta_no_cabe, Dinero.formatear(queda, false)),
                                style = Texto.secundario, color = if (cuota * 2 <= queda) c.pagado else c.urgente,
                            )
                        }
                    }
                    if (avance < 1f) TextButton({ apartando = m }) { Text(stringResource(R.string.aparte), color = c.marcador) }
                }
            }
        }
        BotonPrincipal(stringResource(R.string.agregar_meta), { editando = Meta(nombre = "", objetivoCentavos = 0, creadaEn = hoy) }, Modifier.padding(Espacio.l))
    }

    editando?.let { m ->
        var nombre by remember(m) { mutableStateOf(m.nombre) }
        var objetivo by remember(m) { mutableStateOf(if (m.objetivoCentavos > 0) Dinero.paraCampo(m.objetivoCentavos) else "") }
        var llevas by remember(m) { mutableStateOf(if (m.ahorradoCentavos > 0) Dinero.paraCampo(m.ahorradoCentavos) else "") }
        var limite by remember(m) { mutableStateOf(m.fechaLimite) }
        var fechaAbierta by remember { mutableStateOf(false) }
        val obj = Dinero.leer(objetivo)
        val lle = if (llevas.isBlank()) 0L else Dinero.leer(llevas)
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text(stringResource(if (m.id == 0L) R.string.agregar_meta else R.string.editar_meta)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                    CampoTexto(stringResource(R.string.nombre_meta), nombre, { nombre = it.take(Repositorio.MAX_NOMBRE) })
                    CampoMonto(stringResource(R.string.objetivo), objetivo, { objetivo = it }, null)
                    CampoMonto(stringResource(R.string.ya_tienes), llevas, { llevas = it }, null)
                    CampoSelector(stringResource(R.string.fecha_meta), limite?.let { Formato.fechaConAnio(r, it) } ?: stringResource(R.string.sin_fecha), { fechaAbierta = true })
                    if (m.id != 0L) TextButton({ vm.borrar(m); editando = null }) { Text(stringResource(R.string.eliminar), color = c.urgente) }
                }
            },
            confirmButton = {
                TextButton(
                    { vm.guardar(m.copy(nombre = nombre.trim(), objetivoCentavos = obj ?: 0, ahorradoCentavos = lle ?: 0, fechaLimite = limite)); editando = null },
                    enabled = !errorTexto(nombre) && obj != null && lle != null,
                ) { Text(stringResource(R.string.guardar)) }
            },
            dismissButton = { TextButton({ editando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
        if (fechaAbierta) DialogoFecha(limite ?: hoy.plusMonths(6), hoy, { limite = it; fechaAbierta = false }, { fechaAbierta = false })
    }

    apartando?.let { m ->
        var monto by remember(m) { mutableStateOf("") }
        val centavos = Dinero.leer(monto)
        AlertDialog(
            onDismissRequest = { apartando = null },
            title = { Text(m.nombre) },
            text = { CampoMonto(stringResource(R.string.cuanto_apartaste), monto, { monto = it }, null) },
            confirmButton = {
                TextButton({ vm.guardar(m.copy(ahorradoCentavos = (m.ahorradoCentavos + (centavos ?: 0)).coerceAtMost(Dinero.MAXIMO))); apartando = null }, enabled = centavos != null) {
                    Text(stringResource(R.string.guardar))
                }
            },
            dismissButton = { TextButton({ apartando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
    }
}
