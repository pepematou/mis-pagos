package com.tuusuario.cuentasclaras.ui.ajustes

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.avisos.PlanificadorAvisos
import com.tuusuario.cuentasclaras.datos.preferencias.Ajustes
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.respaldo.Respaldo
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.Tema
import com.tuusuario.cuentasclaras.seguridad.CifradoRespaldo
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltViewModel
class AjustesViewModel @Inject constructor(
    private val prefs: Preferencias,
    private val repo: Repositorio,
    private val planificador: PlanificadorAvisos,
    private val actualizaciones: com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones,
    private val mensajes: Mensajes,
    private val instalador: com.tuusuario.cuentasclaras.actualizaciones.Instalador,
    @ApplicationContext private val ctx: Context,
    private val revisorDeseos: com.tuusuario.cuentasclaras.deseos.RevisorDeseos,
) : ViewModel() {
    val ajustes = prefs.ajustes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Ajustes())
    val trabajando = MutableStateFlow(false)

    fun tema(t: Tema) = viewModelScope.launch { prefs.tema(t) }
    fun estilo(e: com.tuusuario.cuentasclaras.dominio.modelo.Estilo) = viewModelScope.launch { prefs.estilo(e) }
    fun minutoAviso(m: Int) = viewModelScope.launch { prefs.minutoAviso(m); planificador.programar(m, reemplazar = true) }
    fun diasAvisoMeses(d: Int) = viewModelScope.launch { prefs.diasAvisoMeses(d) }
    fun resumenSemanal(b: Boolean) = viewModelScope.launch { prefs.resumenSemanal(b) }
    fun bloqueo(b: Boolean) = viewModelScope.launch { prefs.bloqueo(b); com.tuusuario.cuentasclaras.widget.WidgetPagos.actualizar(ctx) }

    /** 1.7: null = todavía no se ha buscado. */
    val busqueda = MutableStateFlow<EstadoBusqueda?>(null)
    sealed interface EstadoBusqueda {
        data object Buscando : EstadoBusqueda
        data object AlDia : EstadoBusqueda
        data object SinConexion : EstadoBusqueda
        data class Nueva(val v: com.tuusuario.cuentasclaras.actualizaciones.VersionNueva) : EstadoBusqueda
    }
    fun verConsejos() = viewModelScope.launch { prefs.reiniciarConsejos(); aviso(R.string.ver_consejos_desc) }
    fun permitirCapturas(b: Boolean) = viewModelScope.launch { prefs.permitirCapturas(b) }
    fun buscarActualizaciones(b: Boolean) = viewModelScope.launch { prefs.buscarActualizaciones(b); actualizaciones.programar(b) }
    /** 1.9.2: baja e instala desde Ajustes, igual que la tarjeta de Inicio. null = sin descargar. */
    val avance = MutableStateFlow<Int?>(null)
    fun actualizar(apk: String, alTerminar: (com.tuusuario.cuentasclaras.actualizaciones.Instalador.Resultado) -> Unit) = viewModelScope.launch {
        if (avance.value != null) return@launch
        avance.value = 0
        val r = instalador.actualizar(apk) { avance.value = it }
        avance.value = null
        alTerminar(r)
    }
    fun buscarAhora() = viewModelScope.launch {
        busqueda.value = EstadoBusqueda.Buscando
        val texto = actualizaciones.descargar()
        val nueva = texto?.let { com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones.leer(it) }
        busqueda.value = when {
            texto == null || nueva == null -> EstadoBusqueda.SinConexion
            com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones.esMasNueva(nueva.version, com.tuusuario.cuentasclaras.BuildConfig.VERSION_NAME) -> EstadoBusqueda.Nueva(nueva)
            else -> EstadoBusqueda.AlDia
        }
        // 1.8: Inicio muestra la tarjeta "Actualizar" con esto
        (busqueda.value as? EstadoBusqueda.Nueva)?.v?.let { prefs.versionDisponible(it.version, it.apk.orEmpty()) }
    }

    private fun aviso(id: Int) = mensajes.mostrar(Mensajes.Mensaje(ctx.getString(id)))

    /** RF-17. El respaldo siempre sale cifrado: el archivo puede terminar en la nube o en un correo. */
    fun exportar(uri: Uri, contrasena: CharArray) = trabajar(contrasena) {
        val bytes = CifradoRespaldo.cifrar(repo.exportar().aJson(), contrasena)
        withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) } }
        aviso(R.string.respaldo_exportado)
    }

    /** 1.10: CSV para Excel, sin cifrar (la opción lo dice). */
    fun exportarCsv(uri: Uri) = viewModelScope.launch {
        trabajando.value = true
        val ok = runCatching {
            val texto = com.tuusuario.cuentasclaras.dominio.ExportarCsv.generar(repo.agenda.first())
            withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(texto.toByteArray(Charsets.UTF_8)) } }
        }.isSuccess
        trabajando.value = false
        aviso(if (ok) R.string.csv_exportado else R.string.csv_error)
    }

    fun cierreMes(b: Boolean) = viewModelScope.launch { prefs.cierreMes(b) }
    fun funcion(f: com.tuusuario.cuentasclaras.datos.preferencias.Funcion, b: Boolean) = viewModelScope.launch {
        prefs.funcion(f, b)
        // 1.17: apagar Quiero comprar también deja de revisar precios
        if (f == com.tuusuario.cuentasclaras.datos.preferencias.Funcion.DESEOS) revisorDeseos.programar()
    }
    fun presupuestoMes(c: Long?) = viewModelScope.launch { prefs.presupuestoMes(c) }
    fun modoPrivado(b: Boolean) = viewModelScope.launch { prefs.modoPrivado(b); com.tuusuario.cuentasclaras.widget.WidgetPagos.actualizar(ctx) }

    /** 1.14: guarda la carpeta y la contraseña, hace el primer respaldo ya y programa uno cada semana. */
    fun activarRespaldo(carpeta: Uri, contrasena: CharArray) = trabajar(contrasena) {
        ctx.contentResolver.takePersistableUriPermission(carpeta, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        com.tuusuario.cuentasclaras.seguridad.LlaveRespaldo.guardar(ctx, contrasena)
        prefs.respaldoCarpeta(carpeta.toString())
        com.tuusuario.cuentasclaras.datos.respaldo.RespaldoAutomatico.programar(ctx)
        respaldarYa(carpeta, contrasena)
    }

    fun respaldarAhora() = trabajar {
        val carpeta = prefs.actual().respaldoCarpeta?.let(Uri::parse) ?: return@trabajar
        val pw = com.tuusuario.cuentasclaras.seguridad.LlaveRespaldo.leer(ctx) ?: run { aviso(R.string.respaldo_auto_fallo); return@trabajar }
        try { respaldarYa(carpeta, pw) } finally { pw.fill('\u0000') }
    }

    private suspend fun respaldarYa(carpeta: Uri, pw: CharArray) {
        withContext(Dispatchers.IO) { com.tuusuario.cuentasclaras.datos.respaldo.RespaldoAutomatico.ejecutar(ctx, repo, carpeta, pw) }
        prefs.ultimoRespaldo(repo.hoy())
        aviso(R.string.respaldo_exportado)
    }

    fun desactivarRespaldo() = viewModelScope.launch {
        com.tuusuario.cuentasclaras.datos.respaldo.RespaldoAutomatico.cancelar(ctx)
        prefs.actual().respaldoCarpeta?.let { u -> runCatching { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(u), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } }
        com.tuusuario.cuentasclaras.seguridad.LlaveRespaldo.borrar(ctx)
        prefs.respaldoCarpeta(null)
    }

    fun importar(uri: Uri, contrasena: CharArray) = trabajar(contrasena) {
        val bytes = withContext(Dispatchers.IO) { leerLimitado(uri) }
        val r = try {
            Respaldo.deJson(CifradoRespaldo.descifrar(bytes, contrasena)).also { it.validar() }
        } catch (e: CifradoRespaldo.ContrasenaIncorrecta) {
            aviso(R.string.respaldo_contrasena_incorrecta); return@trabajar
        } catch (e: IllegalArgumentException) {
            aviso(R.string.respaldo_invalido); return@trabajar
        }
        NotificationManagerCompat.from(ctx).cancelAll()
        repo.importar(r)
        repo.revisar()
        aviso(R.string.respaldo_importado)
    }

    /** Un archivo elegido por el usuario puede ser enorme: se corta antes de cargarlo todo en memoria. */
    private fun leerLimitado(uri: Uri): ByteArray {
        val salida = ByteArrayOutputStream()
        ctx.contentResolver.openInputStream(uri)!!.use { entrada ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = entrada.read(buf)
                if (n < 0) break
                salida.write(buf, 0, n)
                require(salida.size() <= CifradoRespaldo.MAX_ARCHIVO) { "Respaldo inválido: tamaño" }
            }
        }
        return salida.toByteArray()
    }

    /** Derecho de cancelación: también se quitan los avisos ya publicados, que traen montos y nombres. */
    fun borrarTodo() = trabajar { NotificationManagerCompat.from(ctx).cancelAll(); repo.borrarTodo(); aviso(R.string.datos_borrados) }

    private fun trabajar(contrasena: CharArray? = null, bloque: suspend () -> Unit) = viewModelScope.launch {
        trabajando.value = true
        try {
            withContext(Dispatchers.Default) { bloque() }
        } catch (e: Exception) {
            aviso(R.string.error_respaldo)
        } finally {
            contrasena?.fill('\u0000') // no dejar la contraseña en memoria más de lo necesario
            trabajando.value = false
        }
    }
}
