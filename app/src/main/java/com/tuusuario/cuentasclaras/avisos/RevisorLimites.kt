package com.tuusuario.cuentasclaras.avisos

import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** 1.8: avisa una sola vez por categoría y mes al llegar al 80 % y otra al pasar el límite. */
@Singleton
class RevisorLimites @Inject constructor(private val repo: Repositorio, private val prefs: Preferencias, private val notificador: Notificador) {

    suspend fun revisar() {
        val hoy = repo.hoy()
        val mes = hoy.year * 100 + hoy.monthValue
        val avisados = prefs.actual().limitesAvisados
        val nuevos = mutableSetOf<String>()
        repo.agenda.first().usoCategorias(hoy).forEach { u ->
            val umbral = when { u.gastado > u.limite -> 100; u.gastado * 5 >= u.limite * 4 -> 80; else -> return@forEach }
            val clave = "${u.categoria.id}-$mes-$umbral"
            // Si ya se pasó, no tiene caso avisar también el 80 % después
            if (clave in avisados || (umbral == 80 && "${u.categoria.id}-$mes-100" in avisados)) return@forEach
            notificador.avisarLimite(u, umbral == 100)
            nuevos += clave
        }
        // 1.16: presupuesto del mes completo; clave "P-mes-umbral" para compartir el mismo set
        prefs.actual().presupuestoMes?.let { tope ->
            val gastado = repo.agenda.first().resumenGastos(hoy).totalMes
            val umbral = when { gastado > tope -> 100; gastado * 5 >= tope * 4 -> 80; else -> null }
            if (umbral != null && "P-$mes-$umbral" !in avisados && !(umbral == 80 && "P-$mes-100" in avisados)) {
                notificador.avisarPresupuesto(gastado, tope, umbral == 100)
                nuevos += "P-$mes-$umbral"
            }
        }
        // Solo se guardan las claves de este mes: el set no crece sin fin
        if (nuevos.isNotEmpty()) prefs.limitesAvisados(avisados.filter { it.split('-').getOrNull(1) == mes.toString() }.toSet() + nuevos)
    }
}
