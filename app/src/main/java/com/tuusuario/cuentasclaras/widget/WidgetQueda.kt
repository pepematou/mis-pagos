package com.tuusuario.cuentasclaras.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate

/** 1.16: cuánto te queda del mes y cuánto puedes gastar por día hasta tu próximo ingreso. */
@AndroidEntryPoint
class WidgetQueda : WidgetBase() {
    override fun vistas(ctx: Context, ag: Agenda?, hoy: LocalDate, col: ColoresWidget.Colores, privado: Boolean): RemoteViews {
        val r = ctx.resources
        val v = RemoteViews(ctx.packageName, R.layout.widget_queda)
        v.setOnClickPendingIntent(R.id.widget_raiz, abrirApp(ctx))
        pintar(v, col, listOf(R.id.wq_monto), listOf(R.id.wq_titulo, R.id.wq_dia))
        val q = ag?.queda(hoy)
        if (ag == null || q == null) {
            v.setTextViewText(R.id.wq_titulo, r.getString(R.string.app_name))
            v.setViewVisibility(R.id.wq_monto, View.GONE)
            v.setTextViewText(R.id.wq_dia, r.getString(if (ag == null) R.string.widget_bloqueado else R.string.widget_anota_ingresos))
            return v
        }
        v.setViewVisibility(R.id.wq_monto, View.VISIBLE)
        v.setTextViewText(R.id.wq_titulo, r.getString(if (q.queda >= 0) R.string.reporte_queda else R.string.te_pasas_titulo))
        v.setTextViewText(R.id.wq_monto, montoWidget(if (q.queda >= 0) q.queda else -q.queda, privado))
        v.setTextColor(R.id.wq_monto, if (q.queda >= 0) col.texto else col.urgente)
        val al = ag.alcance(hoy)
        v.setTextViewText(R.id.wq_dia, al?.let { r.getString(R.string.widget_por_dia, montoWidget(maxOf(0, it.porDia), privado), Formato.fechaLarga(r, it.proximoPago)) } ?: "")
        v.setViewVisibility(R.id.wq_dia, if (al == null) View.GONE else View.VISIBLE)
        return v
    }
}
