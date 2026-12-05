package com.tuusuario.cuentasclaras.ui.gastos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text as TextoMl
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.gastos.LectorEstadoCuenta
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 1.14: importar los cargos de un estado de cuenta en PDF. Se lee en el teléfono con ML Kit; el PDF no se guarda. */
object LectorPdf {
    const val MAX_PAGINAS = 20

    suspend fun leer(ctx: Context, uri: Uri, progreso: (Int, Int) -> Unit): List<String> = withContext(Dispatchers.IO) {
        val ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { fd ->
                PdfRenderer(fd).use { pdf ->
                    val n = minOf(pdf.pageCount, MAX_PAGINAS)
                    (0 until n).flatMap { i ->
                        progreso(i + 1, n)
                        val bmp = pdf.openPage(i).use { p ->
                            // 3x para letra chica de tablas, sin pasar de 2500 px de ancho
                            val escala = minOf(3f, 2500f / p.width)
                            Bitmap.createBitmap((p.width * escala).toInt(), (p.height * escala).toInt(), Bitmap.Config.ARGB_8888).also {
                                it.eraseColor(Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                        try { renglones(ocr.procesar(bmp)) } finally { bmp.recycle() }
                    }
                }
            }
        } finally { ocr.close() }
    }

    private suspend fun com.google.mlkit.vision.text.TextRecognizer.procesar(bmp: Bitmap): TextoMl = suspendCancellableCoroutine { k ->
        process(InputImage.fromBitmap(bmp, 0)).addOnSuccessListener { k.resume(it) }.addOnFailureListener { k.resumeWithException(it) }
    }

    /** ML Kit agrupa por columnas; se rearman los renglones de la tabla juntando líneas a la misma altura. */
    private fun renglones(t: TextoMl): List<String> {
        val lineas = t.textBlocks.flatMap { it.lines }.filter { it.boundingBox != null }.sortedBy { it.boundingBox!!.centerY() }
        val grupos = mutableListOf<MutableList<TextoMl.Line>>()
        lineas.forEach { l ->
            val g = grupos.lastOrNull()
            val ref = g?.first()?.boundingBox
            if (ref != null && Math.abs(l.boundingBox!!.centerY() - ref.centerY()) < ref.height() / 2) g.add(l) else grupos += mutableListOf(l)
        }
        return grupos.map { g -> g.sortedBy { it.boundingBox!!.left }.joinToString("  ") { it.text } }
    }
}

@HiltViewModel
class EstadoCuentaViewModel @Inject constructor(
    private val repo: Repositorio,
    private val mensajes: Mensajes,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    data class Item(val mov: LectorEstadoCuenta.Movimiento, val yaRegistrado: Boolean, val marcado: Boolean)
    sealed interface Estado {
        data object Inicio : Estado
        data class Leyendo(val pagina: Int, val total: Int) : Estado
        data class Error(val mensaje: Int) : Estado
        data class Lista(val items: List<Item>) : Estado
    }

    val estado = MutableStateFlow<Estado>(Estado.Inicio)
    val metodo = MutableStateFlow<Long?>(null)
    val categoria = MutableStateFlow<Long?>(null)
    val agenda = repo.agenda

    fun leer(uri: Uri) = viewModelScope.launch {
        estado.value = Estado.Leyendo(0, 0)
        estado.value = try {
            val lineas = LectorPdf.leer(ctx, uri) { i, n -> estado.value = Estado.Leyendo(i, n) }
            val movs = LectorEstadoCuenta.leer(lineas, repo.hoy())
            if (movs.isEmpty()) Estado.Error(R.string.estado_sin_cargos)
            else {
                val existentes = repo.agenda.first().gastos.filter { it.estado == EstadoGasto.CONFIRMADO }
                Estado.Lista(movs.map { m ->
                    val ya = existentes.any { it.montoCentavos == m.montoCentavos && Math.abs(ChronoUnit.DAYS.between(it.fecha.toLocalDate(), m.fecha)) <= 1 }
                    Item(m, ya, !ya)
                })
            }
        } catch (e: SecurityException) {
            Estado.Error(R.string.estado_con_contrasena) // PdfRenderer no abre PDFs protegidos
        } catch (e: Exception) {
            Estado.Error(R.string.estado_ilegible)
        }
    }

    fun marcar(i: Int, b: Boolean) = estado.update { e -> if (e is Estado.Lista) e.copy(items = e.items.mapIndexed { k, it -> if (k == i) it.copy(marcado = b) else it }) else e }

    fun agregar(listo: () -> Unit) = viewModelScope.launch {
        val items = (estado.value as? Estado.Lista)?.items?.filter { it.marcado } ?: return@launch
        items.forEach { (m) ->
            repo.guardarGasto(Gasto(montoCentavos = m.montoCentavos, comercio = m.descripcion, fecha = m.fecha.atTime(12, 0), tipo = TipoMovimiento.COMPRA,
                medio = Medio.TARJETA, origen = OrigenGasto.ESTADO_CUENTA, estado = EstadoGasto.CONFIRMADO, categoriaId = categoria.value, metodoPagoId = metodo.value))
        }
        mensajes.mostrar(Mensajes.Mensaje(ctx.resources.getQuantityString(R.plurals.gastos_agregados, items.size, items.size)))
        listo()
    }
}

@Composable
fun EstadoCuentaScreen(volver: () -> Unit, vm: EstadoCuentaViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val ag by vm.agenda.collectAsStateWithLifecycle(null)
    val metodo by vm.metodo.collectAsStateWithLifecycle()
    val categoria by vm.categoria.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.leer(uri) else if (e == EstadoCuentaViewModel.Estado.Inicio) volver() }
    LaunchedEffect(Unit) { if (e == EstadoCuentaViewModel.Estado.Inicio) elegir.launch(arrayOf("application/pdf")) }

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.importar_estado), volver = volver)
        when (val s = e) {
            EstadoCuentaViewModel.Estado.Inicio -> Unit
            is EstadoCuentaViewModel.Estado.Leyendo -> Text(
                if (s.total == 0) stringResource(R.string.abriendo_pdf) else stringResource(R.string.leyendo_pagina, s.pagina, s.total),
                style = Texto.cuerpo, color = c.apagado, modifier = Modifier.padding(MargenPantalla),
            )
            is EstadoCuentaViewModel.Estado.Error -> Column(Modifier.padding(MargenPantalla), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                Text(stringResource(s.mensaje), style = Texto.cuerpo, color = c.urgente)
                BotonSecundario(stringResource(R.string.elegir_otro_pdf), { elegir.launch(arrayOf("application/pdf")) })
            }
            is EstadoCuentaViewModel.Estado.Lista -> {
                LazyColumn(Modifier.weight(1f).padding(horizontal = MargenPantalla), verticalArrangement = Arrangement.spacedBy(Espacio.xs)) {
                    item {
                        Text(stringResource(R.string.estado_revisa), style = Texto.secundario, color = c.apagado)
                        val tarjetas = ag?.metodos?.filter { it.tipo == TipoMetodo.CREDITO || it.tipo == TipoMetodo.DEBITO }.orEmpty()
                        if (tarjetas.isNotEmpty()) GrupoChips(stringResource(R.string.tarjeta), listOf<Pair<Long?, String>>(null to stringResource(R.string.ninguna)) + tarjetas.map { it.id to it.alias }, metodo, { vm.metodo.value = it }, Modifier.padding(top = Espacio.s))
                        GrupoChips(stringResource(R.string.categoria), listOf<Pair<Long?, String>>(null to stringResource(R.string.ninguna)) + ag?.categorias.orEmpty().map { it.id to it.nombre }, categoria, { vm.categoria.value = it }, Modifier.padding(vertical = Espacio.s))
                    }
                    itemsIndexed(s.items) { i, it ->
                        Row(Modifier.fillMaxWidth().toggleable(it.marcado, role = Role.Checkbox) { b -> vm.marcar(i, b) }.padding(vertical = Espacio.xs), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(it.marcado, null)
                            Column(Modifier.weight(1f)) {
                                Text(it.mov.descripcion, style = Texto.cuerpo, color = c.tinta)
                                Text(Formato.fechaLarga(r, it.mov.fecha) + if (it.yaRegistrado) " · " + stringResource(R.string.ya_registrado) else "", style = Texto.secundario, color = if (it.yaRegistrado) c.urgente else c.apagado)
                            }
                            Text(Dinero.formatear(it.mov.montoCentavos), style = Texto.cuerpo, color = c.tinta)
                        }
                    }
                }
                val n = s.items.count { it.marcado }
                BotonPrincipal(pluralStringResource(R.plurals.agregar_n_gastos, n, n), { vm.agregar(volver) }, Modifier.padding(Espacio.l).fillMaxWidth(), habilitado = n > 0)
            }
        }
    }
}
