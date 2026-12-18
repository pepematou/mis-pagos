package com.tuusuario.cuentasclaras.ui.resumen

import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.clickable
import kotlinx.coroutines.flow.first
import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.montoAnimado
import com.tuusuario.cuentasclaras.ui.componentes.BarraCategoria
import com.tuusuario.cuentasclaras.ui.componentes.EstadoVacio
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.componentes.TarjetaAviso
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ResumenViewModel @Inject constructor(private val repo: Repositorio, private val prefs: com.tuusuario.cuentasclaras.datos.preferencias.Preferencias, @dagger.hilt.android.qualifiers.ApplicationContext private val ctx: android.content.Context) : ViewModel() {
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val descartadas = prefs.ajustes.map { it.sugerenciasDescartadas }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    fun descartar(clave: String) = viewModelScope.launch { prefs.descartarSugerencia(clave) }

    private suspend fun pdf() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        com.tuusuario.cuentasclaras.reportes.ReporteMes.generar(ctx.resources, repo.agenda.first(), repo.hoy())
    }

    /** 1.15: reporte del mes en la carpeta que el usuario eligió. */
    fun guardarReporte(uri: android.net.Uri, listo: (Boolean) -> Unit) = viewModelScope.launch {
        listo(runCatching { val b = pdf(); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(b) } } }.isSuccess)
    }

    /** Se escribe en cache/reportes y se comparte con FileProvider; lo manda el usuario. */
    fun compartirReporte(abrir: (android.content.Intent) -> Unit) = viewModelScope.launch {
        val f = java.io.File(ctx.cacheDir, "reportes").apply { mkdirs() }.resolve("mis-pagos-${repo.hoy()}.pdf")
        val b = pdf()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { f.writeBytes(b) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".archivos", f)
        abrir(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/pdf")
            .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }
    fun hoy() = repo.hoy()
}

private val M = Modifier.padding(horizontal = Espacio.l)

/** RF-11, RF-12 y contador de ahorro (RN-06). */
@Composable
fun ResumenScreen(buscarEtiqueta: (String) -> Unit = {}, darDeAlta: (com.tuusuario.cuentasclaras.dominio.Analisis.PosibleSuscripcion) -> Unit = {}, vm: ResumenViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val descartadas by vm.descartadas.collectAsStateWithLifecycle()
    val c = LocalColores.current
    var anual by remember { mutableStateOf(false) }
    val a = ag ?: Agenda()
    val barras = remember(a, anual) { a.porCategoria(anual) }
    val maximo = barras.maxOfOrNull { it.montoCentavos } ?: 1L
    val aumentos = remember(a) { a.aumentos() }
    val ahorro = remember(a) { a.ahorro(vm.hoy()) }
    val aj = com.tuusuario.cuentasclaras.ui.tema.LocalAjustes.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var hojaReporte by remember { mutableStateOf(false) }
    val guardar = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.guardarReporte(uri) { ok -> android.widget.Toast.makeText(ctx, if (ok) R.string.reporte_guardado else R.string.reporte_error, android.widget.Toast.LENGTH_SHORT).show() }
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
        item {
            TituloPantalla(stringResource(R.string.resumen_sub), stringResource(R.string.nav_resumen))
        }
        if (ag == null) return@LazyColumn
        item {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                GrupoChips(null, listOf(false to stringResource(R.string.por_mes), true to stringResource(R.string.por_anio)), anual, { anual = it }, M.weight(1f))
                // 1.16: el reporte a la vista, no solo como ícono
                androidx.compose.material3.AssistChip(
                    { hojaReporte = true }, { Text(stringResource(R.string.reporte_pdf)) }, Modifier.padding(end = Espacio.l),
                    leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Share, null, tint = c.marcador) },
                )
            }
        }
        if (barras.isEmpty()) {
            item { EstadoVacio(stringResource(R.string.vacio_resumen), null, {}) }
        } else item {
            Tarjeta(M) {
                barras.forEach { BarraCategoria(it.categoria.nombre, it.montoCentavos, it.porcentaje, it.montoCentavos / maximo.toFloat()) }
                Spacer(Modifier.height(Espacio.s))
                Text(
                    stringResource(if (anual) R.string.total_anual_x else R.string.total_mensual_x, Dinero.formatear(montoAnimado(barras.sumOf { it.montoCentavos }), false)),
                    style = Texto.cuerpo, color = c.tinta,
                )
                // 1.8: lo que te queda (solo en la vista por mes y si hay ingresos)
                a.queda(vm.hoy()).takeIf { !anual }?.let { q ->
                    Text(
                        if (q.queda >= 0) stringResource(R.string.ganas_quedan, Dinero.formatear(q.ingresos, false), Dinero.formatear(q.queda, false))
                        else stringResource(R.string.ganas_pasas, Dinero.formatear(q.ingresos, false), Dinero.formatear(-q.queda, false)),
                        style = Texto.cuerpo, color = if (q.queda >= 0) c.pagado else c.urgente,
                    )
                }
            }
        }
        // 1.16: los gastos del día por categoría (las barras de arriba son solo servicios y compras a meses)
        val delMes = if (anual) emptyList() else a.gastosPorCategoria(vm.hoy())
        if (delMes.isNotEmpty()) item(key = "gastosCat") {
            val max = delMes.maxOf { it.montoCentavos }
            Tarjeta(M) {
                Text(stringResource(R.string.gastos_por_categoria), style = Texto.subtitulo, color = c.tinta)
                Text(stringResource(R.string.gastos_por_categoria_desc), style = Texto.secundario, color = c.apagado)
                Spacer(Modifier.height(Espacio.s))
                delMes.forEach { BarraCategoria(it.categoria.nombre.ifEmpty { stringResource(R.string.sin_categoria) }, it.montoCentavos, it.porcentaje, it.montoCentavos / max.toFloat()) }
                Spacer(Modifier.height(Espacio.s))
                Text(stringResource(R.string.total_mensual_x, Dinero.formatear(delMes.sumOf { it.montoCentavos }, false)), style = Texto.cuerpo, color = c.tinta)
            }
        }
        // 1.13: cobros que se repiten y todavía no son suscripción
        val sugeridas = if (!aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.SUGERIR_SUSCRIPCIONES)) emptyList() else com.tuusuario.cuentasclaras.dominio.Analisis.posiblesSuscripciones(a, vm.hoy()).filter { it.clave !in descartadas }
        items(sugeridas, key = { "sug" + it.clave }) { s ->
            val cada = stringResource(if (s.frecuencia == com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.SEMANAL) R.string.cada_semana else R.string.cada_mes)
            TarjetaAviso(
                stringResource(R.string.sugerencia_titulo, s.nombre, cada, Dinero.formatear(s.montoCentavos)),
                stringResource(R.string.sugerencia_desc, s.veces), null, M,
                accion = stringResource(R.string.dar_de_alta) to { darDeAlta(s) },
            )
            androidx.compose.material3.TextButton({ vm.descartar(s.clave) }, Modifier.padding(start = Espacio.l)) { Text(stringResource(R.string.no_es_suscripcion), color = c.apagado) }
        }
        // 1.14: regla 50/30/20 (solo con ingresos y categorías agrupadas)
        a.presupuesto(vm.hoy()).takeIf { !anual && aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.REGLA_503020) }?.let { p ->
            item(key = "503020") {
                Tarjeta(M) {
                    Text(stringResource(R.string.regla_503020), style = Texto.subtitulo, color = c.tinta)
                    Text(stringResource(R.string.regla_503020_desc), style = Texto.secundario, color = c.apagado)
                    Spacer(Modifier.height(Espacio.s))
                    com.tuusuario.cuentasclaras.ui.componentes.BarraLimite(stringResource(R.string.necesidades_50), p.necesidades, p.ingreso / 2)
                    com.tuusuario.cuentasclaras.ui.componentes.BarraLimite(stringResource(R.string.gustos_30), p.gustos, p.ingreso * 3 / 10)
                    val meta = p.ingreso / 5
                    Text(
                        if (p.ahorro >= meta) stringResource(R.string.ahorro_bien, Dinero.formatear(p.ahorro, false), Dinero.formatear(meta, false))
                        else stringResource(R.string.ahorro_falta, Dinero.formatear(p.ahorro, false), Dinero.formatear(meta, false)),
                        style = Texto.cuerpo, color = if (p.ahorro >= meta) c.pagado else c.urgente,
                    )
                    if (p.otros > 0) Text(stringResource(R.string.sin_grupo_n, Dinero.formatear(p.otros, false)), style = Texto.secundario, color = c.apagado)
                }
            }
        }
        // 1.12: por persona (solo si hay personas)
        val porPersona = a.porPersona(vm.hoy())
        if (!anual && porPersona.isNotEmpty() && aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.POR_PERSONA)) item(key = "personas") {
            Tarjeta(M) {
                Text(stringResource(R.string.por_persona), style = Texto.subtitulo, color = c.tinta)
                val total = porPersona.sumOf { it.montoCentavos }.coerceAtLeast(1)
                val pct = com.tuusuario.cuentasclaras.dominio.Calculos.porcentajes(porPersona.map { it.montoCentavos })
                val mayor = porPersona.maxOf { it.montoCentavos }.toFloat()
                porPersona.forEachIndexed { i, p ->
                    BarraCategoria(p.persona?.nombre ?: stringResource(R.string.sin_asignar), p.montoCentavos, pct[i], p.montoCentavos / mayor)
                }
            }
        }
        // 1.15: etiquetas (#viaje en las notas); tocar una busca sus gastos
        val etiquetas = if (anual || !aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.ETIQUETAS)) emptyList() else a.porEtiqueta(vm.hoy())
        if (etiquetas.isNotEmpty()) item(key = "etiquetas") {
            Tarjeta(M) {
                Text(stringResource(R.string.por_etiqueta), style = Texto.subtitulo, color = c.tinta)
                val pct = com.tuusuario.cuentasclaras.dominio.Calculos.porcentajes(etiquetas.map { it.second })
                val mayor = etiquetas.maxOf { it.second }.toFloat()
                etiquetas.forEachIndexed { i, (e, m) ->
                    Column(Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { buscarEtiqueta(e) }) { BarraCategoria("#$e", m, pct[i], m / mayor) }
                }
            }
        }
        // 1.15: tendencias de los últimos 6 meses
        if (!anual && aj.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.TENDENCIAS)) item(key = "tendencias") { com.tuusuario.cuentasclaras.ui.resumen.TarjetaTendencias(a, vm.hoy(), M) }
        items(aumentos, key = { it.cambio.id }) { av ->
            TarjetaAviso(
                stringResource(R.string.subio, av.suscripcion.nombre, Dinero.formatear(av.aumento.mensual, av.aumento.mensual % 100 != 0L)),
                stringResource(R.string.subio_desc, Dinero.formatear(av.cambio.montoAnterior), Dinero.formatear(av.cambio.montoNuevo), Dinero.formatear(av.aumento.anual, false)),
                c.urgente, M,
            )
        }
        // 1.10: dos o más servicios del mismo tipo
        items(a.repetidas(), key = { "rep" + it.tipo.name }) { rp ->
            val tipo = stringResource(when (rp.tipo) {
                com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio.MUSICA -> R.string.tipo_musica
                com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio.STREAMING -> R.string.tipo_streaming
                com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio.NUBE -> R.string.tipo_nube
                com.tuusuario.cuentasclaras.datos.repositorio.TipoServicio.VIDEOJUEGOS -> R.string.tipo_videojuegos
            })
            TarjetaAviso(
                stringResource(R.string.repetidas_titulo, rp.suscripciones.size, tipo),
                stringResource(R.string.repetidas_desc, rp.suscripciones.joinToString(", ") { it.nombre }, Dinero.formatear(rp.mensual, false)),
                null, M,
            )
        }
        if (ahorro.canceladas > 0) item {
            TarjetaAviso(
                stringResource(R.string.llevas_ahorrados, Dinero.formatear(ahorro.acumulado, false)),
                pluralStringResource(R.plurals.cancelaste, ahorro.canceladas, ahorro.canceladas, Dinero.formatear(ahorro.anual, false)),
                c.pagado, M,
            )
        }
        item { Column { Spacer(Modifier.height(24.dp)) } }
    }
    if (hojaReporte) androidx.compose.material3.AlertDialog(
        onDismissRequest = { hojaReporte = false },
        title = { Text(stringResource(R.string.reporte_mes)) },
        text = { Text(stringResource(R.string.reporte_desc)) },
        confirmButton = { androidx.compose.material3.TextButton({ hojaReporte = false; vm.compartirReporte { runCatching { ctx.startActivity(it) } } }) { Text(stringResource(R.string.compartir)) } },
        dismissButton = { androidx.compose.material3.TextButton({ hojaReporte = false; guardar.launch("mis-pagos-${vm.hoy()}.pdf") }) { Text(stringResource(R.string.guardar)) } },
    )
}
