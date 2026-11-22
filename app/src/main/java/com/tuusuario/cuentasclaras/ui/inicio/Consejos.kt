package com.tuusuario.cuentasclaras.ui.inicio

import com.tuusuario.cuentasclaras.R

/** 1.8.1: consejos de primera vez, uno a la vez en Inicio. El orden es el de la lista. */
enum class Consejo(val titulo: Int, val texto: Int) {
    DESLIZAR(R.string.consejo_deslizar_t, R.string.consejo_deslizar),
    DESGLOSE(R.string.consejo_desglose_t, R.string.consejo_desglose),
    WIDGET(R.string.consejo_widget_t, R.string.consejo_widget),
    INGRESOS(R.string.consejo_ingresos_t, R.string.consejo_ingresos),
    LIMITES(R.string.consejo_limites_t, R.string.consejo_limites);

    companion object {
        /** Se salta lo que no aplica (sin cobros no hay qué deslizar; con ingresos ya no hace falta pedirlos). */
        fun siguiente(vistos: Set<String>, hayCobros: Boolean, hayIngresos: Boolean, hayLimites: Boolean): Consejo? = entries.firstOrNull {
            it.name !in vistos && when (it) {
                DESLIZAR -> hayCobros
                INGRESOS -> !hayIngresos
                LIMITES -> !hayLimites
                else -> true
            }
        }
    }
}
