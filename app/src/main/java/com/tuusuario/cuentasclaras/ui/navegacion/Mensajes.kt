package com.tuusuario.cuentasclaras.ui.navegacion

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Mensajes inferiores que sobreviven a la navegación (ej. "Suscripción eliminada · Deshacer"). */
@Singleton
class Mensajes @Inject constructor() {
    data class Mensaje(val texto: String, val accion: String? = null, val alAccion: (suspend () -> Unit)? = null)

    private val canal = Channel<Mensaje>(Channel.BUFFERED)
    val flujo = canal.receiveAsFlow()
    fun mostrar(m: Mensaje) { canal.trySend(m) }
}
