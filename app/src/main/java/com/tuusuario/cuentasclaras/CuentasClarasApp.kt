package com.tuusuario.cuentasclaras

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.tuusuario.cuentasclaras.avisos.Notificador
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class CuentasClarasApp : Application(), Configuration.Provider {
    @Inject lateinit var fabricaWorkers: HiltWorkerFactory
    @Inject lateinit var notificador: Notificador

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(fabricaWorkers).build()

    override fun onCreate() {
        super.onCreate()
        notificador.crearCanales()
    }
}
