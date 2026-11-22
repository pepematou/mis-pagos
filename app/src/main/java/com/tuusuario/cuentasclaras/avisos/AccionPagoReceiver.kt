package com.tuusuario.cuentasclaras.avisos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** "Ya lo pagué" desde la notificación, sin abrir la app (RF-07). No exportado: solo la propia app lo invoca. */
@AndroidEntryPoint
class AccionPagoReceiver : BroadcastReceiver() {
    @Inject lateinit var repo: Repositorio
    @Inject lateinit var notificador: Notificador

    override fun onReceive(context: Context, intent: Intent) {
        val idNotif = intent.getIntExtra(EXTRA_NOTIFICACION, 0)
        val accion: suspend () -> Unit = when (intent.action) {
            ACCION_PAGAR -> {
                val ids = intent.getLongArrayExtra(EXTRA_COBROS)?.toList()?.take(50) ?: return
                ({ repo.registrarPagos(ids) })
            }
            ACCION_PAGAR_TARJETA -> {
                val tarjeta = intent.getLongExtra(EXTRA_TARJETA, -1L).takeIf { it > 0 } ?: return
                val fecha = intent.getLongExtra(EXTRA_FECHA, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay) ?: return
                ({ repo.pagarTarjeta(tarjeta, fecha) })
            }
            else -> return
        }
        val pendiente = goAsync()
        alcance.launch {
            try {
                accion()
                notificador.marcadoPagado(idNotif)
            } finally {
                pendiente.finish()
            }
        }
    }

    companion object {
        const val ACCION_PAGAR = "com.tuusuario.cuentasclaras.PAGAR"
        const val EXTRA_COBROS = "cobros"
        const val ACCION_PAGAR_TARJETA = "com.tuusuario.cuentasclaras.PAGAR_TARJETA"
        const val EXTRA_TARJETA = "tarjeta"
        const val EXTRA_FECHA = "fecha"
        const val EXTRA_NOTIFICACION = "notificacion"
        private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
