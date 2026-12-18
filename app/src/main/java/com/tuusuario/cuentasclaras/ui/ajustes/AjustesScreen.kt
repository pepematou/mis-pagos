package com.tuusuario.cuentasclaras.ui.ajustes

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.BuildConfig
import com.tuusuario.cuentasclaras.R
import androidx.compose.ui.graphics.Brush
import com.tuusuario.cuentasclaras.dominio.modelo.Estilo
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.dominio.modelo.Tema
import com.tuusuario.cuentasclaras.seguridad.CifradoRespaldo
import com.tuusuario.cuentasclaras.ui.componentes.coloresSwitch
import com.tuusuario.cuentasclaras.ui.componentes.DialogoConfirmar
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.legal.Documento
import com.tuusuario.cuentasclaras.ui.tema.Claros
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Oscuros
import com.tuusuario.cuentasclaras.ui.tema.Texto
import java.time.LocalDate

fun autenticadores() = if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
else BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

fun puedeBloquear(ctx: Context) = BiometricManager.from(ctx).canAuthenticate(autenticadores()) == BiometricManager.BIOMETRIC_SUCCESS

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesScreen(volver: () -> Unit, abrirTarjetas: () -> Unit, abrirCategorias: () -> Unit, abrirIngresos: () -> Unit, abrirMeses: () -> Unit, abrirLegal: (Documento) -> Unit, abrirDeteccion: () -> Unit, abrirPersonas: () -> Unit = {}, abrirFunciones: () -> Unit = {}, vm: AjustesViewModel = hiltViewModel()) {
    val a by vm.ajustes.collectAsStateWithLifecycle()
    val trabajando by vm.trabajando.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val ctx = LocalContext.current
    var dialogo by remember { mutableStateOf<String?>(null) }
    var uriPendiente by remember { mutableStateOf<android.net.Uri?>(null) }
    var contrasenaExport by remember { mutableStateOf<CharArray?>(null) }

    val crear = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = contrasenaExport
        if (uri != null && pw != null) vm.exportar(uri, pw)
        contrasenaExport = null
    }
    val crearCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.exportarCsv(uri) }
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    var hayPropias by remember { mutableStateOf(com.tuusuario.cuentasclaras.ui.tema.ImagenesTema.propias(ctx).isNotEmpty()) }
    val elegirFotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(com.tuusuario.cuentasclaras.ui.tema.ImagenesTema.MAXIMO)) { uris ->
        if (uris.isNotEmpty()) alcance.launch { if (com.tuusuario.cuentasclaras.ui.tema.ImagenesTema.guardar(ctx, uris) > 0) hayPropias = true }
    }
    // 1.14: respaldo automático
    val elegirCarpeta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pw = contrasenaExport
        if (uri != null && pw != null) vm.activarRespaldo(uri, pw) else pw?.fill('\u0000')
        contrasenaExport = null
    }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) { uriPendiente = uri; dialogo = "pw_import" } }

    Column(Modifier.fillMaxSize()) {
        com.tuusuario.cuentasclaras.ui.componentes.Encabezado {
            val cb = LocalColores.current
            IconButton(volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = cb.tinta) }
            Text(stringResource(R.string.ajustes), style = Texto.titulo, color = cb.tinta, modifier = Modifier.semantics { heading() })
        }
        if (trabajando) LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.marcador)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            // 1.8.1: lo que más se busca va primero
            Grupo(stringResource(R.string.tu_dinero))
            Opcion(stringResource(R.string.tarjetas_metodos), null, onClick = abrirTarjetas)
            Opcion(stringResource(R.string.ingresos), stringResource(R.string.ingresos_ajustes_desc), onClick = abrirIngresos)
            Opcion(
                stringResource(R.string.presupuesto_mes),
                a.presupuestoMes?.let { com.tuusuario.cuentasclaras.dominio.Dinero.formatear(it) } ?: stringResource(R.string.presupuesto_mes_desc),
                onClick = { dialogo = "presupuesto" },
            )
            Opcion(stringResource(R.string.categorias_limites), stringResource(R.string.categorias_limites_desc), onClick = abrirCategorias)
            Opcion(stringResource(R.string.compras_a_meses), null, onClick = abrirMeses)
            Opcion(stringResource(R.string.personas), stringResource(R.string.personas_desc), onClick = abrirPersonas)

            Opcion(stringResource(R.string.funciones), stringResource(R.string.funciones_desc), onClick = abrirFunciones)

            Grupo(stringResource(R.string.apariencia))
            SelectorTema(a.tema, vm::tema)
            Text(stringResource(R.string.estilo), style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(top = Espacio.s))
            SelectorEstilo(a.estilo, vm::estilo)
            if (a.estilo == Estilo.SUNBRINGER) {
                // 1.9.0: hasta 5 fotos propias; el selector de fotos del sistema no pide permisos
                Opcion(stringResource(R.string.tema_cambiar_imagenes), stringResource(R.string.tema_cambiar_imagenes_desc)) {
                    elegirFotos.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (hayPropias) Opcion(stringResource(R.string.tema_imagenes_fabrica), null) {
                    alcance.launch { com.tuusuario.cuentasclaras.ui.tema.ImagenesTema.restaurar(ctx); hayPropias = false }
                }
            }

            Grupo(stringResource(R.string.avisos))
            Opcion(stringResource(R.string.hora_avisos), java.time.LocalTime.of(a.minutoAviso / 60, a.minutoAviso % 60).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.forLanguageTag("es-MX")))) { dialogo = "hora" }
            GrupoChips(
                stringResource(R.string.aviso_meses),
                listOf(0 to stringResource(R.string.mismo_dia), 1 to stringResource(R.string.un_dia), 3 to stringResource(R.string.tres_dias), 7 to stringResource(R.string.una_semana)),
                a.diasAvisoMeses, vm::diasAvisoMeses,
            )
            Interruptor(stringResource(R.string.resumen_semanal), stringResource(R.string.resumen_semanal_desc), a.resumenSemanal, vm::resumenSemanal)
            Interruptor(stringResource(R.string.cierre_mes), stringResource(R.string.cierre_mes_desc), a.cierreMes, vm::cierreMes)

            Grupo(stringResource(R.string.seguridad))
            val disponible = remember { puedeBloquear(ctx) }
            Interruptor(
                stringResource(R.string.bloqueo), stringResource(if (disponible) R.string.bloqueo_desc else R.string.bloqueo_no_disponible),
                a.bloqueo && disponible, vm::bloqueo, habilitado = disponible,
            )
            Interruptor(stringResource(R.string.permitir_capturas), stringResource(R.string.permitir_capturas_desc), a.permitirCapturas, vm::permitirCapturas)

            Grupo(stringResource(R.string.gastos_grupo))
            // RF-19 / RF-43
            Opcion(stringResource(R.string.deteccion_titulo), stringResource(R.string.deteccion_ajustes_desc), onClick = abrirDeteccion)

            Grupo(stringResource(R.string.tus_datos))
            Opcion(stringResource(R.string.exportar_respaldo), stringResource(R.string.exportar_respaldo_desc)) { dialogo = "pw_export" }
            Opcion(stringResource(R.string.exportar_csv), stringResource(R.string.exportar_csv_desc)) { crearCsv.launch("mis-pagos-${java.time.LocalDate.now()}.csv") }
            Opcion(stringResource(R.string.importar_respaldo), stringResource(R.string.importar_respaldo_desc)) { abrir.launch(arrayOf("*/*")) }
            Opcion(
                stringResource(R.string.respaldo_automatico),
                when {
                    a.respaldoCarpeta == null -> stringResource(R.string.respaldo_automatico_desc)
                    a.ultimoRespaldo != null -> stringResource(R.string.respaldo_auto_ultimo, com.tuusuario.cuentasclaras.ui.componentes.Formato.fechaLarga(ctx.resources, a.ultimoRespaldo!!))
                    else -> stringResource(R.string.respaldo_auto_activo)
                },
            ) { dialogo = if (a.respaldoCarpeta == null) "pw_auto" else "respaldo_auto" }
            Opcion(stringResource(R.string.borrar_todo), stringResource(R.string.borrar_todo_desc), color = c.urgente) { dialogo = "borrar" }

            Grupo(stringResource(R.string.actualizaciones))
            Interruptor(stringResource(R.string.buscar_actualizaciones), stringResource(R.string.buscar_actualizaciones_desc), a.buscarActualizaciones, vm::buscarActualizaciones)
            val busqueda by vm.busqueda.collectAsStateWithLifecycle()
            val nueva = (busqueda as? AjustesViewModel.EstadoBusqueda.Nueva)?.v
            val avance by vm.avance.collectAsStateWithLifecycle()
            Opcion(
                if (nueva != null) stringResource(R.string.actualizar) else stringResource(R.string.buscar_ahora),
                if (avance != null) stringResource(R.string.descargando_n, avance!!) else when (val b = busqueda) {
                    null -> null
                    AjustesViewModel.EstadoBusqueda.Buscando -> stringResource(R.string.buscando)
                    AjustesViewModel.EstadoBusqueda.AlDia -> stringResource(R.string.ya_mas_nueva, BuildConfig.VERSION_NAME)
                    AjustesViewModel.EstadoBusqueda.SinConexion -> stringResource(R.string.sin_conexion_github)
                    is AjustesViewModel.EstadoBusqueda.Nueva -> stringResource(R.string.hay_version, b.v.version)
                },
                color = if (nueva != null) c.marcador else c.tinta,
            ) {
                if (nueva != null) {
                    val apk = nueva.apk
                    if (apk != null) vm.actualizar(apk) { com.tuusuario.cuentasclaras.ui.inicio.resultadoActualizacion(ctx, it) }
                    // Solo si la release no trae APK no queda más que la página
                    else runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(nueva.enlace))) }
                }
                else if (busqueda != AjustesViewModel.EstadoBusqueda.Buscando) vm.buscarAhora()
            }

            Opcion(stringResource(R.string.ver_consejos), stringResource(R.string.ver_consejos_desc)) { vm.verConsejos() }

            Grupo(stringResource(R.string.legal))
            Opcion(stringResource(R.string.aviso_privacidad), null) { abrirLegal(Documento.PRIVACIDAD) }
            Opcion(stringResource(R.string.terminos), null) { abrirLegal(Documento.TERMINOS) }
            Opcion(stringResource(R.string.licencias), null) { abrirLegal(Documento.LICENCIAS) }
            Text(stringResource(R.string.version_x, BuildConfig.VERSION_NAME), style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(vertical = Espacio.l))
        }
    }

    when (dialogo) {
        "hora" -> {
            val estado = rememberTimePickerState(a.minutoAviso / 60, a.minutoAviso % 60, is24Hour = false)
            AlertDialog(
                onDismissRequest = { dialogo = null }, title = { Text(stringResource(R.string.hora_avisos)) },
                text = { TimePicker(estado) },
                confirmButton = { TextButton({ vm.minutoAviso(estado.hour * 60 + estado.minute); dialogo = null }) { Text(stringResource(R.string.listo)) } },
                dismissButton = { TextButton({ dialogo = null }) { Text(stringResource(R.string.cancelar)) } },
            )
        }
        "presupuesto" -> {
            var texto by remember { mutableStateOf(a.presupuestoMes?.let { (it / 100).toString() } ?: "") }
            val monto = com.tuusuario.cuentasclaras.dominio.Dinero.leer(texto)
            AlertDialog(
                onDismissRequest = { dialogo = null }, title = { Text(stringResource(R.string.presupuesto_mes)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
                        Text(stringResource(R.string.presupuesto_mes_desc), style = Texto.secundario, color = c.apagado)
                        com.tuusuario.cuentasclaras.ui.componentes.CampoMonto(stringResource(R.string.monto), texto, { texto = it }, null)
                    }
                },
                confirmButton = { TextButton({ vm.presupuestoMes(monto); dialogo = null }, enabled = monto != null) { Text(stringResource(R.string.listo)) } },
                dismissButton = {
                    TextButton({ vm.presupuestoMes(null); dialogo = null }) { Text(stringResource(if (a.presupuestoMes != null) R.string.quitar else R.string.cancelar)) }
                },
            )
        }
        "pw_export" -> DialogoContrasena(confirmar = true, onListo = { pw ->
            contrasenaExport = pw; dialogo = null
            crear.launch("cuentas-claras-${LocalDate.now()}.ccr")
        }) { dialogo = null }
        "pw_auto" -> DialogoContrasena(confirmar = true, onListo = { pw -> contrasenaExport = pw; dialogo = null; elegirCarpeta.launch(null) }) { dialogo = null }
        "respaldo_auto" -> AlertDialog(
            onDismissRequest = { dialogo = null }, title = { Text(stringResource(R.string.respaldo_automatico)) },
            text = { Text(stringResource(R.string.respaldo_auto_explica)) },
            confirmButton = { TextButton({ vm.respaldarAhora(); dialogo = null }) { Text(stringResource(R.string.respaldar_ahora)) } },
            dismissButton = { TextButton({ vm.desactivarRespaldo(); dialogo = null }) { Text(stringResource(R.string.desactivar), color = c.urgente) } },
        )
        "pw_import" -> DialogoContrasena(confirmar = false, onListo = { pw -> dialogo = "confirmar_import"; contrasenaExport = pw }) { dialogo = null }
        "confirmar_import" -> DialogoConfirmar(
            stringResource(R.string.importar_respaldo), stringResource(R.string.importar_confirmar), stringResource(R.string.importar),
            { uriPendiente?.let { u -> contrasenaExport?.let { vm.importar(u, it) } }; contrasenaExport = null },
        ) { dialogo = null }
        "borrar" -> DialogoConfirmar(stringResource(R.string.borrar_todo), stringResource(R.string.borrar_todo_confirmar), stringResource(R.string.borrar), vm::borrarTodo) { dialogo = null }
    }
}

@Composable
private fun DialogoContrasena(confirmar: Boolean, onListo: (CharArray) -> Unit, onCerrar: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    val corta = pw.length < CifradoRespaldo.MIN_CONTRASENA
    val distinta = confirmar && pw != pw2
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(stringResource(if (confirmar) R.string.contrasena_respaldo else R.string.contrasena_del_respaldo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
                if (confirmar) Text(stringResource(R.string.contrasena_aviso), style = Texto.secundario)
                OutlinedTextField(pw, { pw = it }, label = { Text(stringResource(R.string.contrasena)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (confirmar) OutlinedTextField(pw2, { pw2 = it }, label = { Text(stringResource(R.string.repetir_contrasena)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = pw2.isNotEmpty() && distinta)
                if (confirmar && corta && pw.isNotEmpty()) Text(stringResource(R.string.contrasena_corta, CifradoRespaldo.MIN_CONTRASENA), style = Texto.secundario, color = LocalColores.current.urgente)
            }
        },
        confirmButton = { TextButton({ onListo(pw.toCharArray()) }, enabled = !corta && !distinta) { Text(stringResource(R.string.continuar)) } },
        dismissButton = { TextButton(onCerrar) { Text(stringResource(R.string.cancelar)) } },
    )
}

/** 1.15: prender y apagar funciones; apagada solo se oculta, los datos no se borran. */
@Composable
fun FuncionesScreen(volver: () -> Unit, vm: AjustesViewModel = hiltViewModel()) {
    val a by vm.ajustes.collectAsStateWithLifecycle()
    val textos = mapOf(
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.ALCANCE to (R.string.f_alcance to R.string.f_alcance_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.PRONOSTICO to (R.string.pronostico to R.string.f_pronostico_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.GASTOS_RAROS to (R.string.f_raros to R.string.f_raros_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.SUGERIR_SUSCRIPCIONES to (R.string.f_sugerir to R.string.f_sugerir_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.REGLA_503020 to (R.string.regla_503020 to R.string.f_503020_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.RETOS to (R.string.f_retos to R.string.f_retos_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.POR_PERSONA to (R.string.f_persona to R.string.f_persona_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.TENDENCIAS to (R.string.tendencias to R.string.f_tendencias_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.ETIQUETAS to (R.string.etiquetas to R.string.f_etiquetas_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.DESEOS to (R.string.quiero_comprar to R.string.f_deseos_desc),
        com.tuusuario.cuentasclaras.datos.preferencias.Funcion.LIBERACION to (R.string.se_te_libera to R.string.f_liberacion_desc),
    )
    Column(Modifier.fillMaxSize()) {
        com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla(null, stringResource(R.string.funciones), volver = volver)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            Grupo(stringResource(R.string.privacidad))
            Interruptor(stringResource(R.string.modo_privado), stringResource(R.string.modo_privado_desc), a.modoPrivado, vm::modoPrivado)
            Grupo(stringResource(R.string.funciones))
            Text(stringResource(R.string.funciones_ayuda), style = Texto.secundario, color = LocalColores.current.apagado)
            com.tuusuario.cuentasclaras.datos.preferencias.Funcion.entries.forEach { f ->
                val (t, d) = textos.getValue(f)
                Interruptor(stringResource(t), stringResource(d), f.name !in a.funcionesApagadas, { vm.funcion(f, it) })
            }
            Interruptor(stringResource(R.string.resumen_semanal), stringResource(R.string.resumen_semanal_desc), a.resumenSemanal, vm::resumenSemanal)
            Interruptor(stringResource(R.string.cierre_mes), stringResource(R.string.cierre_mes_desc), a.cierreMes, vm::cierreMes)
            Spacer(Modifier.height(Espacio.l))
        }
    }
}

@Composable
private fun Grupo(t: String) = Text(
    t, style = Texto.etiqueta, color = LocalColores.current.apagado,
    modifier = Modifier.padding(top = Espacio.l, bottom = Espacio.xs).semantics { heading() },
)

@Composable
private fun Opcion(titulo: String, sub: String?, color: Color = LocalColores.current.tinta, onClick: () -> Unit) {
    val c = LocalColores.current
    Column(
        Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = Espacio.l, vertical = Espacio.m),
    ) {
        Text(titulo, style = Texto.cuerpo, color = color)
        if (sub != null) Text(sub, style = Texto.secundario, color = c.apagado)
    }
}

@Composable
private fun Interruptor(titulo: String, sub: String, valor: Boolean, onCambio: (Boolean) -> Unit, habilitado: Boolean = true) {
    val c = LocalColores.current
    Row(
        // 1.16: todo el renglón cambia el interruptor, no solo el switch
        Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
            .toggleable(valor, enabled = habilitado, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onCambio)
            .padding(horizontal = Espacio.l, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Texto.cuerpo, color = c.tinta)
            Text(sub, style = Texto.secundario, color = c.apagado)
        }
        Switch(valor, null, enabled = habilitado, colors = coloresSwitch())
    }
}

/** §10.3 SelectorTema: tres opciones con miniatura. */
@Composable
private fun SelectorTema(actual: Tema, onCambio: (Tema) -> Unit) {
    val c = LocalColores.current
    Row(horizontalArrangement = Arrangement.spacedBy(if (c.sunbringer) Espacio.l else Espacio.s)) {
        listOf(Tema.CLARO to R.string.tema_claro, Tema.OSCURO to R.string.tema_oscuro, Tema.AUTOMATICO to R.string.tema_automatico).forEach { (t, nombre) ->
            val sel = t == actual
            Column(
                Modifier.weight(1f).superficie(c, RoundedCornerShape(Espacio.radioM))
                    // Sunbringer: el sticker ya trae contorno; el elegido se marca en azul
                    .then(if (c.sunbringer) (if (sel) Modifier.border(3.dp, c.marcador, RoundedCornerShape(14.dp)) else Modifier)
                        else Modifier.border(if (sel) 2.dp else 1.dp, if (sel) c.tinta else c.borde, RoundedCornerShape(Espacio.radioM)))
                    .clickable(role = Role.RadioButton) { onCambio(t) }.padding(Espacio.s),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(Espacio.radioS))) {
                    when (t) {
                        Tema.CLARO -> Miniatura(Claros.fondo, Claros.tarjetaFuerte, Modifier.weight(1f))
                        Tema.OSCURO -> Miniatura(Oscuros.fondo, Oscuros.tarjetaFuerte, Modifier.weight(1f))
                        Tema.AUTOMATICO -> { Miniatura(Claros.fondo, Claros.tarjetaFuerte, Modifier.weight(1f)); Miniatura(Oscuros.fondo, Oscuros.tarjetaFuerte, Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(Espacio.xs))
                Text(stringResource(nombre), style = Texto.etiqueta, color = c.tinta)
            }
        }
    }
}

/** 1.8.1: Clásico (sólido) o Cristal (vidrio sobre luces de color). 1.9.0: Sunbringer (zzz.css). */
@Composable
private fun SelectorEstilo(actual: Estilo, onCambio: (Estilo) -> Unit) {
    val c = LocalColores.current
    Row(horizontalArrangement = Arrangement.spacedBy(if (c.sunbringer) Espacio.l else Espacio.s)) {
        listOf(Estilo.CLASICO to R.string.estilo_clasico, Estilo.CRISTAL to R.string.estilo_cristal, Estilo.SUNBRINGER to R.string.estilo_sunbringer).forEach { (e, nombre) ->
            val sel = e == actual
            Column(
                Modifier.weight(1f).superficie(c, RoundedCornerShape(Espacio.radioM))
                    // Sunbringer: el sticker ya trae contorno; el elegido se marca en azul
                    .then(if (c.sunbringer) (if (sel) Modifier.border(3.dp, c.marcador, RoundedCornerShape(14.dp)) else Modifier)
                        else Modifier.border(if (sel) 2.dp else 1.dp, if (sel) c.tinta else c.borde, RoundedCornerShape(Espacio.radioM)))
                    .clickable(role = Role.RadioButton) { onCambio(e) }.padding(Espacio.s),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(Espacio.radioS))) {
                    if (e == Estilo.CRISTAL) {
                        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF93C5FD), Color(0xFFC4B5FD), Color(0xFF99F6E4)))))
                        Box(Modifier.padding(10.dp).fillMaxSize().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(8.dp)))
                    } else if (e == Estilo.SUNBRINGER) {
                        // Barra negra con cinta, banner azul y pestaña dorada
                        Column(Modifier.fillMaxSize().background(Color(0xFFE6E8EE))) {
                            Box(Modifier.fillMaxWidth().height(12.dp).background(Color(0xFF15161C)))
                            Box(Modifier.fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(List(12) { if (it % 2 == 0) Color(0xFFE8B931) else Color(0xFF15161C) })))
                            Box(Modifier.padding(6.dp).fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF142C80), Color(0xFF1F3FAF), Color(0xFF2B52D6))))) {
                                Box(Modifier.align(Alignment.BottomStart).padding(4.dp).size(width = 26.dp, height = 10.dp)
                                    .clip(com.tuusuario.cuentasclaras.ui.componentes.FormaInclinada(4.dp, soloIzquierda = true)).background(Color(0xFFE8B931)))
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize().background(Claros.fondo))
                        Box(Modifier.padding(10.dp).fillMaxSize().clip(RoundedCornerShape(8.dp)).background(Color.White))
                    }
                }
                Spacer(Modifier.height(Espacio.xs))
                Text(stringResource(nombre), style = Texto.etiqueta, color = c.tinta)
            }
        }
    }
}

@Composable
private fun Miniatura(fondo: Color, tarjeta: Color, modifier: Modifier) {
    Box(modifier.fillMaxSize().background(fondo).padding(6.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(4.dp)).background(tarjeta)) {
                Box(Modifier.padding(4.dp).width(18.dp).height(6.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.6f)))
            }
        }
    }
}
