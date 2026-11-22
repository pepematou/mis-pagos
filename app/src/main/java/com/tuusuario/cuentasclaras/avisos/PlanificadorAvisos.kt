package com.tuusuario.cuentasclaras.avisos

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** 11.3: PeriodicWorkRequest de 24 h alineado a la hora de avisos. WorkManager lo conserva tras reiniciar. */
@Singleton
class PlanificadorAvisos @Inject constructor(@ApplicationContext private val ctx: Context) {

    fun programar(minutoDelDia: Int, reemplazar: Boolean = false) {
        val ahora = LocalDateTime.now()
        var siguiente = ahora.toLocalDate().atStartOfDay().plusMinutes(minutoDelDia.toLong())
        if (!siguiente.isAfter(ahora)) siguiente = siguiente.plusDays(1)
        val pedido = PeriodicWorkRequestBuilder<RevisorDiarioWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(ahora, siguiente).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            NOMBRE, if (reemplazar) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP, pedido,
        )
    }

    companion object { const val NOMBRE = "revision_diaria" }
}
