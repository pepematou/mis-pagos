package com.tuusuario.cuentasclaras.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.tuusuario.cuentasclaras.MainActivity
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * 1.16: lo que comparten los widgets con montos. Con el bloqueo activado [vistas] recibe ag = null
 * (cualquiera que vea el teléfono vería el widget); ante cualquier error, también.
 */
abstract class WidgetBase : AppWidgetProvider() {
    @Inject lateinit var repo: Repositorio
    @Inject lateinit var prefs: Preferencias

    abstract fun vistas(ctx: Context, ag: Agenda?, hoy: LocalDate, col: ColoresWidget.Colores, privado: Boolean): RemoteViews

    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val pendiente = goAsync()
        alcance.launch {
            try {
                val aj = runCatching { prefs.actual() }.getOrNull()
                val ag = if (aj == null || aj.bloqueo) null else runCatching { repo.agenda.first() }.getOrNull()
                val col = ColoresWidget.de(ctx)
                ids.forEach { manager.updateAppWidget(it, vistas(ctx, ag, repo.hoy(), col, aj?.modoPrivado ?: true)) }
            } finally { pendiente.finish() }
        }
    }

    companion object {
        private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun abrirApp(ctx: Context, nuevoGasto: Boolean = false): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (nuevoGasto) i.putExtra(MainActivity.EXTRA_NUEVO_GASTO, true)
            return PendingIntent.getActivity(ctx, if (nuevoGasto) 1 else 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        /** Pinta los textos de un layout de widget con los colores del fondo. */
        fun pintar(v: RemoteViews, col: ColoresWidget.Colores, texto: List<Int>, apagado: List<Int>) {
            texto.forEach { v.setTextColor(it, col.texto) }
            apagado.forEach { v.setTextColor(it, col.apagado) }
        }
    }
}
