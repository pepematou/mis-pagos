package com.tuusuario.cuentasclaras.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate

/** 1.8: "Este mes pagas $X · Próximo: Netflix mañana · Te quedan $Y" en la pantalla de inicio del teléfono. */
@AndroidEntryPoint
class WidgetPagos : WidgetBase() {
    override fun vistas(ctx: Context, ag: Agenda?, hoy: LocalDate, col: ColoresWidget.Colores, privado: Boolean) = dibujar(ctx, ag, hoy, col, privado)

    companion object {
        /** Todos los widgets de la app (1.16); los que no muestran montos no hace falta redibujarlos. */
        private val conMontos = listOf(WidgetPagos::class.java, WidgetGastado::class.java, WidgetQueda::class.java)

        /** Pide al sistema que redibuje los widgets que haya; no hace nada si no hay ninguno. */
        fun actualizar(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx) ?: return
            conMontos.forEach { clase ->
                val ids = manager.getAppWidgetIds(ComponentName(ctx, clase))
                if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, clase).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
            }
        }

        /** [ag] null = bloqueado o sin datos: solo una invitación a abrir la app. */
        fun dibujar(ctx: Context, ag: Agenda?, hoy: LocalDate, col: ColoresWidget.Colores = ColoresWidget.elegir(false, null), privado: Boolean = false): RemoteViews {
            val r = ctx.resources
            val v = RemoteViews(ctx.packageName, R.layout.widget_pagos)
            v.setOnClickPendingIntent(R.id.widget_raiz, WidgetBase.abrirApp(ctx))
            WidgetBase.pintar(v, col, listOf(R.id.widget_monto), listOf(R.id.widget_titulo, R.id.widget_proximo))
            if (ag == null) {
                v.setTextViewText(R.id.widget_titulo, r.getString(R.string.app_name))
                v.setTextViewText(R.id.widget_monto, "")
                v.setViewVisibility(R.id.widget_monto, View.GONE)
                v.setTextViewText(R.id.widget_proximo, r.getString(R.string.widget_bloqueado))
                v.setViewVisibility(R.id.widget_queda, View.GONE)
                return v
            }
            v.setViewVisibility(R.id.widget_monto, View.VISIBLE)
            v.setTextViewText(R.id.widget_titulo, r.getString(R.string.widget_este_mes))
            v.setTextViewText(R.id.widget_monto, montoWidget(ag.totalDelMes(hoy).totalCentavos, privado))
            val proximo = ag.proximos(hoy).firstOrNull()
            v.setTextViewText(R.id.widget_proximo, proximo?.let { r.getString(R.string.widget_proximo, it.nombre, Formato.relativo(r, it.fecha, hoy)) } ?: r.getString(R.string.widget_sin_proximos))
            val q = ag.queda(hoy)
            if (q == null) v.setViewVisibility(R.id.widget_queda, View.GONE) else {
                v.setViewVisibility(R.id.widget_queda, View.VISIBLE)
                val texto = if (q.queda >= 0) r.getString(R.string.te_quedan, montoWidget(q.queda, privado))
                else r.getString(R.string.te_pasas, montoWidget(-q.queda, privado))
                v.setTextViewText(R.id.widget_queda, texto)
                v.setTextColor(R.id.widget_queda, if (q.queda >= 0) col.acento else col.urgente)
            }
            return v
        }
    }
}
