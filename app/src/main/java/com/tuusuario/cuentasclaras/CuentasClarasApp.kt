package com.tuusuario.cuentasclaras

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.tuusuario.cuentasclaras.avisos.Notificador
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltAndroidApp
class CuentasClarasApp : Application(), Configuration.Provider {
    @Inject lateinit var fabricaWorkers: HiltWorkerFactory
    @Inject lateinit var notificador: Notificador
    @Inject lateinit var prefs: com.tuusuario.cuentasclaras.datos.preferencias.Preferencias

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(fabricaWorkers).build()

    override fun onCreate() {
        super.onCreate()
        notificador.crearCanales()
        // 1.16: el modo privado también tapa widgets y notificaciones con la app cerrada (antes solo lo ponía MainActivity)
        com.tuusuario.cuentasclaras.dominio.Dinero.privado = kotlinx.coroutines.runBlocking { runCatching { prefs.actual().modoPrivado }.getOrDefault(false) }
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main).launch {
            prefs.ajustes.collect { com.tuusuario.cuentasclaras.dominio.Dinero.privado = it.modoPrivado }
        }
    }
}
