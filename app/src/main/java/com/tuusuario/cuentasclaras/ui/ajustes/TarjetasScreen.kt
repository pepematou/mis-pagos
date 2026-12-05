package com.tuusuario.cuentasclaras.ui.ajustes

import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago
import androidx.compose.foundation.layout.height
import java.time.LocalDate
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.coloresSwitch
import com.tuusuario.cuentasclaras.ui.componentes.textoVentana
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import com.tuusuario.cuentasclaras.datos.repositorio.PagoTarjetaVista
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.datos.local.Ingreso
import com.tuusuario.cuentasclaras.datos.local.Categoria
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.seguridad.ValidadorTarjeta
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.DialogoLista
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DatosViewModel @Inject constructor(val repo: Repositorio, val mensajes: Mensajes) : ViewModel() {
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Agenda())
}

@Composable
private fun Encabezado(titulo: String, volver: () -> Unit) {
    val c = LocalColores.current
    com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
        IconButton(volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = LocalColores.current.tinta) }
        Text(titulo, style = Texto.titulo, color = LocalColores.current.tinta, modifier = Modifier.semantics { heading() })
    }
}

@Composable
private fun Renglon(titulo: String, sub: String, onClick: () -> Unit) {
    val c = LocalColores.current
    Column(
        Modifier.padding(horizontal = Espacio.l).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(Espacio.m),
    ) {
        Text(titulo, style = Texto.cuerpo, color = c.tinta)
        Text(sub, style = Texto.secundario, color = c.apagado)
    }
}

/** 1.4: tarjeta de crédito con su ventana de pago (cortó / fecha límite) y "Ya la pagué". */
@Composable
private fun RenglonCredito(titulo: String, sub: String, v: PagoTarjetaVista, hoy: LocalDate, onClick: () -> Unit, onPagar: () -> Unit) {
    val c = LocalColores.current
    val alerta = v.estado == VentanaTarjeta.Estado.Vencida || v.estado == VentanaTarjeta.Estado.UltimoDia ||
        (v.estado as? VentanaTarjeta.Estado.PorPagar)?.let { it.dias <= 3 } == true
    Column(
        Modifier.padding(horizontal = Espacio.l).fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .then(if (alerta) Modifier.border(1.5.dp, c.urgente, RoundedCornerShape(Espacio.radioM)) else Modifier),
    ) {
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(Espacio.m)) {
            Text(titulo, style = Texto.cuerpo, color = c.tinta)
            Text(sub, style = Texto.secundario, color = c.apagado)
            Spacer(Modifier.height(Espacio.xs))
            Text(textoVentana(v, hoy), style = Texto.secundario, color = when { alerta -> c.urgente; v.estado == VentanaTarjeta.Estado.Pagada -> c.pagado; else -> c.tinta })
        }
        if (v.estado != VentanaTarjeta.Estado.Pagada) {
            BotonSecundario(stringResource(R.string.ya_la_pague), onPagar, Modifier.padding(start = Espacio.m, end = Espacio.m, bottom = Espacio.m))
        }
    }
}

/** RF-14 / RF-23: alias de tarjetas, nunca números completos. */
@Composable
fun TarjetasScreen(volver: () -> Unit, vm: DatosViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val r = LocalContext.current.resources
    var editando by remember { mutableStateOf<MetodoPago?>(null) }
    val tipos = r.getStringArray(R.array.tipos_metodo)
    val alcance = rememberCoroutineScope()
    var hoy by remember { mutableStateOf(vm.repo.hoy()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hoy = vm.repo.hoy() }
    Column(Modifier.fillMaxSize()) {
        Encabezado(stringResource(R.string.tarjetas_metodos), volver)
        Text(stringResource(R.string.tarjetas_privacidad), style = Texto.secundario, color = LocalColores.current.apagado, modifier = Modifier.padding(horizontal = Espacio.l))
        LazyColumn(Modifier.weight(1f).padding(top = Espacio.m), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            items(ag.metodos, key = { it.id }) { m ->
                val sub = buildList {
                    add(tipos[m.tipo.ordinal])
                    m.ultimos4?.let { add("•••• $it") }
                    if (m.tipo == TipoMetodo.CREDITO) add(m.diasParaPagar?.let { r.getString(R.string.corte_dias, m.diaCorte ?: 0, it) } ?: r.getString(R.string.corte_pago, m.diaCorte ?: 0, m.diaLimitePago ?: 0))
                }.joinToString(" · ")
                val ventana = remember(ag, hoy) { ag.ventanaDe(m, hoy) }
                if (ventana == null) Renglon(m.alias, sub) { editando = m }
                else RenglonCredito(m.alias, sub, ventana, hoy, { editando = m }) { alcance.launch { vm.repo.pagarTarjeta(m.id, ventana.periodo.limite) } }
            }
        }
        BotonPrincipal(stringResource(R.string.agregar_tarjeta), { editando = MetodoPago(alias = "", tipo = TipoMetodo.CREDITO) }, Modifier.padding(Espacio.l))
    }
    editando?.let { m -> DialogoMetodo(m, vm) { editando = null } }
}

@Composable
private fun DialogoMetodo(inicial: MetodoPago, vm: DatosViewModel, cerrar: () -> Unit) {
    val r = LocalContext.current.resources
    val alcance = rememberCoroutineScope()
    var alias by remember { mutableStateOf(inicial.alias) }
    var tipo by remember { mutableStateOf(inicial.tipo) }
    var ult4 by remember { mutableStateOf(inicial.ultimos4.orEmpty()) }
    var corte by remember { mutableStateOf(inicial.diaCorte?.toString().orEmpty()) }
    // 1.5: días después del corte. Una tarjeta de antes (día fijo) propone los días de su periodo actual.
    val hoy = remember { vm.repo.hoy() }
    var dias by remember {
        mutableStateOf(
            inicial.diasParaPagar ?: inicial.regla()?.let { VentanaTarjeta.periodo(hoy, it) }?.let { java.time.temporal.ChronoUnit.DAYS.between(it.corte, it.limite).toInt() }
                ?.takeIf { it in 1..ReglaPago.MAX_DIAS } ?: 20,
        )
    }
    var otro by remember { mutableStateOf(dias != 20 && dias != 25) }
    var diasTexto by remember { mutableStateOf(dias.toString()) }
    var avisar by remember { mutableStateOf(inicial.avisarPago) }
    // 1.14: para "Salir de deudas" (opcionales)
    var saldo by remember { mutableStateOf(inicial.saldoCentavos?.let(Dinero::paraCampo).orEmpty()) }
    var tasa by remember { mutableStateOf(inicial.tasaAnual?.let { Dinero.paraCampo(it.toLong()).removeSuffix(".00") }.orEmpty()) }
    var minimo by remember { mutableStateOf(inicial.pagoMinimoCentavos?.let(Dinero::paraCampo).orEmpty()) }
    var intentado by remember { mutableStateOf(false) }
    var errorBorrar by remember { mutableStateOf(false) }

    val errAlias = when (ValidadorTarjeta.errorAlias(alias)) {
        ValidadorTarjeta.Error.VACIO -> R.string.error_alias
        ValidadorTarjeta.Error.LARGO -> R.string.error_alias_largo
        ValidadorTarjeta.Error.NUMERO_TARJETA, ValidadorTarjeta.Error.CVV -> R.string.error_dato_tarjeta
        else -> null
    }
    val errUlt4 = if (ValidadorTarjeta.errorUltimos4(ult4) != null) R.string.error_ultimos4 else null
    val credito = tipo == TipoMetodo.CREDITO
    val diasElegidos = if (otro) diasTexto.toIntOrNull() else dias
    val errCorte = if (credito && corte.toIntOrNull() !in 1..31) R.string.error_dias else null
    val errPagar = if (credito && diasElegidos !in 1..ReglaPago.MAX_DIAS) R.string.error_dias_pagar else null
    val errDias = errCorte ?: errPagar
    fun opcional(t: String) = if (t.isBlank()) null else Dinero.leer(t)
    val errDeuda = (saldo.isNotBlank() && opcional(saldo) == null) || (minimo.isNotBlank() && opcional(minimo) == null) || (tasa.isNotBlank() && (opcional(tasa) ?: -1) !in 0..50_000)
    val valido = errAlias == null && errUlt4 == null && errDias == null && !errDeuda

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(stringResource(if (inicial.id == 0L) R.string.nueva_tarjeta else R.string.editar_tarjeta)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                // RF-14: máximo 30 caracteres y sin 16 dígitos seguidos
                CampoTexto(stringResource(R.string.alias), alias, { alias = it.take(ValidadorTarjeta.MAX_ALIAS) }, error = errAlias?.takeIf { intentado || alias.isNotEmpty() }?.let { stringResource(it) })
                GrupoChips(stringResource(R.string.tipo), TipoMetodo.entries.map { it to r.getStringArray(R.array.tipos_metodo)[it.ordinal] }, tipo, { tipo = it })
                if (tipo == TipoMetodo.CREDITO || tipo == TipoMetodo.DEBITO) {
                    CampoTexto(stringResource(R.string.ultimos4), ult4, { ult4 = it.filter(Char::isDigit).take(4) }, error = errUlt4?.let { stringResource(it) }, teclado = KeyboardType.NumberPassword)
                }
                if (credito) {
                    CampoTexto(stringResource(R.string.dia_corte), corte, { corte = it.filter(Char::isDigit).take(2) }, teclado = KeyboardType.Number,
                        error = errCorte?.takeIf { intentado }?.let { stringResource(it) })
                    GrupoChips(
                        stringResource(R.string.dias_para_pagar),
                        listOf(20 to stringResource(R.string.n_dias, 20), 25 to stringResource(R.string.n_dias, 25), 0 to stringResource(R.string.otro_dias)),
                        if (otro) 0 else dias,
                        { if (it == 0) otro = true else { otro = false; dias = it } },
                    )
                    if (otro) CampoTexto(stringResource(R.string.cuantos_dias), diasTexto, { diasTexto = it.filter(Char::isDigit).take(2) }, teclado = KeyboardType.Number,
                        error = errPagar?.takeIf { intentado || diasTexto.isNotEmpty() }?.let { stringResource(it) })
                    Text(stringResource(R.string.dias_para_pagar_ayuda), style = Texto.secundario, color = LocalColores.current.apagado)
                    // Vista previa con el periodo actual: la app hace la cuenta
                    val vista = corte.toIntOrNull()?.takeIf { it in 1..31 }?.let { c -> diasElegidos?.takeIf { it in 1..ReglaPago.MAX_DIAS }?.let { VentanaTarjeta.periodo(hoy, ReglaPago(c, diasParaPagar = it)) } }
                    if (vista != null) Text(
                        stringResource(R.string.vista_limite, Formato.fechaLarga(r, vista.corte), Formato.fechaLarga(r, vista.limite)),
                        style = Texto.cuerpo, color = LocalColores.current.marcador,
                    )
                    Row(Modifier.fillMaxWidth().toggleable(avisar, role = Role.Switch) { avisar = it }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.avisar_limite), style = Texto.cuerpo, color = LocalColores.current.tinta)
                            Text(stringResource(R.string.avisar_limite_desc), style = Texto.secundario, color = LocalColores.current.apagado)
                        }
                        Switch(avisar, null, colors = coloresSwitch())
                    }
                    Text(stringResource(R.string.deuda_opcional), style = Texto.etiqueta, color = LocalColores.current.tinta)
                    CampoMonto(stringResource(R.string.saldo_actual), saldo, { saldo = it }, null)
                    CampoTexto(stringResource(R.string.tasa_anual), tasa, { tasa = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) }, teclado = KeyboardType.Decimal, sufijo = "%",
                        error = if (tasa.isNotBlank() && (opcional(tasa) ?: -1) !in 0..50_000) stringResource(R.string.error_tasa) else null)
                    CampoMonto(stringResource(R.string.pago_minimo), minimo, { minimo = it }, null)
                }
                if (inicial.id != 0L) TextButton({
                    alcance.launch { if (vm.repo.borrarMetodo(inicial)) cerrar() else errorBorrar = true }
                }) { Text(stringResource(R.string.eliminar), color = LocalColores.current.urgente) }
                if (errorBorrar) Text(stringResource(R.string.tarjeta_en_uso), color = LocalColores.current.urgente, style = Texto.secundario)
            }
        },
        confirmButton = {
            TextButton({
                intentado = true
                if (valido) alcance.launch {
                    vm.repo.guardarMetodo(
                        inicial.copy(alias = alias, tipo = tipo, ultimos4 = ult4.takeIf { it.isNotEmpty() && (credito || tipo == TipoMetodo.DEBITO) },
                            diaCorte = if (credito) corte.toInt() else null, diaLimitePago = null, diasParaPagar = if (credito) diasElegidos else null, avisarPago = avisar,
                            saldoCentavos = if (credito) opcional(saldo) else null, tasaAnual = if (credito) opcional(tasa)?.toInt() else null, pagoMinimoCentavos = if (credito) opcional(minimo) else null),
                    )
                    cerrar()
                }
            }) { Text(stringResource(R.string.guardar)) }
        },
        dismissButton = { TextButton(cerrar) { Text(stringResource(R.string.cancelar)) } },
    )
}

/** RF-13: crear propias; una en uso solo se borra reasignando sus servicios. */
@Composable
fun CategoriasScreen(volver: () -> Unit, vm: DatosViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()
    var editando by remember { mutableStateOf<Categoria?>(null) }
    var reasignar by remember { mutableStateOf<Categoria?>(null) }
    val enUso = remember(ag) { (ag.suscripciones.map { it.categoriaId } + ag.compras.map { it.categoriaId }).toSet() }

    Column(Modifier.fillMaxSize()) {
        Encabezado(stringResource(R.string.categorias), volver)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            items(ag.categorias, key = { it.id }) { cat ->
                val tipo = stringResource(if (cat.predeterminada) R.string.predeterminada else R.string.propia)
                Renglon(cat.nombre, cat.limiteCentavos?.let { tipo + " · " + stringResource(R.string.limite_n, Dinero.formatear(it, conCentavos = false)) } ?: tipo) { editando = cat }
            }
        }
        BotonPrincipal(stringResource(R.string.nueva_categoria), { editando = Categoria(nombre = "", colorHex = "#687089") }, Modifier.padding(Espacio.l))
    }

    editando?.let { cat ->
        var nombre by remember(cat) { mutableStateOf(cat.nombre) }
        var limite by remember(cat) { mutableStateOf(cat.limiteCentavos?.let(Dinero::paraCampo).orEmpty()) }
        var grupo by remember(cat) { mutableStateOf(cat.grupo) }
        val limiteCentavos = Dinero.leer(limite)
        val error = when {
            nombre.isBlank() -> R.string.error_nombre
            ValidadorTarjeta.errorTextoLibre(nombre) != null -> R.string.error_dato_tarjeta
            else -> null
        }
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text(stringResource(if (cat.id == 0L) R.string.nueva_categoria else R.string.editar_categoria)) },
            text = {
                Column {
                    CampoTexto(stringResource(R.string.nombre), nombre, { nombre = it.take(40) }, error = error?.takeIf { nombre.isNotEmpty() }?.let { stringResource(it) })
                    CampoMonto(stringResource(R.string.limite_mes), limite, { limite = it }, null, Modifier.padding(top = Espacio.m))
                    Text(stringResource(R.string.limite_mes_desc), style = Texto.secundario, color = LocalColores.current.apagado)
                    // 1.14: regla 50/30/20
                    GrupoChips(stringResource(R.string.grupo_presupuesto), listOf(null to stringResource(R.string.ninguno), com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto.NECESIDAD to stringResource(R.string.necesidad),
                        com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto.GUSTO to stringResource(R.string.gusto), com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto.AHORRO to stringResource(R.string.ahorro_inversion)), grupo, { grupo = it }, Modifier.padding(top = Espacio.m))
                    if (cat.id != 0L && !cat.predeterminada) TextButton({
                        if (cat.id in enUso) reasignar = cat else alcance.launch { vm.repo.borrarCategoria(cat, null) }
                        editando = null
                    }) { Text(stringResource(R.string.eliminar), color = LocalColores.current.urgente) }
                }
            },
            confirmButton = { TextButton({ alcance.launch { vm.repo.guardarCategoria(cat.copy(nombre = nombre, limiteCentavos = limiteCentavos?.takeIf { it > 0 }, grupo = grupo)) }; editando = null }, enabled = error == null) { Text(stringResource(R.string.guardar)) } },
            dismissButton = { TextButton({ editando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
    }
    reasignar?.let { cat ->
        DialogoLista(
            stringResource(R.string.reasignar_a, cat.nombre), ag.categorias.filter { it.id != cat.id }.map { it.id to it.nombre },
            { destino -> alcance.launch { vm.repo.borrarCategoria(cat, destino) } },
        ) { reasignar = null }
    }
}

/** 1.8: lo que gana la familia, para "lo que te queda". */
@Composable
fun IngresosScreen(volver: () -> Unit, vm: DatosViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()
    val r = LocalContext.current.resources
    var editando by remember { mutableStateOf<Ingreso?>(null) }
    val frecuencias = listOf(Frecuencia.SEMANAL to stringResource(R.string.semanal), Frecuencia.QUINCENAL to stringResource(R.string.quincenal), Frecuencia.MENSUAL to stringResource(R.string.mensual))

    Column(Modifier.fillMaxSize()) {
        Encabezado(stringResource(R.string.ingresos), volver)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            item { Text(stringResource(R.string.ingresos_desc), style = Texto.secundario, color = LocalColores.current.apagado, modifier = Modifier.padding(horizontal = Espacio.l)) }
            items(ag.ingresos, key = { it.id }) { i ->
                Renglon(i.nombre, Dinero.formatear(i.montoCentavos) + " · " + frecuencias.first { it.first == i.frecuencia }.second.lowercase()) { editando = i }
            }
            if (ag.ingresos.isNotEmpty()) item {
                val mensual = ag.ingresos.sumOf { it.frecuencia.mensualDe(it.montoCentavos) }
                Text(stringResource(R.string.ingresos_al_mes, Dinero.formatear(mensual, conCentavos = false)), style = Texto.cuerpo, color = LocalColores.current.tinta, modifier = Modifier.padding(horizontal = Espacio.l, vertical = Espacio.s))
            }
        }
        BotonPrincipal(stringResource(R.string.agregar_ingreso), { editando = Ingreso(nombre = "", montoCentavos = 0, frecuencia = Frecuencia.QUINCENAL) }, Modifier.padding(Espacio.l))
    }

    editando?.let { ing ->
        var nombre by remember(ing) { mutableStateOf(ing.nombre) }
        var monto by remember(ing) { mutableStateOf(if (ing.montoCentavos > 0) Dinero.paraCampo(ing.montoCentavos) else "") }
        var frecuencia by remember(ing) { mutableStateOf(ing.frecuencia) }
        var proximo by remember(ing) { mutableStateOf(ing.proximoPago) }
        var fechaAbierta by remember { mutableStateOf(false) }
        val centavos = Dinero.leer(monto)
        val errNombre = when { nombre.isBlank() -> R.string.error_nombre; ValidadorTarjeta.errorTextoLibre(nombre) != null -> R.string.error_dato_tarjeta; else -> null }
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text(stringResource(if (ing.id == 0L) R.string.agregar_ingreso else R.string.editar_ingreso)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                    CampoTexto(stringResource(R.string.nombre_ingreso), nombre, { nombre = it.take(Repositorio.MAX_NOMBRE) }, error = errNombre?.takeIf { nombre.isNotEmpty() }?.let { stringResource(it) })
                    CampoMonto(stringResource(R.string.cuanto_ganas), monto, { monto = it }, null)
                    GrupoChips(stringResource(R.string.cada_cuando), frecuencias, frecuencia, { frecuencia = it })
                    // 1.11: para "¿me alcanza a la quincena?" en Inicio
                    com.tuusuario.cuentasclaras.ui.componentes.CampoSelector(stringResource(R.string.proximo_pago), proximo?.let { Formato.fechaConAnio(r, it) } ?: stringResource(R.string.sin_fecha), { fechaAbierta = true })
                    if (proximo != null) TextButton({ proximo = null }) { Text(stringResource(R.string.quitar)) }
                    if (ing.id != 0L) TextButton({ alcance.launch { vm.repo.borrarIngreso(ing) }; editando = null }) { Text(stringResource(R.string.eliminar), color = LocalColores.current.urgente) }
                }
            },
            confirmButton = {
                TextButton({ alcance.launch { runCatching { vm.repo.guardarIngreso(ing.copy(nombre = nombre.trim(), montoCentavos = centavos ?: 0, frecuencia = frecuencia, proximoPago = proximo)) } }; editando = null },
                    enabled = errNombre == null && centavos != null && centavos > 0) { Text(stringResource(R.string.guardar)) }
            },
            dismissButton = { TextButton({ editando = null }) { Text(stringResource(R.string.cancelar)) } },
        )
        if (fechaAbierta) com.tuusuario.cuentasclaras.ui.componentes.DialogoFecha(proximo ?: LocalDate.now(), null, { proximo = it; fechaAbierta = false }, { fechaAbierta = false })
    }
}
