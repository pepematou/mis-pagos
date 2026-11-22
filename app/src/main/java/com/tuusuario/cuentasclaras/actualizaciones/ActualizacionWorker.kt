package com.tuusuario.cuentasclaras.actualizaciones

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tuusuario.cuentasclaras.BuildConfig
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** 1.7: una vez al día y solo con red. Avisa una sola vez de cada versión nueva. */
@HiltWorker
class ActualizacionWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val actualizaciones: Actualizaciones,
    private val prefs: Preferencias,
    private val notificador: Notificador,
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val a = prefs.actual()
        if (!a.buscarActualizaciones) return Result.success()
        val nueva = actualizaciones.buscar(BuildConfig.VERSION_NAME) ?: return Result.success()
        // 1.8: Inicio muestra "Actualizar" con esto, aunque ya se haya avisado
        prefs.versionDisponible(nueva.version, nueva.apk.orEmpty())
        if (nueva.version == a.versionAvisada) return Result.success()
        notificador.avisarActualizacion(nueva)
        prefs.versionAvisada(nueva.version)
        return Result.success()
    }
}
