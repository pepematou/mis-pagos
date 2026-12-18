package com.tuusuario.cuentasclaras.gastos

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 11.4: registra gastos SOLO de las apps de banco que el usuario eligió (RNF-15).
 * 1.16: de las demás apps solo se revisa si el aviso trae un monto en pesos, para sugerirlas al elegir;
 * de esas se guarda el nombre del paquete, nunca el texto.
 */
@AndroidEntryPoint
class DetectorNotificaciones : NotificationListenerService() {
    @Inject lateinit var repo: Repositorio
    @Inject lateinit var prefs: Preferencias
    @Inject lateinit var notificador: Notificador
    @Inject lateinit var limites: com.tuusuario.cuentasclaras.avisos.RevisorLimites

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var elegidos: Set<String> = emptySet()
    @Volatile private var pausada = true
    @Volatile private var conMontos: Set<String> = emptySet()

    override fun onListenerConnected() {
        alcance.launch {
            combine(repo.agenda, prefs.ajustes) { ag, aj -> ag.reglas.filter { it.activa }.map { it.paqueteApp }.toSet() to aj.deteccionPausada }
                .collect { (e, p) -> elegidos = e; pausada = p; conMontos = runCatching { prefs.actual().appsConMontos }.getOrDefault(conMontos) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val paquete = sbn.packageName
        // Solo el perfil personal: las apps del perfil de trabajo no son las que el usuario eligió
        if (paquete == packageName || pausada || sbn.user != android.os.Process.myUserHandle()) return
        if (paquete !in elegidos) {
            if (paquete !in conMontos && traeMonto(sbn.notification)) { conMontos = conMontos + paquete; alcance.launch { prefs.appConMonto(paquete) } }
            return
        }
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras
        val texto = listOfNotNull(
            ex.getCharSequence(Notification.EXTRA_TITLE),
            ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT),
        ).joinToString(". ").take(1_000)
        if (texto.isBlank()) return
        alcance.launch {
            prefs.ultimaLectura(System.currentTimeMillis())
            val g = repo.registrarDeteccion(paquete, texto) ?: return@launch
            if (g.estado != EstadoGasto.CONFIRMADO) notificador.gastoDetectado(g, repo.agenda) else runCatching { limites.revisar() }
        }
    }

    private fun traeMonto(n: Notification): Boolean {
        val ex = n.extras
        return listOfNotNull(ex.getCharSequence(Notification.EXTRA_TITLE), ex.getCharSequence(Notification.EXTRA_TEXT)).any { MONTO.containsMatchIn(it) }
    }

    companion object {
        /** "$1,234.50", "$ 89" o "MXN 450": un monto en pesos, no cualquier número. */
        val MONTO = Regex("\\$\\s?\\d|\\bMXN\\s?\\d", RegexOption.IGNORE_CASE)
    }

    override fun onListenerDisconnected() { alcance.coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() } }

    override fun onDestroy() { alcance.cancel(); super.onDestroy() }
}
