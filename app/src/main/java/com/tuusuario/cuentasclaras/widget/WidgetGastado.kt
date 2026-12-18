package com.tuusuario.cuentasclaras.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate

/** 1.16: lo gastado y lo que se paga este mes, como los dos apartados de Inicio. */
@AndroidEntryPoint
class WidgetGastado : WidgetBase() {
    override fun vistas(ctx: Context, ag: Agenda?, hoy: LocalDate, col: ColoresWidget.Colores, privado: Boolean): RemoteViews {
        val r = ctx.resources
        val v = RemoteViews(ctx.packageName, R.layout.widget_gastado)
        v.setOnClickPendingIntent(R.id.widget_raiz, abrirApp(ctx))
        pintar(v, col, listOf(R.id.wg_gastado, R.id.wg_pagar), listOf(R.id.wg_gastado_t, R.id.wg_pagar_t, R.id.wg_falta))
        if (ag == null) {
            v.setTextViewText(R.id.wg_gastado_t, r.getString(R.string.app_name))
            v.setTextViewText(R.id.wg_gastado, r.getString(R.string.widget_bloqueado))
            v.setFloat(R.id.wg_gastado, "setTextSize", 14f)
            v.setViewVisibility(R.id.wg_columna_pagar, View.GONE)
            return v
        }
        val p = ag.porPagar(hoy)
        v.setViewVisibility(R.id.wg_columna_pagar, View.VISIBLE)
        v.setFloat(R.id.wg_gastado, "setTextSize", 24f)
        v.setTextViewText(R.id.wg_gastado_t, r.getString(R.string.gastado_mes))
        v.setTextViewText(R.id.wg_gastado, montoWidget(ag.resumenGastos(hoy).totalMes, privado))
        v.setTextViewText(R.id.wg_pagar, montoWidget(p.total, privado))
        v.setTextViewText(R.id.wg_falta, if (p.falta == 0L) r.getString(R.string.todo_pagado) else r.getString(R.string.falta_x, montoWidget(p.falta, privado)))
        v.setTextColor(R.id.wg_falta, if (p.falta == 0L) col.acento else col.apagado)
        return v
    }
}
