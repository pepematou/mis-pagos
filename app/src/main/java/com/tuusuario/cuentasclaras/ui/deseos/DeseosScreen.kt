package com.tuusuario.cuentasclaras.ui.deseos

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Deseo
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Analisis
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.LectorProducto
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.CampoTexto
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.componentes.coloresSwitch
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import java.time.LocalDate
import java.time.YearMonth

/** 1.17: cosas que quieres comprar, con su precio y cuándo te alcanza sin quedarte corto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeseosScreen(
    linkInicial: String,
    volver: () -> Unit,
    abrirIngresos: () -> Unit,
    compradoMeses: (String, String, Int) -> Unit,
    compradoContado: (String, String) -> Unit,
    vm: DeseosViewModel = hiltViewModel(),
) {
    val lista by vm.deseos.collectAsStateWithLifecycle()
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val revisar by vm.revisarPrecios.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val hoy = vm.hoy()
    var agregando by rememberSaveable { mutableStateOf(linkInicial.isNotBlank()) }
    var viendo by remember { mutableStateOf<Long?>(null) }
    val sinIngresos = ag.ingresos.isEmpty()
    val pendientes = lista.orEmpty().filter { !it.comprado }
    val comprados = lista.orEmpty().filter { it.comprado }

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.quiero_comprar), volver = volver) {
            IconButton({ agregando = true }) { Icon(Icons.Filled.Add, stringResource(R.string.agregar_deseo), tint = c.tinta) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = MargenPantalla, end = MargenPantalla, bottom = Espacio.l * 2), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            item { Text(stringResource(R.string.deseos_intro), style = Texto.secundario, color = c.apagado) }
            if (sinIngresos) item {
                Row(
                    Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).clickable(role = Role.Button, onClick = abrirIngresos).padding(Espacio.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Info, null, tint = c.marcador)
                    Spacer(Modifier.width(Espacio.m))
                    Text(stringResource(R.string.deseos_sin_ingresos), style = Texto.cuerpo, color = c.tinta, modifier = Modifier.weight(1f))
                }
            }
            if (lista != null && pendientes.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = Espacio.l), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Favorite, null, tint = c.marcador, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(Espacio.s))
                    Text(stringResource(R.string.deseos_vacio), style = Texto.cuerpo, color = c.apagado)
                    TextButton({ agregando = true }) { Text(stringResource(R.string.agregar_deseo), color = c.marcador) }
                }
            }
            items(pendientes, key = { it.id }) { d -> TarjetaDeseo(d, ag, hoy) { viendo = d.id } }
            if (comprados.isNotEmpty()) {
                item { Text(stringResource(R.string.ya_comprados), style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(top = Espacio.m)) }
                items(comprados, key = { it.id }) { d ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { viendo = d.id }.padding(horizontal = Espacio.s), verticalAlignment = Alignment.CenterVertically) {
                        Text(d.nombre, style = Texto.cuerpo, color = c.apagado, textDecoration = TextDecoration.LineThrough, modifier = Modifier.weight(1f))
                        d.precioCentavos?.let { Text(Dinero.formatear(it, false), style = Texto.secundario, color = c.apagado) }
                    }
                }
            }
            item {
                Spacer(Modifier.height(Espacio.m))
                Row(
                    Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
                        .toggleable(revisar, role = Role.Switch, onValueChange = vm::revisarPrecios).padding(Espacio.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.revisar_precios), style = Texto.cuerpo, color = c.tinta)
                        Text(stringResource(R.string.revisar_precios_desc), style = Texto.secundario, color = c.apagado)
                    }
                    Switch(revisar, null, colors = coloresSwitch())
                }
                Text(stringResource(R.string.deseos_nota), style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(top = Espacio.s))
            }
        }
    }

    if (agregando) HojaAgregar(linkInicial, vm) { agregando = false }
    lista?.firstOrNull { it.id == viendo }?.let { d ->
        HojaDetalle(d, ag, hoy, vm, cerrar = { viendo = null }, compradoMeses = compradoMeses, compradoContado = compradoContado)
    }
}

// ---------------- Respuesta: ¿cuándo te alcanza? ----------------

/** El mejor plan: el que alcanza antes; a igual mes, menos mensualidades. */
private fun mejor(planes: List<Analisis.PlanAlcance>) = planes.filter { it.desde != null }.minWithOrNull(compareBy({ it.desde }, { it.meses }))

@Composable
private fun textoPlan(p: Analisis.PlanAlcance) =
    if (p.meses == 1) stringResource(R.string.de_contado) else stringResource(R.string.a_n_msi, p.meses, Dinero.formatear(p.cuota, false))

@Composable
private fun cuando(ym: YearMonth, hoy: LocalDate): String {
    val r = LocalContext.current.resources
    val mes = Formato.mes(r, ym.atDay(1))
    return if (ym.year == hoy.year) mes else "$mes ${ym.year}"
}

@Composable
private fun TarjetaDeseo(d: Deseo, ag: Agenda, hoy: LocalDate, onClick: () -> Unit) {
    val c = LocalColores.current
    val planes = remember(d, ag) { d.precioCentavos?.let { Analisis.cuandoAlcanza(ag, hoy, it, d.msi) }.orEmpty() }
    val m = mejor(planes)
    val ya = m?.desde == YearMonth.from(hoy)
    Column(Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).clickable(role = Role.Button, onClick = onClick).padding(Espacio.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.marcador.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Favorite, null, tint = c.marcador, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(Espacio.m))
            Column(Modifier.weight(1f)) {
                Text(d.nombre, style = Texto.cuerpo, color = c.tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(d.tienda ?: stringResource(R.string.sin_tienda), style = Texto.secundario, color = c.apagado, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(d.precioCentavos?.let { Dinero.formatear(it, false) } ?: "—", style = Texto.subtitulo, color = c.tinta)
                // Bajó: flecha y precio de antes (no solo color)
                val antes = d.precioAnterior
                if (antes != null && d.precioCentavos != null && d.precioCentavos < antes) {
                    Text(stringResource(R.string.antes_precio, Dinero.formatear(antes, false)), style = Texto.etiqueta, color = c.pagado)
                }
            }
        }
        if (d.msi != null && d.precioCentavos != null) {
            Spacer(Modifier.height(Espacio.s))
            Box(Modifier.clip(RoundedCornerShape(50)).background(c.marcador.copy(alpha = 0.14f)).padding(horizontal = Espacio.s, vertical = 2.dp)) {
                Text(stringResource(R.string.msi_chip, d.msi, Dinero.formatear((d.precioCentavos + d.msi - 1) / d.msi, false)), style = Texto.etiqueta, color = c.marcador)
            }
        }
        Spacer(Modifier.height(Espacio.s))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (ya) Icons.Filled.CheckCircle else Icons.Filled.DateRange, null, tint = if (ya) c.pagado else c.apagado, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Espacio.s))
            Text(
                when {
                    d.precioCentavos == null -> stringResource(R.string.escribe_precio)
                    ag.ingresos.isEmpty() -> stringResource(R.string.deseos_sin_ingresos_corto)
                    m == null -> stringResource(R.string.no_alcanza_12)
                    ya -> stringResource(R.string.ya_te_alcanza, textoPlan(m))
                    else -> stringResource(R.string.te_alcanza_en, cuando(m.desde!!, hoy), textoPlan(m))
                },
                style = Texto.secundario, color = if (ya) c.pagado else c.tinta,
            )
        }
    }
}

// ---------------- Agregar ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaAgregar(linkInicial: String, vm: DeseosViewModel, cerrar: () -> Unit) {
    val c = LocalColores.current
    val leyendo by vm.leyendo.collectAsStateWithLifecycle()
    var link by rememberSaveable { mutableStateOf(linkInicial) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var precio by rememberSaveable { mutableStateOf("") }
    var msi by rememberSaveable { mutableStateOf(0) }
    var leido by rememberSaveable { mutableStateOf(false) }
    var aviso by rememberSaveable { mutableStateOf<Int?>(null) }
    val url = LectorProducto.primeraUrl(link)
    fun leer() {
        val u = url ?: run { aviso = R.string.link_invalido; return }
        vm.leer(u) { p ->
            leido = p?.precioCentavos != null
            aviso = when { p == null -> R.string.no_pude_leer; p.precioCentavos == null -> R.string.sin_precio_leido; else -> null }
            p?.titulo?.let { if (nombre.isBlank()) nombre = it }
            p?.precioCentavos?.let { precio = Dinero.paraCampo(it) }
            p?.msi?.let { msi = it }
        }
    }
    // Compartido desde una tienda: se lee solo, sin tocar nada
    LaunchedEffect(Unit) { if (linkInicial.isNotBlank()) leer() }

    ModalBottomSheet(onDismissRequest = cerrar, containerColor = c.superficieSolida) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l).padding(bottom = Espacio.l * 2), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
            Text(stringResource(R.string.agregar_deseo), style = Texto.subtitulo, color = c.tinta)
            Row(verticalAlignment = Alignment.Bottom) {
                CampoTexto(stringResource(R.string.pega_link), link, { link = it.take(600); aviso = null }, Modifier.weight(1f), teclado = androidx.compose.ui.text.input.KeyboardType.Uri)
                Spacer(Modifier.width(Espacio.s))
                TextButton(::leer, enabled = !leyendo && link.isNotBlank(), modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.leer), color = c.marcador) }
            }
            if (leyendo) LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.marcador)
            aviso?.let { Text(stringResource(it), style = Texto.secundario, color = c.urgente) }
            CampoTexto(stringResource(R.string.que_quieres), nombre, { nombre = it.take(40) })
            CampoMonto(stringResource(R.string.precio), precio, { precio = it }, null)
            GrupoChips(
                stringResource(R.string.meses_sin_intereses),
                listOf(0 to stringResource(R.string.no_tiene)) + listOf(3, 6, 9, 12, 18, 24).map { it to stringResource(R.string.n_meses, it) },
                msi, { msi = it },
            )
            Text(stringResource(R.string.deseos_privacidad), style = Texto.etiqueta, color = c.apagado)
            BotonPrincipal(stringResource(R.string.guardar), {
                vm.nuevo(nombre, url, Dinero.leer(precio), msi.takeIf { it > 1 }, leido) { ok -> if (ok) cerrar() else aviso = R.string.revisa_datos }
            }, habilitado = nombre.isNotBlank() && !leyendo)
        }
    }
}

// ---------------- Detalle ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaDetalle(
    d: Deseo, ag: Agenda, hoy: LocalDate, vm: DeseosViewModel, cerrar: () -> Unit,
    compradoMeses: (String, String, Int) -> Unit, compradoContado: (String, String) -> Unit,
) {
    val c = LocalColores.current
    val ctx = LocalContext.current
    val leyendo by vm.leyendo.collectAsStateWithLifecycle()
    var editando by rememberSaveable { mutableStateOf(false) }
    var precio by rememberSaveable(d.id) { mutableStateOf(d.precioCentavos?.let(Dinero::paraCampo).orEmpty()) }
    var msi by rememberSaveable(d.id) { mutableStateOf(d.msi ?: 0) }
    val planes = remember(d, ag) { d.precioCentavos?.let { Analisis.cuandoAlcanza(ag, hoy, it, d.msi) }.orEmpty() }
    val m = mejor(planes)

    ModalBottomSheet(onDismissRequest = cerrar, containerColor = c.superficieSolida) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l).padding(bottom = Espacio.l * 2), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            Text(d.nombre, style = Texto.subtitulo, color = c.tinta)
            Text(
                listOfNotNull(d.tienda, d.precioCentavos?.let { Dinero.formatear(it, false) }, d.precioMinimo?.takeIf { it != d.precioCentavos }?.let { stringResource(R.string.minimo_visto, Dinero.formatear(it, false)) }).joinToString(" · "),
                style = Texto.secundario, color = c.apagado,
            )
            if (planes.isNotEmpty()) {
                Text(stringResource(R.string.cuando_te_alcanza), style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(top = Espacio.s))
                Column(Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).padding(vertical = Espacio.xs)) {
                    planes.forEach { p ->
                        val ya = p.desde == YearMonth.from(hoy)
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Espacio.m), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (ya) Icons.Filled.CheckCircle else Icons.Filled.DateRange, null, tint = if (ya) c.pagado else c.apagado, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(Espacio.m))
                            Text(textoPlan(p), style = Texto.cuerpo, color = c.tinta, modifier = Modifier.weight(1f))
                            Text(
                                when { p.desde == null -> stringResource(R.string.mas_de_un_anio); ya -> stringResource(R.string.ya); else -> cuando(p.desde, hoy) },
                                style = Texto.cuerpo, color = if (ya) c.pagado else c.apagado,
                            )
                        }
                    }
                }
                m?.terminan?.takeIf { it.isNotEmpty() && m.desde != YearMonth.from(hoy) }?.let { t ->
                    Text(stringResource(R.string.porque_terminan, t.joinToString(", ")), style = Texto.secundario, color = c.tinta)
                }
                Text(stringResource(R.string.deseos_nota), style = Texto.etiqueta, color = c.apagado)
            }
            if (d.precioCentavos == null || editando) {
                CampoMonto(stringResource(R.string.precio), precio, { precio = it }, null)
                GrupoChips(
                    stringResource(R.string.meses_sin_intereses),
                    listOf(0 to stringResource(R.string.no_tiene)) + listOf(3, 6, 9, 12, 18, 24).map { it to stringResource(R.string.n_meses, it) },
                    msi, { msi = it },
                )
                BotonPrincipal(stringResource(R.string.guardar), {
                    vm.guardar(d.copy(precioCentavos = Dinero.leer(precio), msi = msi.takeIf { it > 1 }, precioMinimo = listOfNotNull(d.precioMinimo, Dinero.leer(precio)).minOrNull())) { editando = false }
                }, habilitado = Dinero.leer(precio) != null)
            }
            Spacer(Modifier.height(Espacio.s))
            if (!d.comprado && d.precioCentavos != null) BotonPrincipal(stringResource(R.string.ya_lo_compre), {
                val total = Dinero.paraCampo(d.precioCentavos)
                vm.comprado(d); cerrar()
                if (m != null && m.meses > 1) compradoMeses(d.nombre, total, m.meses) else compradoContado(d.nombre, total)
            })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (d.url != null) TextButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(d.url))) } }) { Text(stringResource(R.string.abrir_tienda), color = c.marcador) }
                if (d.url != null) TextButton({ vm.actualizar(d) }, enabled = !leyendo) { Text(stringResource(R.string.actualizar_precio), color = c.marcador) }
                if (d.precioCentavos != null && !editando) TextButton({ editando = true }) { Text(stringResource(R.string.editar), color = c.marcador) }
            }
            if (leyendo) LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.marcador)
            TextButton({ vm.borrar(d); cerrar() }) { Text(stringResource(R.string.borrar), color = c.urgente) }
        }
    }
}
