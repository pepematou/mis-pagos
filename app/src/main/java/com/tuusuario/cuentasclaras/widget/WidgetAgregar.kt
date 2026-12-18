package com.tuusuario.cuentasclaras.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.tuusuario.cuentasclaras.R

/** 1.16: botón 1×1 que abre el editor de gasto (igual que el mosaico de ajustes rápidos). Sin montos. */
class WidgetAgregar : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val col = ColoresWidget.de(ctx)
        val v = RemoteViews(ctx.packageName, R.layout.widget_agregar)
        v.setOnClickPendingIntent(R.id.widget_raiz, WidgetBase.abrirApp(ctx, nuevoGasto = true))
        v.setTextColor(R.id.wa_texto, col.texto)
        v.setInt(R.id.wa_icono, "setColorFilter", col.acento)
        ids.forEach { manager.updateAppWidget(it, v) }
    }
}
