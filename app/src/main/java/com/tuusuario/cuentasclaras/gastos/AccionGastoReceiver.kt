package com.tuusuario.cuentasclaras.gastos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Botón "Registrar" de la notificación de gasto detectado (RF-34). No exportado. */
@AndroidEntryPoint
class AccionGastoReceiver : BroadcastReceiver() {
    @Inject lateinit var repo: Repositorio
    @Inject lateinit var limites: com.tuusuario.cuentasclaras.avisos.RevisorLimites

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACCION_REGISTRAR) return
        val id = intent.getLongExtra(EXTRA_GASTO, -1).takeIf { it > 0 } ?: return
        val pendiente = goAsync()
        alcance.launch {
            try {
                repo.confirmarGasto(id, intent.getLongExtra(EXTRA_CATEGORIA, -1).takeIf { it > 0 })
                NotificationManagerCompat.from(context).cancel(idNotificacion(id))
                runCatching { limites.revisar() }
            } finally { pendiente.finish() }
        }
    }

    companion object {
        const val ACCION_REGISTRAR = "com.tuusuario.cuentasclaras.REGISTRAR_GASTO"
        const val EXTRA_GASTO = "gasto"
        const val EXTRA_CATEGORIA = "categoria"
        fun idNotificacion(gastoId: Long) = 2_000_000_000 + (gastoId % 100_000_000).toInt()
        private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
