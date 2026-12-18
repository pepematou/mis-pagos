package com.tuusuario.cuentasclaras

import dev.chrisbanes.haze.hazeSource
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.tuusuario.cuentasclaras.avisos.PlanificadorAvisos
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.Tema
import com.tuusuario.cuentasclaras.seguridad.LlaveBaseDatos
import com.tuusuario.cuentasclaras.ui.ajustes.autenticadores
import com.tuusuario.cuentasclaras.ui.ajustes.puedeBloquear
import com.tuusuario.cuentasclaras.ui.bienvenida.Bienvenida
import com.tuusuario.cuentasclaras.ui.bienvenida.PantallaBloqueo
import com.tuusuario.cuentasclaras.ui.legal.VERSION_LEGAL
import com.tuusuario.cuentasclaras.ui.navegacion.AppNavegacion
import com.tuusuario.cuentasclaras.ui.navegacion.Mensajes
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.TemaCuentasClaras
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var prefs: Preferencias
    @Inject lateinit var repo: Repositorio
    @Inject lateinit var planificador: PlanificadorAvisos
    @Inject lateinit var actualizaciones: com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones
    @Inject lateinit var mensajes: Mensajes

    // Bloqueada hasta saber si el usuario activó el bloqueo: nunca se muestra contenido antes de decidir.
    private var bloqueada by mutableStateOf(true)
    // El contenido no se compone hasta el primer desbloqueo; después solo se tapa, para no perder pantallas abiertas
    // ni resultados de otras apps (como el selector de archivos del respaldo).
    private var desbloqueadaAlgunaVez by mutableStateOf(false)
    private var abrirSuscripcion by mutableStateOf<Long?>(null)
    private var abrirGasto by mutableStateOf<Long?>(null)
    /** 1.17: "" abre Quiero comprar; un link abre la hoja para agregarlo. */
    private var abrirDeseos by mutableStateOf<String?>(null)
    private var bloqueoActivo = false
    private var autenticando = false
    private var ultimoDesbloqueo = 0L

    private val observadorProceso = object : DefaultLifecycleObserver {
        // Se marca al instante con el valor en memoria: volver rápido a la app no se salta el bloqueo
        override fun onStop(owner: LifecycleOwner) {
            // 1.8: al salir de la app el widget refleja lo que se acaba de capturar
            com.tuusuario.cuentasclaras.widget.WidgetPagos.actualizar(this@MainActivity)
            // En API 26-29 el PIN del sistema es otra app y su ON_STOP llega tarde, justo después de desbloquear
            if (bloqueoActivo && System.currentTimeMillis() - ultimoDesbloqueo > 2_000) bloqueada = true
            com.tuusuario.cuentasclaras.dominio.Dinero.revelado = false // 1.15: el modo privado vuelve a tapar los montos
        }
    }

    // La app solo existe en español de México: los selectores de fecha y hora del sistema también (RNF-09)
    override fun attachBaseContext(base: Context) {
        val conf = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag("es-MX")) }
        super.attachBaseContext(base.createConfigurationContext(conf))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sin capturas ni contenido en apps recientes hasta leer el ajuste "Permitir capturas"
        if (!BuildConfig.PERMITIR_CAPTURAS) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        leerIntent(intent)
        ProcessLifecycleOwner.get().lifecycle.addObserver(observadorProceso)
        if (LlaveBaseDatos.hayDatosApartados(this)) mensajes.mostrar(Mensajes.Mensaje(getString(R.string.datos_ilegibles)))

        lifecycleScope.launch {
            val a = prefs.ajustes.first()
            bloqueoActivo = a.bloqueo && puedeBloquear(this@MainActivity)
            bloqueada = bloqueoActivo
            if (!bloqueada) desbloqueadaAlgunaVez = true else pedirDesbloqueo()
            planificador.programar(a.minutoAviso)
            actualizaciones.programar(a.buscarActualizaciones)
            repo.revisar()
        }
        lifecycleScope.launch {
            prefs.ajustes.collect {
                bloqueoActivo = it.bloqueo && puedeBloquear(this@MainActivity)
                com.tuusuario.cuentasclaras.dominio.Dinero.privado = it.modoPrivado
                if (BuildConfig.PERMITIR_CAPTURAS || it.permitirCapturas) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        setContent {
            val ajustes by prefs.ajustes.collectAsState(initial = null)
            val a = ajustes
            // Íconos de la barra de estado según el tema elegido en la app, no solo el del teléfono
            val oscuro = when (a?.tema ?: Tema.AUTOMATICO) { Tema.CLARO -> false; Tema.OSCURO -> true; Tema.AUTOMATICO -> androidx.compose.foundation.isSystemInDarkTheme() }
            androidx.compose.runtime.SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !oscuro; isAppearanceLightNavigationBars = !oscuro
                }
            }
            TemaCuentasClaras(a?.tema ?: Tema.AUTOMATICO, a?.estilo ?: com.tuusuario.cuentasclaras.dominio.modelo.Estilo.CLASICO) {
                val alcance = rememberCoroutineScope()
                val tapada = a == null || (a.bloqueo && bloqueada)
                // 1.8.1: el fondo es la fuente del desenfoque; las superficies de vidrio lo difuminan
                val haze = androidx.compose.runtime.remember { dev.chrisbanes.haze.HazeState() }
                Box(Modifier.fillMaxSize().background(LocalColores.current.fondo)) {
                    com.tuusuario.cuentasclaras.ui.tema.FondoApp(Modifier.fillMaxSize().hazeSource(haze))
                    if (a != null && desbloqueadaAlgunaVez) androidx.compose.runtime.CompositionLocalProvider(com.tuusuario.cuentasclaras.ui.tema.LocalHaze provides haze, com.tuusuario.cuentasclaras.ui.tema.LocalAjustes provides a) {
                        Box(if (tapada) Modifier.clearAndSetSemantics {} else Modifier) {
                            if (a.versionLegalAceptada < VERSION_LEGAL) {
                                Bienvenida(soloLegal = a.bienvenidaVista) { alcance.launch { prefs.aceptarLegal(VERSION_LEGAL); prefs.bienvenidaVista() } }
                            } else {
                                AppNavegacion(mensajes, abrirSuscripcion.takeIf { !tapada }, { abrirSuscripcion = null }, abrirGasto.takeIf { !tapada }, { abrirGasto = null }, abrirDeseos.takeIf { !tapada }, { abrirDeseos = null })
                            }
                        }
                    }
                    if (a != null && tapada) PantallaBloqueo(::pedirDesbloqueo)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (bloqueada && bloqueoActivo) pedirDesbloqueo()
        lifecycleScope.launch { repo.revisar() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leerIntent(intent)
    }

    // Solo se acepta un id positivo; si no existe, la pantalla de detalle dice "ya no existe".
    private fun leerIntent(i: Intent?) {
        i?.getLongExtra(EXTRA_SUSCRIPCION, -1L)?.takeIf { it > 0 }?.let { abrirSuscripcion = it }
        i?.getLongExtra(EXTRA_GASTO, -1L)?.takeIf { it > 0 }?.let { abrirGasto = it }
        // 1.10: el botón del panel rápido abre un gasto nuevo (id 0)
        if (i?.getBooleanExtra(EXTRA_NUEVO_GASTO, false) == true) { abrirGasto = 0L; i.removeExtra(EXTRA_NUEVO_GASTO) }
        if (i?.getBooleanExtra(EXTRA_DESEOS, false) == true) { abrirDeseos = ""; i.removeExtra(EXTRA_DESEOS) }
        // 1.17: "Compartir" desde la app de una tienda; solo se toma un link https del texto
        if (i?.action == Intent.ACTION_SEND && i.type == "text/plain") {
            val texto = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty().take(2_000)
            com.tuusuario.cuentasclaras.dominio.LectorProducto.primeraUrl(texto)?.let { abrirDeseos = it }
            i.action = null
        }
    }

    private fun pedirDesbloqueo() {
        if (autenticando) return
        if (!puedeBloquear(this)) { desbloquear(); return } // el usuario quitó su huella/PIN del teléfono
        autenticando = true
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { autenticando = false; desbloquear() }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { autenticando = false }
        }).authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.desbloquear_titulo))
                .setSubtitle(getString(R.string.desbloquear_sub))
                .setAllowedAuthenticators(autenticadores())
                .build(),
        )
    }

    private fun desbloquear() {
        ultimoDesbloqueo = System.currentTimeMillis()
        bloqueada = false
        desbloqueadaAlgunaVez = true
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(observadorProceso)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SUSCRIPCION = "suscripcion_id"
        const val EXTRA_GASTO = "gasto_id"
        const val EXTRA_NUEVO_GASTO = "nuevo_gasto"
        const val EXTRA_DESEOS = "deseos"
    }
}
