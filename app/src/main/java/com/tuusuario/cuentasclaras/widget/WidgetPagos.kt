package com.tuusuario.cuentasclaras.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.tuusuario.cuentasclaras.MainActivity
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * 1.8: "Este mes pagas $X · Próximo: Netflix mañana · Te quedan $Y" en la pantalla de inicio del teléfono.
 * Con el bloqueo activado no muestra montos: cualquiera que vea el teléfono vería el widget.
 */
@AndroidEntryPoint
class WidgetPagos : AppWidgetProvider() {
    @Inject lateinit var repo: Repositorio
    @Inject lateinit var prefs: Preferencias

    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val pendiente = goAsync()
        alcance.launch {
            try {
                // Ante cualquier error se muestra la versión sin montos
                val bloqueada = runCatching { prefs.actual().bloqueo }.getOrDefault(true)
                val ag = if (bloqueada) null else runCatching { repo.agenda.first() }.getOrNull()
                ids.forEach { manager.updateAppWidget(it, vistas(ctx, ag, repo.hoy())) }
            } finally { pendiente.finish() }
        }
    }

    companion object {
        private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Pide al sistema que redibuje los widgets que haya; no hace nada si no hay ninguno. */
        fun actualizar(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(ctx, WidgetPagos::class.java))
            if (ids.isEmpty()) return
            ctx.sendBroadcast(Intent(ctx, WidgetPagos::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }

        /** [ag] null = bloqueado o sin datos: solo una invitación a abrir la app. */
        fun vistas(ctx: Context, ag: Agenda?, hoy: LocalDate): RemoteViews {
            val r = ctx.resources
            val v = RemoteViews(ctx.packageName, R.layout.widget_pagos)
            val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.widget_raiz, abrir)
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
            v.setTextViewText(R.id.widget_monto, Dinero.formatear(ag.totalDelMes(hoy).totalCentavos, conCentavos = false))
            val proximo = ag.proximos(hoy).firstOrNull()
            v.setTextViewText(R.id.widget_proximo, proximo?.let { r.getString(R.string.widget_proximo, it.nombre, Formato.relativo(r, it.fecha, hoy)) } ?: r.getString(R.string.widget_sin_proximos))
            val q = ag.queda(hoy)
            if (q == null) v.setViewVisibility(R.id.widget_queda, View.GONE) else {
                v.setViewVisibility(R.id.widget_queda, View.VISIBLE)
                val texto = if (q.queda >= 0) r.getString(R.string.te_quedan, Dinero.formatear(q.queda, conCentavos = false))
                else r.getString(R.string.te_pasas, Dinero.formatear(-q.queda, conCentavos = false))
                v.setTextViewText(R.id.widget_queda, texto)
                v.setTextColor(R.id.widget_queda, ctx.getColor(if (q.queda >= 0) R.color.widget_marca else R.color.widget_urgente))
            }
            return v
        }
    }
}
